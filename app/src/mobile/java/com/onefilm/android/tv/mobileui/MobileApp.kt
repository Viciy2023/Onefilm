package com.onefilm.android.tv.mobileui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onefilm.android.tv.compose.bridge.ComposeDependencies
import com.onefilm.android.tv.compose.bridge.ExternalPlaybackRequest
import com.onefilm.android.tv.compose.bridge.HomeCategory
import com.onefilm.android.tv.compose.bridge.HomeFeedCache
import com.onefilm.android.tv.compose.bridge.LibraryData
import com.onefilm.android.tv.compose.bridge.LibraryDataSource
import com.onefilm.android.tv.compose.bridge.MediaCard
import com.onefilm.android.tv.compose.bridge.SearchDataSource
import com.onefilm.android.tv.compose.bridge.UpdateInfo
import com.onefilm.android.tv.compose.feature.home.HomeSitePickerDialog
import com.onefilm.android.tv.compose.feature.home.HomeUiState
import com.onefilm.android.tv.compose.feature.player.PlaybackEpisode
import com.onefilm.android.tv.compose.feature.player.PlaybackSession
import com.onefilm.android.tv.compose.feature.search.SearchSession
import com.onefilm.android.tv.compose.feature.search.SearchUiState
import com.onefilm.android.tv.compose.feature.settings.SettingsScreen
import com.onefilm.android.tv.mobileui.component.MobileHorizontalGrid
import com.onefilm.android.tv.mobileui.component.MobileRemoteImage
import com.onefilm.android.tv.mobileui.player.MobilePlayerScreen
import com.onefilm.android.tv.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class MobileTab(val labelRes: Int, val icon: ImageVector) {
    HOME(R.string.mobile_tab_home, Icons.Outlined.Home),
    LIBRARY(R.string.mobile_tab_continue, Icons.Outlined.History),
    LIVE(R.string.nav_live, Icons.Outlined.LiveTv),
    SETTINGS(R.string.nav_setting, Icons.Outlined.Settings),
}

/** 手机端页面栈：列表 → 详情 → 播放器。 */
sealed interface MobileScreen {
    data object Root : MobileScreen
    data class SearchResults(val keyword: String) : MobileScreen
    data class Detail(
        val key: String,
        val id: String,
        val title: String,
        val poster: String?,
        val returnTo: MobileScreen? = null,
    ) : MobileScreen
    data class Player(val detail: Detail) : MobileScreen

    /** 网盘直接播放：不经过详情页，返回时回到进入前的页面（继续观看 Tab）。 */
    data class NetdiskPlayer(val returnTo: MobileScreen = Root) : MobileScreen

    /** 外部链接/文件直接播放：返回时停播并回到首页。 */
    data class ExternalPlayer(val returnTo: MobileScreen = Root) : MobileScreen
}

/** 可持久化到 Bundle 的 JSON 字符串 Saver：深色模式/语言切换导致 Activity 重建时保留当前详情/播放页栈。 */
private val MobileScreenSaver = androidx.compose.runtime.saveable.Saver<MobileScreen, String>(
    save = { screenToJson(it).toString() },
    restore = { str -> runCatching { jsonToScreen(org.json.JSONObject(str)) }.getOrDefault(MobileScreen.Root) },
)

private val CategorySaver = androidx.compose.runtime.saveable.Saver<HomeCategory?, String>(
    save = { c -> if (c == null) "" else "${c.key}\u0001${c.id}\u0001${c.name}" },
    restore = { s ->
        if (s.isEmpty()) null
        else s.split('\u0001').let { if (it.size >= 3) HomeCategory(it[0], it[1], it[2]) else null }
    },
)

private fun screenToJson(screen: MobileScreen): org.json.JSONObject = org.json.JSONObject().apply {
    when (screen) {
        MobileScreen.Root -> put("t", "root")
        is MobileScreen.SearchResults -> put("t", "search").put("kw", screen.keyword)
        is MobileScreen.Detail -> put("t", "detail").put("key", screen.key).put("id", screen.id)
            .put("title", screen.title).put("poster", screen.poster ?: "")
            .put("ret", screen.returnTo?.let { screenToJson(it).toString() } ?: "")
        is MobileScreen.Player -> put("t", "player").put("d", screenToJson(screen.detail).toString())
        is MobileScreen.NetdiskPlayer -> put("t", "netdisk").put("ret", screenToJson(screen.returnTo).toString())
        is MobileScreen.ExternalPlayer -> put("t", "external").put("ret", screenToJson(screen.returnTo).toString())
    }
}

private fun jsonToScreen(o: org.json.JSONObject): MobileScreen = when (o.optString("t", "root")) {
    "search" -> MobileScreen.SearchResults(o.optString("kw"))
    "detail" -> MobileScreen.Detail(
        key = o.optString("key"),
        id = o.optString("id"),
        title = o.optString("title"),
        poster = o.optString("poster").ifEmpty { null },
        returnTo = o.optString("ret").takeIf { it.isNotEmpty() }?.let { jsonToScreen(org.json.JSONObject(it)) },
    )
    "player" -> {
        val d = jsonToScreen(org.json.JSONObject(o.optString("d", "{}")))
        if (d is MobileScreen.Detail) MobileScreen.Player(d) else MobileScreen.Root
    }
    "netdisk" -> MobileScreen.NetdiskPlayer(
        o.optString("ret").takeIf { it.isNotEmpty() }?.let { jsonToScreen(org.json.JSONObject(it)) } ?: MobileScreen.Root,
    )
    "external" -> MobileScreen.ExternalPlayer(
        o.optString("ret").takeIf { it.isNotEmpty() }?.let { jsonToScreen(org.json.JSONObject(it)) } ?: MobileScreen.Root,
    )
    else -> MobileScreen.Root
}

