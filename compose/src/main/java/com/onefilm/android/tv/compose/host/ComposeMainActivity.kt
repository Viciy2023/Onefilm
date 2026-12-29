package com.onefilm.android.tv.compose.host

import android.app.PictureInPictureParams
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.AttributeSet
import android.util.Rational
import android.view.KeyEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.onefilm.android.tv.compose.R
import com.onefilm.android.tv.compose.bridge.ComposeDependencies
import com.onefilm.android.tv.compose.bridge.ExternalPlaybackRequest
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.onefilm.android.tv.compose.navigation.TvHeaderFocusState
import com.onefilm.android.tv.compose.design.OneFilmTheme
import com.onefilm.android.tv.compose.design.component.TvFocusScrolling
import com.onefilm.android.tv.compose.design.PosterStyleController
import com.onefilm.android.tv.compose.design.ThemeController
import com.onefilm.android.tv.compose.bridge.MediaCard
import com.onefilm.android.tv.compose.feature.category.CategoryRoute
import com.onefilm.android.tv.compose.feature.detail.DetailRoute
import com.onefilm.android.tv.compose.feature.library.LibraryRoute
import com.onefilm.android.tv.compose.feature.player.PlaybackEpisode
import com.onefilm.android.tv.compose.feature.player.PlaybackSession
import com.onefilm.android.tv.compose.feature.player.PlayerRoute
import com.onefilm.android.tv.compose.feature.player.TvPlayerKeyState
import com.onefilm.android.tv.compose.feature.player.TvAdFilterTip
import com.onefilm.android.tv.compose.feature.search.SearchRoute
import com.onefilm.android.tv.compose.feature.search.SearchSession
import com.onefilm.android.tv.compose.feature.source.SourceRoute
import com.onefilm.android.tv.compose.feature.source.ResolveRoute
import com.onefilm.android.tv.compose.feature.home.HomeScreen
import com.onefilm.android.tv.compose.feature.home.HomeUiState
import com.onefilm.android.tv.compose.feature.home.HomeViewModel
import com.onefilm.android.tv.compose.feature.home.TvHomeSitePickerDialog
import com.onefilm.android.tv.compose.bridge.WebConfigStore
import com.onefilm.android.tv.compose.navigation.AdaptiveNavigation
import com.onefilm.android.tv.compose.navigation.TvBrandState
import com.onefilm.android.tv.compose.navigation.TvHeader
import com.onefilm.android.tv.compose.navigation.TvHeaderVariant
import com.onefilm.android.tv.compose.navigation.TvDrawer
import com.onefilm.android.tv.compose.navigation.TvTopBar
import com.onefilm.android.tv.compose.navigation.TvSidebar
import com.onefilm.android.tv.compose.navigation.SidebarEntry
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.ui.focus.FocusRequester
import com.onefilm.android.tv.compose.feature.category.CategoryCache
import com.onefilm.android.tv.compose.feature.category.CategoryFilterController
import com.onefilm.android.tv.compose.feature.category.CategoryPreloader

import com.onefilm.android.tv.compose.feature.settings.SettingsScreen
import com.onefilm.android.tv.compose.navigation.OneFilmNavHost
import com.onefilm.android.tv.compose.navigation.Routes
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel
import androidx.compose.ui.res.stringResource

/** 主页菜单键：由 Compose 内容注册，Activity 负责分发（对齐欧歌的 MENU 键行为）。 */
private object TvHomeKeyState {
    @Volatile
    var onMenu: (() -> Boolean)? = null
}

class ComposeMainActivity : ComponentActivity() {
    /** 从设置页「打开网盘」进来时要展开的空间 id；-1 表示空间列表。 */
    private var pendingNetdiskDrive: Int = -1

