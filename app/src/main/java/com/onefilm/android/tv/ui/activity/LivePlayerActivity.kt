package com.onefilm.android.tv.ui.activity

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.MotionEvent
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import kotlin.math.abs
import com.onefilm.android.tv.api.config.LiveConfig
import com.onefilm.android.tv.api.config.VodConfig
import com.onefilm.android.tv.bean.Channel
import com.onefilm.android.tv.bean.Config
import com.onefilm.android.tv.bean.EpgData
import com.onefilm.android.tv.bean.Group
import com.onefilm.android.tv.bean.Keep
import com.onefilm.android.tv.bean.Live
import com.onefilm.android.tv.bean.Result
import com.onefilm.android.tv.compose.bridge.LegacyPlayerListener
import com.onefilm.android.tv.compose.feature.live.LivePlayerRoute
import com.onefilm.android.tv.composebridge.AppLegacyPlayer
import com.onefilm.android.tv.composebridge.LiveUiSession
import com.onefilm.android.tv.impl.Callback
import com.onefilm.android.tv.model.LiveViewModel
import com.onefilm.android.tv.playback.live.LivePlaybackController
import com.onefilm.android.tv.playback.live.LivePlaybackHost
import java.time.ZoneId

/**
 * 新版直播播放页（M2 骨架，TV）。
 *
 * <p>与旧 [LiveActivity] 并存，通过设置开关切换。播放内核仍是 `AppLegacyPlayer`
 * → `PlaybackService` → `PlayerManager`，UI 换成 Compose 的 [LivePlayerRoute]，
 * 因此直播与点播共用同一套播放器壳与 AI 字幕。
 */
class LivePlayerActivity : AppCompatActivity(), LivePlaybackHost {

    private lateinit var legacy: AppLegacyPlayer
    private lateinit var viewModel: LiveViewModel
    private lateinit var controller: LivePlaybackController
    private lateinit var session: LiveUiSession

    private var live: Live? = null
    private var channel: Channel? = null
    private var groupPosition = 0
    private var playbackKey: String? = null

    private val loadingState = mutableStateOf(true)
    private val errorState = mutableStateOf<String?>(null)
    /** 首次进入直播且还没出现画面时显示的启动页；切台不会重新置位。 */
    private val splashState = mutableStateOf(true)
    private val splashShownAt = SystemClock.elapsedRealtime()
    private val splashHandler = Handler(Looper.getMainLooper())
    private val firstFrameListener = object : Player.Listener {
        override fun onRenderedFirstFrame() {
            hideSplash("first-frame")
        }
    }

    private fun hideSplash(reason: String) {
        if (!splashState.value) return
        splashState.value = false
        Log.i("LiveSplash", "hide reason=$reason cost=${SystemClock.elapsedRealtime() - splashShownAt}ms")
    }
    private val groupsState = mutableStateOf<List<Group>>(emptyList())
    private val groupIndexState = mutableIntStateOf(-1)
    private val channelIndexState = mutableIntStateOf(-1)
    private val epgState = mutableStateOf<List<EpgData>>(emptyList())
    private var loadLiveStartedAt = 0L

    // 手机专属：手势 / 锁屏 / 旋转
    private val isMobile: Boolean by lazy {
        // 投影仪/平板类设备常把 uiMode 报成 NORMAL，不能据此判断端；
        // 手机包 applicationId 带 .mobile 后缀，和 AppLiveLauncher 的规则保持一致。
        packageName.endsWith(".mobile")
    }
    private val lockedState = mutableStateOf(false)
    /** 频道面板是否打开：打开时手势不接管触摸，交给 Compose 面板。 */
    @Volatile private var browseOpen = false
    private var gestureStartX = 0f
    private var gestureStartY = 0f
    private var gestureMode = 0 // 0 无 / 1 亮度 / 2 音量 / 3 切台
    private var startBrightness = 1f
    private var startVolume = 0
    private val audioManager by lazy { getSystemService(AudioManager::class.java) }

    // 手势 OSD：亮度/音量变化时短暂显示
    private val brightnessHint = mutableStateOf<Float?>(null)
    private val volumeHint = mutableStateOf<Int?>(null)
    private val hintHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val clearHint = Runnable {
        brightnessHint.value = null
        volumeHint.value = null
    }