@Composable
fun MobileApp() {
    val context = LocalContext.current
    var homeState by remember {
        mutableStateOf<HomeUiState>(
            HomeFeedCache.feed?.let { HomeUiState.Content(it) } ?: HomeUiState.Loading,
        )
    }
    var homeRefresh by remember { mutableIntStateOf(0) }
    // 「主页」chip 再点一次：选择首页数据源
    var showSitePicker by remember { mutableStateOf(false) }
    // 配置中心类站点自动进入第一个分类的防重标记
    var autoCategoryKey by remember { mutableStateOf<String?>(null) }
    // 纯设置型站点（首页只有分类）：卡片点了直接进详情/动作页，不按标题搜索
    var settingsStyleSite by remember { mutableStateOf(false) }
    // 分类来自接口主页源（true）还是用户挑选的站点（false）
    var categoryToSearch by remember { mutableStateOf(false) }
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
    var panForm by remember {
        mutableStateOf<Pair<String, com.onefilm.android.tv.compose.bridge.PanFormSpec>?>(null)
    }
    var panEmby by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    // 网页版配置中心二维码
    var panLink by remember { mutableStateOf<String?>(null) }
    val pageScope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableStateOf(MobileTab.HOME) }
    // 「继续观看」页默认打开「历史」。
    var libraryTab by rememberSaveable { mutableIntStateOf(1) }
    /** 设置页当前是否在子页（子页隐藏顶部品牌行）。 */
    var settingsSubpage by remember { mutableStateOf(false) }
    val appScope = rememberCoroutineScope()
    var subtitleTokenDialog by remember { mutableStateOf(false) }
    var tokenSavedTick by remember { mutableIntStateOf(0) }
    var pendingAiCategory by remember { mutableStateOf<Int?>(null) }
    if (subtitleTokenDialog) {
        val tokenFocusManager = androidx.compose.ui.platform.LocalFocusManager.current
        var tokenDraft by remember { mutableStateOf(runCatching { ComposeDependencies.settingsDataSource.getSubtitleSearchToken() }.getOrNull().orEmpty()) }
        com.onefilm.android.tv.mobileui.design.MobileDialogShell(
            title = "字幕搜索 Token",
            subtitle = "填写在线字幕搜索（Assrt）接口 Token，留空则使用接口默认配置。",
            onDismiss = { subtitleTokenDialog = false },
            actions = {
                com.onefilm.android.tv.mobileui.design.MobileDialogButton(
                    text = stringResource(com.onefilm.android.tv.compose.R.string.settings_cancel),
                    modifier = Modifier.weight(1f),
                    style = com.onefilm.android.tv.mobileui.design.MobileDialogButtonStyle.Secondary,
                    onClick = { subtitleTokenDialog = false },
                )
                Spacer(Modifier.width(12.dp))
                com.onefilm.android.tv.mobileui.design.MobileDialogButton(
                    text = stringResource(com.onefilm.android.tv.compose.R.string.settings_save),
                    modifier = Modifier.weight(1f),
                    style = com.onefilm.android.tv.mobileui.design.MobileDialogButtonStyle.Primary,
                    onClick = {
                        tokenFocusManager.clearFocus()
                        ComposeDependencies.settingsDataSource.setSubtitleSearchToken(tokenDraft)
                        tokenSavedTick++
                        subtitleTokenDialog = false
                    },
                )
            },
        ) {
            // 复用 AGENTS 9 标准输入框组件（自带边框/聚焦主色边/占位），手机触控最小高 44dp
            com.onefilm.android.tv.compose.design.component.PanTextField(
                value = tokenDraft,
                onValueChange = { tokenDraft = it },
                placeholder = "粘贴字幕 Token",
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(vertical = 4.dp),
            )
        }
    }
    var categoryTarget by rememberSaveable(stateSaver = CategorySaver) { mutableStateOf<HomeCategory?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var searchHistory by remember { mutableStateOf(MobileSearchHistory.load(context)) }
    var searchActive by rememberSaveable { mutableStateOf(false) }
    var screen by rememberSaveable(stateSaver = MobileScreenSaver) { mutableStateOf<MobileScreen>(MobileScreen.Root) }
    // 外部 App 通过 VIEW/SEND 交来的地址：入口 Activity 只写 pending，这里消费并直接播放。
    val pendingExternalPlay = ExternalPlaybackRequest.pending
    LaunchedEffect(pendingExternalPlay) {
        val request = pendingExternalPlay ?: return@LaunchedEffect
        ExternalPlaybackRequest.pending = null
        val url = request.url
        PlaybackSession.setQueue(
            key = "push_agent",
            id = url,
            vodTitle = url,
            vodPoster = null,
            flag = "push",
            episodes = listOf(PlaybackEpisode("外部播放", url)),
            index = 0,
        )
        if (request.expand) {
            // 磁力 / 电驴 / 迅雷 / .torrent 种子：走 push_agent 详情把种子文件展开成剧集列表再逐集解析
            appScope.launch {
                val realSource = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    if (url.startsWith("content://")) {
                        runCatching {
                            val cacheFile = java.io.File(context.cacheDir, "ext_seed_${url.hashCode()}.torrent")
                            context.contentResolver.openInputStream(android.net.Uri.parse(url))?.use { input ->
                                cacheFile.outputStream().use { out -> input.copyTo(out) }
                            }
                            if (cacheFile.exists() && cacheFile.length() > 0L) cacheFile.absolutePath else url
                        }.getOrDefault(url)
                    } else url
                }
                val detail = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching { ComposeDependencies.detailDataSource.load("push_agent", realSource) }.getOrNull()
                }
                val d = detail
                val flag = d?.flags?.firstOrNull { it.episodes.isNotEmpty() }
                    ?: d?.flags?.firstOrNull()
                if (d != null && flag != null && flag.episodes.isNotEmpty()) {
                    PlaybackSession.setQueue(
                        key = "push_agent", id = url, vodTitle = d.title.ifBlank { url }, vodPoster = null,
                        flag = flag.name,
                        episodes = flag.episodes.map { PlaybackEpisode(it.name.ifBlank { "播放" }, it.url) },
                        index = 0,
                    )
                    PlaybackSession.setAlternatives(
                        d.flags.filter { it.episodes.isNotEmpty() }.map { f ->
                            f.name to f.episodes.map { PlaybackEpisode(it.name.ifBlank { "播放" }, it.url) }
                        }
                    )
                    PlaybackSession.playEpisode(context, 0, ComposeDependencies.playbackResolver)
                } else {
                    PlaybackSession.setQueue(
                        key = "push_agent", id = url, vodTitle = url, vodPoster = null, flag = "push",
                        episodes = listOf(PlaybackEpisode("外部播放", realSource)), index = 0,
                    )
                    PlaybackSession.playEpisode(context, 0, ComposeDependencies.playbackResolver)
                }
            }
            screen = MobileScreen.ExternalPlayer()
            return@LaunchedEffect
        }
        // 本地文件直接播；网络地址走解析流程（站点解析 + 网页解析引擎）
        if (request.direct) {
            PlaybackSession.play(context, url)
        } else {
            PlaybackSession.playEpisode(context, 0, ComposeDependencies.playbackResolver)
        }
        screen = MobileScreen.ExternalPlayer()
    }

    // 手机端更新检查：进主界面 30 秒后查一次，是否强制由数据源按设置判定。
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var updateProgress by remember { mutableIntStateOf(-1) }
    var updateError by remember { mutableStateOf<String?>(null) }
    var updateInstallReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(30_000L)
        runCatching { ComposeDependencies.updateDataSource.check { info -> updateInfo = info } }
    }

    fun exitSearch() {
        SearchSession.cancel()
        searchActive = false
    }

    androidx.compose.runtime.DisposableEffect(Unit) {
        ComposeDependencies.aiSettingsOpener = {
            pendingAiCategory = 3
            exitSearch()
            categoryTarget = null
            screen = MobileScreen.Root
            tab = MobileTab.SETTINGS
        }
        onDispose { ComposeDependencies.aiSettingsOpener = null }
    }

    fun submitSearch(keywordValue: String = searchQuery) {
        val keyword = keywordValue.trim()
        if (keyword.isEmpty()) return
        searchQuery = keyword
        searchHistory = MobileSearchHistory.add(context, keyword)
        searchActive = true
        categoryTarget = null
        SearchSession.start(ComposeDependencies.searchDataSource, keyword)
    }

    /** 外部远程/深链推送搜索：必须切回 Root + HOME Tab 展示内嵌搜索页，详情/播放页中收到也不能无反应。 */
    fun openExternalSearch(keywordValue: String) {
        val keyword = keywordValue.trim()
        if (keyword.isEmpty()) return
        categoryTarget = null
        screen = MobileScreen.Root
        tab = MobileTab.HOME
        runCatching {
            if (ComposeDependencies.settingsDataSource.backgroundMode() == 0) PlaybackSession.pause()
        }
        submitSearch(keyword)
    }

    val pendingExternalSearch = com.onefilm.android.tv.compose.bridge.ExternalSearchRequest.pending
    LaunchedEffect(pendingExternalSearch) {
        if (!pendingExternalSearch.isNullOrBlank()) {
            com.onefilm.android.tv.compose.bridge.ExternalSearchRequest.pending = null
            openExternalSearch(pendingExternalSearch)
        }
    }

    // 手机网页远程搜索：由手机主壳常驻订阅并直接触发手机搜索（原实现无人订阅导致 100% 丢失）
    val bridgeRemoteSearch = com.onefilm.android.tv.compose.bridge.ServerEventBridge.pendingSearchQuery
    LaunchedEffect(bridgeRemoteSearch) {
        if (!bridgeRemoteSearch.isNullOrBlank()) {
            val kw = com.onefilm.android.tv.compose.bridge.ServerEventBridge.consumePendingSearch()
            if (!kw.isNullOrBlank()) openExternalSearch(kw)
        }
    }

    // 从「安装未知应用」授权页或其它系统页返回时恢复已下载安装包状态，避免诱导用户重下整个 APK
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner, updateInfo?.version) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                val info = updateInfo
                if (info != null && updateProgress < 0) {
                    val savedVer = com.github.catvod.utils.Prefers.getString("mobile_update_apk_version", "")
                    val apk = com.github.catvod.utils.Path.cache("update.apk")
                    val canInstall = android.os.Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()
                    if (savedVer == info.version && apk.isFile && apk.length() > 0L && canInstall) {
                        updateInstallReady = true
                        updateError = null
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    /**
     * 首页 / 分类：首页影片走搜索结果页；
     * 普通站点的分类页影片直接进详情；接口自己的分类页仍走搜索结果。
     */
    fun openSearchFirst(card: MediaCard, fromCategory: Boolean = false) {
        // 配置中心：注册 / 扫码登录 / Cookie 输入 / 清除 全部走统一原生弹窗
        val categoryId = categoryTarget?.id.orEmpty()
        // 动作卡按标题识别，与站点类型无关（配置站的卡片可能出现在任意站点上下文）
        run {
            when {
                card.title.contains("注册") -> {
                    panRegister = Triple(card.key, categoryId, card.title)
                    return
                }
                card.title.contains("扫码") -> {
                    panLogin = Triple(card.key, categoryId, card.title)
                    return
                }
                card.title.contains("清除") -> {
                    val clearer = com.onefilm.android.tv.compose.bridge.PanProviders
                        .clearAction(categoryId, card.title)
                    if (clearer != null) {
                        panConfirm = com.onefilm.android.tv.compose.bridge.PanConfirmState(
                            siteKey = card.key,
                            title = card.title,
                            message = "确定清除该平台已保存的登录信息吗？",
                            action = clearer,
                            body = "此操作只清除本地已保存的登录信息，可随时重新扫码或粘贴。",
                        )
                        return
                    }
                }
                com.onefilm.android.tv.compose.bridge.PanProviders.isManualTitle(card.title) -> {
                    panCookie = Triple(card.key, categoryId, card.title)
                    return
                }
                card.title.contains("Emby", ignoreCase = true) -> {
                    panEmby = Triple(card.key, categoryId, card.title)
                    return
                }
                card.title.contains("刷新登录") || card.title.contains("重建设备") -> {
                    panConfirm = com.onefilm.android.tv.compose.bridge.PanConfirmState(
                        siteKey = card.key,
                        title = card.title,
                        message = "确定执行该操作吗？结果会写回接口配置。",
                        action = if (card.title.contains("重建设备")) "resetPan139Device" else "refreshPan139",
                    )
                    return
                }
            }
            // 表单类：手机号验证码登录 / 账号密码登录 / DIY 配置地址 / WebDAV 备份
            com.onefilm.android.tv.compose.bridge.PanForms.resolve(categoryId, card.title)?.let { spec ->
                panForm = card.key to spec
                return
            }
            if (card.title.contains("网页版配置中心")) {
                panLink = card.webUrl
                    ?: com.onefilm.android.tv.compose.bridge.WebConfigStore.get(card.key)
                    ?: runCatching {
                        // 兜底为本机回环地址（手机本机浏览器可直接访问），不再给带 ?tab=4 的旧局域网推送页
                        com.onefilm.android.tv.server.Server.get().getAddress(true) + "?tab=4"
                    }.getOrNull()
                return
            }
            // 只有动作卡才继续走「接口页面」兜底；影片卡要落到详情/搜索
            if (com.onefilm.android.tv.compose.bridge.PanProviders.isActionTitle(card.title)) {
                com.onefilm.android.tv.compose.bridge.PanSettings.resolve(card.title)?.let { setting ->
                    panSetting = Triple(card.key, card.title, setting)
                    return
                }
            }
        }
        // 其余动作卡片打开接口下发的网页（备注里带地址，或用基址 + #分类）
        val isAction = com.onefilm.android.tv.compose.bridge.PanProviders.isActionTitle(card.title)
        val target = card.webUrl
            ?: if (settingsStyleSite && isAction) {
                com.onefilm.android.tv.compose.bridge.WebConfigStore.pageUrl(card.key, categoryTarget?.id)
            } else {
                null
            }
        if (!target.isNullOrBlank()) {
            pageScope.launch {
                ComposeDependencies.webPageLauncher?.open(
                    target,
                    if (card.webUrl != null) null else card.title,
                    compact = card.webUrl == null,
                )
            }
            return
        }
        // 普通站点的分类页：影片卡直接进详情播放；接口自己的分类页（配置中心）与首页仍走搜索结果
        if (card.folder && card.id.isNotBlank()) {
            categoryTarget = HomeCategory(card.key, card.id, card.title)
            return
        }
        if (fromCategory && card.id.isNotBlank()) {
            screen = if (categoryToSearch) {
                MobileScreen.SearchResults(card.title)
            } else {
                MobileScreen.Detail(card.key, card.id, card.title, card.posterUrl)
            }
            return
        }
        if (card.title.isNotBlank()) screen = MobileScreen.SearchResults(card.title)
    }

    /** 搜索结果 / 收藏 / 历史：已知站点与影片 id，直接进详情。 */
    fun openCardDirect(card: MediaCard) {
        if (card.folder && card.id.isNotBlank()) {
            categoryTarget = HomeCategory(card.key, card.id, card.title)
            return
        }
        // 网盘历史不走普通站点详情接口（否则 SiteApi.detailContent 不认 _netdisk 报错），直接按路径重解析恢复播放
        if (card.key == "_netdisk" && card.id.isNotBlank()) {
            val path = card.id
            appScope.launch {
                val ok = MobileNetdiskQueue.playFromHistoryPath(context, path)
                if (ok) screen = MobileScreen.NetdiskPlayer()
            }
            return
        }
        if (card.key.isNotBlank() && card.id.isNotBlank()) {
            screen = MobileScreen.Detail(card.key, card.id, card.title, card.posterUrl)
        } else if (card.title.isNotBlank()) {
            // 兜底：没有 id 的条目（如榜单）按标题去搜，避免"点了没反应"。
            screen = MobileScreen.SearchResults(card.title)
        }
    }

    LaunchedEffect(Unit) {
        // 磁盘快照在 IO 线程读取：命中就先垫首帧
        val cached = runCatching { ComposeDependencies.homeDataSource.cachedFeed() }.getOrNull()
        if (cached != null && homeState is HomeUiState.Loading) homeState = HomeUiState.Content(cached)
    }

    LaunchedEffect(homeRefresh) {
        val loaded = runCatching { ComposeDependencies.homeDataSource.load() }.getOrNull()
        if (loaded == null) {
            // 已有快照/内容时不要退回错误页，避免离线把卡片清空
            if (homeState !is HomeUiState.Content) homeState = HomeUiState.Error()
        } else {
            val next = if (loaded.hero.isEmpty() && loaded.sections.isEmpty() && loaded.categories.isEmpty()) {
                // 配置中心这类站点只返回分类、不返回影片，不能判成空首页
                HomeUiState.Empty
            } else {
                HomeUiState.Content(loaded)
            }
            // 内容没变就不重组，避免刷新回来闪烁
            val current = homeState
            if (!(current is HomeUiState.Content && next is HomeUiState.Content && current.feed == next.feed)) {
                homeState = next
            }
        }
        // 首页没有影片但有分类：直接进第一个分类（对齐欧歌的「配置中心」体验）
        val feed = (homeState as? HomeUiState.Content)?.feed
        settingsStyleSite = feed?.settingsStyleSite ?: false
        categoryToSearch = feed?.categoryToSearch ?: false
        if (feed != null && feed.sections.none { it.items.isNotEmpty() }) {
            val first = feed.categories.firstOrNull()
            val key = first?.let { it.key + ":" + it.id }
            if (first != null && key != autoCategoryKey) {
                autoCategoryKey = key
                categoryTarget = first
            }
        }
    }

    if (showSitePicker) {
        HomeSitePickerDialog(
            options = ComposeDependencies.homeDataSource.sites(),
            onDismiss = { showSitePicker = false },
            onPick = { key ->
                showSitePicker = false
                // 切换成功才刷新；缓存失效由 dataSource.setHomeSite 负责
                if (ComposeDependencies.homeDataSource.setHomeSite(key)) homeRefresh++
            },
        )
    }

    panRegister?.let { (siteKey, categoryId, panTitle) ->
        com.onefilm.android.tv.compose.design.component.PanRegisterDialog(
            siteKey = siteKey,
            categoryId = categoryId,
            title = panTitle,
useTvCanvas = false) { panRegister = null }
    }
    panLogin?.let { (siteKey, categoryId, panTitle) ->
        com.onefilm.android.tv.compose.design.component.PanLoginDialog(
            siteKey = siteKey,
            categoryId = categoryId,
            title = panTitle,
useTvCanvas = false) {
            panLogin = null
            homeRefresh++
        }
    }
    panCookie?.let { (siteKey, categoryId, panTitle) ->
        com.onefilm.android.tv.compose.design.component.PanCookieDialog(
            siteKey = siteKey,
            categoryId = categoryId,
            title = panTitle,
            onClose = { panCookie = null },
            onSaved = { homeRefresh++ },
useTvCanvas = false)
    }
    panConfirm?.let { state ->
        com.onefilm.android.tv.compose.design.component.PanConfirmDialog(state, useTvCanvas = false) {
            panConfirm = null
            homeRefresh++
        }
    }
    panSetting?.let { (siteKey, panTitle, setting) ->
        val closeAndRefresh: () -> Unit = {
            panSetting = null
            homeRefresh++
        }
        when (setting) {
            is com.onefilm.android.tv.compose.bridge.PanSetting.Choice ->
                com.onefilm.android.tv.compose.design.component.PanChoiceDialog(
                    siteKey = siteKey,
                    setting = setting,
                    onDone = closeAndRefresh,
useTvCanvas = false)
            com.onefilm.android.tv.compose.bridge.PanSetting.Order ->
                com.onefilm.android.tv.compose.design.component.PanOrderDialog(
                    siteKey = siteKey,
                    title = panTitle,
                    onDone = closeAndRefresh,
useTvCanvas = false)
            com.onefilm.android.tv.compose.bridge.PanSetting.Logs ->
                com.onefilm.android.tv.compose.design.component.PanLogsDialog(
                    siteKey = siteKey,
                    title = panTitle,
                    onDone = closeAndRefresh,
useTvCanvas = false)
            com.onefilm.android.tv.compose.bridge.PanSetting.GoStatus ->
                com.onefilm.android.tv.compose.design.component.PanGoStatusDialog(
                    siteKey = siteKey,
                    title = panTitle,
                    onDone = closeAndRefresh,
useTvCanvas = false)
        }
    }
    panForm?.let { (siteKey, spec) ->
        com.onefilm.android.tv.compose.design.component.PanFormDialog(
            siteKey = siteKey,
            spec = spec,
            onDone = {
                panForm = null
                homeRefresh++
            },
useTvCanvas = false)
    }
    panEmby?.let { (siteKey, _, panTitle) ->
        com.onefilm.android.tv.compose.design.component.PanEmbyDialog(
            siteKey = siteKey,
            title = panTitle,
            onDone = {
                panEmby = null
                homeRefresh++
            },
useTvCanvas = false)
    }
    panLink?.let { url ->
        // 手机端网页版配置中心：主按钮「本机浏览器打开」+ 复制链接（原只给二维码让手机扫自己，不可用）
        com.onefilm.android.tv.mobileui.design.MobileDialogShell(
            title = "网页版配置中心",
            subtitle = "可直接在本机浏览器中打开下方地址完成配置，无需扫码。",
            onDismiss = { panLink = null },
            actions = {
                androidx.compose.material3.TextButton(onClick = { panLink = null }) {
                    Text("关闭")
                }
                androidx.compose.material3.TextButton(onClick = {
                    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("url", url))
                    android.widget.Toast.makeText(context, "已复制链接", android.widget.Toast.LENGTH_SHORT).show()
                }) { Text("复制链接") }
                androidx.compose.material3.Button(onClick = {
                    runCatching {
                        context.startActivity(
                            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                                .addCategory(android.content.Intent.CATEGORY_BROWSABLE),
                        )
                    }.onFailure {
                        android.widget.Toast.makeText(context, "未找到可用浏览器", android.widget.Toast.LENGTH_SHORT).show()
                    }
                    panLink = null
                }) { Text("本机浏览器打开") }
            },
        ) {
            androidx.compose.foundation.text.selection.SelectionContainer {
                Text(
                    text = url,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    // 直播改为可停留的竖屏页面（保留在 MobileTab.LIVE 高亮），全屏时通知外层隐藏顶栏与底部导航。
    var liveFullscreen by remember { mutableStateOf(false) }
    LaunchedEffect(tab) {
        if (tab != MobileTab.LIVE) liveFullscreen = false
    }

    BackHandler(enabled = categoryTarget != null) { categoryTarget = null }
    BackHandler(enabled = searchActive) { exitSearch() }

    // 更新弹窗：放在子页面 return 之前渲染，详情/播放页同样能弹出。
    updateInfo?.let { info ->
        val canDismissUpdate = com.onefilm.android.tv.compose.bridge.UpdateDialogPolicy.canDismiss(
            info.force, updateProgress >= 0, !updateError.isNullOrBlank(), updateInstallReady,
        )
        BackHandler(enabled = canDismissUpdate) {
            // 强制版本关闭不写入 IgnoredVersion（仅非强制的「以后再说」忽略）
            if (!info.force) ComposeDependencies.updateDataSource.ignore()
            updateProgress = -1
            updateError = null
            updateInstallReady = false
            updateInfo = null
        }
        MobileUpdateDialog(
            version = info.version,
            notes = info.notes,
            progress = updateProgress,
            error = updateError,
            force = info.force,
            installReady = updateInstallReady,
            onConfirm = {
                val cachedApk = com.github.catvod.utils.Path.cache("update.apk")
                val savedVer = com.github.catvod.utils.Prefers.getString("mobile_update_apk_version", "")
                val canInstall = android.os.Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()
                if (updateInstallReady && savedVer == info.version && cachedApk.isFile && cachedApk.length() > 0L && canInstall) {
                    runCatching { com.onefilm.android.tv.utils.FileUtil.openFile(cachedApk) }
                        .onFailure { updateError = it.message.orEmpty() }
                } else {
                updateProgress = 0
                updateError = null
                updateInstallReady = false
                ComposeDependencies.updateDataSource.download(
                    url = info.url,
                    onProgress = { updateProgress = it },
                    onSuccess = {
                        com.github.catvod.utils.Prefers.put("mobile_update_apk_version", info.version)
                        updateProgress = -1
                        updateInstallReady = true
                    },
                    onError = { message ->
                        updateProgress = -1
                        updateError = message.ifBlank {
                            context.getString(com.onefilm.android.tv.compose.R.string.app_update_failed)
                        }
                    },
                )
                }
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

    when (val current = screen) {
        is MobileScreen.SearchResults -> {
            MobileSearchResultsScreen(
                keyword = current.keyword,
                onBack = { screen = MobileScreen.Root },
                onSelectTab = { selected ->
                    exitSearch()
                    categoryTarget = null
                    tab = selected
                    screen = MobileScreen.Root
                },
                onCardClick = { card ->
                    screen = MobileScreen.Detail(
                        key = card.key,
                        id = card.id,
                        title = card.title,
                        poster = card.posterUrl,
                        returnTo = current,
                    )
                },
            )
            return
        }

        is MobileScreen.Detail -> {
            MobileDetailScreen(
                key = current.key,
                id = current.id,
                title = current.title,
                poster = current.poster,
                onBack = {
                    PlaybackSession.pause()
                    screen = current.returnTo ?: MobileScreen.Root
                    if (current.returnTo == null) homeRefresh++
                },
                onOpenPlayer = { screen = MobileScreen.Player(current) },
            )
            return
        }

        is MobileScreen.Player -> {
            MobilePlayerScreen(onBack = { screen = current.detail })
            return
        }

        is MobileScreen.NetdiskPlayer -> {
            val back: () -> Unit = {
                // 网盘播放是「临时预览」：最后退出播放页时才停掉，避免声音留在后台。
                PlaybackSession.stop()
                screen = current.returnTo
            }
            // 系统返回交给 PlayerControls 内部分层处理（先关面板/收控制条，最后才回调 back 停播），
            // 不再在外层叠加 BackHandler 抢占导致直接退出播放器。
            MobilePlayerScreen(onBack = back)
            return
        }

        is MobileScreen.ExternalPlayer -> {
            val back: () -> Unit = {
                // 外部链接同样按临时播放处理：最后退出播放页时停播。
                PlaybackSession.stop()
                screen = current.returnTo
            }
            MobilePlayerScreen(onBack = back)
            return
        }

        MobileScreen.Root -> Unit
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .then(if (liveFullscreen) Modifier else Modifier.statusBarsPadding()),
    ) {
        // 设置子页不显示品牌行（预览 05–15 直接以「‹ 标题」起页），分类页同理（预览 02）。
        // 竖屏直播使用自带标题与搜索框的独立页面，横屏全屏时隐藏外层框架。
        if (!liveFullscreen && tab != MobileTab.LIVE && !(tab == MobileTab.SETTINGS && settingsSubpage) && categoryTarget == null) {
            MobileTopBar()
        }
        // 搜索栏固定在品牌行下方；设置、继续观看、直播、分类页不显示（预览 04–15、17–19、02 都没有搜索区）。
        if (!liveFullscreen && tab != MobileTab.SETTINGS && tab != MobileTab.LIBRARY && tab != MobileTab.LIVE && categoryTarget == null) {
            MobileSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                onSubmit = { submitSearch() },
            )
        }
        Box(Modifier.weight(1f)) {
            val category = categoryTarget
            when {
                searchActive -> MobileSearchScreen(
                    history = searchHistory,
                    onClearHistory = {
                        MobileSearchHistory.clear(context)
                        searchHistory = emptyList()
                    },
                    onSubmit = { submitSearch(it) },
                    onCardClick = ::openCardDirect,
                )
                category != null -> MobileCategoryScreen(
                    category = category,
                    dataSource = ComposeDependencies.categoryDataSource,
                    onBack = { categoryTarget = null },
                    onCardClick = { openSearchFirst(it, fromCategory = true) },
                )
                else -> when (tab) {
                    MobileTab.HOME -> MobileHomeScreen(
                        state = homeState,
                        onRetry = { homeRefresh++ },
                        onOpenConfig = { tab = MobileTab.SETTINGS },
                        onCardClick = ::openSearchFirst,
                        onCategoryClick = { categoryTarget = it },
                        onHomeClick = { showSitePicker = true },
                    )
                    MobileTab.LIBRARY -> MobileLibraryScreen(
                        dataSource = ComposeDependencies.libraryDataSource,
                        initialTab = libraryTab,
                        onTabChange = { libraryTab = it },
                        onGoHome = { tab = MobileTab.HOME },
                        onCardClick = ::openCardDirect,
                        onPlayNetdisk = { playback, entry ->
                            MobileNetdiskQueue.playSingleDirect(context, playback, entry)
                            screen = MobileScreen.NetdiskPlayer()
                        },
                        onPlayNetdiskQueue = { playback, entry, folderEntries, drive ->
                            appScope.launch {
                                val ok = MobileNetdiskQueue.playInFolder(context, playback, entry, folderEntries, drive)
                                if (ok) screen = MobileScreen.NetdiskPlayer()
                            }
                        },
                        onPlayLocalStarted = { screen = MobileScreen.NetdiskPlayer() },
                    )
                    MobileTab.LIVE -> com.onefilm.android.tv.mobileui.live.MobileLivePortraitScreen(
                        onFullscreenChange = { fs -> liveFullscreen = fs },
                        onOpenSourceSettings = {
                            categoryTarget = null
                            tab = MobileTab.SETTINGS
                        },
                    )
                    // 手机设置直接复用 TV 的设置页：同一套分组与设置项，TV 侧更新自动同步。
                    MobileTab.SETTINGS -> SettingsScreen(
                        dataSource = ComposeDependencies.settingsDataSource,
                        onConfigChanged = {
                            com.onefilm.android.tv.compose.bridge.WebConfigStore.clear()
                            com.onefilm.android.tv.compose.bridge.HomeFeedCache.feed = null
                            com.onefilm.android.tv.compose.bridge.DetailCache.clear()
                            com.onefilm.android.tv.compose.feature.category.CategoryCache.clear()
                            homeState = HomeUiState.Loading
                            homeRefresh++
                        },
                        panelMode = true,
                        onRequestClose = { tab = MobileTab.HOME },
                        onCheckUpdate = {
                            // 手动检查更新：忽略「忽略版本」与自动检查开关过滤；没有新版本时才提示已最新。
                            runCatching {
                                ComposeDependencies.updateDataSource.checkManual { info ->
                                    if (info == null) {
                                        android.widget.Toast.makeText(
                                            context,
                                            context.getString(R.string.mobile_update_latest),
                                            android.widget.Toast.LENGTH_SHORT,
                                        ).show()
                                    } else {
                                        updateInfo = info
                                    }
                                }
                            }
                        },
                        onEditSubtitleToken = { subtitleTokenDialog = true },
                        subtitleTokenSavedVersion = tokenSavedTick,
                        initialCategory = pendingAiCategory,
                        onInitialCategoryConsumed = { pendingAiCategory = null },
                        onSubpageChanged = { settingsSubpage = it },
                    )
                }
            }
        }
        if (!liveFullscreen) {
            // 导航栏与内容之间加一条细分隔线。
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
            )
            MobileNavBar(
                selected = tab,
                onSelect = { selected ->
                    exitSearch()
                    categoryTarget = null
                    tab = selected
                },
            )
        }
    }
}

/** 顶部品牌行：ONEFILM 与「壹家影院」同一行居中。 */
@Composable
private fun MobileTopBar() {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        // 壹家影院与 ONEFILM 底端对齐。
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            text = "ONEFILM",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.mobile_app_brand),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 14.sp,
            modifier = Modifier.padding(bottom = 1.dp),
        )
    }
}

/** 品牌行下的搜索输入框：长条、与设置项统一的边框与高度。 */
@Composable
private fun MobileSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface,
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                focusManager.clearFocus()
                keyboardController?.hide()
                onSubmit()
            }),
            // 去掉右侧「搜索」按钮后输入框整行铺满；软键盘回车即搜（ImeAction.Search 已就绪）。
            modifier = Modifier.fillMaxWidth().height(40.dp),
            decorationBox = { innerTextField ->
                Row(
                    Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp))
                        // 预览里搜索框是无边框的纯填充块
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // 与预览一致：搜索框左侧一个放大镜图标
                    androidx.compose.material3.Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                stringResource(R.string.mobile_search_hint),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 13.sp,
                            )
                        }
                        innerTextField()
                    }
                }
            },
        )
    }
}

