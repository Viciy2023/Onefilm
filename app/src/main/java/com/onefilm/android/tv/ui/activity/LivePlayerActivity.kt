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
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import kotlin.math.abs
import com.onefilm.android.tv.api.config.LiveConfig
import com.onefilm.android.tv.api.config.VodConfig
import com.onefilm.android.tv.bean.Channel
import com.onefilm.android.tv.bean.Config
import com.onefilm.android.tv.bean.EpgData
import com.onefilm.android.tv.bean.Group
import com.onefilm.android.tv.bean.Live
import com.onefilm.android.tv.bean.Result
import com.onefilm.android.tv.compose.bridge.LegacyPlayerListener
import com.onefilm.android.tv.compose.design.tvos.TvosToast
import com.onefilm.android.tv.compose.bridge.ComposeDependencies
import com.onefilm.android.tv.compose.design.OneFilmTheme
import com.onefilm.android.tv.compose.feature.live.LivePlayerRoute
import com.onefilm.android.tv.composebridge.AppLegacyPlayer
import com.onefilm.android.tv.composebridge.LiveUiSession
import com.onefilm.android.tv.impl.Callback
import com.onefilm.android.tv.model.LiveViewModel
import com.onefilm.android.tv.playback.live.LivePlaybackController
import com.onefilm.android.tv.playback.live.LivePlaybackHost
import com.onefilm.android.tv.setting.Setting
import com.onefilm.android.tv.utils.LiveFavoriteStore
import java.time.ZoneId

/**
 * 新版直播播放页（M2 骨架，TV）。
 *
 * <p>与旧 [LiveActivity] 并存，通过设置开关切换。播放内核仍是 `AppLegacyPlayer`
 * → `PlaybackService` → `PlayerManager`，UI 换成 Compose 的 [LivePlayerRoute]，
 * 因此直播与点播共用同一套播放器壳与 AI 字幕。
 */