    private fun scheduleHintClear() {
        hintHandler.removeCallbacks(clearHint)
        hintHandler.postDelayed(clearHint, 1_500L)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        legacy = AppLegacyPlayer().apply {
            listener = object : LegacyPlayerListener {
                override fun onPrepare() {
                    loadingState.value = false
                    errorState.value = null
                }

                override fun onTracksChanged() = Unit

                override fun onDecodeChanged() = Unit

                override fun onError(message: String) {
                    errorState.value = message
                    loadingState.value = false
                }

                override fun onPlayerRebuild(player: Player?) {
                    if (this@LivePlayerActivity::session.isInitialized) {
                        session.onPlayerChanged(player)
                    }
                    // 首帧回调只挂在直播用的这个 Player 上，点播链路不参与
                    player?.addListener(firstFrameListener)
                }
            }
        }
        viewModel = ViewModelProvider(this)[LiveViewModel::class.java]
        controller = viewModel.createPlaybackController(this)
        session = LiveUiSession(legacy, controller) { channel }

        viewModel.live().observe(this) { onLiveParsed(it) }
        viewModel.playback().observe(this) { it?.let { result -> controller.onPlaybackResult(result) } }
        viewModel.error().observe(this) { message ->
            if (!message.isNullOrBlank()) {
                errorState.value = message
                loadingState.value = false
            }
        }
        viewModel.epg().observe(this) { epg ->
            epgState.value = epg?.list.orEmpty()
        }

        setContent {
            val groupItems = groupsState.value.map { com.onefilm.android.tv.compose.feature.live.LiveGroupItem(it.name) }
            val currentGroup = groupsState.value.getOrNull(groupIndexState.value)
            val channelItems = currentGroup?.channel
                ?.filterNotNull()
                ?.map { com.onefilm.android.tv.compose.feature.live.LiveChannelItem(it.number, it.name, it.logo) }
                .orEmpty()
            val epgItems = epgState.value.map {
                com.onefilm.android.tv.compose.feature.live.LiveEpgItem(it.time, it.title)
            }

            LivePlayerRoute(
                session = session,
                loading = loadingState.value,
                showSplash = splashState.value && errorState.value.isNullOrBlank(),
                error = errorState.value,
                groups = groupItems,
                channels = channelItems,
                groupIndex = groupIndexState.value,
                channelIndex = channelIndexState.value,
                epg = epgItems,
                onSelectGroup = { index ->
                    groupsState.value.getOrNull(index)?.let { controller.selectGroup(it) }
                },
                onSelectChannel = { index ->
                    val group = groupsState.value.getOrNull(groupIndexState.value)
                    val channel = group?.channel?.filterNotNull()?.getOrNull(index)
                    if (group != null && channel != null) {
                        // 必须同步 group.position，否则上下键切台会从旧索引 +1（跳到错误频道）
                        group.setPosition(index)
                        channel.group(group)
                        controller.selectChannel(channel)
                    }
                },
                onSelectEpg = { index ->
                    epgState.value.getOrNull(index)?.let { controller.selectEpg(it) }
                },
                onLongPressChannel = { index ->
                    groupsState.value.getOrNull(groupIndexState.value)
                        ?.channel
                        ?.filterNotNull()
                        ?.getOrNull(index)
                        ?.let { channel ->
                            val name = channel.name
                            if (Keep.exist(name)) {
                                Keep.delete(name)
                            } else {
                                Keep().apply {
                                    key = name
                                    type = 1
                                    save()
                                }
                            }
                        }
                },
                onBack = { finish() },
                onPreviousChannel = { controller.prevChannel() },
                onNextChannel = { controller.nextChannel() },
                isMobile = isMobile,
                isLocked = lockedState.value,
                onToggleLock = { lockedState.value = !lockedState.value },
                onRotate = {
                    requestedOrientation =
                        if (requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE) {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                        } else {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        }
                },
                brightnessHint = brightnessHint.value,
                volumeHint = volumeHint.value,
                onBrowseVisibleChange = { browseOpen = it },
                onCast = {
                    val manager = legacy.playerManager
                    if (manager != null) {
                        runCatching {
                            val clazz = Class.forName("com.onefilm.android.tv.ui.dialog.CastDialog")
                            val dialog = clazz
                                .getMethod("create", com.onefilm.android.tv.player.PlayerManager::class.java)
                                .invoke(null, manager) as? android.app.Dialog
                            dialog?.show()
                        }
                    }
                },
            )
        }

        loadLive()

        // 兜底：10 秒还没出首帧就收起启动页，避免一直停在启动页
        splashHandler.postDelayed({ hideSplash("timeout") }, 10_000L)

        // 直播默认关闭 AI 字幕（每次进入都重置），避免识别占用 CPU 拖慢起播与切台
        runCatching {
            com.onefilm.android.tv.compose.bridge.ComposeDependencies.aiSubtitle?.setEnabled(false)
        }
    }