/** 底部导航：上图标下文字（预览 10.1），选中用主文字色 + SemiBold，不做胶囊底。 */
@Composable
private fun MobileNavBar(selected: MobileTab, onSelect: (MobileTab) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MobileTab.entries.forEach { tab ->
            val active = tab == selected
            val tint = if (active) MaterialTheme.colorScheme.onBackground
            else MaterialTheme.colorScheme.onSurfaceVariant
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelect(tab) }
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                androidx.compose.material3.Icon(
                    imageVector = tab.icon,
                    contentDescription = stringResource(tab.labelRes),
                    tint = tint,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(tab.labelRes),
                    color = tint,
                    fontSize = 10.5.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun MobileHomeScreen(
    state: HomeUiState,
    onRetry: () -> Unit,
    onOpenConfig: () -> Unit,
    onCardClick: (MediaCard) -> Unit,
    onCategoryClick: (HomeCategory) -> Unit,
    onHomeClick: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        when (state) {
            HomeUiState.Loading -> MobileLoading()
            HomeUiState.Empty -> MobileWelcomeScreen(
                onOpenConfig = onOpenConfig,
                onRetry = onRetry,
            )
            is HomeUiState.Error -> MobileWelcomeScreen(
                errorMessage = state.message,
                onOpenConfig = onOpenConfig,
                onRetry = onRetry,
            )
            is HomeUiState.Content -> MobileHomeContent(state, onCardClick, onCategoryClick, onHomeClick)
        }
    }
}

@Composable
private fun MobileHomeContent(
    state: HomeUiState.Content,
    onCardClick: (MediaCard) -> Unit,
    onCategoryClick: (HomeCategory) -> Unit,
    onHomeClick: () -> Unit,
) {
    val feed = state.feed
    val recommendationIndex = feed.sections.indexOfFirst {
        it.key == "recommend" && it.items.isNotEmpty()
    }
    val recommendation = feed.sections.getOrNull(recommendationIndex)?.items
        ?: feed.hero.takeIf { it.isNotEmpty() }
    // 首页只保留「推荐」；收藏/历史/继续观看统一收进导航栏的「继续观看」页面。
    val hasRecommend = !recommendation.isNullOrEmpty()

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val hPad = 16.dp
        val vPad = 8.dp
        val rowGap = 8.dp
        val sectionGap = 12.dp
        val hasChips = true
        val chipsHeight = if (hasChips) 46.dp else 0.dp
        val horizontal = com.onefilm.android.tv.compose.design.PosterStyleController.horizontal

        if (!hasRecommend) {
            // 配置中心这类站点没有推荐影片：显示引导，避免空白页
            Column(Modifier.fillMaxSize()) {
                MobileHomeCategoryChips(feed.categories, chipsHeight, onCategoryClick, onHomeClick)
                Box(
                    Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(com.onefilm.android.tv.compose.R.string.home_no_recommend),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else if (horizontal) {
            // 横版海报：一行两列；第一张是占满整行的英雄卡片，其余按 2 列排列。
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = hPad, vertical = vPad),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (hasChips) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        MobileHomeCategoryChips(feed.categories, chipsHeight, onCategoryClick, onHomeClick)
                    }
                }
                if (hasRecommend) {
                    val items = recommendation!!
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        com.onefilm.android.tv.mobileui.component.MobileLandscapeCard(
                            card = items.first(),
                            hero = true,                            onClick = { onCardClick(items.first()) },
                        )
                    }
                    itemsIndexed(items.drop(1)) { _, card ->
                        com.onefilm.android.tv.mobileui.component.MobileLandscapeCard(
                            card = card,
                            onClick = { onCardClick(card) },
                        )
                    }
                }
            }
        } else {
            androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                // 竖向 3 列（预览 01）：整页纵向滚动，分类胶囊作为整行。
                columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = hPad, vertical = vPad),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    MobileHomeCategoryChips(feed.categories, chipsHeight, onCategoryClick, onHomeClick)
                }
                items(recommendation!!) { card ->
                    com.onefilm.android.tv.mobileui.component.MobilePosterCardFill(
                        card = card,
                        onClick = { onCardClick(card) },
                    )
                }
            }
        }
    }
}