class LivePlayerActivity : AppCompatActivity(), LivePlaybackHost {

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.github.catvod.utils.LocaleManager.wrap(newBase))
    }

    private lateinit var legacy: AppLegacyPlayer
    private lateinit var viewModel: LiveViewModel
    private lateinit var controller: LivePlaybackController
    private lateinit var session: LiveUiSession

    private var live: Live? = null
    private var hasEpgSource = false
    private var channel: Channel? = null
    private var groupPosition = 0
    private var playbackKey: String? = null

    private val loadingState = mutableStateOf(true)
    private val errorState = mutableStateOf<String?>(null)
    /** 启动即直播失败原因：非空时弹窗提示并回退点播。 */
    private val startupErrorState = mutableStateOf<String?>(null)
    private var startupLive = false
    /** 首次进入直播且还没出现画面时显示的启动页；切台不会重新置位。 */
    private val splashState = mutableStateOf(true)
    private val splashShownAt = SystemClock.elapsedRealtime()
    private val splashHandler = Handler(Looper.getMainLooper())
    private val firstFrameListener = object : Player.Listener {
        override fun onRenderedFirstFrame() {
            Log.i("LiveSplash", "onRenderedFirstFrame")
            markPlaybackEstablished()
            hideSplash("first-frame")
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            Log.i("LiveSplash", "state=$playbackState")
            if (playbackState == Player.STATE_READY) {
                playerReady = true
                markPlaybackEstablished()
                splashHandler.removeCallbacks(playWatchdog)
            } else if (playbackState == Player.STATE_BUFFERING) {
                // 起播后中途卡缓冲重新武装 8s 线路看门狗，避免弱网无限转圈
                playerReady = false
                if (replayTitle.value == null && this@LivePlayerActivity::controller.isInitialized) {
                    splashHandler.removeCallbacks(playWatchdog)
                    splashHandler.postDelayed(playWatchdog, 8_000L)
                }
            } else if (playbackState == Player.STATE_ENDED) {
                splashHandler.removeCallbacks(playWatchdog)
                if (this@LivePlayerActivity::controller.isInitialized) controller.playbackEnded()
            }
        }
    }
    private var firstFramePlayer: Player? = null
    private var playerReady = false
    /** 是否已经播出过画面：用于区分「启动失败」与「运行中换台失败」。 */
    private var firstFrameSeen = false
    /**
     * 本轮失败是否已经提示过：一次换台/换线可能触发播放器回调 + 8 秒看门狗两次错误，
     * 这里保证同一个失败回合只提示一次；起播成功（首帧/READY）后再重置。
     */
    private var tipShownForEpisode = false
    /** 当前是否在回放，以及回放的节目名（右上角提示用）。 */
    private val replayTitle = mutableStateOf<String?>(null)
    /** 线路面板数据与当前线路。 */
    private val linesState = mutableStateOf<List<com.onefilm.android.tv.compose.feature.live.LiveLineItem>>(emptyList())
    private val lineIndexState = mutableIntStateOf(0)
    /** 长按已收藏频道时待确认移除的频道名；非空时弹出确认框。 */
    private val favoriteRemoval = mutableStateOf<String?>(null)

    /** 每条线路 8 秒还没 READY 就当作失败，交给控制器换下一条线路（比 PlayerManager 的 15 秒更快）。 */
    private val playWatchdog = Runnable {
        // 回放中不做线路切换
        if (!playerReady && replayTitle.value == null) {
            Log.i("LiveUrl", "watchdog timeout, request line fallback")
            if (this::controller.isInitialized) controller.playbackError("连接超时")
        }
    }

    /**
     * 首帧监听按需重挂：onPlayerRebuild 可能早于 player 真正就绪，
     * 只在那时挂一次会永远收不到 onRenderedFirstFrame（启动页只能等 10 秒兜底）。
     */
    private fun attachFirstFrameListener(target: Player? = null) {
        val player = target ?: runCatching { legacy.player }.getOrNull()
        Log.i("LiveSplash", "attach target=${target != null} player=${player != null} same=${player === firstFramePlayer}")
        if (player == null) return
        if (player === firstFramePlayer) return
        runCatching { firstFramePlayer?.removeListener(firstFrameListener) }
        firstFramePlayer = player
        runCatching { player.addListener(firstFrameListener) }
    }

    private fun hideSplash(reason: String) {
        if (!splashState.value) return
        splashState.value = false
        Log.i("LiveSplash", "hide reason=$reason cost=${SystemClock.elapsedRealtime() - splashShownAt}ms")
    }

    /** 回放判定沿用 onetv-iptv：URL 含 PLTV/TVOD 才认为该线路支持回看。 */
    private fun supportsReplay(channel: Channel): Boolean {
        val url = channel.current.lowercase(java.util.Locale.US)
        return url.contains("pltv") || url.contains("tvod")
    }

    /** 构建线路面板数据，并在后台测量各线路延迟。 */
    private fun refreshLines(channel: Channel) {
        val urls = channel.urls
        linesState.value = urls.mapIndexed { index, url ->
            com.onefilm.android.tv.compose.feature.live.LiveLineItem(
                number = index + 1,
                ipv6 = url.contains("://["),
                replay = url.contains("PLTV", true) || url.contains("TVOD", true),
                delayMs = null,
            )
        }
        lineIndexState.value = channel.index
        if (urls.size <= 1) return
        lifecycleScope.launch(Dispatchers.IO) {
            val measured = urls.mapIndexed { index, url -> index to measureDelay(url) }
            withContext(Dispatchers.Main) {
                val current = linesState.value.toMutableList()
                measured.forEach { (index, delay) ->
                    if (index < current.size) current[index] = current[index].copy(delayMs = delay)
                }
                linesState.value = current
            }
        }
    }

    private fun measureDelay(url: String): Int? = runCatching {
        val startedAt = System.currentTimeMillis()
        val request = okhttp3.Request.Builder()
            .url(url)
            .header("Range", "bytes=0-0")
            .build()
        com.github.catvod.net.OkHttp.client(3_000L).newCall(request).execute().use { it.isSuccessful }
        (System.currentTimeMillis() - startedAt).toInt()
    }.getOrNull()

    private fun selectLine(index: Int) {
        val current = channel ?: return
        if (index !in 0 until current.urls.size || index == current.index) return
        current.setIndex(index)
        errorState.value = null
        loadingState.value = true
        replayTitle.value = null
        lineIndexState.value = index
        controller.refresh()
    }

    /** 回放地址：路径里的 /PLTV/ → /TVOD/（大写，主流实现一致），追加 playseek。 */
    private fun buildReplayUrl(channel: Channel, data: com.onefilm.android.tv.bean.EpgData): String? {
        if (!supportsReplay(channel)) return null
        if (data.startTime <= 0L || data.endTime <= data.startTime) return null
        val format = java.text.SimpleDateFormat("yyyyMMddHHmmss", java.util.Locale.US)
        val seek = "playseek=" +
            format.format(java.util.Date(data.startTime)) + "-" +
            format.format(java.util.Date(data.endTime))
        val url = channel.current.replaceFirst(
            Regex("/pltv/", RegexOption.IGNORE_CASE),
            "/TVOD/",
        )
        return if (url.contains("?")) "$url&$seek" else "$url?$seek"
    }

    /**
     * 回放前先探一次地址：PLTV 线路并不都支持 tvod，
     * 直接起播会在「加载中」里无限等，这里先验证再切。
     */
    private fun startReplay(channel: Channel, data: com.onefilm.android.tv.bean.EpgData, url: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            val ok = runCatching {
                fun fetch(target: String): String = runCatching {
                    val request = okhttp3.Request.Builder()
                        .url(target)
                        .header("Range", "bytes=0-4096")
                        .build()
                    com.github.catvod.net.OkHttp.client(4_000L)
                        .newCall(request)
                        .execute()
                        .use { if (it.isSuccessful) it.body?.string().orEmpty() else "" }
                }.getOrDefault("")
                fun sequence(body: String): Int? =
                    Regex("#EXT-X-MEDIA-SEQUENCE:(\\d+)").find(body)?.groupValues?.get(1)?.toIntOrNull()
                val liveBody = fetch(channel.current)
                val replayBody = fetch(url)
                if (replayBody.isEmpty()) {
                    false
                } else if (replayBody.contains("#EXT-X-ENDLIST", true) ||
                    replayBody.contains("PLAYLIST-TYPE:VOD", true)
                ) {
                    true
                } else {
                    val liveSeq = sequence(liveBody)
                    val replaySeq = sequence(replayBody)
                    liveSeq != null && replaySeq != null && replaySeq < liveSeq
                }
            }.getOrDefault(false)
            withContext(Dispatchers.Main) {
                if (!ok) {
                    TvosToast.show(this@LivePlayerActivity, getString(com.onefilm.android.tv.compose.R.string.live_epg_replay_unavailable))
                    return@withContext
                }
                // 交给控制器起播，界面缓冲状态才会同步；直接 legacy.start 会让「加载中」一直挂着
                channel.catchup = com.onefilm.android.tv.bean.Catchup.create().apply {
                    type = "append"
                    regex = "/PLTV/"
                    replace = "/PLTV/,/TVOD/"
                    source = "?playseek=\${(b)yyyyMMddHHmmss}-\${(e)yyyyMMddHHmmss}"
                }
                replayTitle.value = data.title
                controller.selectEpg(data)
            }
        }
    }
    private val groupsState = mutableStateOf<List<Group>>(emptyList())
    private val groupIndexState = mutableIntStateOf(-1)
    private val channelIndexState = mutableIntStateOf(-1)
    /** 频道面板内的 UI 预览组下标（与真实播放组 groupIndexState 隔离，关闭面板即恢复播放组，不改 state.group）。 */
    private val previewGroupIndexState = mutableIntStateOf(-1)
    private var pausedByLeavePolicy = false
    private val epgState = mutableStateOf<List<EpgData>>(emptyList())
    private var loadLiveStartedAt = 0L
    private var liveLoadGeneration = 0

    // 手机专属：手势 / 锁屏 / 旋转
    private val isMobile: Boolean by lazy {
        // 投影仪/平板类设备常把 uiMode 报成 NORMAL，不能据此判断端；
        // 手机包 applicationId 带 .mobile 后缀，和 AppLiveLauncher 的规则保持一致。
        packageName.endsWith(".mobile")
    }
    private val lockedState = mutableStateOf(false)
    /** 频道面板是否打开：打开时手势不接管触摸，交给 Compose 面板。 */
    @Volatile private var browseOpen = false
    /** 播放器内部面板（AI 字幕、识别语言、线路等）是否打开；打开时手机手势全部让给 Compose。 */
    @Volatile private var playerOverlayOpen = false
    private var gestureStartX = 0f
    private var gestureStartY = 0f
    private var gestureMode = 0 // 0 无 / 1 亮度 / 2 音量 / 3 切台
    private var startBrightness = 1f
    private var startVolume = 0
    // getSystemService(Class) 需要 API 23；LITE 的 minSdk 是 21，低版本走字符串接口。
    private val audioManager by lazy {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            getSystemService(AudioManager::class.java)
        } else {
            @Suppress("DEPRECATION")
            getSystemService(android.content.Context.AUDIO_SERVICE) as AudioManager
        }
    }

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
        startupLive = intent?.getBooleanExtra(EXTRA_FROM_STARTUP, false) == true
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        if (isMobile) {
            // 手机直播必须真正全屏：隐藏状态栏/导航栏，窗口底色改黑，避免顶部出现白色状态栏带
            androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
            val controller = androidx.core.view.WindowInsetsControllerCompat(window, window.decorView)
            controller.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            @Suppress("DEPRECATION")
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            @Suppress("DEPRECATION")
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            window.setBackgroundDrawable(
                android.graphics.drawable.ColorDrawable(android.graphics.Color.BLACK),
            )
        }

        legacy = AppLegacyPlayer().apply {
            listener = object : LegacyPlayerListener {
                override fun onPrepare() {
                    loadingState.value = false
                    errorState.value = null
                    Log.i("LiveSplash", "onPrepare")
                    attachFirstFrameListener()
                }

                override fun onTracksChanged() = Unit

                override fun onDecodeChanged() = Unit

                override fun onError(message: String) {
                    // 启动阶段弹窗，播放中换台/换线路只轻提示（见 notifyPlaybackError）。
                    notifyPlaybackError(message)
                    // 不能在播放器自己的错误回调里同步重建播放（会触发 media3 内部状态错乱），
                    // post 到主线程队列，等回调返回后再换源。
                    splashHandler.post {
                        if (this@LivePlayerActivity::controller.isInitialized && replayTitle.value == null) {
                            controller.playbackError(message)
                        }
                    }
                }

                override fun onPlayerRebuild(player: Player?) {
                    if (this@LivePlayerActivity::session.isInitialized) {
                        session.onPlayerChanged(player)
                    }
                    // 首帧回调只挂在直播用的这个 Player 上，点播链路不参与
                    attachFirstFrameListener(player)
                }
            }
        }
        viewModel = ViewModelProvider(this)[LiveViewModel::class.java]
        controller = viewModel.createPlaybackController(this)
        session = LiveUiSession(legacy, controller) { channel }
        session.onFavoriteChanged = { _, favorited ->
            // 收藏变化：重建面板里的收藏组，并同步当前组/频道索引
            rebuildKeepGroup()
            syncGroupIndices()
            TvosToast.show(
                this,
                getString(
                    if (favorited) {
                        com.onefilm.android.tv.compose.R.string.live_favorite_added
                    } else {
                        com.onefilm.android.tv.compose.R.string.live_favorite_removed
                    },
                ),
            )
        }

        viewModel.live().observe(this) { onLiveParsed(it) }
        viewModel.playback().observe(this) { it?.let { result -> controller.onPlaybackResult(result) } }
        viewModel.error().observe(this) { message ->
            if (!message.isNullOrBlank()) {
                startupErrorState.value = message
                errorState.value = message
                loadingState.value = false
            }
        }
        viewModel.epg().observe(this) { epg ->
            epgState.value = epg?.list.orEmpty()
        }
        // EPG XML 解析完成后，重新取一次当前频道的节目单（首次进入时解析还没结束）
        viewModel.xml().observe(this) { ok ->
            if (ok == true) {
                channel?.let { viewModel.getEpg(it) }
            } else if (ok == false && hasEpgSource) {
                TvosToast.show(this, getString(com.onefilm.android.tv.compose.R.string.live_epg_failed))
            }
        }

        setContent {
            val groupItems = groupsState.value.map {
                // 分组频道数：数据本来就在组里，透传给 UI 显示（不改任何行为）。
                com.onefilm.android.tv.compose.feature.live.LiveGroupItem(
                    it.name,
                    it.channel?.filterNotNull()?.size ?: 0,
                )
            }
            val displayGroupIdx = previewGroupIndexState.value.takeIf { it >= 0 } ?: groupIndexState.value
            val currentGroup = groupsState.value.getOrNull(displayGroupIdx)
            val channelItems = currentGroup?.channel
                ?.filterNotNull()
                ?.mapIndexed { index, channel ->
                    com.onefilm.android.tv.compose.feature.live.LiveChannelItem(
                        channel.number.ifBlank { String.format(java.util.Locale.US, "%03d", index + 1) },
                        channel.name,
                        channel.logo,
                        supportsReplay(channel),
                    )
                }
                .orEmpty()
            val epgItems = epgState.value.map {
                com.onefilm.android.tv.compose.feature.live.LiveEpgItem(it.time, it.title, it.startTime, it.endTime)
            }

            // 与主界面保持一致：简约白/暗黑/跟随系统，由设置里的主题模式决定
            val themeMode = runCatching {
                com.onefilm.android.tv.compose.bridge.ComposeDependencies.settingsDataSource.load().themeMode
            }.getOrDefault(0)
            // 用资源里的 uiMode 判断系统深浅色：appcore 不依赖 compose-foundation
            val systemDark = (resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
            OneFilmTheme(
                darkTheme = when (themeMode) {
                    0 -> false
                    1 -> true
                    else -> systemDark
                },
            ) {
            LivePlayerRoute(
                session = session,
                loading = loadingState.value,
                showSplash = splashState.value,
                error = errorState.value,
                startupLive = startupLive,
                startupError = startupErrorState.value,
                onStartupErrorConfirm = {
                    startupErrorState.value = null
                    stopPlayback()
                    if (startupLive) goToVod() else finish()
                },
                onStartupErrorDismiss = { startupErrorState.value = null },
                onRetryLive = {
                    startupErrorState.value = null
                    errorState.value = null
                    loadingState.value = true
                    loadLive()
                },
                onExitApp = { stopPlayback(); finishAffinity() },
                onBackToVod = { stopPlayback(); if (startupLive) goToVod() else finish() },
                groups = groupItems,
                channels = channelItems,
                groupIndex = displayGroupIdx,
                channelIndex = channelIndexState.value,
                epg = epgItems,
                canReplay = channel?.let { supportsReplay(it) } ?: false,
                replayTitle = replayTitle.value,
                lines = linesState.value,
                lineIndex = lineIndexState.value,
                onSelectLine = { selectLine(it) },
                onSelectGroup = { index ->
                    // 只更新预览 UI 分组与 EPG，不改 controller.state.group（防面板预览组污染上下键切台组）
                    previewGroupIndexState.value = index
                    groupsState.value.getOrNull(index)?.channel?.filterNotNull()?.firstOrNull()?.let { ch ->
                        viewModel.getEpg(ch)
                    }
                },
                onSelectChannel = { index ->
                    val gIdx = if (previewGroupIndexState.value >= 0) previewGroupIndexState.value else groupIndexState.value
                    val group = groupsState.value.getOrNull(gIdx)
                    val channel = group?.channel?.filterNotNull()?.getOrNull(index)
                    previewGroupIndexState.value = -1
                    if (group != null && channel != null) {
                        // 必须同步 group.position，否则上下键切台会从旧索引 +1（跳到错误频道）
                        group.setPosition(index)
                        groupIndexState.value = gIdx
                        channel.group(group)
                        controller.selectGroup(group)
                        controller.selectChannel(channel)
                    }
                },
                onDigitChannelNumber = { digits -> selectChannelByGlobalNumber(digits) },
                onSelectEpg = { index ->
                    val target = channel
                    val data = epgState.value.getOrNull(index)
                    val replayUrl = if (target != null && data != null) buildReplayUrl(target, data) else null
                    if (replayUrl == null || target == null || data == null) {
                        TvosToast.show(this@LivePlayerActivity, getString(com.onefilm.android.tv.compose.R.string.live_epg_replay_unavailable))
                    } else {
                        startReplay(target, data, replayUrl)
                    }
                },
                onChannelFocused = { index ->
                    val focusGroupIdx = if (previewGroupIndexState.value >= 0) previewGroupIndexState.value else groupIndexState.value
                    val target = groupsState.value.getOrNull(focusGroupIdx)
                        ?.channel
                        ?.filterNotNull()
                        ?.getOrNull(index)
                    if (target != null) {
                        viewModel.getEpg(target)
                    }
                },
                onLongPressChannel = { index -> handleChannelLongPress(index) },
                favoriteRemovalName = favoriteRemoval.value,
                onConfirmFavoriteRemoval = { confirmFavoriteRemoval() },
                onCancelFavoriteRemoval = { favoriteRemoval.value = null },
                onBack = { stopPlayback(); finish() },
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
                onBrowseVisibleChange = { open ->
                    browseOpen = open
                    if (!open && previewGroupIndexState.value >= 0) {
                        // 关闭浏览面板：放弃预览组，恢复正在播放的分组与频道节目单
                        previewGroupIndexState.value = -1
                        this@LivePlayerActivity.channel?.let { ch -> viewModel.getEpg(ch) }
                    }
                },
                onPlayerOverlayChange = { playerOverlayOpen = it },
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
        }

        loadLive()

        // 兜底：10 秒还没出首帧就收起启动页，避免一直停在启动页
        splashHandler.postDelayed({ hideSplash("timeout") }, 20_000L)

        // 直播默认关闭 AI 字幕（每次进入都重置），避免识别占用 CPU 拖慢起播与切台
        runCatching {
            com.onefilm.android.tv.compose.bridge.ComposeDependencies.aiSubtitle?.setEnabled(false)
        }
    }

    /** 已经出过画面：清掉启动失败弹窗，允许下一次失败重新提示。 */
    private fun markPlaybackEstablished() {
        firstFrameSeen = true
        tipShownForEpisode = false
        startupErrorState.value = null
    }

    /**
     * 播放失败统一入口：
     * - 从未出过画面（启动阶段）→ 保留启动失败弹窗（确认后回退点播）；
     * - 已经播出过画面（换台 / 换线路失败）→ 只做一次非模态轻提示，不打断观看。
     */
    private fun notifyPlaybackError(message: String?) {
        val reason = message?.takeIf { it.isNotBlank() }
            ?: getString(com.onefilm.android.tv.compose.R.string.live_connect_timeout)
        loadingState.value = false
        if (!firstFrameSeen) {
            errorState.value = reason
            startupErrorState.value = reason
            return
        }
        errorState.value = null
        startupErrorState.value = null
        // 同一失败回合（含自动换线重试）只提示一次
        if (tipShownForEpisode) return
        tipShownForEpisode = true
        TvosToast.show(
            this,
            getString(com.onefilm.android.tv.compose.R.string.live_channel_error_toast, reason),
            android.widget.Toast.LENGTH_SHORT,
            // 与播放器加载提示「哎呀！正在加载中呢」的 32sp 画布字号保持一致
            liveCanvasSp(32f),
        )
    }

    /**
     * 把 TvosTheme 画布里的 sp 换算成原生 sp：
     * 直播页外层 TvosTheme 按宽度对齐 1920 画布，canvasDensity = density * (widthDp / 1920)。
     */
    private fun liveCanvasSp(canvasSp: Float): Float {
        val dm = resources.displayMetrics
        val base = dm.density.takeIf { it > 0f } ?: 1f
        val widthPx = window.decorView.width.takeIf { it > 0 } ?: dm.widthPixels
        val scale = (widthPx / base / 1920f).coerceIn(0.22f, 2.0f)
        return canvasSp * scale
    }

    /** 直播失败：启动阶段弹窗，运行中只轻提示。 */
    private fun handleLiveError(msg: String?) {
        notifyPlaybackError(msg ?: getString(com.onefilm.android.tv.compose.R.string.live_start_fail_no_config))
    }

    private fun loadLive() {
        loadLiveStartedAt = System.currentTimeMillis()
        android.util.Log.i("LiveUrl", "loadLive start")
        // 用户清空全部直播线路后，残留的 compose_live_url 不能再把线路「复活」
        if (Config.isLiveImportDisabled() && Config.getAll(1).isEmpty()) {
            handleLiveError(null)
            return
        }
        // 与 AppLiveLauncher 一致：先按设置里的直播接口加载，避免直接 am start 时 LiveConfig 为空
        try {
            val dbLives = Config.getAll(1)
            val savedUrl = com.github.catvod.utils.Prefers.getString("compose_live_url")
            // 只有数据库中仍存在的直播线路才可用：LiveConfig.load 会把传入配置写回数据库，
            // 直接用残留 URL 会让已删除的线路「复活」。
            val saved = savedUrl?.let { url -> dbLives.firstOrNull { it.url == url }?.url }
            val config = if (saved.isNullOrBlank()) {
                dbLives.firstOrNull {
                    !it.url.isNullOrBlank() && it.url != VodConfig.getUrl()
                }
            } else {
                Config.find(saved, 1)
            }
            if (config != null) {
                loadLiveConfig(config)
                return
            }
            val home = LiveConfig.get().home
            if (home.groups.isNullOrEmpty()) {
                loadLiveConfig(Config.live())
            } else {
                viewModel.parse(home)
            }
        } catch (t: Throwable) {
            handleLiveError(t.message)
        }
    }

    /** 直播接口加载最多等 15 秒；超时取消请求并弹出启动失败弹窗。 */
    private fun loadLiveConfig(config: Config) {
        val generation = ++liveLoadGeneration
        val timeout = Runnable {
            if (generation != liveLoadGeneration) return@Runnable
            liveLoadGeneration++
            LiveConfig.cancelLoad()
            handleLiveError(getString(com.onefilm.android.tv.compose.R.string.live_connect_timeout))
        }
        splashHandler.postDelayed(timeout, LIVE_CONFIG_TIMEOUT_MS)
        LiveConfig.load(config, object : Callback() {
            override fun success() {
                if (generation != liveLoadGeneration) return
                liveLoadGeneration++
                splashHandler.removeCallbacks(timeout)
                viewModel.parse(LiveConfig.get().home)
            }

            override fun error(msg: String) {
                if (generation != liveLoadGeneration) return
                liveLoadGeneration++
                splashHandler.removeCallbacks(timeout)
                handleLiveError(msg)
            }
        })
    }

    private fun onLiveParsed(live: Live) {
        android.util.Log.i(
            "LiveUrl",
            "onLiveParsed groups=${live.groups?.size ?: 0}"
                + " cost=${System.currentTimeMillis() - loadLiveStartedAt}ms",
        )
        this.live = live
        // 解析 EPG：延迟 1.5 秒再开始，避免和直播起播抢带宽；用户配置优先，未配置时跟随播放列表。
        splashHandler.postDelayed({
            val epgOverride = runCatching { ComposeDependencies.settingsDataSource.epgUrlNow() }.getOrDefault("")
            hasEpgSource = epgOverride.isNotBlank() || live.epgXml.isNotEmpty()
            if (epgOverride.isNotBlank()) viewModel.parseXml(live, epgOverride) else viewModel.parseXml(live)
        }, 1500L)
        // 先按当前直播源重建收藏组，再按「上次频道」起播
        rebuildKeepGroup()
        startFromKeepOrFirst()
    }

    /**
     * 重建「收藏」频道组：只保留当前直播源收藏的频道。
     *
     * <p>空收藏组仍保留在 [Live] 模型里（保证索引稳定），但不会出现在面板列表 [groupsState]。
     */
    private fun rebuildKeepGroup() {
        val groups = live?.groups ?: return
        val alive = groups.filterNotNull()
        var keep = alive.firstOrNull { it.isKeep }
        if (keep == null) {
            keep = Group.create(com.onefilm.android.tv.R.string.keep)
            groups.add(0, keep)
        }
        keep.channel.clear()
        if (Setting.isLiveFavorite()) {
            val names = LiveFavoriteStore.names().toSet()
            if (names.isNotEmpty()) {
                alive.filter { !it.isKeep }
                    .flatMap { it.channel?.filterNotNull().orEmpty() }
                    .filter { names.contains(it.name) }
                    .forEach { keep.add(it) }
            }
        }
        // Java 侧列表可能含 null（解析失败的频道组/频道），必须先滤掉再访问字段
        groupsState.value = groups.filterNotNull().filter { !it.isHidden && it.channel?.isNotEmpty() == true }
        if (groupsState.value.isEmpty()) {
            handleLiveError(getString(com.onefilm.android.tv.compose.R.string.live_start_fail_no_config))
        }
    }

    /** 起播：优先「上次频道」，找不到时从第一个非收藏组的第一个频道开始。 */
    private fun startFromKeepOrFirst() {
        val visible = groupsState.value
        if (visible.isEmpty()) return
        val all = live?.groups.orEmpty()
        val pos = runCatching { LiveConfig.get().findKeepPosition(all) }.getOrDefault(intArrayOf(1, 0))
        var group = all.getOrNull(pos.getOrElse(0) { 1 })
        var index = pos.getOrElse(1) { 0 }
        // 上次停在收藏组：按频道名回到它原本的组，既保留「上次频道」又不把收藏组当选台组
        if (group != null && group.isKeep) {
            val name = group.channel?.getOrNull(index)?.name
            val real = visible.firstOrNull { g ->
                !g.isKeep && g.channel?.any { it != null && it.name == name } == true
            }
            if (real != null) {
                group = real
                index = real.channel?.indexOfFirst { it != null && it.name == name } ?: 0
            }
        }
        if (group == null || group.isKeep || visible.indexOf(group) < 0) {
            group = visible.firstOrNull { !it.isKeep } ?: visible.first()
            index = 0
        }
        val channels = group.channel.orEmpty()
        val target = channels.getOrNull(index) ?: channels.firstOrNull { it != null } ?: return
        groupIndexState.value = visible.indexOf(group).coerceAtLeast(0)
        channelIndexState.value = channels.indexOf(target)
        // 回写记忆台位在组内的 position（初始 -1 不回写会导致首次上下键切到错误频道）
        group.setPosition(channels.indexOf(target).coerceAtLeast(0))
        previewGroupIndexState.value = -1
        controller.selectGroup(group)
        // 必须把频道绑定回所属 Group：LiveConfig.setKeep() 会读 channel.getGroup().isHidden()
        controller.selectChannel(target.group(group))
    }

    /** 重建收藏组后把当前组/频道索引对齐到新列表（插入或移除第 0 组会整体挪位）。 */
    private fun syncGroupIndices() {
        val visible = groupsState.value
        val group = channel?.group
        groupIndexState.value = group?.let { visible.indexOf(it) }?.takeIf { it >= 0 } ?: 0
        channelIndexState.value = channel?.let { group?.channel?.indexOf(it) } ?: 0
    }

    /** 频道列表长按：未收藏直接收藏；已收藏弹确认框再移除。 */
    private fun handleChannelLongPress(index: Int) {
        if (!Setting.isLiveFavorite()) {
            TvosToast.show(this, getString(com.onefilm.android.tv.compose.R.string.live_favorite_disabled))
            return
        }
        val group = groupsState.value.getOrNull(groupIndexState.value) ?: return
        // 面板里的频道列表是过滤掉 null 之后的顺序，这里必须用同一份列表取下标
        val target = group.channel?.filterNotNull()?.getOrNull(index) ?: return
        if (LiveFavoriteStore.isFavorite(target.name)) {
            favoriteRemoval.value = target.name
        } else {
            session.toggleFavoriteByName(target.name)
        }
    }

    /** 确认移除收藏（长按弹窗确认后调用）。 */
    private fun confirmFavoriteRemoval() {
        val name = favoriteRemoval.value ?: return
        favoriteRemoval.value = null
        session.toggleFavoriteByName(name)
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
        legacy.setLiveHint(replayTitle.value == null)
        // 新流已起播：清掉上一轮启动失败弹窗，避免自动换线成功后弹窗还挂着
        startupErrorState.value = null
        val startedAt = System.currentTimeMillis()
        legacy.start(url, url, metadata.displayTitle?.toString().orEmpty(), position, result.header)
        // 每条线路起播后 8 秒没 READY 就换线
        playerReady = false
        splashHandler.removeCallbacks(playWatchdog)
        splashHandler.postDelayed(playWatchdog, 8_000L)
        android.util.Log.i(
            "LiveUrl",
            "start title=${metadata.displayTitle} url=$url cost=${System.currentTimeMillis() - startedAt}ms",
        )
    }

    override fun resetPlaybackForError(msg: String) {
        notifyPlaybackError(msg)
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
        replayTitle.value = null
        // 新频道：允许下一次失败重新提示
        tipShownForEpisode = false
        refreshLines(channel)
        // 切台后刷新该频道的节目单（XML EPG 已在解析阶段写入 dataList，这里取当天数据）
        viewModel.getEpg(channel)
    }

    override fun renderLineSelection(channel: Channel, show: Boolean) {
        this.channel = channel
        lineIndexState.value = channel.index
        // 换线（含自动换源）后清掉上一条线路的错误，重新进入加载态
        errorState.value = null
        loadingState.value = true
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
        // 频道面板或播放器内部面板打开时手势全部让出，否则上下滑会被亮度/音量吃掉
        if (browseOpen || playerOverlayOpen) return super.dispatchTouchEvent(ev)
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
        liveLoadGeneration++
        runCatching { LiveConfig.cancelLoad() }
        runCatching { legacy.player?.removeListener(firstFrameListener) }
        legacy.release()
        super.onDestroy()
    }

    /** 全局真实台号跨组选台（LiveConfig.findByChannelNumber 返回组下标与组内频道下标）。 */
    private fun selectChannelByGlobalNumber(digits: String): Boolean {
        val clean = digits.trim()
        if (clean.isEmpty() || clean.none { it.isDigit() }) return false
        val visible = groupsState.value
        if (visible.isEmpty()) return false
        val pos = runCatching {
            com.onefilm.android.tv.api.config.LiveConfig.get().findByChannelNumber(clean, visible)
        }.getOrNull() ?: return false
        val gIdx = pos.getOrElse(0) { -1 }
        val cIdx = pos.getOrElse(1) { -1 }
        if (gIdx < 0 || cIdx < 0) return false
        val group = visible.getOrNull(gIdx) ?: return false
        val target = group.channel?.filterNotNull()?.getOrNull(cIdx) ?: return false
        previewGroupIndexState.value = -1
        group.setPosition(cIdx)
        groupIndexState.value = gIdx
        channelIndexState.value = group.channel?.indexOf(target) ?: cIdx
        target.group(group)
        controller.selectGroup(group)
        controller.selectChannel(target)
        return true
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val mode = runCatching {
            com.onefilm.android.tv.compose.bridge.ComposeDependencies.settingsDataSource.backgroundMode()
        }.getOrDefault(1)
        val supportsPip = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)
        when (com.onefilm.android.tv.compose.feature.player.BackgroundModePolicy.onUserLeave(mode, supportsPip)) {
            com.onefilm.android.tv.compose.feature.player.BackgroundModePolicy.LeaveAction.PAUSE -> {
                pausedByLeavePolicy = true
                runCatching { legacy.player?.pause() }
                runCatching { legacy.playerManager?.pause() }
            }
            com.onefilm.android.tv.compose.feature.player.BackgroundModePolicy.LeaveAction.KEEP_BACKGROUND -> Unit
            com.onefilm.android.tv.compose.feature.player.BackgroundModePolicy.LeaveAction.ENTER_PIP -> {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    runCatching {
                        enterPictureInPictureMode(
                            android.app.PictureInPictureParams.Builder()
                                .setAspectRatio(android.util.Rational(16, 9))
                                .build(),
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (pausedByLeavePolicy) {
            pausedByLeavePolicy = false
            runCatching { legacy.player?.play() }
        }
    }

    /** 退出直播前显式停掉播放与前台服务，避免回到点播后声音还在后台。 */
    private fun stopPlayback() {
        if (this::legacy.isInitialized) runCatching { legacy.release() }
    }

    /** 启动即直播失败或返回点播：清任务并进入点播主界面。 */
    private fun goToVod() {
        stopPlayback()
        // 手机宿主是竖屏的 MobileComposeActivity；TV/LITE 仍是 ComposeMainActivity。
        val host = if (packageName.endsWith(".mobile")) {
            runCatching {
                Class.forName("com.onefilm.android.tv.ui.activity.MobileComposeActivity")
            }.getOrNull() ?: com.onefilm.android.tv.compose.host.ComposeMainActivity::class.java
        } else {
            com.onefilm.android.tv.compose.host.ComposeMainActivity::class.java
        }
        val intent = android.content.Intent(this, host)
        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
        startActivity(intent)
        finish()
    }

    companion object {
        const val EXTRA_FROM_STARTUP = "from_startup"
        private const val LIVE_CONFIG_TIMEOUT_MS = 15_000L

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