    @Volatile
    private var playerRouteActive = false
    private val pendingSearchQuery = mutableStateOf<String?>(null)
    /** 「打开网盘」请求（Compose 状态）：onNewIntent 收到后要能触发重组并导航。 */
    private val netdiskRequest = mutableStateOf<Int?>(null)
    private val netdiskRequestTick = mutableIntStateOf(0)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        com.onefilm.android.tv.compose.bridge.ComposeDependencies.tvosAddressReadOnly =
            intent?.getBooleanExtra("tvosAddressRO", false) == true
        pendingNetdiskDrive = intent?.getIntExtra("netdiskDrive", -1) ?: -1
        netdiskRequest.value = pendingNetdiskDrive.takeIf { it >= 0 }
        // 设置页「打开网盘」：宿主负责导航到网盘页并直接展开该空间。
        com.onefilm.android.tv.compose.bridge.ComposeDependencies.openNetdisk = { id ->
            // 单实例导航：只更新 Compose 状态，由 setContent 内 navController 导航，不再 startActivity 叠栈
            netdiskRequest.value = id
            netdiskRequestTick.value++
        }
        handleExternalIntent(intent)
    }

    private val netdiskUiScope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main,
    )

    private fun launchNetdiskResume(cardId: String, onDone: (Boolean) -> Unit) {
        netdiskUiScope.launch {
            val ok = runCatching {
                com.onefilm.android.tv.compose.bridge.NetdiskPlaybackSupport.resumeFromHistory(this@ComposeMainActivity, cardId)
            }.getOrDefault(false)
            onDone(ok)
        }
    }

    private fun launchNetdiskQueue(
        entry: com.onefilm.android.tv.compose.bridge.NetdiskEntry,
        siblings: List<com.onefilm.android.tv.compose.bridge.NetdiskEntry>,
        drive: com.onefilm.android.tv.compose.bridge.NetdiskDrive?,
        onDone: (Boolean) -> Unit,
    ) {
        netdiskUiScope.launch {
            val ok = runCatching {
                com.onefilm.android.tv.compose.bridge.NetdiskPlaybackSupport.playEntryInFolder(
                    context = this@ComposeMainActivity,
                    clickedPlayback = com.onefilm.android.tv.compose.bridge.NetdiskPlayback(entry.path),
                    clicked = entry,
                    currentDrive = drive,
                    allEntries = siblings,
                )
            }.getOrDefault(false)
            onDone(ok)
        }
    }

    private fun handleExternalIntent(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_SEARCH -> {
                intent.getStringExtra(SearchManager.QUERY)
                    ?.takeIf { it.isNotBlank() }
                    ?.let { pendingSearchQuery.value = it }
            }
            Intent.ACTION_SEND, Intent.ACTION_VIEW -> {
                ComposeDependencies.externalIntentHandler.handle(this, intent)
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // 遥控器菜单键：在主页时打开「选择首页数据源」面板（对齐欧歌的使用习惯），长按连发只触发一次。
        if (event.action == KeyEvent.ACTION_DOWN && event.keyCode == KeyEvent.KEYCODE_MENU && event.repeatCount == 0) {
            if (TvHomeKeyState.onMenu?.invoke() == true) return true
        }
        // 控件隐藏时焦点不在任何播放按钮上，Compose 的 onPreviewKeyEvent
        // 收不到按键；这里在全屏播放路由直接处理确认/左右键。
        if (event.action == KeyEvent.ACTION_DOWN && TvPlayerKeyState.fullscreenActive) {
            // 任何按键都算用户操作，用于重置控制栏的 10 秒自动隐藏计时。
            TvPlayerKeyState.onUserInteraction?.invoke()
            if (event.keyCode == KeyEvent.KEYCODE_BACK && TvPlayerKeyState.controlsVisible) {
                // 返回键分层：先关弹窗，再收控制栏，最后才退出全屏。
                if (TvPlayerKeyState.closeOverlay?.invoke() == true) return true
                TvPlayerKeyState.hideControls?.invoke()
                return true
            }
            if (!TvPlayerKeyState.controlsVisible) {
                when (event.keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        // 控制栏隐藏时左右键只负责快进/快退，不唤出控制栏；
                        // 位置反馈由播放器的短提示给出。
                        TvPlayerKeyState.seekBy?.invoke(-5_000L)
                        return true
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        TvPlayerKeyState.seekBy?.invoke(5_000L)
                        return true
                    }
                    KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                        // 控件隐藏时上下键唤出控制栏（过滤长按连发），焦点直接落到菜单行第一项。
                        if (event.repeatCount == 0) TvPlayerKeyState.requestControlsToMenu?.invoke()
                        return true
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                        if (event.repeatCount == 0) {
                            if (PlaybackSession.error != null) PlaybackSession.retry() else PlaybackSession.toggle()
                            TvPlayerKeyState.requestControls?.invoke()
                        }
                        return true
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        enterPipIfPossible()
    }

    override fun onDestroy() {
        netdiskUiScope.cancel()
        super.onDestroy()
    }

    private fun enterPipIfPossible() {
        if (!playerRouteActive) return
        // isInPictureInPictureMode 是 API 24；5.x 上没有这个方法，必须按版本判断
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode) return
        val bgMode = ComposeDependencies.settingsDataSource.backgroundMode()
        when {
            // 关：暂停播放，留在后台但不继续出声
            bgMode == 0 -> {
                PlaybackSession.pause()
                return
            }
            // 后台（1），或 <26 不支持 PiP 的系统把默认 mode=2 显式按后台继续播放处理
            bgMode == 1 || Build.VERSION.SDK_INT < Build.VERSION_CODES.O -> return
        }
        runCatching {
            enterPictureInPictureMode(
                PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build(),
            )
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(com.github.catvod.utils.LocaleManager.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.onefilm.android.tv.compose.design.tvos.TvosOpacity.init(this)
        com.onefilm.android.tv.compose.bridge.LanguageBridge.current =
            { com.github.catvod.utils.LocaleManager.get() }
        com.onefilm.android.tv.compose.bridge.LanguageBridge.labelOf =
            { com.github.catvod.utils.LocaleManager.label(it) }
        com.onefilm.android.tv.compose.bridge.LanguageBridge.tags =
            { com.github.catvod.utils.LocaleManager.TAGS.toList() }
        com.onefilm.android.tv.compose.bridge.LanguageBridge.apply = { tag ->
            com.github.catvod.utils.LocaleManager.set(tag)
            com.onefilm.android.tv.compose.bridge.HomeFeedCache.feed = null
            recreate()
        }
        com.onefilm.android.tv.compose.bridge.ComposeDependencies.tvosAddressReadOnly =
            intent?.getBooleanExtra("tvosAddressRO", false) == true
        pendingNetdiskDrive = intent?.getIntExtra("netdiskDrive", -1) ?: -1
        netdiskRequest.value = pendingNetdiskDrive.takeIf { it >= 0 }
        // 设置页「打开网盘」：宿主负责导航到网盘页并直接展开该空间。
        com.onefilm.android.tv.compose.bridge.ComposeDependencies.openNetdisk = { id ->
            // 单实例导航：只更新 Compose 状态，由 setContent 内 navController 导航，不再 startActivity 叠栈
            netdiskRequest.value = id
            netdiskRequestTick.value++
        }
        handleExternalIntent(intent)
        // TV/LITE 只会启动本 Activity，方向由清单固定为 sensorLandscape；
        // 手机端走 MobileComposeActivity（清单 portrait），这里不再做设备类型/方向判断。
        val isTv = !packageName.endsWith(".mobile")
        val dataSource = ComposeDependencies.homeDataSource
        val detailDataSource = ComposeDependencies.detailDataSource
        val categoryDataSource = ComposeDependencies.categoryDataSource
        val searchDataSource = ComposeDependencies.searchDataSource
        val searchMetaDataSource = ComposeDependencies.searchMetaDataSource
        val libraryDataSource = ComposeDependencies.libraryDataSource
        val favoriteStore = ComposeDependencies.favoriteStore
        val sourceDataSource = ComposeDependencies.sourceDataSource

        // 先按主题模式定好窗口底色，避免 Compose 首帧前出现深色底闪一下
        val initialSettings = runCatching { ComposeDependencies.settingsDataSource.load() }.getOrNull()
        val themeMode = initialSettings?.themeMode ?: 0
        ThemeController.apply(themeMode)
        PosterStyleController.apply(initialSettings?.posterStyle ?: 0)
        val systemDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val darkWindow = when (themeMode) {
            0 -> false
            1 -> true
            else -> systemDark
        }
        window.setBackgroundDrawable(
            android.graphics.drawable.ColorDrawable(
                // 窗口底色与 OneFilmTheme 暗黑/简约的画布色一致（预览外壳 #0E0E10）。
                if (darkWindow) 0xFF0E0E10.toInt() else 0xFFF2F2F7.toInt(),
            ),
        )

        setContent {
            // S2 组件验证入口：仅显式 extra 触发；next 分支调试用，S11 发版前删除。
            val netdiskTarget = netdiskRequest.value
            val showTvosGallery = intent?.getBooleanExtra("tvosGallery", false) == true
            if (showTvosGallery) {
                com.onefilm.android.tv.compose.design.tvos.TvosGalleryScreen()
                return@setContent
            }
            // S4 设置面板骨架：--ez tvosSettings true
            if (intent?.getBooleanExtra("tvosSettings", false) == true && netdiskTarget == null) {
                com.onefilm.android.tv.compose.feature.settings.TvosSettingsScreen()
                return@setContent
            }
            // S2.1 交互面板验证：--es tvosDialog exit|live|liveStart
            val tvosDialog = intent?.getStringExtra("tvosDialog")
            if (tvosDialog != null) {
                // 调试入口必须有状态：回调留空时按中心键没有任何可见结果，无法验证点击。
                var tvosDialogOpen by remember { mutableStateOf(true) }
                com.onefilm.android.tv.compose.design.tvos.TvosTheme(true) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(com.onefilm.android.tv.compose.design.tvos.TvosDarkPalette.canvas),
                    ) {
                        if (!tvosDialogOpen) {
                            androidx.compose.material3.Text(
                                text = "弹窗已关闭（D-pad 中心键生效）",
                                color = androidx.compose.ui.graphics.Color.White,
                                modifier = Modifier.padding(80.dp),
                            )
                        } else when (tvosDialog) {
                            "live" -> com.onefilm.android.tv.compose.design.tvos.TvosLiveBackDialog(
                                startupLive = false,
                                onExitApp = { tvosDialogOpen = false },
                                onBackToVod = { tvosDialogOpen = false },
                                onCancel = { tvosDialogOpen = false },
                            )
                            "liveStart" -> com.onefilm.android.tv.compose.design.tvos.TvosLiveBackDialog(
                                startupLive = true,
                                onExitApp = { tvosDialogOpen = false },
                                onBackToVod = { tvosDialogOpen = false },
                                onCancel = { tvosDialogOpen = false },
                            )
                            "error" -> com.onefilm.android.tv.compose.design.tvos.TvosLiveErrorDialog(
                                message = "未配置直播接口",
                                onBackToVod = { tvosDialogOpen = false },
                                onCancel = { tvosDialogOpen = false },
                            )
                            else -> com.onefilm.android.tv.compose.design.tvos.TvosExitDialog(
                                onConfirm = { tvosDialogOpen = false },
                                onDismiss = { tvosDialogOpen = false },
                            )
                        }
                    }
                }
                return@setContent
            }
            PlaybackSession.historyStore = ComposeDependencies.playbackHistoryStore
            OneFilmTheme(
                darkTheme = when (ThemeController.mode) {
                    0 -> false
                    1 -> true
                    else -> androidx.compose.foundation.isSystemInDarkTheme()
                },
            ) {
                val navController = rememberNavController()
        LaunchedEffect(netdiskTarget, netdiskRequestTick.intValue) {
            if (netdiskTarget != null || netdiskRequestTick.intValue > 0) {
                navController.navigate(com.onefilm.android.tv.compose.navigation.Routes.NETDISK) {
                    launchSingleTop = true
                }
            }
        }
                val pendingSearch = pendingSearchQuery.value
                LaunchedEffect(pendingSearch) {
                    if (!pendingSearch.isNullOrBlank()) {
                        navController.navigate(Routes.search(pendingSearch)) { launchSingleTop = true }
                        pendingSearchQuery.value = null
                    }
                }
                // 播放器 AI 面板「识别模型」跳设置 AI 分类（索引 2）
                androidx.compose.runtime.DisposableEffect(Unit) {
                    com.onefilm.android.tv.compose.bridge.ComposeDependencies.aiSettingsOpener = {
                        com.onefilm.android.tv.compose.bridge.ComposeDependencies.pendingSettingsCategory.value = 2
                        navController.navigate(Routes.SETTINGS) { launchSingleTop = true }
                    }
                    onDispose { com.onefilm.android.tv.compose.bridge.ComposeDependencies.aiSettingsOpener = null }
                }
                // 网页远程搜索：由主壳常驻消费并跳到 TV 搜索路由（离开搜索页也能收到）
                val bridgeSearchQuery = com.onefilm.android.tv.compose.bridge.ServerEventBridge.pendingSearchQuery
                LaunchedEffect(bridgeSearchQuery) {
                    if (!bridgeSearchQuery.isNullOrBlank()) {
                        val q = bridgeSearchQuery
                        com.onefilm.android.tv.compose.bridge.ServerEventBridge.consumePendingSearch()
                        navController.navigate(Routes.search(q)) { launchSingleTop = true }
                    }
                }
                val pendingExternalPlay = ExternalPlaybackRequest.pending
                LaunchedEffect(pendingExternalPlay) {
                    if (pendingExternalPlay != null) {
                        val request = pendingExternalPlay
                        ExternalPlaybackRequest.pending = null
                        val url = request.url
                        if (request.expand) {
                            // 磁力 / 电驴 / 迅雷 / .torrent 种子：走 push_agent 详情把种子展开成剧集列表再逐集解析（R2D-008）
                            netdiskUiScope.launch {
                                val realSource = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    if (url.startsWith("content://")) {
                                        runCatching {
                                            val cacheFile = java.io.File(this@ComposeMainActivity.cacheDir, "ext_seed_${url.hashCode()}.torrent")
                                            this@ComposeMainActivity.contentResolver.openInputStream(android.net.Uri.parse(url))?.use { input ->
                                                cacheFile.outputStream().use { out -> input.copyTo(out) }
                                            }
                                            if (cacheFile.exists() && cacheFile.length() > 0L) cacheFile.absolutePath else url
                                        }.getOrDefault(url)
                                    } else url
                                }
                                val detail = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    runCatching { detailDataSource.load("push_agent", realSource) }.getOrNull()
                                }
                                val flag = detail?.flags?.firstOrNull { it.episodes.isNotEmpty() } ?: detail?.flags?.firstOrNull()
                                if (detail != null && flag != null && flag.episodes.isNotEmpty()) {
                                    PlaybackSession.setQueue(
                                        key = "push_agent", id = url, vodTitle = detail.title.ifBlank { url }, vodPoster = null,
                                        flag = flag.name,
                                        episodes = flag.episodes.map { PlaybackEpisode(it.name.ifBlank { "播放" }, it.url) },
                                        index = 0,
                                    )
                                    PlaybackSession.setAlternatives(
                                        detail.flags.filter { it.episodes.isNotEmpty() }.map { f ->
                                            f.name to f.episodes.map { PlaybackEpisode(it.name.ifBlank { "播放" }, it.url) }
                                        },
                                    )
                                    PlaybackSession.playEpisode(this@ComposeMainActivity, 0, ComposeDependencies.playbackResolver)
                                } else {
                                    PlaybackSession.setQueue(
                                        key = "push_agent", id = url, vodTitle = url, vodPoster = null, flag = "push",
                                        episodes = listOf(PlaybackEpisode("外部播放", realSource)), index = 0,
                                    )
                                    PlaybackSession.playEpisode(this@ComposeMainActivity, 0, ComposeDependencies.playbackResolver)
                                }
                            }
                            navController.navigate(Routes.PLAYER) { launchSingleTop = true }
                            return@LaunchedEffect
                        }
                        PlaybackSession.setQueue(
                            key = "push_agent",
                            id = url,
                            vodTitle = url,
                            vodPoster = null,
                            flag = "push",
                            episodes = listOf(PlaybackEpisode("外部播放", url)),
                            index = 0,
                        )
                        // 本地文件直接播；网络地址走解析流程（站点解析 + 网页解析引擎）
                        if (request.direct) {
                            PlaybackSession.play(this@ComposeMainActivity, url)
                        } else {
                            PlaybackSession.playEpisode(
                                this@ComposeMainActivity,
                                0,
                                ComposeDependencies.playbackResolver,
                            )
                        }
                        navController.navigate(Routes.PLAYER) { launchSingleTop = true }
                    }
                }
                var searchFocusToken by remember { mutableIntStateOf(0) }
                var homeCategoryFocusToken by remember { mutableIntStateOf(0) }
                var drawerOpen by remember { mutableStateOf(false) }
                // 抽屉 10 秒无操作自动收起；切页也会收起（见下方 LaunchedEffect）。
                var drawerActivity by remember { mutableIntStateOf(0) }
                var menuFocusToken by remember { mutableIntStateOf(0) }
                val drawerFirstFocus = remember { FocusRequester() }
                LaunchedEffect(drawerOpen) {
                    if (drawerOpen) {
                        delay(80)
                        runCatching { drawerFirstFocus.requestFocus() }
                    }
                }
                // 10 秒内没有按键操作就自动收起抽屉；任何按键都会重置计时。
                LaunchedEffect(drawerOpen, drawerActivity) {
                    if (drawerOpen) {
                        delay(10_000)
                        drawerOpen = false
                        menuFocusToken++
                    }
                }
                var searchResultVisible by remember { mutableStateOf(false) }
                val prefetchScope = rememberCoroutineScope()
                // 启动后延迟预热设置页数据（读盘 + 站点解析 + 1024px 二维码），
                // 打开设置时直接命中缓存，不再现场等约 2 秒。
                LaunchedEffect(Unit) {
                    delay(1500)
                    com.onefilm.android.tv.compose.feature.settings.TvosSettingsCache.warmUp(prefetchScope)
                }
                val emptyActionFocus = remember { FocusRequester() }
                val backStackEntry by navController.currentBackStackEntryAsState()
                val route = backStackEntry?.destination?.route
                // 操作了其它页面（路由变化）时同样收起抽屉。
                LaunchedEffect(route) { if (drawerOpen) { drawerOpen = false; menuFocusToken++ } }
                val categoryArgs = backStackEntry?.arguments
                val selectedCategoryKey = categoryArgs?.getString("key")
                val selectedCategoryId = categoryArgs?.getString("tid")
                LaunchedEffect(route) {
                    TvHeaderFocusState.homeRoute = route?.startsWith(Routes.HOME) == true
                    if (TvHeaderFocusState.homeRoute) TvHeaderFocusState.navFocusedOnce = false
                    // 顶部导航只存在于首页/分类页；离开这些页面时清掉“主页按钮”
                    // 焦点标记，避免详情/播放页按返回误弹退出。
                    if (route?.startsWith(Routes.HOME) != true &&
                        route?.startsWith("category") != true
                    ) {
                        TvHeaderFocusState.homeCategoryFocused = false
                    }
                    if (route?.startsWith("search") == true) searchFocusToken++
                    playerRouteActive = route?.startsWith("player") == true
                    val keepPlaying = route?.startsWith("detail") == true ||
                        route?.startsWith("player") == true
                    if (!keepPlaying) PlaybackSession.release()
                    val keepSearching = route?.startsWith("search") == true ||
                        route?.startsWith("detail") == true ||
                        route?.startsWith("sources") == true ||
                        route?.startsWith("resolve") == true ||
                        route?.startsWith("player") == true
                    if (!keepSearching) SearchSession.cancel()
                }
                val homeViewModel: HomeViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer { HomeViewModel(dataSource) }
                    },
                )
                val homeState by homeViewModel.state.collectAsState()
                val brandFeed = (homeState as? HomeUiState.Content)?.feed
                LaunchedEffect(brandFeed?.notice, brandFeed?.siteName) {
                    TvBrandState.notice = brandFeed?.notice.orEmpty()
                    TvBrandState.siteName = brandFeed?.siteName.orEmpty()
                }
                // 配置中心这类站点：首页只返回分类、没有影片，进入站点后自动打开第一个分类（对齐欧歌）
                var autoCategoryKey by remember { mutableStateOf<String?>(null) }
                val autoFeed = (homeState as? HomeUiState.Content)?.feed
                // 配置中心这类「纯设置型」站点：条目不是影片，点了应直接进详情/动作页，而不是按标题去搜索
                // 首页可能已经用「推荐源」兜底填了影片，所以判定以接口给的标记为准
                val settingsStyleSite = autoFeed?.settingsStyleSite ?: (autoFeed != null &&
                    autoFeed.sections.none { it.items.isNotEmpty() } &&
                    autoFeed.categories.isNotEmpty())
                // 分类来自接口自己的主页源 → 分类里的影片卡走搜索结果；来自用户挑选的站点 → 详情
                val categoryToSearch = autoFeed?.categoryToSearch ?: false
                LaunchedEffect(autoFeed?.categories, route) {
                    val feed = autoFeed ?: return@LaunchedEffect
                    if (route != Routes.HOME) return@LaunchedEffect
                    // 首页已经有推荐内容（含推荐源兜底）就留在首页；完全没有内容才自动进第一个分类
                    if (feed.sections.any { it.items.isNotEmpty() }) return@LaunchedEffect
                    val first = feed.categories.firstOrNull() ?: return@LaunchedEffect
                    val key = first.key + ":" + first.id
                    if (autoCategoryKey == key) return@LaunchedEffect
                    autoCategoryKey = key
                    navController.navigate(Routes.category(first.key, first.id, first.name)) {
                        popUpTo(Routes.HOME) { inclusive = false }
                        launchSingleTop = true
                    }
                }

                var showHomeSitePicker by remember { mutableStateOf(false) }
                // 配置中心动作统一走 AppDialog 弹窗层（注册二维码 / 扫码登录 / Cookie 输入 / 清除）
                var panLogin by remember { mutableStateOf<Triple<String, String, String>?>(null) }
                var panCookie by remember { mutableStateOf<Triple<String, String, String>?>(null) }
                var panRegister by remember { mutableStateOf<Triple<String, String, String>?>(null) }
                var panConfirm by remember {
                    mutableStateOf<com.onefilm.android.tv.compose.bridge.PanConfirmState?>(null)
                }
                // 综合设置项（排序 / 弹幕 / DNS / 日志等）也走同一套弹窗
                var panSetting by remember {
                    mutableStateOf<Triple<String, String, com.onefilm.android.tv.compose.bridge.PanSetting>?>(null)
                }
                // 表单 / Emby / 网页版配置中心
                var panForm by remember {
                    mutableStateOf<Pair<String, com.onefilm.android.tv.compose.bridge.PanFormSpec>?>(null)
                }
                var panEmby by remember { mutableStateOf<Triple<String, String, String>?>(null) }
                // 网页版配置中心：扫码打开（与欧歌一致），不再直接跳网页
                var panLink by remember { mutableStateOf<String?>(null) }
                // 遥控器菜单键：呼出/收起左侧抽屉；首页数据源改由「主页」标签再次点击打开。
                TvHomeKeyState.onMenu = {
                    drawerOpen = !drawerOpen
                    true
                }
                var showExitDialog by remember { mutableStateOf(false) }
                var showStorageIntro by remember {
                    mutableStateOf(ComposeDependencies.settingsDataSource.shouldShowStorageIntro())
                }
                var storageGrantRequested by remember { mutableStateOf(false) }
                if (storageGrantRequested) {
                    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
                    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
                        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME && Build.VERSION.SDK_INT >= 30) {
                                if (android.os.Environment.isExternalStorageManager()) {
                                    ComposeDependencies.settingsDataSource.markStorageIntroDone()
                                    storageGrantRequested = false
                                }
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                    }
                }

                var updateInfo by remember { mutableStateOf<com.onefilm.android.tv.compose.bridge.UpdateInfo?>(null) }
                var updateProgress by remember { mutableIntStateOf(-1) }
                var updateError by remember { mutableStateOf<String?>(null) }
                var updateInstallReady by remember { mutableStateOf(false) }

                DisposableEffect(Unit) {
                    ComposeDependencies.manualUpdateResultHandler = { info ->
                        updateInstallReady = false
                        updateProgress = -1
                        updateError = null
                        if (info != null) {
                            updateInfo = info
                        } else {
                            // 手动检查无结果（已最新/网络失败/无可装包）时给出明确反馈，避免点击毫无反应
                            android.widget.Toast.makeText(
                                this@ComposeMainActivity,
                                "当前已是最新版本，或本次检查未获取到可安装更新",
                                android.widget.Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }
                    onDispose { ComposeDependencies.manualUpdateResultHandler = null }
                }

                LaunchedEffect(Unit) {
                    // 启动进入主界面后等待 60 秒再检查更新，避免打扰首屏播放。
                    delay(60_000L)
                    runCatching {
                        ComposeDependencies.updateDataSource.check { info -> updateInfo = info }
                    }
                }

                LaunchedEffect(Unit) { homeViewModel.retry() }

                if (showStorageIntro) {
                    val storagePermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
                    ) { granted ->
                        if (granted) ComposeDependencies.settingsDataSource.markStorageIntroDone()
                        showStorageIntro = false
                    }
                    com.onefilm.android.tv.compose.design.tvos.TvosStorageDialog(
                        onGrant = {
                            showStorageIntro = false
                            when {
                                Build.VERSION.SDK_INT < 23 -> ComposeDependencies.settingsDataSource.markStorageIntroDone()
                                Build.VERSION.SDK_INT >= 30 -> {
                                    // API 30+ 跳转所有文件访问设置页；返回（ON_RESUME）确认已授予后才写完成标记。
                                    storageGrantRequested = true
                                    runCatching {
                                        startActivity(
                                            Intent(
                                                android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                                android.net.Uri.parse("package:$packageName"),
                                            ),
                                        )
                                    }.onFailure {
                                        runCatching {
                                            startActivity(Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                                        }
                                    }
                                }
                                else -> {
                                    // API 23–28 走运行时存储权限请求（原先误跳 API 30 的 MANAGE intent 导致静默失败）。
                                    val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                                        this@ComposeMainActivity,
                                        android.Manifest.permission.READ_EXTERNAL_STORAGE,
                                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        ComposeDependencies.settingsDataSource.markStorageIntroDone()
                                    } else {
                                        storagePermissionLauncher.launch(android.Manifest.permission.READ_EXTERNAL_STORAGE)
                                    }
                                }
                            }
                        },
                        onDismiss = {
                            ComposeDependencies.settingsDataSource.markStorageIntroDone()
                            showStorageIntro = false
                        },
                    )
                }
                if (showExitDialog) {
                    BackHandler(enabled = true) { showExitDialog = false }
                    com.onefilm.android.tv.compose.design.tvos.TvosExitDialog(
                        onConfirm = {
                            // 先停掉播放器和前台播放服务，再关界面，避免退出后还在出声
                            PlaybackSession.release()
                            finish()
                        },
                        onDismiss = { showExitDialog = false },
                    )
                }
                updateInfo?.let { info ->
                    val canDismissUpdate = com.onefilm.android.tv.compose.bridge.UpdateDialogPolicy.canDismiss(
                        info.force, updateProgress >= 0, !updateError.isNullOrBlank(), updateInstallReady,
                    )
                    BackHandler(enabled = canDismissUpdate) {
                        // 强制版本因失败/安装器返回退出时不写 IgnoredVersion，避免下次自动检查永久跳过该强制版本
                        if (!info.force) ComposeDependencies.updateDataSource.ignore()
                        updateInfo = null
                        updateError = null
                        updateInstallReady = false
                    }
                    com.onefilm.android.tv.compose.design.tvos.TvosUpdateDialog(
                        version = info.version,
                        notes = info.notes,
                        progress = updateProgress,
                        error = updateError,
                        force = info.force,
                        installReady = updateInstallReady,
                        onConfirm = {
                            updateProgress = 0
                            updateError = null
                            updateInstallReady = false
                            ComposeDependencies.updateDataSource.download(
                                url = info.url,
                                onProgress = { updateProgress = it },
                                onSuccess = {
                                    // 已调起系统安装器：不强留也不谎报关闭，保留弹窗供取消安装后重试/手动关闭
                                    updateProgress = -1
                                    updateInstallReady = true
                                },
                                onError = { message ->
                                    updateProgress = -1
                                    updateError = message.ifBlank { getString(R.string.app_update_failed) }
                                },
                            )
                        },
                        onDismiss = {
                            if (canDismissUpdate) {
                                if (!info.force) ComposeDependencies.updateDataSource.ignore()
                                ComposeDependencies.updateDataSource.cancelDownload()
                                updateProgress = -1
                                updateError = null
                                updateInstallReady = false
                                updateInfo = null
                            }
                        },
                    )
                }
                Box(Modifier.fillMaxSize()) {
                TvFocusScrolling {
                AdaptiveNavigation(
                    isTv = isTv,
                    currentRoute = route,
                    showTabs = route?.startsWith("detail") != true && route?.startsWith("sources") != true &&
                        route?.startsWith("resolve") != true && route?.startsWith("player") != true && route?.startsWith("settings") != true,
                    transparentBackground = isTv,
                    wallpaper = if (isTv) {
                        { LegacyWallpaper() }
                    } else null,
                    onNavigate = { target ->
                        if (target == Routes.LIVE) {
                            ComposeDependencies.liveLauncher.open(this@ComposeMainActivity)
                        } else {
                            navController.navigate(target) {
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    },
                    tvHeader = {
                        val feed = (homeState as? HomeUiState.Content)?.feed
                        val showBrand = route?.startsWith("detail") != true &&
                            route?.startsWith("sources") != true &&
                            route?.startsWith("resolve") != true &&
                            route?.startsWith("player") != true
                        if (showBrand) {
                            TvTopBar(
                                currentRoute = route,
                                brand = "ONEFILM",
                                pageTitle = when {
                                    route?.startsWith(Routes.CONFIG) == true || route?.startsWith(Routes.LINES) == true -> stringResource(R.string.drawer_sources)
                                    route?.startsWith(Routes.SETTINGS) == true -> stringResource(R.string.nav_settings)
                                    route?.startsWith(Routes.HISTORY) == true -> stringResource(R.string.nav_history)
                                    route?.startsWith(Routes.LIBRARY) == true -> stringResource(R.string.nav_favorites)
                                    route?.startsWith(Routes.NETDISK) == true -> stringResource(R.string.nav_netdisk)
                                    route?.startsWith(Routes.LOCAL_FILES) == true -> stringResource(R.string.nav_local_files)
                                    // 与 PC 一致：SEARCH_QUERY（search?q={q}）为搜索结果页，SEARCH 才是搜索落地页。
                                    route == Routes.SEARCH_QUERY -> stringResource(R.string.search_results_title)
                                    route == Routes.SEARCH -> if (searchResultVisible) stringResource(R.string.search_results_title) else stringResource(R.string.nav_search)
                                    else -> null
                                },
                                categories = feed?.categories.orEmpty(),
                                selectedCategoryKey = selectedCategoryKey,
                                selectedCategoryId = selectedCategoryId,
                                onNavigate = { target ->
                                    navController.navigate(target) {
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                onLive = { ComposeDependencies.liveLauncher.open(this@ComposeMainActivity) },
                                onCategory = { category ->
                                    if (route?.startsWith("category") == true &&
                                        CategoryFilterController.matches(category.key, category.id)
                                    ) {
                                        CategoryFilterController.requestShow()
                                    } else {
                                        val all = (homeState as? HomeUiState.Content)?.feed?.categories.orEmpty()
                                        val index = all.indexOfFirst {
                                            it.key == category.key && it.id == category.id
                                        }
                                        if (index >= 0) {
                                            listOf(index - 1, index + 1).forEach { neighbor ->
                                                all.getOrNull(neighbor)?.let { item ->
                                                    prefetchScope.launch {
                                                        CategoryPreloader.prefetch(item.key, item.id, categoryDataSource)
                                                    }
                                                }
                                            }
                                        }
                                        navController.navigate(Routes.category(category.key, category.id, category.name)) {
                                            popUpTo(Routes.HOME) { inclusive = false }
                                            launchSingleTop = true
                                        }
                                    }
                                },
                                onHomeClick = { showHomeSitePicker = true },
                                hasCategoryFilters = { category ->
                                    val version = CategoryFilterController.filtersVersion
                                    version >= 0 && ComposeDependencies.categoryDataSource.hasFilters(category.key, category.id)
                                },
                                onHomeFocused = { home ->
                                    TvHeaderFocusState.homeCategoryFocused = home
                                },
                                focusHomeToken = homeCategoryFocusToken,
                                onMenu = { drawerOpen = true },
                                focusMenuToken = menuFocusToken,
                            )
                        }

                    },
                    drawerOpen = drawerOpen,
                    onDrawerClose = {
                        drawerOpen = false
                        menuFocusToken++
                    },
                    onMenuKey = { drawerOpen = !drawerOpen },
                    drawer = {
                        Box(
                            Modifier.onPreviewKeyEvent {
                                drawerActivity++
                                false
                            },
                        ) {
                            TvDrawer(
                                currentRoute = route,
                                sourcesOpen = route?.startsWith(Routes.CONFIG) == true || route?.startsWith(Routes.LINES) == true,
                                settingsOpen = route?.startsWith(Routes.SETTINGS) == true,
                                firstFocus = drawerFirstFocus,
                                onHistory = {
                                    drawerOpen = false
                                    navController.navigate(Routes.HISTORY) { launchSingleTop = true }
                                },
                                onFavorites = {
                                    drawerOpen = false
                                    navController.navigate(Routes.LIBRARY) { launchSingleTop = true }
                                },
                                onNetdisk = {
                                    drawerOpen = false
                                    navController.navigate(Routes.NETDISK) { launchSingleTop = true }
                                },
                                onSources = {
                                    drawerOpen = false
                                    navController.navigate(Routes.CONFIG) { launchSingleTop = true }
                                },
                                onSettings = {
                                    drawerOpen = false
                                    navController.navigate(Routes.SETTINGS) { launchSingleTop = true }
                                },
                                onLocalFiles = {
                                    drawerOpen = false
                                    navController.navigate(Routes.LOCAL_FILES) { launchSingleTop = true }
                                },
                            )
                        }
                    },
                ) {
                    OneFilmNavHost(
                        navController = navController,
                        homeContent = {
                            HomeScreen(
                                state = homeState,
                                isTv = isTv,
                                onRetry = homeViewModel::retry,
                                onOpenConfig = { navController.navigate(Routes.CONFIG) { launchSingleTop = true } },
                                firstActionFocus = emptyActionFocus,
                                onCardClick = { card ->
                                    // 只有备注里带网址的才是「打开网页」动作；其余按影片处理，
                                    // 否则配置站的影片卡会被误当成动作卡打开接口页面。
                                    val web = card.webUrl
                                    val target = web ?: WebConfigStore.pageUrl(card.key, null)
                                    when {
                                        !web.isNullOrBlank() -> prefetchScope.launch {
                                            ComposeDependencies.webPageLauncher?.open(
                                                web,
                                                null,
                                                compact = false,
                                            )
                                        }
                                        com.onefilm.android.tv.compose.bridge.PanProviders
                                            .isActionTitle(card.title) -> prefetchScope.launch {
                                            val page = target ?: return@launch
                                            ComposeDependencies.webPageLauncher?.open(
                                                page,
                                                card.title,
                                                compact = true,
                                            )
                                        }
                                        card.title.isNotBlank() -> navController.navigate(Routes.search(card.title))
                                    }
                                },
                                onCategoryClick = { category ->
                                    navController.navigate(
                                        Routes.category(category.key, category.id, category.name),
                                    )
                                },
                            )
                        },
                        searchContent = { initialQuery ->
                            SearchRoute(
                                focusToken = searchFocusToken,
                                dataSource = searchDataSource,
                                metaDataSource = searchMetaDataSource,
                                initialQuery = initialQuery,
                                onResultVisibilityChange = { searchResultVisible = it },
                                onCardClick = { card ->
                                    if (card.key.isNotBlank() && card.id.isNotBlank() &&
                                        !card.id.startsWith("msearch:")
                                    ) {
                                        navController.navigate(Routes.detail(card.key, card.id, card.title, card.posterUrl))
                                    } else if (card.title.isNotBlank()) {
                                        navController.navigate(Routes.sources(card.title))
                                    }
                                },
                            )
                        },
                        sourceContent = { title ->
                            SourceRoute(
                                title = title,
                                dataSource = sourceDataSource,
                                onBack = { navController.popBackStack() },
                                onSelect = { item ->
                                    if (item.key.isNotBlank() && item.id.isNotBlank()) {
                                        navController.navigate(
                                            Routes.detail(
                                                item.key,
                                                item.id,
                                                item.title,
                                                item.posterUrl,
                                            ),
                                        )
                                    }
                                },
                            )
                        },
                        resolveContent = { title ->
                            ResolveRoute(
                                title = title,
                                dataSource = sourceDataSource,
                                onResolved = { item ->
                                    navController.navigate(
                                        Routes.detail(item.key, item.id, item.title, item.posterUrl),
                                    ) {
                                        popUpTo(Routes.RESOLVE) { inclusive = true }
                                    }
                                },
                                onBack = { navController.popBackStack() },
                                onSearch = {
                                    navController.navigate(Routes.SEARCH) {
                                        popUpTo(Routes.RESOLVE) { inclusive = true }
                                    }
                                },
                            )
                        },
                        libraryContent = { initialTab ->
                            LibraryRoute(
                                dataSource = libraryDataSource,
                                initialTab = initialTab,
                                onCardClick = { card ->
                                    if (card.key == "_netdisk") {
                                        // 网盘历史绝不进普通详情接口：重解析新鲜地址、恢复进度并建立目录队列直接起播
                                        this@ComposeMainActivity.launchNetdiskResume(card.id) { ok ->
                                            if (ok) navController.navigate(Routes.PLAYER) { launchSingleTop = true }
                                        }
                                    } else if (card.key.isNotBlank() && card.id.isNotBlank()) {
                                        navController.navigate(Routes.detail(card.key, card.id, card.title, card.posterUrl))
                                    }
                                },
                            )
                        },
                        playerContent = { PlayerRoute(onBack = { navController.popBackStack() }) },
                        detailContent = { key, id, title, poster ->
                            DetailRoute(
                                key = key,
                                id = id,
                                previewTitle = title,
                                previewPoster = poster,
                                dataSource = detailDataSource,
                                favoriteStore = favoriteStore,
                        playbackResolver = ComposeDependencies.playbackResolver,
                        historyStore = ComposeDependencies.playbackHistoryStore,
                                onBack = { navController.popBackStack() },
                                onEnterFullscreen = { navController.navigate(Routes.PLAYER) },
                                searchDataSource = ComposeDependencies.searchDataSource,
                                onSwitchSite = { newKey, newId, newTitle, newPoster ->
                                    navController.navigate(Routes.detail(newKey, newId, newTitle, newPoster))
                                },
                            )
                        },
                        categoryContent = { key, tid, name ->
                            CategoryRoute(
                                key = key,
                                tid = tid,
                                title = name,
                                dataSource = categoryDataSource,
                                onBack = { navController.popBackStack() },
                                onCardClick = { card ->
                                    val web = card.webUrl
                                    val target = web ?: WebConfigStore.pageUrl(card.key, tid)
                                    // 兜底：没有原生弹窗可用的动作，才打开接口页面本身
                                    fun openPage() {
                                        if (target.isNullOrBlank()) return
                                        prefetchScope.launch {
                                            ComposeDependencies.webPageLauncher?.open(
                                                target,
                                                if (card.webUrl != null) null else card.title,
                                                compact = card.webUrl == null,
                                            )
                                        }
                                    }
                                    when {
                                        card.title.contains("注册") ->
                                            panRegister = Triple(card.key, tid, card.title)
                                        card.title.contains("扫码") ->
                                            panLogin = Triple(card.key, tid, card.title)
                                        card.title.contains("清除") -> {
                                            val confirm = panClearConfirm(card.key, tid, card.title)
                                            if (confirm != null) panConfirm = confirm else openPage()
                                        }
                                        isPanManualTitle(card.title) ->
                                            panCookie = Triple(card.key, tid, card.title)
                                        card.title.contains("Emby", ignoreCase = true) ->
                                            panEmby = Triple(card.key, tid, card.title)
                                        (card.title.contains("刷新登录") || card.title.contains("重建设备")) -> {
                                            val action = if (card.title.contains("重建设备")) {
                                                "resetPan139Device"
                                            } else {
                                                "refreshPan139"
                                            }
                                            panConfirm = com.onefilm.android.tv.compose.bridge.PanConfirmState(
                                                siteKey = card.key,
                                                title = card.title,
                                                message = "确定执行该操作吗？结果会写回接口配置。",
                                                action = action,
                                            )
                                        }
                                        com.onefilm.android.tv.compose.bridge.PanForms
                                            .resolve(tid, card.title) != null -> {
                                            val spec = com.onefilm.android.tv.compose.bridge.PanForms
                                                .resolve(tid, card.title)!!
                                            panForm = card.key to spec
                                        }
                                        card.title.contains("网页版配置中心") ->
                                            // 接口没给地址时，退回 App 自带的调试网页（同端口，tab=4）
                                            panLink = card.webUrl
                                                ?: WebConfigStore.get(card.key)
                                                ?: ComposeDependencies.settingsDataSource
                                                    .configPushUrl()
                                                    .ifBlank { null }
                                        com.onefilm.android.tv.compose.bridge.PanProviders
                                            .isActionTitle(card.title) -> {
                                            val setting = com.onefilm.android.tv.compose.bridge.PanSettings.resolve(card.title)
                                            if (setting != null) {
                                                panSetting = Triple(card.key, card.title, setting)
                                            } else {
                                                openPage()
                                            }
                                        }
                                        !web.isNullOrBlank() -> openPage()
                                        // 接口自己的分类页 → 搜索结果；用户挑选的站点分类页 → 详情
                                        categoryToSearch && card.id.isNotBlank() ->
                                            navController.navigate(Routes.search(card.title))
                                        card.id.isNotBlank() ->
                                            navController.navigate(
                                                Routes.detail(card.key, card.id, card.title, card.posterUrl),
                                            )
                                        card.title.isNotBlank() -> navController.navigate(Routes.search(card.title))
                                    }
                                },
                            )
                        },
                        netdiskContent = {
                            com.onefilm.android.tv.compose.feature.netdisk.NetdiskScreen(
                                dataSource = ComposeDependencies.netdiskDataSource,
                                initialDriveId = netdiskTarget,
                                onBackToHome = {
                                    if (!navController.popBackStack(Routes.HOME, false)) {
                                        navController.navigate(Routes.HOME) {
                                            popUpTo(navController.graph.startDestinationId) { inclusive = false }
                                            launchSingleTop = true
                                        }
                                    }
                                },
                                onPlayQueue = { playback, entry, siblings, drive ->
                                    // 目录视频多集队列：元素存原始 entry.path，由 _netdisk resolver 实时重解析
                                    this@ComposeMainActivity.launchNetdiskQueue(entry, siblings, drive) { ok ->
                                        if (ok) navController.navigate(Routes.PLAYER) { launchSingleTop = true }
                                    }
                                },
                            ) { playback, entry ->
                                val name = entry.name.ifBlank { getString(R.string.netdisk_video_name) }
                                PlaybackSession.setQueue(
                                    key = "_netdisk",
                                    id = entry.path,
                                    vodTitle = name,
                                    vodPoster = null,
                                    flag = "netdisk",
                                    episodes = listOf(PlaybackEpisode(name, playback.url)),
                                    index = 0,
                                )
                                PlaybackSession.play(
                                    this@ComposeMainActivity,
                                    playback.url,
                                    headers = playback.headers,
                                )
                                navController.navigate(Routes.PLAYER)
                            }
                        },
                        onConfigChanged = {
                            CategoryCache.clear()
                            com.onefilm.android.tv.compose.bridge.HomeFeedCache.feed = null
                            com.onefilm.android.tv.compose.bridge.DetailCache.clear()
                            homeViewModel.retry()
                        },
                    )
                }
                }
                panRegister?.let { (siteKey, categoryId, panTitle) ->
                    com.onefilm.android.tv.compose.design.component.PanRegisterDialog(
                        siteKey = siteKey,
                        categoryId = categoryId,
                        title = panTitle,
                    ) { panRegister = null }
                }
                panLogin?.let { (siteKey, categoryId, panTitle) ->
                    com.onefilm.android.tv.compose.design.component.PanLoginDialog(
                        siteKey = siteKey,
                        categoryId = categoryId,
                        title = panTitle,
                    ) {
                        panLogin = null
                        CategoryCache.clear()
                        homeViewModel.retry()
                    }
                }
                panCookie?.let { (siteKey, categoryId, panTitle) ->
                    com.onefilm.android.tv.compose.design.component.PanCookieDialog(
                        siteKey = siteKey,
                        categoryId = categoryId,
                        title = panTitle,
                        onClose = { panCookie = null },
                        onSaved = {
                            CategoryCache.clear()
                            homeViewModel.retry()
                        },
                    )
                }
                panConfirm?.let { state ->
                    com.onefilm.android.tv.compose.design.component.PanConfirmDialog(state) {
                        panConfirm = null
                        CategoryCache.clear()
                        homeViewModel.retry()
                    }
                }
                panSetting?.let { (siteKey, panTitle, setting) ->
                    val closeAndRefresh = {
                        panSetting = null
                        CategoryCache.clear()
                        homeViewModel.retry()
                    }
                    when (setting) {
                        is com.onefilm.android.tv.compose.bridge.PanSetting.Choice ->
                            com.onefilm.android.tv.compose.design.component.PanChoiceDialog(
                                siteKey = siteKey,
                                setting = setting,
                                onDone = closeAndRefresh,
                            )
                        com.onefilm.android.tv.compose.bridge.PanSetting.Order ->
                            com.onefilm.android.tv.compose.design.component.PanOrderDialog(
                                siteKey = siteKey,
                                title = panTitle,
                                onDone = closeAndRefresh,
                            )
                        com.onefilm.android.tv.compose.bridge.PanSetting.Logs ->
                            com.onefilm.android.tv.compose.design.component.PanLogsDialog(
                                siteKey = siteKey,
                                title = panTitle,
                                onDone = closeAndRefresh,
                            )
                        com.onefilm.android.tv.compose.bridge.PanSetting.GoStatus ->
                            com.onefilm.android.tv.compose.design.component.PanGoStatusDialog(
                                siteKey = siteKey,
                                title = panTitle,
                                onDone = closeAndRefresh,
                            )
                    }
                }
                panForm?.let { (siteKey, spec) ->
                    com.onefilm.android.tv.compose.design.component.PanFormDialog(
                        siteKey = siteKey,
                        spec = spec,
                        onDone = {
                            panForm = null
                            CategoryCache.clear()
                            homeViewModel.retry()
                        },
                    )
                }
                panEmby?.let { (siteKey, _, panTitle) ->
                    com.onefilm.android.tv.compose.design.component.PanEmbyDialog(
                        siteKey = siteKey,
                        title = panTitle,
                        onDone = {
                            panEmby = null
                            CategoryCache.clear()
                            homeViewModel.retry()
                        },
                    )
                }
                panLink?.let { url ->
                    com.onefilm.android.tv.compose.design.component.PanQrDialog(
                        title = "扫码打开网页版配置中心",
                        message = "用手机扫码打开链接。",
                        content = url,
                    ) { panLink = null }
                }
                if (showHomeSitePicker) {                    TvHomeSitePickerDialog(
                        options = remember(showHomeSitePicker) { ComposeDependencies.homeDataSource.sites() },
                        onDismiss = { showHomeSitePicker = false; homeCategoryFocusToken++ },
                        onPick = { key ->
                            showHomeSitePicker = false
                            if (ComposeDependencies.homeDataSource.setHomeSite(key)) {
                                navController.navigate(Routes.HOME) {
                                    popUpTo(Routes.HOME) { inclusive = true }
                                    launchSingleTop = true
                                }
                                homeViewModel.retry()
                                homeCategoryFocusToken++
                            }
                        },
                    )
                }
                TvAdFilterTip(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 64.dp),
                )
                }
                // 返回键统一由这里处理。必须放在 NavHost 之后组合：navigation-compose 2.7.7
                // 的 NavHost 内部自带一个 BackHandler（NavHost.kt:216，返回栈深度 > 1 时启用），
                // 后注册的优先；放在它前面会被它抢先弹栈，表现就是“回到主页后按返回变成返回上一步”。
                BackHandler(enabled = true) {
                    // 子页面局部返回拦截优先消费（搜索结果回搜索框、网盘逐级返回、设置三栏回退等）
                    if (TvBackIntercept.dispatch()) return@BackHandler
                    when {
                        // 只有主页按返回才弹退出确认；分类页一律先回主页。
                        route?.startsWith(Routes.HOME) == true -> showExitDialog = true
                        // Any API category returns straight to home, never to the
                        // previously focused category.
                        route?.startsWith("category") == true -> {
                            if (!navController.popBackStack(Routes.HOME, false)) {
                                navController.navigate(Routes.HOME) {
                                    popUpTo(navController.graph.startDestinationId) { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                            // 回到主页后把焦点还给“主页”分类标签。
                            homeCategoryFocusToken++
                        }
                        // 侧栏页面返回点播主页，不回到上一个侧栏页面。
                        route == Routes.HISTORY || route == Routes.LIBRARY ||
                            route == Routes.SEARCH || route == Routes.SEARCH_QUERY || route == Routes.NETDISK ||
                            route == Routes.LOCAL_FILES -> {
                            navController.navigate(Routes.HOME) {
                                popUpTo(navController.graph.startDestinationId) { inclusive = false }
                                launchSingleTop = true
                            }
                        }
                        navController.previousBackStackEntry != null -> navController.popBackStack()
                        else -> navController.navigate(Routes.HOME) {
                            popUpTo(navController.graph.startDestinationId) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegacyWallpaper() {
    val context = LocalContext.current
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            runCatching {
                val type = Class.forName("com.onefilm.android.tv.ui.custom.CustomWallView")
                type.getConstructor(Context::class.java, AttributeSet::class.java)
                    .newInstance(ctx, null) as View
            }.getOrNull() ?: View(ctx)
        },
    )
}

@Composable
private fun SettingsPanelOverlay(
    visible: Boolean,
    onDismiss: () -> Unit,
    onConfigChanged: () -> Unit,
) {
    if (!visible) return
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
    ) {
        // 设置面板内部在「设置项/右栏」层级自己消费返回键；回到最外层分类时由这里关闭。
        androidx.activity.compose.BackHandler(enabled = true) { onDismiss() }
        com.onefilm.android.tv.compose.feature.settings.TvosSettingsScreen(
            onConfigChanged = onConfigChanged,
        )
    }
}

/** 配置中心里「手动粘贴 Cookie / Token / 远程地址」类卡片的标题特征。 */
private fun isPanManualTitle(title: String): Boolean =
    com.onefilm.android.tv.compose.bridge.PanProviders.isManualTitle(title)

/** 清除类卡片对应的确认弹窗；接口没有清除动作时返回 null。 */
private fun panClearConfirm(
    siteKey: String,
    categoryId: String,
    title: String,
): com.onefilm.android.tv.compose.bridge.PanConfirmState? {
    val clearer = com.onefilm.android.tv.compose.bridge.PanProviders
        .clearAction(categoryId, title)
        ?: return null
    return com.onefilm.android.tv.compose.bridge.PanConfirmState(
        siteKey = siteKey,
        title = title,
        message = "确定清除该平台已保存的登录信息吗？",
        action = clearer,
        body = "此操作只清除本地已保存的登录信息，可随时重新扫码或粘贴。",
    )
}