/** 首页分类 chips：首个固定为「主页」（展示接口推荐数据），其后是接口分类。 */
@Composable
private fun MobileHomeCategoryChips(
    categories: List<HomeCategory>,
    chipsHeight: Dp,
    onCategoryClick: (HomeCategory) -> Unit,
    onHomeClick: () -> Unit,
) {
    val homeLabel = stringResource(com.onefilm.android.tv.compose.R.string.category_home)
    LazyRow(
        Modifier.height(chipsHeight - 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            // 「主页」= 当前页；再点一次弹出「选择首页数据源」。
            com.onefilm.android.tv.mobileui.design.MobileTag(
                text = homeLabel,
                selected = true,
                onClick = { onHomeClick() },
            )
        }
        items(categories) { category ->
            com.onefilm.android.tv.mobileui.design.MobileTag(
                text = category.name,
                selected = false,
                onClick = { onCategoryClick(category) },
            )
        }
    }
}

/**
 * 首页分区：固定行数的横向网格（非分页），左右连续滑动。
 * 每列是一个纵向 strip，避免出现「一屏一页」的跳转感。
 */
@Composable
private fun MobileHomeSection(
    title: String?,
    items: List<MediaCard>,
    rows: Int,
    rowHeight: Dp,
    cardWidth: Dp,
    rowGap: Dp,
    onCardClick: (MediaCard) -> Unit,
    placeholder: String? = null,
) {
    if (items.isEmpty() && placeholder == null) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        if (items.isEmpty()) {
            MobileHomePlaceholderCard(cardWidth, rowHeight, placeholder.orEmpty())
        } else {
            MobileHorizontalGrid(
                items = items,
                rows = rows,
                rowHeight = rowHeight,
                cardWidth = cardWidth,
                rowGap = rowGap,
                onCardClick = onCardClick,
            )
        }
    }
}

