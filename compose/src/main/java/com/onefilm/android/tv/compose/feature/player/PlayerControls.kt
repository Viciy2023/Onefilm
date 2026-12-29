package com.onefilm.android.tv.compose.feature.player


import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.net.TrafficStats
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.util.Rational
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.Canvas
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.media3.common.Player
import androidx.media3.common.C
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.media3.ui.danmaku.DanmakuView
import com.onefilm.android.tv.compose.bridge.AiLanguageGroups
import com.onefilm.android.tv.compose.bridge.ComposeDependencies
import com.onefilm.android.tv.compose.bridge.DlnaDevice
import com.onefilm.android.tv.compose.bridge.SettingsSnapshot
import com.onefilm.android.tv.compose.design.component.AppLogoLoading
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import com.onefilm.android.tv.compose.R
import com.onefilm.android.tv.compose.design.tvos.TvosToast
import androidx.compose.ui.res.stringResource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 全屏播放器的按键状态。Activity 在控件隐藏时直接消费确认/左右键，
 * 避免控件移除后焦点丢失导致按键到不了 Compose。
 */
object TvPlayerKeyState {
    @Volatile var fullscreenActive: Boolean = false
    @Volatile var controlsVisible: Boolean = true
    @Volatile var playFocused: Boolean = false
    @Volatile var menuOpen: Boolean = false
    @Volatile var requestControls: (() -> Unit)? = null
    @Volatile var requestControlsToMenu: (() -> Unit)? = null
    @Volatile var hideControls: (() -> Unit)? = null
    @Volatile var closeOverlay: (() -> Boolean)? = null
    @Volatile var seekBy: ((Long) -> Unit)? = null
    @Volatile var onUserInteraction: (() -> Unit)? = null
}


/** 视频画面：绑定旧 PlayerManager，Exo 用 PlayerView，MPV 额外挂 SurfaceView。 */
@Composable
fun VideoSurface(modifier: Modifier = Modifier, session: PlayerUiSession = VodUiSession) {
    val context = LocalContext.current
    val legacy = session.legacyPlayer
    val player = session.playerState.value
    val textureRender = session.textureRender
    val resizeMode = session.resizeMode
    val mpv = session.engineMpv
    val episode = session.currentEpisode
    val danmakuKey = "${session.siteKey}:${session.vodId}:${episode?.url.orEmpty()}"
    LaunchedEffect(danmakuKey, player, DanmakuController.enabled) {
        // 用户未手动开启弹幕时不下载不解析弹幕（默认关闭保护性能与流量）
        if (player != null && DanmakuController.enabled) {
            DanmakuController.ensureLoaded(context, danmakuKey, ComposeDependencies.danmakuDataSource)
        }
    }
    if (legacy == null || player == null) {
        Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.player_empty), color = Ink)
        }
        return
    }
    val aiCue = rememberAiSubtitleCue()
    Box(modifier) {
        key(mpv, textureRender) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val root = FrameLayout(ctx)
                    val video = PlayerView(ctx).apply {
                        useController = false
                        setRender(if (textureRender) 1 else 0)
                        this.resizeMode = resizeMode
                        setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                    }
                    root.addView(video, FrameLayout.LayoutParams(-1, -1))
                    if (mpv) {
                        val surfaceView = SurfaceView(ctx)
                        surfaceView.holder.addCallback(object : SurfaceHolder.Callback {
                            override fun surfaceCreated(holder: SurfaceHolder) {
                                legacy?.attachMpvSurface(holder.surface)
                            }

                            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit

                            override fun surfaceDestroyed(holder: SurfaceHolder) {
                                legacy.attachMpvSurface(null)
                            }
                        })
                        root.addView(surfaceView, FrameLayout.LayoutParams(-1, -1))
                    }
                    val danmaku = DanmakuView(ctx)
                    root.addView(danmaku, FrameLayout.LayoutParams(-1, -1))
                    legacy?.bindPlayerView(video)
                    video.player = player
                    // 直播不做弹幕：既没有弹幕源，也避免未配置弹幕接口时读取配置崩溃
                    if (!session.isLive) {
                        DanmakuController.attach(danmaku, video, player, danmakuKey)
                    }
                    root.tag = Triple(video, danmaku, mpv)
                    root
                },
                update = { root ->
                    val triple = root.tag as? Triple<*, *, *>
                    val video = triple?.first as? PlayerView
                    val danmaku = triple?.second as? DanmakuView
                    video?.player = session.playerState.value
                    video?.resizeMode = session.resizeMode
                    video?.setRender(if (session.textureRender) 1 else 0)
                    if (danmaku != null && !session.isLive) {
                        if (!DanmakuController.attachedTo(danmaku)) {
                            DanmakuController.attach(danmaku, video, session.playerState.value, danmakuKey)
                        } else {
                            DanmakuController.setPlayer(session.playerState.value)
                        }
                    }
                },
                onRelease = { root ->
                    val triple = root.tag as? Triple<*, *, *>
                    (triple?.first as? PlayerView)?.player = null
                    (triple?.second as? DanmakuView)?.let { DanmakuController.detach(it) }
                    legacy.attachMpvSurface(null)
                },
            )
        }
        // AI 字幕：独立覆盖层，不参与 PlayerView 原生字幕渲染，避免与内嵌字幕互相覆盖
        AiSubtitleOverlay(cue = aiCue, modifier = Modifier.matchParentSize())
    }
}

/**
 * iOS 扁平化控制层：黑白灰、无边框、Canvas 图标、自定义细进度条。
 * 单击显隐；小窗双击进入全屏。
 */