    private fun loadLive() {
        loadLiveStartedAt = System.currentTimeMillis()
        android.util.Log.i("LiveUrl", "loadLive start")
        // 与 AppLiveLauncher 一致：先按设置里的直播接口加载，避免直接 am start 时 LiveConfig 为空
        try {
            val saved = com.github.catvod.utils.Prefers.getString("compose_live_url")
            val config = if (saved.isNullOrBlank()) {
                Config.getAll(1).firstOrNull {
                    !it.url.isNullOrBlank() && it.url != VodConfig.getUrl()
                }
            } else {
                Config.find(saved, 1)
            }
            if (config != null) {
                LiveConfig.load(config, object : Callback() {
                    override fun success() {
                        viewModel.parse(LiveConfig.get().home)
                    }

                    override fun error(msg: String) {
                        errorState.value = msg
                        loadingState.value = false
                    }
                })
                return
            }
            val home = LiveConfig.get().home
            if (home.groups.isNullOrEmpty()) {
                LiveConfig.get().init().load(object : Callback() {
                    override fun success() {
                        viewModel.parse(LiveConfig.get().home)
                    }

                    override fun error(msg: String) {
                        errorState.value = msg
                        loadingState.value = false
                    }
                })
            } else {
                viewModel.parse(home)
            }
        } catch (t: Throwable) {
            errorState.value = t.message
            loadingState.value = false
        }
    }

    private fun onLiveParsed(live: Live) {
        android.util.Log.i(
            "LiveUrl",
            "onLiveParsed groups=${live.groups?.size ?: 0}"
                + " cost=${System.currentTimeMillis() - loadLiveStartedAt}ms",
        )
        this.live = live
        // Java 侧列表可能含 null（解析失败的频道组/频道），必须先滤掉再访问字段
        val visibleGroups = live.groups
            ?.filterNotNull()
            ?.filter { !it.isHidden && !it.channel.isNullOrEmpty() }
            .orEmpty()
        groupsState.value = visibleGroups
        val group = visibleGroups.firstOrNull() ?: return
        val first = group.channel?.filterNotNull()?.firstOrNull() ?: return
        groupIndexState.value = 0
        channelIndexState.value = 0
        controller.selectGroup(group)
        // 必须把频道绑定回所属 Group：LiveConfig.setKeep() 会读 channel.getGroup().isHidden()
        controller.selectChannel(first.group(group))
    }

    // ---- LivePlaybackHost ----

    override fun getGroupCount(): Int = live?.groups?.size ?: 0

    override fun getGroupPosition(): Int = groupPosition

    override fun getGroup(position: Int): Group =
        live?.groups?.getOrNull(position) ?: Group("")

    override fun isPlayerLive(): Boolean = legacy.player?.isCurrentMediaItemLive == true

    override fun hasPlaybackSession(): Boolean = legacy.player != null

    override fun isPlaybackServiceReady(): Boolean = true

    override fun restorePlaybackKey(key: String?) {
        playbackKey = key
    }

    override fun getPlayerPosition(): Long = legacy.player?.currentPosition ?: 0L

    override fun getZoneId(): ZoneId = ZoneId.systemDefault()

    override fun onCatchupRequested() = Unit

    override fun stopPlaybackForRefresh() {
        // 切台不 stop：旧画面保留到新流首帧，避免中间黑屏
    }