/** 首页空态占位卡：显示 Logo 和提示文案，有真实数据后自动被替换。 */
@Composable
private fun MobileHomePlaceholderCard(width: Dp, height: Dp, label: String) {
    Column(
        Modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painter = painterResource(R.drawable.splash_logo),
            contentDescription = null,
            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

@Composable
private fun MobileSearchScreen(
    history: List<String>,
    onClearHistory: () -> Unit,
    onCardClick: (MediaCard) -> Unit,
    onSubmit: (String) -> Unit,
) {
    val state by SearchSession.state.collectAsState()

    Column(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (history.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(history) { keyword ->
                        Text(
                            text = keyword,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .clickable { onSubmit(keyword) }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                        )
                    }
                }
                TextButton(onClick = onClearHistory) {
                    Text(stringResource(R.string.mobile_search_clear), fontSize = 12.sp)
                }
            }
        }

        when (val current = state) {
            SearchUiState.Idle -> MobileHint(stringResource(R.string.mobile_search_idle))
            SearchUiState.Loading -> MobileLoading()
            is SearchUiState.Empty -> MobileHint(stringResource(R.string.mobile_search_empty, current.keyword))
            is SearchUiState.Error -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp)) {
                MobileHint(current.message)
                Spacer(Modifier.height(12.dp))
                com.onefilm.android.tv.mobileui.design.MobileButton(
                    text = stringResource(R.string.mobile_retry),
                    onClick = { SearchSession.retry(ComposeDependencies.searchDataSource) },
                )
            }
            is SearchUiState.Content -> {
                Text(
                    stringResource(R.string.mobile_search_result_count, current.items.size) +
                        if (!current.done) " · " + stringResource(R.string.mobile_search_searching) else "",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (com.onefilm.android.tv.compose.design.PosterStyleController.horizontal) {
                    com.onefilm.android.tv.mobileui.component.MobileLandscapeGrid(
                        items = current.items,
                        modifier = Modifier.weight(1f),
                        showSite = true,
                        onCardClick = onCardClick,
                    )
                } else androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                    // 竖向 3 列（与首页/分类/搜索结果同一套）
                    columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(3),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(current.items) { card ->
                        com.onefilm.android.tv.mobileui.component.MobilePosterCardFill(
                            card = card,
                            showSite = true,
                            onClick = { onCardClick(card) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MobileLibraryScreen(
    dataSource: LibraryDataSource,
    initialTab: Int,
    onTabChange: (Int) -> Unit,
    onGoHome: () -> Unit = {},
    onCardClick: (MediaCard) -> Unit,
    onPlayNetdisk: (com.onefilm.android.tv.compose.bridge.NetdiskPlayback, com.onefilm.android.tv.compose.bridge.NetdiskEntry) -> Unit,
    onPlayNetdiskQueue: ((com.onefilm.android.tv.compose.bridge.NetdiskPlayback, com.onefilm.android.tv.compose.bridge.NetdiskEntry, List<com.onefilm.android.tv.compose.bridge.NetdiskEntry>, com.onefilm.android.tv.compose.bridge.NetdiskDrive?) -> Unit)? = null,
    onPlayLocalStarted: () -> Unit = {},
) {
    var data by remember { mutableStateOf<LibraryData?>(null) }
    var pendingDelete by remember { mutableStateOf<MediaCard?>(null) }
    var pendingClearAll by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val libRev = ComposeDependencies.libraryRevision.intValue
    LaunchedEffect(libRev) { data = runCatching { dataSource.load() }.getOrNull() }
    val items = if (initialTab == 1) data?.history.orEmpty() else data?.favorites.orEmpty()

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        // 分段控件（预览 17–19）：容器圆角 14、选中段白底。
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                com.onefilm.android.tv.mobileui.design.MobileSegmented(
                    options = listOf(
                        stringResource(R.string.mobile_tab_library),
                        stringResource(R.string.mobile_library_history),
                        stringResource(R.string.mobile_library_netdisk),
                        "本地",
                    ),
                    selectedIndex = initialTab,
                    onSelect = { onTabChange(it) },
                )
            }
            if (initialTab == 0 || initialTab == 1) {
                if (!items.isEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.mobile_library_clear_all),
                        fontSize = 13.sp,
                        color = com.onefilm.android.tv.mobileui.design.rememberMobileColors().danger,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { pendingClearAll = true }
                            .heightIn(min = 44.dp)
                            .padding(horizontal = 10.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        pendingClearAll.let { showClear ->
            if (showClear) {
                com.onefilm.android.tv.mobileui.design.MobileConfirmDialog(
                    title = stringResource(R.string.mobile_library_clear_all),
                    message = stringResource(R.string.mobile_library_clear_all_desc),
                    confirmText = stringResource(R.string.menu_delete),
                    cancelText = stringResource(com.onefilm.android.tv.compose.R.string.settings_cancel),
                    destructive = true,
                    onConfirm = {
                        pendingClearAll = false
                        scope.launch {
                            if (initialTab == 1) dataSource.clearHistory() else dataSource.clearFavorites()
                            data = runCatching { dataSource.load() }.getOrNull()
                        }
                    },
                    onDismiss = { pendingClearAll = false },
                )
            }
        }
        if (initialTab == 2) {
            MobileNetdiskScreen(
                dataSource = ComposeDependencies.netdiskDataSource,
                onPlay = onPlayNetdisk,
                onPlayQueue = onPlayNetdiskQueue,
            )
        } else if (initialTab == 3) {
            com.onefilm.android.tv.mobileui.MobileLocalVideoScreen(
                onPlayStarted = { onPlayLocalStarted() },
            )
        } else if (data == null) {
            MobileLoading()
        } else if (items.isEmpty()) {
            // 空状态统一模板：图标 + 标题 + 说明（收藏与历史各一套文案）
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                com.onefilm.android.tv.mobileui.design.MobileEmptyState(
                    icon = if (initialTab == 1) "◷" else "☆",
                    title = stringResource(
                        if (initialTab == 1) R.string.mobile_empty_history_title
                        else R.string.mobile_empty_favorites_title,
                    ),
                    description = stringResource(
                        if (initialTab == 1) R.string.mobile_empty_history_desc
                        else R.string.mobile_empty_favorites_desc,
                    ),
                    actionLabel = if (initialTab == 0) stringResource(R.string.mobile_go_home) else null,
                    onAction = if (initialTab == 0) onGoHome else null,
                )
            }
        } else if (initialTab == 0) {
            // 收藏：3 列海报墙（与首页一致），长按弹出删除确认。
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(items, key = { "${it.key}|${it.id}" }) { card ->
                    com.onefilm.android.tv.mobileui.component.MobilePosterCardFill(
                        card = card,
                        onClick = { onCardClick(card) },
                        onLongClick = { pendingDelete = card },
                    )
                }
            }
            Text(
                text = stringResource(R.string.mobile_library_long_press_hint),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
            )
        } else if (com.onefilm.android.tv.compose.design.PosterStyleController.horizontal) {
            // 横版海报：历史与首页统一为一行两列 16:9，长按删除。
            com.onefilm.android.tv.mobileui.component.MobileLandscapeGrid(
                items = items,
                modifier = Modifier.weight(1f),
                onCardClick = onCardClick,
                onCardLongClick = { pendingDelete = it },
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(items, key = { "${it.key}|${it.id}" }) { card ->
                    MobileSwipeDeleteRow(
                        card = card,
                        onClick = { onCardClick(card) },
                        // 左滑只是「请求删除」，真正删除走统一的确认弹窗。
                        onDelete = { pendingDelete = card },
                    )
                }
            }
            // 提示下沉为一行说明（预览 18）。
            Text(
                text = stringResource(R.string.mobile_library_swipe_hint),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
            )
        }
        // 长按删除确认（收藏海报墙 / 横版网格共用）
        pendingDelete?.let { card ->
            com.onefilm.android.tv.mobileui.design.MobileConfirmDialog(
                title = stringResource(R.string.mobile_library_delete_confirm),
                message = stringResource(R.string.mobile_library_delete_desc),
                confirmText = stringResource(R.string.menu_delete),
                cancelText = stringResource(com.onefilm.android.tv.compose.R.string.settings_cancel),
                destructive = true,
                onConfirm = {
                    pendingDelete = null
                    scope.launch {
                        if (initialTab == 1) dataSource.deleteHistory(card)
                        else dataSource.deleteFavorite(card)
                        data = runCatching { dataSource.load() }.getOrNull()
                    }
                },
                onDismiss = { pendingDelete = null },
            )
        }
    }
}

@Composable
private fun MobileSwipeDeleteRow(
    card: MediaCard,
    onClick: () -> Unit,
    onDelete: suspend () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val threshold = with(density) { 80.dp.toPx() }
    val maxSwipe = with(density) { 150.dp.toPx() }
    var offsetX by remember(card.key, card.id) { mutableFloatStateOf(0f) }

    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                // 没在滑动时不画红色底，避免卡片边缘出现一圈红边。
                if (offsetX == 0f) Color.Transparent
                else MaterialTheme.colorScheme.error.copy(alpha = 0.9f),
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = stringResource(R.string.menu_delete),
            color = MaterialTheme.colorScheme.onError,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 18.dp),
        )
        MobileMediaRow(
            card = card,
            onClick = onClick,
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), 0) }
                    .pointerInput(card.key, card.id) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            // 只允许左滑删除（预览 18），右滑不再触发。
                            offsetX = (offsetX + dragAmount).coerceIn(-maxSwipe, 0f)
                        },
                        onDragEnd = {
                            if (offsetX <= -threshold) {
                                scope.launch {
                                    offsetX = -maxSwipe
                                    onDelete()
                                    // 确认弹窗出现后让行回位；真正删除由弹窗确认。
                                    offsetX = 0f
                                }
                            } else {
                                offsetX = 0f
                            }
                        },
                        onDragCancel = { offsetX = 0f },
                    )
                },
        )
    }
}