@Composable
fun PlayerControls(
    inline: Boolean,
    onToggleFullscreen: () -> Unit,
    onBack: (() -> Unit)? = null,
    /** 返回键在关面板前调用的外层拦截：返回 true 表示外层已消费本次返回（默认 false 不影响 TV 原有逻辑）。 */
    onBeforeBack: () -> Boolean = { false },
    onSelectEpisode: ((Int) -> Unit)? = null,
    onPrevious: (() -> Unit)? = null,
    onNext: (() -> Unit)? = null,
    /** 直播页：菜单「线路」改为打开线路面板；为 null 时沿用会话的循环切线路。 */
    onOpenLinePanel: (() -> Unit)? = null,
    host: PlayerChromeHost? = null,
    session: PlayerUiSession = VodUiSession,
    /** 直播页用：双击切换频道面板，避免与控制条的单击行为冲突。 */
    onDoubleTapOverride: (() -> Unit)? = null,
    /** 直播页进入时先隐藏控制条，保持画面干净。 */
    initiallyShowControls: Boolean = true,
    /** 频道面板打开时强制隐藏控制条，避免两层叠加。 */
    hideControls: Boolean = false,
    /** 直播页的线路面板在路由层渲染，这里传入以便共用「关闭面板后焦点回到菜单项」逻辑。 */
    extraOverlayOpen: Boolean = false,
    /** 直播页：当前频道的节目单名称；为空时底栏时间显示北京时间。 */
    liveProgram: String? = null,
    /** 直播页：频道名称（底栏第一行）；为空时退回会话标题。 */
    liveChannelName: String? = null,
    /** 直播页：当前节目单起止时间（毫秒），用于第二行下方的节目进度条。 */
    liveProgramStartMs: Long = 0L,
    liveProgramEndMs: Long = 0L,
    modifier: Modifier = Modifier,
    /** 高度画布基准（默认 1080 不变；手机触控全屏传更小值放大按钮与字号）。 */
    canvasHeightDp: Float = 1080f,
) {
    val player = session.playerState.value
    val context = LocalContext.current
    val useFocus = host?.usesFocus == true
    val danmakuKey = "${session.siteKey}:${session.vodId}:${session.currentEpisode?.url.orEmpty()}"
    // 投影仪/平板可能把 uiMode 报成 NORMAL，用包名判断端更可靠
    val isTv = !context.packageName.endsWith(".mobile")
    var controlsVisible by remember { mutableStateOf(initiallyShowControls && !inline) }
    var position by remember { mutableLongStateOf(session.positionMs()) }
    var dragging by remember { mutableStateOf(false) }
    var showEpisodes by remember { mutableStateOf(false) }
    var showAiPanel by remember { mutableStateOf(false) }
    var showAiLanguage by remember { mutableStateOf(false) }
    var showAiProvider by remember { mutableStateOf(false) }
    val aiPanelFirstFocus = remember { FocusRequester() }
    val aiLanguageFirstFocus = remember { FocusRequester() }
    val aiProviderFirstFocus = remember { FocusRequester() }
    var showMore by remember { mutableStateOf(false) }
    var showDlna by remember { mutableStateOf(false) }
    var showParse by remember { mutableStateOf(false) }
    var showQuality by remember { mutableStateOf(false) }
    var showTracks by remember { mutableStateOf(false) }
    var showAudio by remember { mutableStateOf(false) }
    var showDanmakuPanel by remember { mutableStateOf(false) }
    var danmakuSnapshot by remember { mutableStateOf<SettingsSnapshot?>(null) }
    /** -1=根页，-2=屏蔽词编辑，>=0=选项页。 */
    var danmakuPage by remember { mutableIntStateOf(-1) }
    var showSubtitleSearch by remember { mutableStateOf(false) }
    var showSubtitleSettings by remember { mutableStateOf(false) }
    var showEngine by remember { mutableStateOf(false) }
    var showChapters by remember { mutableStateOf(false) }
    var showEditions by remember { mutableStateOf(false) }
    var showDescription by remember { mutableStateOf(false) }
    var showSpeed by remember { mutableStateOf(false) }
    var showSleepTimer by remember { mutableStateOf(false) }
    var showPlaybackInfo by remember { mutableStateOf(false) }
    val sleepTimerFirstFocus = remember { FocusRequester() }
    val playbackInfoFirstFocus = remember { FocusRequester() }
    var subtitleLoading by remember { mutableStateOf(false) }
    var subtitleChoices by remember { mutableStateOf<List<com.onefilm.android.tv.compose.bridge.DownloadedSubtitle>>(emptyList()) }
    val subtitleChoiceFirstFocus = remember { FocusRequester() }
    var subtitleSearchToken by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var subtitleList by remember {
        mutableStateOf<List<com.onefilm.android.tv.compose.bridge.SubtitleCandidate>>(emptyList())
    }
    var trackList by remember { mutableStateOf<List<com.onefilm.android.tv.compose.bridge.LegacyTrack>>(emptyList()) }
    var audioList by remember { mutableStateOf<List<com.onefilm.android.tv.compose.bridge.LegacyTrack>>(emptyList()) }
    var parseHint by remember { mutableStateOf<String?>(null) }
    // 解析引擎列表来自配置，配置变更后重新进入播放页即可刷新。
    val parseEngines = remember {
        runCatching { ComposeDependencies.parseEngine.engines() }.getOrDefault(emptyList())
    }
    var dlnaDevices by remember { mutableStateOf<List<DlnaDevice>>(emptyList()) }
    var dlnaLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var overflowEntries by remember { mutableStateOf<List<PlayerMenuEntry>>(emptyList()) }
    /** 当前子面板是从「更多」打开的：返回键关闭子面板后要回到「更多」。 */
    var moreParent by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    var playButtonFocused by remember { mutableStateOf(false) }
    // 控制栏隐藏时左右键只快进/快退：用一条短提示给出位置反馈，不唤出控制栏。
    var seekHint by remember { mutableStateOf<String?>(null) }
    val playFocus = remember { FocusRequester() }
    val fullscreenFocus = remember { FocusRequester() }
    val menuFirstFocus = remember { FocusRequester() }
    // 菜单行每个条目一个 FocusRequester：面板关闭后把焦点还给「打开面板的那一项」。
    val menuItemFocus = remember { List(24) { FocusRequester() } }
    var lastMenuIndex by remember { mutableIntStateOf(-1) }
    val episodesFirstFocus = remember { FocusRequester() }
    val parseFirstFocus = remember { FocusRequester() }
    val qualityFirstFocus = remember { FocusRequester() }
    val tracksFirstFocus = remember { FocusRequester() }
    val audioFirstFocus = remember { FocusRequester() }
    val danmakuFirstFocus = remember { FocusRequester() }
    val subtitleSearchFirstFocus = remember { FocusRequester() }
    val subtitleSettingsFirstFocus = remember { FocusRequester() }
    val engineFirstFocus = remember { FocusRequester() }
    val chaptersFirstFocus = remember { FocusRequester() }
    val editionsFirstFocus = remember { FocusRequester() }
    val descriptionFirstFocus = remember { FocusRequester() }
    val speedFirstFocus = remember { FocusRequester() }
    val moreFirstFocus = remember { FocusRequester() }
    // 面板打开时把焦点移进去，关闭后还给菜单行；否则遥控器焦点会留在已移除的节点上。
    var panelWasOpen by remember { mutableStateOf(false) }
    // 任何按键/点击都算一次操作，控制栏只在 10 秒无操作后才隐藏。
    var lastInteractionAt by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    // 用上下键唤出控制栏时，焦点直接落到菜单行第一项。
    var revealToMenu by remember { mutableStateOf(false) }
    // 任一弹层打开时，底层播放器控件不再参与焦点遍历（避免焦点跑到左上/中间/右上）。
    val internalOverlayOpen = showEpisodes || showMore || showDlna || showParse || showQuality ||
        showTracks || showAudio || showDanmakuPanel || showSubtitleSearch || showSubtitleSettings || showEngine ||
        showChapters || showEditions || showDescription || showSpeed || showAiPanel ||
        showAiLanguage || showAiProvider || showSleepTimer || subtitleChoices.isNotEmpty()
    val overlayOpen = internalOverlayOpen || extraOverlayOpen

    val resContext = LocalContext.current

    // 本地字幕：用应用内文件浏览页（电视上没有 DocumentsUI，OpenDocument 会崩）。
    val subtitlePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (result.resultCode == android.app.Activity.RESULT_OK && uri != null) {
            val name = uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "subtitle"
            session.addSubtitle(name, uri.toString())
        }
    }

    fun seekWithHint(deltaMs: Long) {
        session.seekBy(deltaMs)
        val target = (session.positionMs() + deltaMs).coerceAtLeast(0L)
        val action = resContext.getString(
            if (deltaMs > 0) R.string.player_forward else R.string.player_rewind
        )
        seekHint = resContext.getString(
            R.string.player_seek_hint,
            action,
            kotlin.math.abs(deltaMs) / 1000,
            formatTime(target),
        )
    }

    fun closeTopOverlay(): Boolean {
        // 从「更多」打开的子面板关闭后，返回上一层「更多」，再按一次才真正收起。
        fun restoreMore() {
            if (moreParent) {
                moreParent = false
                showMore = true
            }
        }
        return when {
            showDlna -> { showDlna = false; restoreMore(); true }
            showParse -> { showParse = false; restoreMore(); true }
            showQuality -> { showQuality = false; restoreMore(); true }
            showTracks -> { showTracks = false; restoreMore(); true }
            showAudio -> { showAudio = false; restoreMore(); true }
            showDanmakuPanel -> {
                if (danmakuPage != -1) {
                    danmakuPage = -1
                } else {
                    showDanmakuPanel = false
                    restoreMore()
                }
                true
            }
            showAiLanguage -> { showAiLanguage = false; showAiPanel = true; true }
            showAiProvider -> { showAiProvider = false; showAiPanel = true; true }
            showAiPanel -> { showAiPanel = false; restoreMore(); true }
            subtitleChoices.isNotEmpty() -> { subtitleChoices = emptyList(); true }
            showSubtitleSearch -> { showSubtitleSearch = false; restoreMore(); true }
            showSubtitleSettings -> { showSubtitleSettings = false; restoreMore(); true }
            showEngine -> { showEngine = false; restoreMore(); true }
            showChapters -> { showChapters = false; restoreMore(); true }
            showEditions -> { showEditions = false; restoreMore(); true }
            showDescription -> { showDescription = false; restoreMore(); true }
            showSleepTimer -> { showSleepTimer = false; restoreMore(); true }
            showPlaybackInfo -> { showPlaybackInfo = false; true }
            showSpeed -> { showSpeed = false; restoreMore(); true }
            showEpisodes -> { showEpisodes = false; restoreMore(); true }
            showMore -> { showMore = false; moreParent = false; true }
            else -> false
        }
    }

    // 触摸端：返回键关闭最上层图层；TV 端由 Activity 的 dispatchKeyEvent 先行处理。
    BackHandler(enabled = !inline) {
        if (onBeforeBack()) return@BackHandler
        if (closeTopOverlay()) return@BackHandler
        // 控制条显示时返回先收起控制条，再按才退出（与频道面板一致）
        if (controlsVisible && !hideControls) {
            controlsVisible = false
        } else {
            onBack?.invoke()
        }
    }

    SideEffect {
        host?.onControlsVisible(controlsVisible)
        host?.onMenuOpen(overlayOpen)
        host?.bind(
            reveal = {
                if (!controlsVisible) revealToMenu = false
                controlsVisible = true
            },
            revealToMenu = {
                if (!controlsVisible) revealToMenu = true
                controlsVisible = true
            },
            hide = { controlsVisible = false },
            closeTop = { closeTopOverlay() },
            seekBy = { deltaMs -> seekWithHint(deltaMs) },
            userInteraction = { lastInteractionAt = SystemClock.uptimeMillis() },
        )
    }
    LaunchedEffect(seekHint) {
        if (seekHint != null) {
            delay(1_200)
            seekHint = null
        }
    }
    LaunchedEffect(parseHint) {
        if (parseHint != null) {
            delay(2_000)
            parseHint = null
        }
    }

    fun startParse(engine: String?) {
        scope.launch {
            val ok = session.parseAndPlay(engine)
            if (!ok) parseHint = resContext.getString(R.string.player_parse_failed)
        }
    }

    fun reloadDanmaku() {
        danmakuSnapshot = runCatching { ComposeDependencies.settingsDataSource.load() }.getOrNull()
        DanmakuController.refreshSettings()
    }

    fun toggleDanmaku(next: Boolean) {
        DanmakuController.updateEnabled(next)
        session.legacyPlayer?.setDanmakuEnabled(next)
        if (next) {
            DanmakuController.ensureLoaded(context, danmakuKey, ComposeDependencies.danmakuDataSource)
        }
        reloadDanmaku()
    }

    /** 从「更多」打开子面板：先隐藏更多面板，返回时再恢复。 */
    fun openFromMore() {
        if (showMore) {
            moreParent = true
            showMore = false
        }
    }

    /** 在线搜索字幕：关闭字幕设置面板，打开搜索结果面板。 */
    fun openSubtitleSearch() {
        showSubtitleSettings = false
        openFromMore()
        val token = ++subtitleSearchToken
        subtitleLoading = true
        showSubtitleSearch = true
        subtitleList = emptyList()
        scope.launch {
            try {
                val repo = ComposeDependencies.subtitleRepository
                val keyword = com.onefilm.android.tv.core.danmaku.DanmakuQuery.bestName(session.title)
                val result = kotlinx.coroutines.withTimeoutOrNull(30_000L) {
                    runCatching { repo.search(keyword) }.getOrDefault(emptyList())
                } ?: emptyList()
                if (token == subtitleSearchToken) subtitleList = result
            } finally {
                // 无论完成/超时/被取消，只有最新一次请求能复位 loading，防止永久卡死
                if (token == subtitleSearchToken) subtitleLoading = false
            }
        }
    }

    /** 导入本地字幕文件。 */
    fun importSubtitle() {
        showSubtitleSettings = false
        openFromMore()
        val intent = runCatching { ComposeDependencies.fileLauncher?.intent(context) }.getOrNull()
        if (intent != null) runCatching { subtitlePicker.launch(intent) }
    }

    val menuEntries = buildPlayerMenu(
        PlayerMenuActions(
            onPrevious = onPrevious,
            onNext = onNext,
            onOpenEpisodes = { openFromMore(); showEpisodes = true },
        onOpenAiPanel = { openFromMore(); showAiPanel = true },
            onOpenChapters = if (session.chapters.isNotEmpty()) ({ openFromMore(); showChapters = true }) else null,
            onOpenEditions = if (session.editions.isNotEmpty()) ({ openFromMore(); showEditions = true }) else null,
            onOpenDescription = if (session.description.isNotBlank()) ({ openFromMore(); showDescription = true }) else null,
            onToggleFavorite = { session.toggleFavorite() },
            onParse = if (parseEngines.isEmpty()) null else ({ openFromMore(); showParse = true }),
            onOpenQuality = if (session.qualityOptions.size > 1) ({ openFromMore(); showQuality = true }) else null,
            onSwitchLine = if (session.hasAlternatives) ({ session.switchLine() }) else null,
            onOpenLinePanel = onOpenLinePanel,
            onOpenTracks = ({
                openFromMore()
                trackList = session.tracks()
                showTracks = true
            }),
            onOpenAudio = ({
                openFromMore()
                audioList = session.tracks().filter { it.type == androidx.media3.common.C.TRACK_TYPE_AUDIO }
                showAudio = true
            }),
            onOpenDanmaku = ({
                openFromMore()
                danmakuPage = -1
                danmakuSnapshot = runCatching { ComposeDependencies.settingsDataSource.load() }.getOrNull()
                showDanmakuPanel = true
            }),
            onOpenSpeed = ({ openFromMore(); showSpeed = true }),
            onOpenSleepTimer = ({ openFromMore(); showSleepTimer = true }),
            onOpenPlaybackInfo = ({ openFromMore(); showPlaybackInfo = true }),
            onOpenEngine = ({ openFromMore(); showEngine = true }),
            onOpenSubtitlePanel = ({ openFromMore(); showSubtitleSettings = true }),
            onSearchSubtitle = if (runCatching { ComposeDependencies.subtitleRepository.available }.getOrDefault(false)) ({
                openSubtitleSearch()
            }) else null,
            onImportSubtitle = ({ importSubtitle() }),
            onPip = {
                val activity = context.findActivity()
                if (activity != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    runCatching {
                        activity.enterPictureInPictureMode(
                            PictureInPictureParams.Builder()
                                .setAspectRatio(Rational(16, 9))
                                .build(),
                        )
                    }
                }
            },
            onDlna = {
                openFromMore()
                val source = ComposeDependencies.dlnaDataSource
                if (source != null) {
                    showDlna = true
                    dlnaLoading = true
                    dlnaDevices = emptyList()
                    scope.launch {
                        dlnaDevices = runCatching { source.devices() }.getOrDefault(emptyList())
                        dlnaLoading = false
                    }
                }
            },
        ),
        resContext,
        session,
        session.isLive,
    )

    LaunchedEffect(player, controlsVisible, session.isPlaying, overlayOpen) {
        if (!controlsVisible) return@LaunchedEffect
        // 菜单打开或暂停时不自动隐藏；播放中则 10 秒无操作才隐藏。
        if (!session.isPlaying || overlayOpen) return@LaunchedEffect
        // 重新开始计时：暂停后恢复、弹窗关闭都要从当下重新数 10 秒。
        lastInteractionAt = SystemClock.uptimeMillis()
        while (true) {
            if (SystemClock.uptimeMillis() - lastInteractionAt >= 10_000L) {
                controlsVisible = false
                break
            }
            delay(250)
        }
    }
    // 不要再在“暂停时自动显示控制栏”：seek 引起的瞬时 isPlaying=false 会把
    // 控制栏弹出来，导致隐藏态按左右键既快进又显示控制栏。用户主动暂停时，
    // 按键处理本身就会唤出控制栏。
    // 面板打开时把焦点移进去，关闭后还给「打开面板的那一项」菜单条；否则遥控器焦点会留在已移除的节点上。
    LaunchedEffect(overlayOpen) {
        if (!useFocus) return@LaunchedEffect
        if (overlayOpen) {
            panelWasOpen = true
            delay(80)
            val first = when {
                showSpeed -> speedFirstFocus
                showDescription -> descriptionFirstFocus
                showChapters -> chaptersFirstFocus
                showEditions -> editionsFirstFocus
                showSubtitleSearch -> subtitleSearchFirstFocus
                showSubtitleSettings -> subtitleSettingsFirstFocus
                showEngine -> engineFirstFocus
                showTracks -> tracksFirstFocus
                showAudio -> audioFirstFocus
                showDanmakuPanel -> danmakuFirstFocus
                showQuality -> qualityFirstFocus
                showParse -> parseFirstFocus
                showAiLanguage -> aiLanguageFirstFocus
                showAiProvider -> aiProviderFirstFocus
                showAiPanel -> aiPanelFirstFocus
                showMore -> moreFirstFocus
                else -> null
            }
            if (first != null) runCatching { first.requestFocus() }
        } else if (panelWasOpen) {
            panelWasOpen = false
            delay(80)
            val target = menuItemFocus.getOrNull(lastMenuIndex) ?: menuFirstFocus
            val restored = runCatching { target.requestFocus() }.isSuccess
            if (!restored) {
                android.util.Log.w("PlayerControls", "menu focus restore failed for index=$lastMenuIndex, fallback to menuFirstFocus")
                runCatching { menuFirstFocus.requestFocus() }
            }
            // 面板关闭后重新开始计时，控制栏仍然由用户再按一次返回才收起。
            lastInteractionAt = SystemClock.uptimeMillis()
        }
    }
    // 弹幕面板有根页/选项页/屏蔽词页三级，翻页后要重新把焦点放到第一项。
    LaunchedEffect(showDanmakuPanel, danmakuPage) {
        if (!useFocus) return@LaunchedEffect
        if (showDanmakuPanel) {
            delay(80)
            runCatching { danmakuFirstFocus.requestFocus() }
        }
    }
    // AI 字幕面板打开时把焦点送到第一项（与弹幕面板一致，否则 TV 遥控器无处落脚）
    LaunchedEffect(showAiPanel) {
        if (!useFocus) return@LaunchedEffect
        if (showAiPanel) {
            delay(80)
            runCatching { aiPanelFirstFocus.requestFocus() }
        }
    }
    LaunchedEffect(showAiLanguage) {
        if (!useFocus) return@LaunchedEffect
        if (showAiLanguage) {
            delay(80)
            runCatching { aiLanguageFirstFocus.requestFocus() }
        }
    }
    LaunchedEffect(showAiProvider) {
        if (!useFocus) return@LaunchedEffect
        if (showAiProvider) {
            delay(80)
            runCatching { aiProviderFirstFocus.requestFocus() }
        }
    }
    // 「更多」是从菜单行点开的，必须显式把焦点送进面板的第一项。
    // 首帧可能还没完成布局，requestFocus 会抛异常，这里短间隔重试两次。
    LaunchedEffect(showMore) {
        if (!useFocus) return@LaunchedEffect
        if (showMore) {
            delay(120)
            if (runCatching { moreFirstFocus.requestFocus() }.isFailure) {
                delay(120)
                runCatching { moreFirstFocus.requestFocus() }
            }
        }
    }
    LaunchedEffect(showMore, isTv, inline) {
        if (!useFocus) return@LaunchedEffect
        // The inline player must not steal focus from the detail actions.
        // Only the dedicated full-screen route owns the initial player focus.
        if (!inline && !showMore && isTv) {
            runCatching { playFocus.requestFocus() }
        }
    }
    LaunchedEffect(player, controlsVisible, isTv, inline) {
        if (!useFocus) return@LaunchedEffect
        if (!inline && controlsVisible && isTv) {
            // 等控件完成淡入后再请求焦点，避免暂停后确认键落空。
            delay(100)
            val target = if (revealToMenu) menuFirstFocus else playFocus
            runCatching { target.requestFocus() }
            revealToMenu = false
        }
    }
    LaunchedEffect(player) {
        while (player != null) {
            if (!dragging) position = session.positionMs()
            session.enforceMarkers()
            tick++
            if (tick % 10 == 0) session.saveHistory()
            delay(500)
        }
    }
    DisposableEffect(player) {
        onDispose { session.saveHistory() }
    }

    // 播放器是全屏媒体 UI：全屏时按「高度对齐 1080」建立画布（fitHeight = !inline）。
    // 16:9 上与按宽度对齐完全等价（TV 真机两种算法都是 1.0，画面不变）；
    // 超宽手机（20:9）上只有按高度对齐，1080p 内容的高度占比才与电视一致，
    // 否则按宽度会把所有项放大 25%，底栏只能排到「倍速」就进「更多」。
    // 详情页内嵌预览（inline）沿用外层画布，避免预览控制条与详情页其它元素不同尺度。
    val playerDark = when (com.onefilm.android.tv.compose.design.ThemeController.mode) {
        0 -> false
        1 -> true
        else -> androidx.compose.foundation.isSystemInDarkTheme()
    }
    com.onefilm.android.tv.compose.design.tvos.TvosTheme(darkTheme = playerDark, fitHeight = !inline, canvasHeightDp = canvasHeightDp) {
    Box(
        modifier
            .fillMaxSize()
            .onPreviewKeyEvent { ev ->
                // 任意 D-pad 按键都重置 10 秒自动隐藏计时（不消费按键本身）
                if (ev.type == androidx.compose.ui.input.key.KeyEventType.KeyDown) {
                    lastInteractionAt = SystemClock.uptimeMillis()
                }
                false
            }
            .pointerInput(inline) {
                detectTapGestures(
                    onTap = {
                        lastInteractionAt = SystemClock.uptimeMillis()
                        when {
                            showAiLanguage -> { showAiLanguage = false; showAiPanel = true }
                            showAiProvider -> { showAiProvider = false; showAiPanel = true }
                            showAiPanel -> showAiPanel = false
                            showEpisodes -> showEpisodes = false
                            showMore -> showMore = false
                            else -> controlsVisible = !controlsVisible
                        }
                    },
                    onDoubleTap = {
                        if (onDoubleTapOverride != null) onDoubleTapOverride()
                        else if (inline) onToggleFullscreen()
                    },
                )
            },
    ) {
        if (session.isBuffering && session.error == null) {
            Column(
                Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AppLogoLoading(size = 220.dp)
                Spacer(Modifier.height(22.dp))
                Text(
                    text = stringResource(R.string.player_loading_hint),
                    color = Ink,
                    fontSize = 32.sp,
                )
                Spacer(Modifier.height(10.dp))
                // 缓冲时显示实时下载速度，与旧播放器中心加载区一致
                TrafficText()
            }
        }
        session.error?.let { message ->
            Row(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 58.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(message, color = Ink, fontSize = 12.sp)
                Spacer(Modifier.width(8.dp))
                com.onefilm.android.tv.compose.design.tvos.TvosActionButton(
                    text = stringResource(R.string.detail_retry),
                    onClick = { session.retry() },
                    style = com.onefilm.android.tv.compose.design.tvos.TvosButtonStyle.Primary,
                )
            }
        }

        if (controlsVisible && !hideControls && !overlayOpen) {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(Color(0x8C000000), Color(0x00000000), Color(0x8C000000)),
                    ),
                ),
            )

            if (inline) {
                Row(
                Modifier.align(Alignment.Center),
                horizontalArrangement = Arrangement.spacedBy(if (inline) 40.dp else 88.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!inline) {
                    IconAction(PlayerGlyph.Previous, 116.dp, enabled = onPrevious != null) {
                        onPrevious?.invoke()
                    }
                }
                Box(
                    Modifier
                        .size(if (inline) 76.dp else 132.dp)
                        // 全屏下键固定落到菜单行，避免跑到底部右侧的全屏按钮。
                        .then(
                            if (inline) Modifier
                            else Modifier.focusProperties { down = menuFirstFocus },
                        )
                        .focusRequester(playFocus)
                        .onFocusChanged {
                            playButtonFocused = it.isFocused
                            host?.onPlayFocused(it.isFocused)
                        }
                        .focusable()
                        .clip(CircleShape)
                        .background(
                            if (playButtonFocused) Press else Color.Black.copy(alpha = 0.32f),
                        )
                        .clickable { session.toggle() },
                    contentAlignment = Alignment.Center,
                ) {
                    PlayerIcon(
                        glyph = if (session.isPlaying) PlayerGlyph.Pause else PlayerGlyph.Play,
                        tint = if (playButtonFocused) Color.Black else Ink,
                        modifier = Modifier.size(if (inline) 36.dp else 84.dp),
                    )
                }
                if (!inline) {
                    IconAction(PlayerGlyph.Next, 116.dp, enabled = onNext != null) {
                        onNext?.invoke()
                    }
                }
            }
            }

            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    // 全屏：菜单行与底边 12dp、左右 48dp；小屏：收到 20dp / 24dp
                    .padding(
                        start = if (inline) 24.dp else 48.dp,
                        end = if (inline) 24.dp else 48.dp,
                        top = 0.dp,
                        bottom = if (inline) 20.dp else 12.dp,
                    ),
            ) {
                // 直播没有可拖动的时间轴：不显示「已播 / 总长」与进度条
                if (!session.isLive) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = formatTime(position),
                            color = InkDim,
                            fontSize = if (inline) 18.sp else 24.sp,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = formatTime(session.durationMs),
                            color = InkFaint,
                            fontSize = if (inline) 18.sp else 24.sp,
                        )
                        // 小屏：全屏入口独立放在这一行右端（点画面也能展开全屏）。
                        if (inline) {
                            Spacer(Modifier.width(16.dp))
                            IconAction(
                                PlayerGlyph.Fullscreen,
                                56.dp,
                                modifier = Modifier.focusRequester(fullscreenFocus),
                            ) { onToggleFullscreen() }
                        }
                    }
                    androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
                    SeekBar(
                        position = position,
                        duration = session.durationMs,
                        onPreview = { position = it },
                        onCommit = { session.seekTo(it) },
                    )
                }
                // 小屏不放菜单行：选集/线路等入口由详情页承担，面板也不该压在小画面上。
                if (!inline) {
                    androidx.compose.foundation.layout.Spacer(Modifier.height(6.dp))
                    // 直播：有节目单显示节目名，否则显示北京时间
                    val clockText = rememberClockText()
                    val liveNowMs = rememberNowMs()
                    VodMenuRow(
                        entries = menuEntries,
                        title = if (session.isLive) {
                            liveChannelName?.takeIf { it.isNotBlank() }
                                ?: session.title.ifBlank { stringResource(R.string.player_playing) }
                        } else {
                            buildString {
                                append(session.title.ifBlank { stringResource(R.string.player_playing) })
                                val episodeName = session.currentEpisode?.name.orEmpty()
                                if (episodeName.isNotBlank()) {
                                    append(" · ")
                                    append(episodeName)
                                }
                            }
                        },
                        time = if (session.isLive) {
                            liveProgram?.takeIf { it.isNotBlank() }
                                ?: context.getString(R.string.player_beijing_time, clockText)
                        } else {
                            "${formatTime(position)} / ${formatTime(session.durationMs)}"
                        },
                        progress = if (
                            session.isLive &&
                            liveProgramStartMs > 0L &&
                            liveProgramEndMs > liveProgramStartMs
                        ) {
                            ((liveNowMs - liveProgramStartMs).toFloat() /
                                (liveProgramEndMs - liveProgramStartMs)).coerceIn(0f, 1f)
                        } else {
                            null
                        },
                        isPlaying = session.isPlaying,
                        onPlayPause = { session.toggle() },
                        onPrevious = onPrevious,
                        onNext = onNext,
                        onMore = { hidden ->
                            overflowEntries = hidden
                            moreParent = false
                            showMore = true
                        },
                        onFullscreen = onToggleFullscreen,
                        playFocusRequester = playFocus,
                        fullscreenFocusRequester = null,
                        firstItemFocusRequester = menuFirstFocus,
                        itemFocusRequesters = menuItemFocus,
                        onItemFocused = { lastMenuIndex = it },
                    )
                }
            }
        }

        if (showAiPanel) {
            var aiVersion by remember { mutableStateOf(0) }
            // 读取版本号：任一项改动后重组，重建面板条目
            LaunchedEffect(aiVersion) { }
            val aiBridge = com.onefilm.android.tv.compose.bridge.ComposeDependencies.aiSubtitle
            val aiItems = if (aiBridge != null) {
                buildAiSubtitleItems(
                    bridge = aiBridge,
                    style = aiBridge.subtitleStyleState.value,
                    onStyleChange = {
                        aiBridge.setSubtitleStyle(it)
                        aiVersion++
                    },
                    onModelTap = {
                        // 点击直接跳转 AI 字幕模型设置页；未接入跳转回调时才回退提示
                        aiBridge.openSettings()
                        if (ComposeDependencies.aiSettingsOpener == null) {
                            TvosToast.show(context, "请到「设置 → AI字幕」中下载管理识别模型")
                        }
                        showAiPanel = false
                    },
                    onPickLanguage = {
                        showAiPanel = false
                        showAiLanguage = true
                    },
                    onPickProvider = {
                        showAiPanel = false
                        showAiProvider = true
                    },
                    onChanged = { aiVersion++ },
                )
            } else {
                emptyList()
            }
            val aiColumns = panelColumns(aiItems.size)
            PanelScrim(onDismiss = { showAiPanel = false }, width = panelWidth(aiColumns, 6.dp)) {
                PlayerPanelTitle(stringResource(R.string.panel_subtitles) + " AI")
                if (aiItems.isNotEmpty()) {
                    DanmakuItemGrid(
                        items = aiItems,
                        firstFocus = aiPanelFirstFocus,
                        columns = aiColumns,
                    ) { index -> aiItems.getOrNull(index)?.onClick?.invoke() }
                }
            }
        }
        // 识别语言选择面板：复用播放器统一面板样式（与清晰度/选集一致），按大洲分组、洲内按人工顺序排列。
        if (showAiLanguage) {
            val aiBridge = com.onefilm.android.tv.compose.bridge.ComposeDependencies.aiSubtitle
            val options = runCatching { aiBridge?.languageOptions() }.getOrNull().orEmpty()
            val currentCode = aiBridge?.languageCode().orEmpty()
            val grouped = AiLanguageGroups.grouped(options, includeSmall = true)
            val langColumns = panelColumns(options.size.coerceAtLeast(1))
            PanelScrim(onDismiss = { showAiLanguage = false; showAiPanel = true }, width = panelWidth(langColumns)) {
                PlayerPanelTitle(stringResource(R.string.settings_ai_language))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(langColumns),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 720.dp),
                ) {
                    grouped.forEachIndexed { groupIndex, group ->
                        val groupTitle = group.first
                        val groupOptions = group.second
                        item(
                            key = "ai-lang-header-$groupTitle",
                            span = { GridItemSpan(maxLineSpan) },
                        ) {
                            Text(
                                text = groupTitle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                            )
                        }
                        itemsIndexed(groupOptions, key = { _, option -> option.code }) { index, option ->
                            FlatTile(
                                text = option.label,
                                emphasis = option.code == currentCode,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (groupIndex == 0 && index == 0) Modifier.focusRequester(aiLanguageFirstFocus) else Modifier,
                                    ),
                            ) {
                                aiBridge?.setLanguage(option.code)
                                showAiLanguage = false
                                showAiPanel = true
                            }
                        }
                    }
                }
            }
        }
        // 翻译服务选择面板：同样复用统一面板样式。
        if (showAiProvider) {
            val aiBridge = com.onefilm.android.tv.compose.bridge.ComposeDependencies.aiSubtitle
            val currentProvider = aiBridge?.translationConfig()?.provider ?: 0
            val providers = listOf(
                0 to stringResource(R.string.settings_ai_subtitle_provider_default),
                1 to stringResource(R.string.settings_ai_subtitle_provider_mtran),
                2 to stringResource(R.string.settings_ai_subtitle_provider_openai),
                3 to stringResource(R.string.settings_ai_subtitle_provider_tencent),
                4 to stringResource(R.string.settings_ai_subtitle_provider_bing),
            )
            val providerColumns = panelColumns(providers.size)
            PanelScrim(onDismiss = { showAiProvider = false; showAiPanel = true }, width = panelWidth(providerColumns)) {
                PlayerPanelTitle(stringResource(R.string.settings_ai_subtitle_provider))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(providerColumns),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 720.dp),
                ) {
                    itemsIndexed(providers) { index, entry ->
                        FlatTile(
                            text = entry.second,
                            emphasis = entry.first == currentProvider,
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (index == 0) Modifier.focusRequester(aiProviderFirstFocus) else Modifier),
                        ) {
                            aiBridge?.setTranslationProvider(entry.first)
                            showAiProvider = false
                            showAiPanel = true
                        }
                    }
                }
            }
        }
        if (showEngine) {
            val mpvAvailable = runCatching { session.legacyPlayer?.isMpvEngineAvailable() == true }.getOrDefault(false)
            val engineItems = buildList {
                if (mpvAvailable) {
                    add(DanmakuItem(label = "MPV" + if (session.engineMpv) "  ✓" else "") {
                        session.setEngine(true)
                        showEngine = false
                    })
                }
                add(DanmakuItem(label = "Exo" + if (!session.engineMpv) "  ✓" else "") {
                    session.setEngine(false)
                    showEngine = false
                })
            }
            val engineColumns = panelColumns(engineItems.size)
            PanelScrim(onDismiss = { showEngine = false }, width = panelWidth(engineColumns, 6.dp)) {
                PlayerPanelTitle(stringResource(R.string.panel_engine))
                DanmakuItemGrid(
                    items = engineItems,
                    firstFocus = engineFirstFocus,
                    columns = engineColumns,
                ) { index ->
                    engineItems.getOrNull(index)?.onClick?.invoke()
                }
            }
        }
        if (showSubtitleSettings) {
            var subtitleVersion by remember { mutableIntStateOf(0) }
            LaunchedEffect(subtitleVersion) { }
            val subtitleItems = buildSubtitleItems(
                session = session,
                onSearch = if (runCatching { ComposeDependencies.subtitleRepository.available }.getOrDefault(false)) {
                    ({ openSubtitleSearch() })
                } else null,
                onImport = ({ importSubtitle() }),
                onChanged = { subtitleVersion++ },
            )
            val subtitleColumns = panelColumns(subtitleItems.size)
            PanelScrim(onDismiss = { showSubtitleSettings = false }, width = panelWidth(subtitleColumns, 6.dp)) {
                PlayerPanelTitle(stringResource(R.string.panel_subtitles))
                DanmakuItemGrid(
                    items = subtitleItems,
                    firstFocus = subtitleSettingsFirstFocus,
                    columns = subtitleColumns,
                ) { index ->
                    subtitleItems.getOrNull(index)?.onClick?.invoke()
                }
            }
        }
        if (showEpisodes) {
            val episodeColumns = panelColumns(session.queue.size)
            val episodesGridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
            val focusTargetIndex = session.currentIndex.coerceIn(0, (session.queue.size - 1).coerceAtLeast(0))
            LaunchedEffect(Unit) {
                if (session.queue.isNotEmpty()) {
                    runCatching { episodesGridState.scrollToItem(focusTargetIndex) }
                    delay(60)
                    runCatching { episodesFirstFocus.requestFocus() }
                }
            }
            PanelScrim(
                onDismiss = { showEpisodes = false },
                width = panelWidth(episodeColumns),
            ) {
                PlayerPanelTitle(stringResource(R.string.player_select_episode), session.title.ifBlank { "" })
                LazyVerticalGrid(
                    state = episodesGridState,
                    columns = GridCells.Fixed(episodeColumns),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 720.dp),
                ) {
                    itemsIndexed(session.queue) { index, episode ->
                        val selected = index == session.currentIndex
                        FlatTile(
                            text = episode.name.ifBlank { "${index + 1}" },
                            emphasis = selected,
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (index == focusTargetIndex) Modifier.focusRequester(episodesFirstFocus) else Modifier),
                        ) {
                            showEpisodes = false
                            onSelectEpisode?.invoke(index)
                        }
                    }
                }
            }
        }

        if (showParse) {
            val parseColumns = panelColumns(parseEngines.size + 1)
            PanelScrim(onDismiss = { showParse = false }, width = panelWidth(parseColumns)) {
                PlayerPanelTitle(stringResource(R.string.player_parse), stringResource(R.string.panel_parse_hint))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(parseColumns),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 720.dp),
                ) {
                    item {
                        FlatTile(
                            text = stringResource(R.string.player_parse_default),
                            modifier = Modifier.fillMaxWidth().focusRequester(parseFirstFocus),
                        ) { startParse(null) }
                    }
                    items(parseEngines) { entry ->
                        FlatTile(
                            text = entry.name,
                            emphasis = entry.god,
                            modifier = Modifier.fillMaxWidth(),
                        ) { startParse(entry.name) }
                    }
                }
            }
        }

        if (showQuality) {
            val qualityColumns = panelColumns(session.qualityOptions.size)
            PanelScrim(onDismiss = { showQuality = false }, width = panelWidth(qualityColumns)) {
                PlayerPanelTitle(stringResource(R.string.player_quality_title))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(qualityColumns),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 720.dp),
                ) {
                    itemsIndexed(session.qualityOptions) { index, option ->
                        FlatTile(
                            text = option.name.ifBlank { "${index + 1}" },
                            emphasis = index == session.qualityIndex,
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (index == 0) Modifier.focusRequester(qualityFirstFocus) else Modifier),
                        ) {
                            session.selectQuality(index)
                        }
                    }
                }
            }
        }

        if (showTracks) {
            val trackColumns = panelColumns(trackList.size)
            PanelScrim(onDismiss = { showTracks = false }, width = panelWidth(trackColumns)) {
                PlayerPanelTitle(stringResource(R.string.player_track_panel))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(trackColumns),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 720.dp),
                ) {
                    itemsIndexed(trackList) { index, track ->
                        FlatTile(
                            text = trackLabel(track),
                            emphasis = track.selected,
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (index == 0) Modifier.focusRequester(tracksFirstFocus) else Modifier),
                        ) {
                            // 必须标记 selected=true：TrackUtil 对 isSelected=false 的轨道只做 putIfAbsent，点了不会切换
                            session.selectTrack(track.copy(selected = true))
                            trackList = session.tracks()
                        }
                    }
                }
            }
        }

        if (showAudio) {
            val audioColumns = panelColumns(audioList.size)
            PanelScrim(onDismiss = { showAudio = false }, width = panelWidth(audioColumns)) {
                PlayerPanelTitle(
                    text = stringResource(R.string.panel_audio_track),
                    hint = if (audioList.isEmpty()) stringResource(R.string.panel_audio_only) else stringResource(R.string.panel_audio_hint),
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(audioColumns),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 720.dp),
                ) {
                    itemsIndexed(audioList) { index, track ->
                        FlatTile(
                            text = audioTrackDisplayName(track),
                            emphasis = track.selected,
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (index == 0) Modifier.focusRequester(audioFirstFocus) else Modifier),
                        ) {
                            session.selectTrack(track.copy(selected = true))
                            audioList = session.tracks().filter {
                                it.type == androidx.media3.common.C.TRACK_TYPE_AUDIO
                            }
                            showAudio = false
                        }
                    }
                }
            }
        }

        if (showDanmakuPanel) {
            val snapshot = danmakuSnapshot
            val danmakuItems = if (snapshot != null && danmakuPage != -2) {
                buildDanmakuItems(snapshot, onToggleShow = { toggleDanmaku(it) }) { reloadDanmaku() }
            } else {
                emptyList()
            }
            val danmakuColumns = panelColumns(danmakuItems.size.coerceAtLeast(3))
            PanelScrim(
                onDismiss = {
                    showDanmakuPanel = false
                    danmakuPage = -1
                },
                width = panelWidth(danmakuColumns, 6.dp),
            ) {
                PlayerPanelTitle(stringResource(R.string.player_danmaku_settings))
                when {
                    snapshot == null -> Text(
                        text = stringResource(R.string.player_loading_hint),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                    )

                    danmakuPage == -2 -> DanmakuTextPanel(
                        initial = snapshot.danmakuBlockWords,
                        firstFocus = danmakuFirstFocus,
                        onSave = { words ->
                            ComposeDependencies.settingsDataSource.setDanmakuBlockWords(words)
                            reloadDanmaku()
                            danmakuPage = -1
                        },
                    )

                    else -> {
                        DanmakuItemGrid(
                            items = danmakuItems,
                            firstFocus = danmakuFirstFocus,
                            columns = danmakuColumns,
                            onActivate = { index ->
                                val item = danmakuItems[index]
                                if (item.text) danmakuPage = -2 else item.onClick()
                            },
                        )
                    }
                }
            }
        }

        if (showSleepTimer) {
            val sleepOptions = listOf(
                "关闭" to 0,
                "15 分钟" to 15,
                "30 分钟" to 30,
                "45 分钟" to 45,
                "60 分钟" to 60,
            )
            PanelScrim(onDismiss = { showSleepTimer = false }, width = panelWidth(1)) {
                PlayerPanelTitle(stringResource(R.string.player_sleep_timer))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(1),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 600.dp),
                ) {
                    itemsIndexed(sleepOptions) { index, opt ->
                        FlatTile(
                            text = opt.first,
                            emphasis = opt.second > 0 && PlaybackSession.sleepTimerLabel.isNotBlank() && opt.second.toString() == PlaybackSession.sleepTimerLabel.removeSuffix("m"),
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (index == 0) Modifier.focusRequester(sleepTimerFirstFocus) else Modifier),
                        ) {
                            PlaybackSession.setSleepTimerMinutes(opt.second)
                            showSleepTimer = false
                        }
                    }
                    item {
                        FlatTile(
                            text = "播完当前集停",
                            emphasis = PlaybackSession.sleepStopAfterEpisodeEnabled,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            PlaybackSession.setSleepStopAfterEpisode(true)
                            showSleepTimer = false
                        }
                    }
                }
            }
            LaunchedEffect(Unit) {
                delay(80)
                runCatching { sleepTimerFirstFocus.requestFocus() }
            }
        }

        // 非模态无遮罩播放信息 OSD 卡：右上角展示，不抢底层控制栏交互，10s 自动隐藏（R2D-107）
        if (showPlaybackInfo) {
            val infoPalette = com.onefilm.android.tv.compose.design.tvos.LocalTvosPalette.current
            var infoLines by remember { mutableStateOf<List<String>>(emptyList()) }
            LaunchedEffect(Unit) {
                val startAt = SystemClock.uptimeMillis()
                while (SystemClock.uptimeMillis() - startAt < 10_000L) {
                    infoLines = PlaybackSession.playbackInfoLines()
                    kotlinx.coroutines.delay(1_000L)
                }
                showPlaybackInfo = false
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 56.dp, end = 40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(infoPalette.panel)
                    .border(1.dp, infoPalette.ring, RoundedCornerShape(12.dp))
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            ) {
                Column {
                    Text(
                        stringResource(R.string.player_playback_info),
                        color = infoPalette.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(6.dp))
                    infoLines.forEach { line ->
                        Text(
                            line,
                            color = infoPalette.label2,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }

        if (showSpeed) {
            val speedColumns = panelColumns(session.speedPresets.size)
            PanelScrim(onDismiss = { showSpeed = false }, width = panelWidth(speedColumns)) {
                PlayerPanelTitle(stringResource(R.string.panel_speed), stringResource(R.string.panel_speed_current, session.speedText(session.speed)))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(speedColumns),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 720.dp),
                ) {
                    itemsIndexed(session.speedPresets) { index, value ->
                        FlatTile(
                            text = session.speedText(value),
                            emphasis = kotlin.math.abs(value - session.speed) < 0.011f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (index == 0) Modifier.focusRequester(speedFirstFocus) else Modifier),
                        ) { session.updateSpeed(value) }
                    }
                }
            }
        }

        if (showSubtitleSearch) {
            val subtitleSearchColumns = panelColumns(subtitleList.size.coerceAtLeast(3))
            PanelScrim(
                onDismiss = { showSubtitleSearch = false },
                width = panelWidth(subtitleSearchColumns),
            ) {
                when {
                    subtitleLoading -> Text(
                        text = stringResource(R.string.player_subtitle_searching),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                    )

                    subtitleList.isEmpty() -> Text(
                        text = stringResource(R.string.player_subtitle_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                    )

                    else -> LazyVerticalGrid(
                        columns = GridCells.Fixed(subtitleSearchColumns),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(max = 720.dp),
                    ) {
                        itemsIndexed(subtitleList) { index, item ->
                            FlatTile(
                                text = item.name.ifBlank { item.lang.ifBlank { "Subtitle" } },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(if (index == 0) Modifier.focusRequester(subtitleSearchFirstFocus) else Modifier),
                            ) {
                                scope.launch {
                                    val token = ++subtitleSearchToken
                                    subtitleLoading = true
                                    try {
                                        val repo = ComposeDependencies.subtitleRepository
                                        // 下载/解压该字幕条目的全部本地候选文件（zip 多语言包不再只取第一个）
                                        val targetSeed = com.onefilm.android.tv.compose.bridge.SubtitleCandidate(id = item.id, name = item.name, url = item.url, lang = item.lang)
                                        val downloaded = kotlinx.coroutines.withTimeoutOrNull(45_000L) {
                                            runCatching { repo.downloadAll(targetSeed) }.getOrNull()
                                        }.orEmpty().filter { it.path.isNotBlank() }
                                        if (token == subtitleSearchToken) {
                                            if (downloaded.isEmpty()) {
                                                android.widget.Toast.makeText(
                                                    context,
                                                    "字幕下载失败或超时，请重试",
                                                    android.widget.Toast.LENGTH_SHORT,
                                                ).show()
                                            } else if (downloaded.size == 1) {
                                                val f = downloaded.first()
                                                session.addSubtitle(f.name.ifBlank { item.name }, f.path, f.lang)
                                                showSubtitleSearch = false
                                            } else {
                                                // 多候选按当前音轨语言确定性优选置顶，弹列表供用户选择切换
                                                val preferredLang = runCatching {
                                                    session.tracks().firstOrNull { it.type == 2 && it.selected }?.language
                                                }.getOrNull().orEmpty().ifBlank { session.audioLabel }
                                                subtitleChoices = com.onefilm.android.tv.compose.bridge.SubtitleLanguagePicker.rank(downloaded, preferredLang)
                                            }
                                        }
                                    } finally {
                                        if (token == subtitleSearchToken) subtitleLoading = false
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (subtitleChoices.isNotEmpty()) {
            PanelScrim(
                onDismiss = { subtitleChoices = emptyList() },
                width = panelWidth(2),
            ) {
                PlayerPanelTitle(
                    text = stringResource(R.string.player_subtitle_choose_file),
                    hint = subtitleChoices.size.toString(),
                )
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    subtitleChoices.forEachIndexed { index, f ->
                        item(key = "sub_choice_${f.path}") {
                            FlatTile(
                                text = buildString {
                                    append(f.name.ifBlank { "Subtitle ${index + 1}" })
                                    if (f.lang.isNotBlank()) append(" · ").append(f.lang)
                                    if (index == 0) append(" ★")
                                },
                                emphasis = index == 0,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(if (index == 0) Modifier.focusRequester(subtitleChoiceFirstFocus) else Modifier),
                            ) {
                                val chosen = f
                                session.addSubtitle(chosen.name, chosen.path, chosen.lang)
                                subtitleChoices = emptyList()
                                showSubtitleSearch = false
                            }
                        }
                    }
                }
            }
            LaunchedEffect(subtitleChoices) {
                delay(80)
                runCatching { subtitleChoiceFirstFocus.requestFocus() }
            }
        }

        if (showChapters) {
            val chapterColumns = panelColumns(session.chapters.size)
            PanelScrim(onDismiss = { showChapters = false }, width = panelWidth(chapterColumns)) {
                PlayerPanelTitle(stringResource(R.string.player_chapter))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(chapterColumns),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 720.dp),
                ) {
                    itemsIndexed(session.chapters) { index, chapter ->
                        FlatTile(
                            text = if (chapter.timeMs >= 0) {
                                "${chapter.label} [${formatTime(chapter.timeMs)}]"
                            } else {
                                chapter.label
                            },
                            emphasis = chapter.selected,
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (index == 0) Modifier.focusRequester(chaptersFirstFocus) else Modifier),
                        ) { session.selectChapter(index) }
                    }
                }
            }
        }

        if (showEditions) {
            val editionColumns = panelColumns(session.editions.size)
            PanelScrim(onDismiss = { showEditions = false }, width = panelWidth(editionColumns)) {
                PlayerPanelTitle(stringResource(R.string.player_edition))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(editionColumns),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 720.dp),
                ) {
                    itemsIndexed(session.editions) { index, edition ->
                        FlatTile(
                            text = if (edition.durationMs >= 0) {
                                "${edition.label} [${formatTime(edition.durationMs)}]"
                            } else {
                                edition.label
                            },
                            emphasis = edition.selected,
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (index == 0) Modifier.focusRequester(editionsFirstFocus) else Modifier),
                        ) { session.selectEdition(index) }
                    }
                }
            }
        }

        if (showDescription) {
            PanelScrim(onDismiss = { showDescription = false }) {
                PlayerPanelTitle(stringResource(R.string.player_description))
                val scrollState = rememberScrollState()
                Text(
                    text = session.description,
                    color = PlayerInk,
                    fontSize = 12.5.sp,
                    lineHeight = 21.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .focusRequester(descriptionFirstFocus)
                        .focusable()
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            val delta = when (event.key) {
                                Key.DirectionDown -> 120f
                                Key.DirectionUp -> -120f
                                else -> return@onPreviewKeyEvent false
                            }
                            scrollState.dispatchRawDelta(delta)
                            true
                        }
                        .verticalScroll(scrollState)
                        .padding(4.dp),
                )
            }
        }

        // 解析进行中/失败的提示，与快进提示区分位置，避免互相遮挡。
        val parseCapsule = if (session.parsing) {
            stringResource(R.string.player_parsing)
        } else {
            parseHint
        }
        parseCapsule?.let { hint ->
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (inline) 130.dp else 190.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.Black.copy(alpha = 0.62f))
                    .padding(horizontal = 18.dp, vertical = 8.dp),
            ) {
                Text(
                    text = hint,
                    color = Ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        AnimatedVisibility(
            visible = showMore,
            enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
        ) {
            OverflowPopup(
                entries = overflowEntries,
                inline = inline,
                firstFocus = moreFirstFocus,
                onDismiss = { showMore = false },
            )
        }

        AnimatedVisibility(
            visible = showDlna,
            enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(),
        ) {
            DlnaPopup(
                devices = dlnaDevices,
                loading = dlnaLoading,
                onDismiss = { showDlna = false },
                onRefresh = {
                    val source = ComposeDependencies.dlnaDataSource ?: return@DlnaPopup
                    dlnaLoading = true
                    dlnaDevices = emptyList()
                    scope.launch {
                        dlnaDevices = runCatching { source.devices() }.getOrDefault(emptyList())
                        dlnaLoading = false
                    }
                },
                onPick = { device ->
                    val source = ComposeDependencies.dlnaDataSource
                    val url = session.url?.takeIf { it.isNotBlank() }
                    if (source != null && url != null) {
                        // 携带防盗链 headers，且只有电视确认 Play 成功后才暂停本地；失败保持本地继续播并提示原因
                        source.castWithCallback(
                            deviceId = device.id,
                            title = session.title,
                            url = url,
                            positionMs = session.positionMs(),
                            headers = session.castHeaders,
                        ) { success, message ->
                            if (success) {
                                session.playerState.value?.pause()
                            } else {
                                android.widget.Toast.makeText(
                                    context,
                                    "投屏失败，已保持本地播放" + (if (!message.isNullOrBlank()) "：$message" else ""),
                                    android.widget.Toast.LENGTH_SHORT,
                                ).show()
                            }
                        }
                    } else if (url.isNullOrBlank()) {
                        android.widget.Toast.makeText(context, "当前播放地址为空，无法投屏", android.widget.Toast.LENGTH_SHORT).show()
                    }
                    showDlna = false
                },
            )
        }

        // 控制栏隐藏时的快进/快退提示：扁平胶囊，1.2 秒后自动消失。
        seekHint?.let { hint ->
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (inline) 90.dp else 150.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.Black.copy(alpha = 0.62f))
                    .padding(horizontal = 18.dp, vertical = 8.dp),
            ) {
                Text(
                    text = hint,
                    color = Ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
    }
}

/** 轨道面板行文案：视频轨 / 音轨 / 字幕 + 名称。 */
@Composable
private fun trackLabel(track: com.onefilm.android.tv.compose.bridge.LegacyTrack): String {
    val name = track.name.ifBlank { track.format }
    return when (track.type) {
        C.TRACK_TYPE_VIDEO -> stringResource(R.string.player_video_track, name)
        // 音轨用人类可读名称（国语/粤语/英语），避免显示 und
        C.TRACK_TYPE_AUDIO -> stringResource(R.string.player_audio_track, audioTrackDisplayName(track))
        C.TRACK_TYPE_TEXT -> stringResource(R.string.player_subtitle, name)
        else -> name
    }
}

/** 详情页顶部小窗播放器。 */
@Composable
fun InlinePlayer(
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
    // 供详情页把默认焦点直接放到小屏播放器上（进入详情页按一次确认即全屏）。
    focusRequester: FocusRequester? = null,
    video: @Composable () -> Unit = { VideoSurface(Modifier.fillMaxSize()) },
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .background(Color.Black)
            .clipToBounds()
            .border(
                2.dp,
                if (focused) Color.White else Color.Transparent,
                RoundedCornerShape(12.dp),
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown &&
                    (event.key == Key.DirectionCenter || event.key == Key.Enter)
                ) {
                    onExpand()
                    true
                } else false
            },
    ) {
        video()
        PlayerControls(
            inline = true,
            onToggleFullscreen = onExpand,
            modifier = Modifier.fillMaxSize(),
        )
        if (focused) {
            Text(
                text = stringResource(R.string.player_confirm_fullscreen),
                color = Color.White,
                fontSize = 12.sp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

/** 自定义细进度条：白色 2dp 轨道 + 白色圆点，不依赖 Material Slider。 */
/** 进度条下方的紧凑菜单项：自适应宽度，保证手机可点按。 */
/** 纯图标按钮：无边框、无底色，仅焦点态显示极淡白色。 */
/** 文本按钮：扁平、无边框，选中态才用白色底。 */
/** 当前时间（毫秒），默认每秒刷新；用于直播节目进度条。 */
@Composable
private fun rememberNowMs(intervalMs: Long = 1_000L): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(intervalMs) {
        while (true) {
            delay(intervalMs)
            now = System.currentTimeMillis()
        }
    }
    return now
}

/** 时钟文本，默认 HH:mm，每秒刷新；控制栏隐藏时 composable 被移除，自动停止。 */
@Composable
private fun rememberClockText(pattern: String = "HH:mm"): String {
    val formatter = remember(pattern) { SimpleDateFormat(pattern, Locale.getDefault()) }
    var text by remember(pattern) { mutableStateOf(formatter.format(Date())) }
    LaunchedEffect(pattern) {
        while (true) {
            delay(1_000)
            text = formatter.format(Date())
        }
    }
    return text
}

/** 缓冲时的实时下载速度：KB/s，超过 1024 KB/s 显示 MB/s。 */
@Composable
private fun TrafficText() {
    var text by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        var lastBytes = TrafficStats.getUidRxBytes(Process.myUid())
        while (true) {
            delay(1_000)
            val current = TrafficStats.getUidRxBytes(Process.myUid())
            if (current == TrafficStats.UNSUPPORTED.toLong() || current < 0L ||
                lastBytes == TrafficStats.UNSUPPORTED.toLong() || lastBytes < 0L
            ) {
                text = ""
                continue
            }
            val kb = ((current - lastBytes).coerceAtLeast(0L)) / 1024f
            lastBytes = current
            text = if (kb < 1024f) "${kb.toInt()} KB/s" else "%.1f MB/s".format(kb / 1024f)
        }
    }
    if (text.isNotBlank()) {
        Text(text = text, color = InkDim, fontSize = 22.sp, maxLines = 1)
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
