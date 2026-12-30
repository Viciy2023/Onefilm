package com.onefilm.android.tv.composebridge

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import com.onefilm.android.tv.bean.Channel
import com.onefilm.android.tv.compose.bridge.LegacyChapter
import com.onefilm.android.tv.compose.bridge.LegacyEdition
import com.onefilm.android.tv.compose.bridge.LegacyPlayer
import com.onefilm.android.tv.compose.bridge.LegacyTrack
import com.onefilm.android.tv.compose.bridge.PlayOption
import com.onefilm.android.tv.compose.feature.player.PlaybackEpisode
import com.onefilm.android.tv.compose.feature.player.PlayerUiSession
import com.onefilm.android.tv.playback.live.LivePlaybackController
import com.onefilm.android.tv.utils.LiveFavoriteStore

/**
 * 直播会话：把现有 [LivePlaybackController] 与 [LegacyPlayer] 适配成 [PlayerUiSession]。
 *
 * <p>与点播的 `VodUiSession` 不同，这里不是单例，必须由直播页面持有并在退出时释放；
 * 禁止写进 `PlaybackSession`。
 *
 * <p>直播不支持的 VOD 能力（选集、清晰度、章节、版次、片头片尾、倍速、解析、导入字幕）
 * 统一返回空值或空实现，菜单层按 [isLive] 裁剪。
 */