@Composable
private fun MobileMediaRow(
    card: MediaCard,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = com.onefilm.android.tv.mobileui.design.rememberMobileColors()
    val duration = card.durationMs
    val position = card.positionMs
    val fraction = if (duration > 0L) {
        (position.toFloat() / duration).coerceIn(0f, 1f)
    } else {
        (card.progress ?: 0f).coerceIn(0f, 1f)
    }
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.card)
            .border(1.dp, colors.line, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MobileRemoteImage(
            rawUrl = card.posterUrl,
            contentDescription = card.title,
            modifier = Modifier
                .width(54.dp)
                .height(76.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(colors.fill2),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = card.title.ifBlank { stringResource(R.string.mobile_unnamed) },
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = card.subtitle
            val progressText = if (duration > 0L) {
                stringResource(
                    R.string.mobile_history_progress,
                    formatClock(position),
                    formatClock(duration),
                )
            } else {
                null
            }
            val second = listOfNotNull(subtitle?.takeIf { it.isNotBlank() }, progressText)
                .joinToString(" · ")
            if (second.isNotBlank()) {
                Text(
                    text = second,
                    fontSize = 12.sp,
                    color = colors.text2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (fraction > 0f) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(colors.fill2),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(fraction)
                            .height(3.dp)
                            .background(colors.text),
                    )
                }
            }
        }
    }
}