    override fun startPlayback(result: Result, position: Long, metadata: MediaMetadata) {
        // 新流开始播放：清掉上一条线路的错误提示
        errorState.value = null
        val url = result.realUrl?.takeIf { it.isNotBlank() }
        if (url == null) {
            errorState.value = result.msg ?: "直播地址为空"
            loadingState.value = false
            return
        }
        playbackKey = url
        val startedAt = System.currentTimeMillis()
        legacy.start(url, url, metadata.displayTitle?.toString().orEmpty(), position, result.header)
        android.util.Log.i(
            "LiveUrl",
            "start title=${metadata.displayTitle} url=$url cost=${System.currentTimeMillis() - startedAt}ms",
        )
    }

    override fun resetPlaybackForError(msg: String) {
        errorState.value = msg
        loadingState.value = false
    }

    override fun renderGroupSelection(group: Group) {
        groupPosition = live?.groups?.indexOf(group)?.takeIf { it >= 0 } ?: 0
        groupIndexState.value = groupsState.value.indexOf(group)
    }

    override fun renderGroupChannels(group: Group) = Unit

    override fun renderChannelSelection(channel: Channel) {
        this.channel = channel
        channelIndexState.value = channel.group?.channel?.indexOf(channel) ?: -1
        errorState.value = null
        loadingState.value = true
    }

    override fun renderLineSelection(channel: Channel, show: Boolean) {
        this.channel = channel
    }

    override fun renderEpgSelection(data: EpgData) = Unit

    override fun renderPlaybackMetadata(metadata: MediaMetadata) = Unit

    override fun showCatchupReady(data: EpgData) = Unit

    override fun showProgress() {
        loadingState.value = true
    }

    /** 手机手势：左侧上下=亮度，右侧上下=音量，左右滑=切台；锁屏时吞掉全部触摸。 */
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (!isMobile) return super.dispatchTouchEvent(ev)
        val h = window.decorView.height.toFloat().coerceAtLeast(1f)
        val w = window.decorView.width.toFloat().coerceAtLeast(1f)
        // 频道面板打开时手势全部让出，否则上下滑会被亮度/音量吃掉
        if (browseOpen) return super.dispatchTouchEvent(ev)
        if (lockedState.value) {
            // 锁屏：只放行右侧「解锁」按钮区域，其余触摸吞掉
            return if (ev.x > w * 0.85f) super.dispatchTouchEvent(ev) else true
        }
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // 底部控制条区域交给 Compose，避免滑动误触按钮
                if (ev.y > h * 0.82f) return super.dispatchTouchEvent(ev)
                gestureStartX = ev.x
                gestureStartY = ev.y
                gestureMode = 0
                startBrightness = window.attributes.screenBrightness.let { if (it < 0f) 1f else it }
                startVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            }

            MotionEvent.ACTION_MOVE -> {
                val dx = ev.x - gestureStartX
                val dy = ev.y - gestureStartY
                if (gestureMode == 0 && (abs(dx) > 40f || abs(dy) > 40f)) {
                    gestureMode = when {
                        abs(dx) > abs(dy) * 1.5f -> 3
                        ev.x < w / 2f -> 1
                        else -> 2
                    }
                }
                when (gestureMode) {
                    1 -> {
                        val next = (startBrightness - dy / h).coerceIn(0.02f, 1f)
                        window.attributes = window.attributes.apply { screenBrightness = next }
                        brightnessHint.value = next
                        scheduleHintClear()
                        return true
                    }

                    2 -> {
                        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                        val next = (startVolume - dy / h * max).toInt().coerceIn(0, max)
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                        volumeHint.value = if (max > 0) next * 100 / max else 0
                        scheduleHintClear()
                        return true
                    }

                    3 -> return true
                }
            }

            MotionEvent.ACTION_UP -> {
                if (gestureMode == 3) {
                    if (ev.x - gestureStartX > 0f) controller.prevChannel() else controller.nextChannel()
                    gestureMode = 0
                    return true
                }
                gestureMode = 0
            }

            MotionEvent.ACTION_CANCEL -> gestureMode = 0
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onDestroy() {
        splashHandler.removeCallbacksAndMessages(null)
        runCatching { legacy.player?.removeListener(firstFrameListener) }
        legacy.release()
        super.onDestroy()
    }

    companion object {
        /** 供 AppLiveLauncher 反射调用（LITE 不编译本类，不能用编译期引用）。 */
        @JvmStatic
        fun start(context: android.content.Context) {
            context.startActivity(
                android.content.Intent(context, LivePlayerActivity::class.java)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}
