package com.onefilm.android.tv.composebridge

import android.content.Context
import com.onefilm.android.tv.compose.R

import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Surface
import androidx.media3.common.C
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.ui.PlayerView
import com.onefilm.android.tv.App
import com.onefilm.android.tv.Constant
import com.onefilm.android.tv.bean.Track
import com.onefilm.android.tv.compose.bridge.LegacyChapter
import com.onefilm.android.tv.compose.bridge.LegacyEdition
import com.onefilm.android.tv.compose.bridge.LegacyPlayer
import com.onefilm.android.tv.compose.bridge.LegacyPlayerListener
import com.onefilm.android.tv.compose.bridge.LegacyTrack
import com.onefilm.android.tv.player.PlayerManager
import com.onefilm.android.tv.player.media.PlaySpec
import com.onefilm.android.tv.player.track.TrackUtil
import com.onefilm.android.tv.service.PlaybackService
import com.onefilm.android.tv.setting.PlayerSetting
import com.onefilm.android.tv.setting.SubtitleSetting

/** 包装旧 PlayerManager，优先复用 PlaybackService 的实例以保留 MediaSession/后台播放。 */
class AppLegacyPlayer(
    private val forceStandalone: Boolean = false,
    /** 仅 VOD 点播播放器注册剧集导航回调；直播默认 false，避免劫持直播通知栏上一台/下一台/停止。 */
    private val registerVodQueueNav: Boolean = false,
) : LegacyPlayer {

    private data class PendingStart(
        val url: String,
        val key: String,
        val title: String,
        val startMs: Long,
        val headers: Map<String, String>,
        val extras: com.onefilm.android.tv.compose.bridge.ResolvedPlaybackExtras? = null,
    )

    private val context: Context = App.get()
    private var manager: PlayerManager? = null
    private var service: PlaybackService? = null
    private var pendingStart: PendingStart? = null
    private var pendingSurface: Surface? = null
    private var boundView: PlayerView? = null
    private var renderMode: Int = PlayerSetting.getRender()
    private var liveHint: Boolean = false

    /** 直播宿主起播前显式标记为直播，使 PlaySpec / MpvPlayer 的 isLive 不依赖 mpv 容器时长猜测。 */
    fun setLiveHint(live: Boolean) {
        liveHint = live
    }
    private var standalone = false
    /** release() 幂等：退出路径与 onDestroy 都会调用，避免重复解绑。 */
    private var released = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private val fallbackRunnable = Runnable { fallbackStandalone() }
    override var listener: LegacyPlayerListener? = null

    override val player: Player?
        get() = manager?.player

    /** 供共享直播页反射创建 CastDialog（CastDialog 只在 mobile 源集）。 */
    val playerManager: PlayerManager?
        get() = manager

    private val standaloneCallback = object : PlayerManager.Callback {
        override fun onPrepare() = listener?.onPrepare() ?: Unit
        override fun onTracksChanged() = listener?.onTracksChanged() ?: Unit
        override fun onDecodeChanged() = listener?.onDecodeChanged() ?: Unit
        override fun onMediaOptionsChanged() { listener?.onTracksChanged() }
        override fun onError(msg: String) = listener?.onError(msg) ?: Unit
        override fun onPlayerRebuild(newPlayer: Player?) = listener?.onPlayerRebuild(newPlayer) ?: Unit
        override fun onDanmakuSourceChanged(uri: android.net.Uri?) = Unit
        override fun onDanmakuConfigChanged(config: androidx.media3.ui.danmaku.DanmakuConfig) = Unit
        override fun onDanmakuEnabledChanged(enabled: Boolean) = Unit
        override fun onDanmakuSent(text: String) = Unit
    }

    private val serviceCallback = object : PlaybackService.PlayerCallback {
        override fun onPrepare() { listener?.onPrepare() }
        override fun onTracksChanged() { listener?.onTracksChanged() }
        override fun onDecodeChanged() { listener?.onDecodeChanged() }
        override fun onMediaOptionsChanged() { listener?.onTracksChanged() }
        override fun onError(msg: String) { listener?.onError(msg) }
        override fun onPlayerRebuild(newPlayer: Player?) { listener?.onPlayerRebuild(newPlayer) }
        override fun onDanmakuSourceChanged(uri: android.net.Uri?) {}
        override fun onDanmakuConfigChanged(config: androidx.media3.ui.danmaku.DanmakuConfig) {}
        override fun onDanmakuEnabledChanged(enabled: Boolean) {}
        override fun onDanmakuSent(text: String) {}
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            if (released) {
                runCatching { context.unbindService(this) }
                return
            }
            val local = binder as? PlaybackService.LocalBinder ?: return
            val svc = local.service
            // 若服务绑定迟到、此前已建了独立播放器，先释放独立引擎再接管服务，避免双播放器同时出声。
            if (standalone) {
                runCatching { manager?.release() }
                standalone = false
            }
            service = svc
            manager = svc.player()
            svc.removePlayerCallback(serviceCallback)
            svc.addPlayerCallback(serviceCallback)
            // 仅 VOD 点播播放器接管媒体导航：直播实例（registerVodQueueNav=false）不覆盖服务回调，
            // 保留 PlaybackService 自带的直播上一台/下一台、停止与 STATE_ENDED 换台逻辑。
            if (registerVodQueueNav) {
                runCatching { svc.setNavigationCallback(playbackSessionNavCallback, null) }
                vodNavOwner = this@AppLegacyPlayer
            }
            boundView?.let { view ->
                view.setRender(renderMode)
                manager?.bindPlayerView(view)
            }
            pendingSurface?.let { manager?.attachMpvSurface(it) }
            listener?.onPlayerRebuild(manager?.player)
            pendingStart?.let { startInternal(it) }
            pendingStart = null
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            if (released) return
            service = null
            manager = null
            listener?.onPlayerRebuild(null)
        }
    }

    init {
        if (forceStandalone) {
            // 强制独立播放器（手机竖屏直播使用）：不与点播共享 PlaybackService.player()，避免回调串扰与释放互停
            fallbackStandalone()
        } else {
            val bound = runCatching {
                context.bindService(
                    Intent(context, PlaybackService::class.java).setAction(PlaybackService.LOCAL_BIND_ACTION),
                    connection,
                    Context.BIND_AUTO_CREATE,
                )
            }.getOrDefault(false)
            // 服务无法立即连接或 2 秒内未绑上时，退回独立 PlayerManager 保证播放可用。
            if (!bound) fallbackStandalone() else mainHandler.postDelayed(fallbackRunnable, 2_000L)
        }
    }

    private fun fallbackStandalone() {
        if (released || manager != null) return
        standalone = true
        manager = PlayerManager(standaloneCallback)
        listener?.onPlayerRebuild(manager?.player)
        pendingStart?.let { startInternal(it) }
        pendingStart = null
    }

    override fun start(
        url: String,
        key: String,
        title: String,
        startMs: Long,
        headers: Map<String, String>,
    ) {
        startWithExtras(url, key, title, startMs, headers, com.onefilm.android.tv.compose.bridge.ResolvedPlaybackExtras())
    }

    override fun startWithExtras(
        url: String,
        key: String,
        title: String,
        startMs: Long,
        headers: Map<String, String>,
        extras: com.onefilm.android.tv.compose.bridge.ResolvedPlaybackExtras,
    ) {
        val pending = PendingStart(url, key, title, startMs, headers, extras)
        if (manager != null) startInternal(pending) else pendingStart = pending
    }

    private fun startInternal(pending: PendingStart) {
        val metadata = MediaMetadata.Builder().setTitle(pending.title).build()
        val e = pending.extras
        val hasRichExtras = e != null && (e.format.isNotBlank() || e.drmKey.isNotBlank() || e.drmType.isNotBlank() || e.subs.isNotEmpty())
        val spec = if (hasRichExtras && e != null) {
            // 复用原生 PlaySpec.from(Result, ...) 携带 format(mime)/drm/subs 构造完整播放规格
            val r = com.onefilm.android.tv.bean.Result().apply {
                setUrl(pending.url)
                setHeader(pending.headers)
                if (e.format.isNotBlank()) setFormat(e.format)
                if (e.drmKey.isNotBlank() || e.drmType.isNotBlank() || e.drmHeaders.isNotEmpty()) {
                    setDrm(com.onefilm.android.tv.bean.Drm.create(e.drmKey, e.drmType, e.drmHeaders, e.drmForceKey))
                }
                if (e.subs.isNotEmpty()) {
                    setSubs(e.subs.map { s ->
                        com.onefilm.android.tv.bean.Sub.from(s.name, s.url, s.lang, s.format)
                    })
                }
            }
            PlaySpec.from(r, pending.key, metadata).checkUa()
        } else {
            PlaySpec.from(
                pending.key,
                pending.url,
                pending.headers.toMutableMap(),
                metadata,
            ).checkUa()
        }
        spec.setLive(liveHint)
        manager?.start(spec, PlayerSetting.getPlayTimeout() * 1000L, pending.startMs)
    }

    override fun bindPlayerView(view: PlayerView) {
        boundView = view
        view.setRender(renderMode)
        manager?.bindPlayerView(view)
        if (!isMpv()) com.onefilm.android.tv.player.subtitle.OutlineSubtitleView.attachTo(view)
    }

    override fun attachMpvSurface(surface: Surface?) {
        pendingSurface = surface
        manager?.attachMpvSurface(surface)
    }

    override fun isMpv(): Boolean = manager?.isMpv == true

    override fun isMpvEngineAvailable(): Boolean =
        runCatching { com.onefilm.android.tv.player.mpv.MpvUtil.isAvailable() }.getOrDefault(false)

    override fun setEngine(mpv: Boolean) {
        val target = mpv && isMpvEngineAvailable()
        manager?.setEngine(if (target) PlayerSetting.ENGINE_MPV else PlayerSetting.ENGINE_EXO)
    }

    override fun setRender(mode: Int) {
        renderMode = mode
        boundView?.setRender(mode)
    }

    override fun toggleDecode() {
        manager?.toggleDecode()
    }

    override fun isSoftwareDecode(): Boolean = manager?.isSoftwareDecode == true

    override fun decodeText(): String = if (isSoftwareDecode()) context.getString(R.string.player_decode_sw) else context.getString(R.string.player_decode_hw)

    override fun tracks(): List<LegacyTrack> {
        val tracks = manager?.currentTracks ?: return emptyList()
        val result = ArrayList<LegacyTrack>()
        tracks.groups.forEachIndexed { groupIdx, group: Tracks.Group ->
            for (i in 0 until group.length) {
                val format = group.getTrackFormat(i)
                val fallbackTypeName = when (group.type) {
                    C.TRACK_TYPE_AUDIO -> "音轨"
                    C.TRACK_TYPE_TEXT -> "字幕"
                    else -> "轨道"
                }
                val codecSuffix = if (!format.codecs.isNullOrBlank()) " · " + format.codecs!!.substringAfterLast('.').uppercase() else ""
                val friendlyName: String = when {
                    !format.label.isNullOrBlank() -> format.label.orEmpty()
                    !format.language.isNullOrBlank() -> format.language.orEmpty()
                    format.id != null && format.id!!.startsWith("mpv-") -> "$fallbackTypeName${i + 1}$codecSuffix"
                    else -> format.id ?: context.getString(R.string.player_track_name, i + 1)
                }
                result.add(
                    LegacyTrack(
                        type = group.type,
                        name = friendlyName,
                        format = TrackUtil.describeFormat(format),
                        selected = group.isTrackSelected(i),
                        language = format.language.orEmpty(),
                        codec = format.codecs.orEmpty(),
                        channels = if (format.channelCount == androidx.media3.common.C.LENGTH_UNSET) 0 else format.channelCount,
                        groupIndex = groupIdx,
                        indexInGroup = i,
                    ),
                )
            }
        }
        return result
    }

    override fun selectTrack(track: LegacyTrack) {
        // 优先按 (groupIndex, indexInGroup) 精确 TrackSelectionOverride 选轨，避免同 format 描述多音轨串轨
        val mediaPlayer = manager?.player
        if (mediaPlayer != null && track.groupIndex >= 0 && track.indexInGroup >= 0) {
            val groups = mediaPlayer.currentTracks.groups
            val targetGroup = groups.getOrNull(track.groupIndex)
            if (targetGroup != null && targetGroup.type == track.type && track.indexInGroup < targetGroup.length) {
                val builder = mediaPlayer.trackSelectionParameters.buildUpon().clearOverridesOfType(track.type)
                if (track.type == C.TRACK_TYPE_TEXT) {
                    builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !track.selected)
                }
                if (track.type == C.TRACK_TYPE_AUDIO) {
                    builder.setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, !track.selected)
                }
                if (track.selected) {
                    builder.setOverrideForType(
                        androidx.media3.common.TrackSelectionOverride(targetGroup.mediaTrackGroup, listOf(track.indexInGroup)),
                    )
                }
                mediaPlayer.trackSelectionParameters = builder.build()
                Track(track.type, track.name, track.format).apply {
                    isSelected = track.selected
                    key(manager?.key ?: "")
                }.save()
                listener?.onTracksChanged()
                return
            }
        }
        val item = Track(track.type, track.name, track.format)
        item.isSelected = track.selected
        item.key(manager?.key ?: "")
        manager?.setTrack(item)
    }

    override fun chapters(): List<LegacyChapter> =
        manager?.currentMediaChapters.orEmpty().map { chapter ->
            LegacyChapter(
                label = chapter.label,
                timeMs = if (chapter.timeUs == C.TIME_UNSET) -1L else chapter.timeUs / 1000L,
                selected = chapter.selected,
            )
        }

    override fun selectChapter(index: Int) {
        val chapter = manager?.currentMediaChapters?.getOrNull(index) ?: return
        if (chapter.timeUs != C.TIME_UNSET) manager?.selectChapter(chapter)
    }

    override fun editions(): List<LegacyEdition> =
        manager?.currentMediaEditions.orEmpty().map { edition ->
            LegacyEdition(
                label = edition.label,
                durationMs = if (edition.durationUs == C.TIME_UNSET) -1L else edition.durationUs / 1000L,
                selected = edition.selected,
            )
        }

    override fun selectEdition(index: Int) {
        manager?.currentMediaEditions?.getOrNull(index)?.let { manager?.selectEdition(it) }
    }

    override fun toggleRepeat() {
        manager?.let { it.setRepeatOne(!it.isRepeatOne) }
    }

    override fun setTextOffset(ms: Long) {
        manager?.setTextOffsetMs(ms)
    }

    override fun setAudioOffset(ms: Long) {
        manager?.setAudioOffsetMs(ms)
    }

    override fun textOffset(): Long = manager?.textOffsetMs ?: 0L

    override fun audioOffset(): Long = manager?.audioOffsetMs ?: 0L

    override fun setDanmakuEnabled(enabled: Boolean) {
        manager?.setDanmakuEnabled(enabled)
    }

    override fun preload(url: String, key: String, title: String) {
        preloadWithHeaders(url, key, title, emptyMap())
    }

    override fun preloadWithHeaders(url: String, key: String, title: String, headers: Map<String, String>) {
        val metadata = MediaMetadata.Builder().setTitle(title).build()
        val spec = PlaySpec.from(key, url, headers.toMutableMap(), metadata).checkUa()
        manager?.preload(spec, 0L)
    }

    override fun addSubtitle(name: String, url: String, lang: String) {
        val format = com.onefilm.android.tv.player.track.TrackUtil.getSubtitleMimeType(name)
        manager?.setSub(com.onefilm.android.tv.bean.Sub.from(name, url, lang, format))
    }

    override fun subtitleScale(): Float = SubtitleSetting.getScale()

    override fun cycleSubtitleScale() {
        val values = listOf(0.8f, 1.0f, 1.2f, 1.5f)
        val next = values[(values.indexOfFirst { it == subtitleScale() }.takeIf { it >= 0 }?.plus(1) ?: 1) % values.size]
        SubtitleSetting.putScale(next)
        manager?.applySubtitleStyle()
    }

    override fun subtitlePosition(): Float = SubtitleSetting.getPosition()

    override fun cycleSubtitlePosition() {
        val values = listOf(-5f, 0f, 5f, 10f, 20f)
        val next = values[(values.indexOfFirst { it == subtitlePosition() }.takeIf { it >= 0 }?.plus(1) ?: 1) % values.size]
        SubtitleSetting.putPosition(next)
        manager?.applySubtitleStyle()
    }

    private val subtitleColorPalette: List<Int>
        get() = listOf(
            SubtitleSetting.SUBTITLE_COLOR_WHITE,
            SubtitleSetting.SUBTITLE_COLOR_YELLOW,
            SubtitleSetting.SUBTITLE_COLOR_CYAN,
            SubtitleSetting.SUBTITLE_COLOR_GREEN,
            SubtitleSetting.SUBTITLE_COLOR_ORANGE,
        )

    private val subtitleColorResIds: List<Int>
        get() = listOf(
            R.string.player_color_white,
            R.string.player_color_yellow,
            R.string.player_color_cyan,
            R.string.player_color_green,
            R.string.player_color_orange,
        )

    override fun subtitleColorLabel(): String {
        val idx = subtitleColorPalette.indexOf(SubtitleSetting.getTextColor()).coerceAtLeast(0)
        return context.getString(subtitleColorResIds[idx])
    }

    override fun cycleSubtitleColor() {
        val nextIdx = com.onefilm.android.tv.compose.feature.player.PlaybackLogicRules.nextColorIndex(
            SubtitleSetting.getTextColor(), subtitleColorPalette,
        )
        SubtitleSetting.putTextColor(subtitleColorPalette[nextIdx])
        val currentMode = SubtitleSetting.getStyleMode()
        val targetMode = com.onefilm.android.tv.compose.feature.player.PlaybackLogicRules.subtitleStyleAfterColorPick(currentMode)
        if (currentMode != targetMode) SubtitleSetting.putStyleMode(targetMode)
        manager?.applySubtitleStyle()
        listener?.onTracksChanged()
    }

    private val playbackSessionNavCallback = object : PlaybackService.NavigationCallback {
        override fun onPrev() {
            com.onefilm.android.tv.compose.feature.player.PlaybackSession.playPrevious(
                context, com.onefilm.android.tv.compose.bridge.ComposeDependencies.playbackResolver,
            )
        }

        override fun onNext() {
            com.onefilm.android.tv.compose.feature.player.PlaybackSession.playNext(
                context, com.onefilm.android.tv.compose.bridge.ComposeDependencies.playbackResolver,
            )
        }

        override fun onStop() {
            com.onefilm.android.tv.compose.feature.player.PlaybackSession.stop()
        }

        override fun onReplay() {
            com.onefilm.android.tv.compose.feature.player.PlaybackSession.replay()
        }
    }

    override fun release() {
        if (released) return
        released = true
        mainHandler.removeCallbacks(fallbackRunnable)
        // 只清理本实例注册过的导航回调，避免旧播放器 release 误清新播放器回调；直播实例从不触碰该回调
        if (vodNavOwner === this) {
            vodNavOwner = null
            if (!standalone) runCatching { service?.setNavigationCallback(null, null) }
        }
        // 先注销服务回调并清空监听者，避免停止/解绑过程或后续外部 MediaClient 触发已销毁页面的回调。
        runCatching { service?.removePlayerCallback(serviceCallback) }
        if (standalone) {
            // 独立播放器只释放自身 PlayerManager，不停止也不 shutdown 任何共享 PlaybackService
            runCatching { manager?.release() }
        } else {
            // 解绑不足以停止播放：PlaybackService 是前台服务，可能仍有媒体客户端连着。
            runCatching { manager?.player?.stop() }
            runCatching { manager?.player?.clearMediaItems() }
            runCatching { service?.shutdown() }
            runCatching { context.unbindService(connection) }
        }
        manager = null
        service = null
        pendingStart = null
        pendingSurface = null
        boundView = null
        listener = null
    }

    private companion object {
        /** 当前把 VOD 队列导航回调注册到 PlaybackService 的实例（用于 release 时只清自己的回调）。 */
        @Volatile
        var vodNavOwner: AppLegacyPlayer? = null
    }
}