/** 毫秒 → mm:ss / h:mm:ss（历史进度显示）。 */
private fun formatClock(ms: Long): String {
    val total = (ms / 1000L).toInt().coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

@Composable
private fun MobileLoading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun MobileHint(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MobileStatus(text: String, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        Button(onClick = onRetry) { Text(stringResource(R.string.mobile_retry)) }
    }
}


/** 从首页/分类榜单卡片进入的搜索结果页：选中一个站点后再进详情。 */
@Composable
private fun MobileSearchResultsScreen(
    keyword: String,
    onBack: () -> Unit,
    onSelectTab: (MobileTab) -> Unit,
    onCardClick: (MediaCard) -> Unit,
) {
    val state by SearchSession.state.collectAsState()
    LaunchedEffect(keyword) {
        if (!SearchSession.hasSession(keyword)) {
            SearchSession.start(ComposeDependencies.searchDataSource, keyword)
        }
    }
    BackHandler { onBack() }
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        com.onefilm.android.tv.mobileui.design.MobilePageHeader(
            title = stringResource(R.string.menu_search) + " · " + keyword,
            onBack = onBack,
        )
        Box(Modifier.weight(1f)) {
            when (val current = state) {
                SearchUiState.Idle, SearchUiState.Loading -> MobileLoading()
                is SearchUiState.Empty -> MobileHint(stringResource(R.string.mobile_search_empty, current.keyword))
                is SearchUiState.Error -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp)) {
                    MobileHint(current.message)
                    Spacer(Modifier.height(12.dp))
                    com.onefilm.android.tv.mobileui.design.MobileButton(
                        text = stringResource(R.string.mobile_retry),
                        onClick = { SearchSession.retry(ComposeDependencies.searchDataSource) },
                    )
                }
                is SearchUiState.Content -> Column(Modifier.fillMaxSize()) {
                    Text(
                        stringResource(R.string.mobile_search_result_count, current.items.size),
                        fontSize = 12.sp,
                        color = com.onefilm.android.tv.mobileui.design.rememberMobileColors().text3,
                        modifier = Modifier.padding(horizontal = 14.dp),
                    )
                    if (com.onefilm.android.tv.compose.design.PosterStyleController.horizontal) {
                        com.onefilm.android.tv.mobileui.component.MobileLandscapeGrid(
                            items = current.items,
                            modifier = Modifier.weight(1f),
                            showSite = true,
                            onCardClick = onCardClick,
                        )
                    } else androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                        // 竖向 3 列（预览 03）
                        columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(3),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(current.items) { card ->
                            com.onefilm.android.tv.mobileui.component.MobilePosterCardFill(
                                card = card,
                                showSite = true,
                                onClick = { onCardClick(card) },
                            )
                        }
                    }
                }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        )
        MobileNavBar(selected = MobileTab.HOME, onSelect = onSelectTab)
    }
}