class LiveUiSession(
    private val legacy: LegacyPlayer,
    private val controller: LivePlaybackController,
    private val channelProvider: () -> Channel?,
) : PlayerUiSession {

    private val playerStateImpl = mutableStateOf(legacy.player)
    /** 缓冲状态用 Compose State 驱动：直接读 playbackState 不会在 BUFFERING→READY 时触发重组。 */
    private val bufferingStateImpl = mutableStateOf(false)
    private var stateListenedPlayer: Player? = null
    private val playbackStateListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            bufferingStateImpl.value = playbackState == Player.STATE_BUFFERING
        }

        override fun onRenderedFirstFrame() {
            // 有些直播流在持续出画时仍停留在 BUFFERING，首帧到达即认为可以收起加载层
            bufferingStateImpl.value = false
        }
    }
    /** 直播画面比例：0 原始 / 1 16:9 / 2 4:3 / 3 填充 / 4 裁剪（与旧版播放器一致）。 */
    private val resizeModeState = mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT)

    override val isLive: Boolean get() = true

    override val player: Player? get() = playerStateImpl.value
    override val playerState: State<Player?> get() = playerStateImpl

    /** 播放服务连接 / 播放器重建时由宿主调用，驱动 Compose 重组。 */
    fun onPlayerChanged(player: Player?) {
        playerStateImpl.value = player
        if (stateListenedPlayer !== player) {
            runCatching { stateListenedPlayer?.removeListener(playbackStateListener) }
            stateListenedPlayer = player
            runCatching { player?.addListener(playbackStateListener) }
        }
        bufferingStateImpl.value = player?.playbackState == Player.STATE_BUFFERING
    }

    override val legacyPlayer: LegacyPlayer get() = legacy

    override val url: String? get() = player?.currentMediaItem?.localConfiguration?.uri?.toString()
    override val siteKey: String get() = "live"
    override val vodId: String get() = channelProvider()?.name.orEmpty()
    override val title: String get() = channelProvider()?.show.orEmpty()
    override val description: String get() = ""

    override val queue: List<PlaybackEpisode> get() = emptyList()
    override val currentIndex: Int get() = -1
    override val currentEpisode: PlaybackEpisode? get() = null

    override val qualityOptions: List<PlayOption> get() = emptyList()
    override val qualityIndex: Int get() = 0
    override val hasAlternatives: Boolean
        get() = channelProvider()?.let { !it.isOnly } ?: false

    override val isPlaying: Boolean get() = player?.isPlaying == true
    override val isBuffering: Boolean get() = bufferingStateImpl.value
    override val durationMs: Long get() = 0L
    override val speed: Float get() = 1f
    override val error: String? get() = null
    override val parsing: Boolean get() = false

    private val engineRevision = mutableIntStateOf(0)
    override val engineMpv: Boolean
        get() {
            engineRevision.intValue
            return legacy.isMpv()
        }
    override val textureRender: Boolean get() = false
    override val resizeMode: Int get() = resizeModeState.intValue

    override val chapters: List<LegacyChapter> get() = emptyList()
    override val editions: List<LegacyEdition> get() = emptyList()

    override val speedPresets: List<Float> get() = listOf(1f)

    override fun speedText(value: Float): String = "%.1fx".format(value)

    override fun positionMs(): Long = player?.currentPosition?.coerceAtLeast(0L) ?: 0L

    override fun seekTo(positionMs: Long) {
        // 直播流本身不可 seek；回看（catchup）时媒体会被标记为非 live，才允许拖动
        if (playingLive()) return
        player?.seekTo(positionMs.coerceAtLeast(0L))
    }

    override fun seekBy(deltaMs: Long) {
        if (playingLive()) return
        val target = player ?: return
        val max = target.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
        target.seekTo((target.currentPosition + deltaMs).coerceIn(0L, max))
    }

    override fun toggle() {
        val target = player ?: return
        if (target.isPlaying) target.pause() else target.play()
    }

    override fun retry() = controller.refresh()

    override fun saveHistory() = Unit

    override fun enforceMarkers() = Unit

    override fun updateSpeed(value: Float) = Unit

    /** 直播的「收藏」是收藏频道（按直播源隔离），不是点播的影片收藏。 */
    /** 收藏状态版本号：变化时驱动菜单重组（[favorite] 读它建立依赖）。 */
    private val favoriteRevision = mutableStateOf(0)
    /** 收藏状态变化回调：宿主用它重建频道面板里的收藏组。 */
    var onFavoriteChanged: ((String, Boolean) -> Unit)? = null

    override fun toggleFavorite() {
        val channel = channelProvider() ?: return
        toggleFavoriteByName(channel.name)
    }

    /** 按频道名切换收藏（频道列表长按、收藏组内取消都走这里）。 */
    fun toggleFavoriteByName(name: String) {
        if (name.isBlank()) return
        val nowFavorite = LiveFavoriteStore.toggle(name)
        favoriteRevision.value++
        onFavoriteChanged?.invoke(name, nowFavorite)
    }

    /** 外部改动收藏后调用，驱动菜单重新读取状态。 */
    fun refreshFavorite() {
        favoriteRevision.value++
    }

    override fun selectQuality(index: Int) = Unit

    /** 切到当前频道的下一条线路。 */
    override fun switchLine() = controller.nextLine(false)

    override fun selectChapter(index: Int) = Unit

    override fun selectEdition(index: Int) = Unit

    override fun tracks(): List<LegacyTrack> = legacy.tracks()

    override fun selectTrack(track: LegacyTrack) = legacy.selectTrack(track)

    override fun addSubtitle(name: String, url: String, lang: String) = Unit

    override val decodeLabel: String get() = legacy.decodeText()
    override val renderLabel: String get() = "Surface"
    override val resizeLabel: String
        get() = when (resizeMode) {
            AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH -> res(com.onefilm.android.tv.compose.R.string.player_resize_16_9)
            AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT -> res(com.onefilm.android.tv.compose.R.string.player_resize_4_3)
            AspectRatioFrameLayout.RESIZE_MODE_FILL -> res(com.onefilm.android.tv.compose.R.string.player_resize_fill)
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> res(com.onefilm.android.tv.compose.R.string.player_resize_crop)
            else -> res(com.onefilm.android.tv.compose.R.string.player_resize_original)
        }
    override val subtitleLabel: String get() = "关"
    override val audioLabel: String get() = "默认"
    override val videoLabel: String get() = "默认"
    override val subtitleScale: Float get() = 1f
    override val subtitlePosition: Float get() = 0f
    override val subtitleColor: String get() = "白"
    override val textOffsetMs: Long get() = legacy.textOffset()
    override val audioOffsetMs: Long get() = legacy.audioOffset()
    override val repeatMode: Int get() = Player.REPEAT_MODE_OFF
    override val openingMs: Long get() = 0L
    override val endingMs: Long get() = 0L
    override val favorite: Boolean
        get() {
            favoriteRevision.value // 建立 Compose 依赖：收藏变化后菜单立即刷新
            return channelProvider()?.let { LiveFavoriteStore.isFavorite(it.name) } ?: false
        }
    override val qualityLabel: String get() = "默认"
    override val flagName: String get() = channelProvider()?.line.orEmpty()

    override fun setEngine(mpv: Boolean) {
        legacy.setEngine(mpv)
        engineRevision.intValue++
    }
    override fun toggleDecode() = legacy.toggleDecode()
    override fun cycleResizeMode() {
        resizeModeState.intValue = (resizeModeState.intValue + 1) % 5
        (player as? androidx.media3.mpvplayer.MpvPlayer)?.setResizeMode(resizeModeState.intValue)
    }
    override fun cycleSubtitle() = Unit
    override fun cycleSubtitleScale() = Unit
    override fun cycleSubtitlePosition() = Unit
    override fun cycleSubtitleColor() = Unit
    override fun cycleAudio() = Unit
    override fun cycleVideo() = Unit
    override fun toggleRepeat() = Unit
    override fun replay() = Unit
    override fun toggleRenderMode() = Unit
    override fun shiftTextOffset(deltaMs: Long) = legacy.setTextOffset(legacy.textOffset() + deltaMs)
    override fun shiftAudioOffset(deltaMs: Long) = legacy.setAudioOffset(legacy.audioOffset() + deltaMs)

    private fun res(id: Int): String = com.onefilm.android.tv.App.get().getString(id)

    override suspend fun parseAndPlay(engine: String?): Boolean = false

    private fun playingLive(): Boolean = player?.isCurrentMediaItemLive == true
}
