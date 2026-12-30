@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.onefilm.android.tv.compose.feature.settings


import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.onefilm.android.tv.compose.bridge.SettingsDataSource
import com.onefilm.android.tv.compose.bridge.ComposeDependencies
import com.onefilm.android.tv.compose.bridge.SettingsSnapshot
import com.onefilm.android.tv.compose.bridge.ReleaseNoteKind
import com.onefilm.android.tv.compose.bridge.parseReleaseNotes
import com.onefilm.android.tv.compose.bridge.releaseVersionNewer
import com.onefilm.android.tv.compose.bridge.ConfigLine
import com.onefilm.android.tv.compose.bridge.EpgEntry
import com.onefilm.android.tv.compose.design.component.TvTagButton
import com.onefilm.android.tv.compose.design.component.PanTextField
import com.onefilm.android.tv.compose.bridge.ServerEventBridge
import com.onefilm.android.tv.compose.bridge.SEARCH_THREAD_OPTIONS
import com.onefilm.android.tv.compose.bridge.SearchSiteItem
import com.onefilm.android.tv.compose.design.PosterStyleController
import com.onefilm.android.tv.compose.design.ThemeController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.onefilm.android.tv.compose.bridge.ConfigLoadMessages
import com.onefilm.android.tv.compose.R
import com.onefilm.android.tv.compose.design.tvos.TvosToast
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Info

/**
 * 设置页当前打开的分类：-1 = 总览（列表），其它 = 对应分类的子页。
 * 只用于本页的界面切换，不参与任何设置项读写。
 */
private val settingsOpenCategory = androidx.compose.runtime.mutableStateOf(-1)

@Composable
fun SettingsScreen(
    dataSource: SettingsDataSource,
    onConfigChanged: () -> Unit = {},
    panelMode: Boolean = false,
    onRequestClose: () -> Unit = {},
    onCheckUpdate: () -> Unit = {},
    onEditSubtitleToken: (() -> Unit)? = null,
    subtitleTokenSavedVersion: Int = 0,
    onSubpageChanged: (Boolean) -> Unit = {},
    initialCategory: Int? = null,
    onInitialCategoryConsumed: () -> Unit = {},
) {
    androidx.compose.runtime.LaunchedEffect(initialCategory) {
        if (initialCategory != null) {
            settingsOpenCategory.value = initialCategory
            onInitialCategoryConsumed()
        }
    }
    var snapshot by remember { mutableStateOf(dataSource.load()) }
    // 总览「网络接口」行显示已保存的地址总数（点播/直播 + 壁纸 + 弹幕 + MTran + 大模型 + EPG）。
    val savedAddressCount = remember(snapshot) {
        runCatching {
            dataSource.allConfigLines().size +
                dataSource.configLines(2).size +
                dataSource.configLines(3).size +
                dataSource.configLines(4).size +
                dataSource.configLines(5).size +
                snapshot.epgSaved.size
        }.getOrDefault(0)
    }
    var editType by remember { mutableStateOf<Int?>(null) }
    var editUrl by remember { mutableStateOf("") }
    var editName by remember { mutableStateOf("") }
    var configLoading by remember { mutableStateOf(false) }
    var reloadingType by remember { mutableStateOf<Int?>(null) }
    var configError by remember { mutableStateOf<String?>(null) }
    var configLoadFailure by remember { mutableStateOf<ConfigLoadFailureUi?>(null) }
    var activeConfigLoadId by remember { mutableStateOf(0) }
    var activeConfigLoadType by remember { mutableStateOf(-1) }
    var qrBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var editBlockWords by remember { mutableStateOf(false) }
    var blockWordsDraft by remember { mutableStateOf("") }
    /** 当前接口类型下已保存的线路，以及所属仓库的线路（手机/ TV 共享同一套设置 UI）。 */
    var editLines by remember { mutableStateOf<List<ConfigLine>>(emptyList()) }
    var editDepotLines by remember { mutableStateOf<List<ConfigLine>>(emptyList()) }
    var editDepotTitle by remember { mutableStateOf("") }
    var showClearCacheConfirm by remember { mutableStateOf(false) }
    var showDeleteAiModelConfirm by remember { mutableStateOf(false) }
    val clearingCacheState = remember { mutableStateOf(false) }
    var showStartupDialog by remember { mutableStateOf(false) }
    var showSearchSites by remember { mutableStateOf(false) }
    var showPosterStyleHint by remember { mutableStateOf(false) }
    var showContact by remember { mutableStateOf(false) }
    var reloadingDanmaku by remember { mutableStateOf(false) }
    var reloadingEpg by remember { mutableStateOf(false) }
    var epgDraft by remember { mutableStateOf("") }
    var epgNameDraft by remember { mutableStateOf("") }
    var panelPage by remember { mutableStateOf(0) }
    var uaDraft by remember { mutableStateOf("") }
    /** 进入 UA 编辑页时记录的列表下标，返回时用它把该行滚回可视区域。 */
    var uaRowIndex by remember { mutableStateOf(-1) }
    /** 同上，弹幕屏蔽词行。 */
    var blockWordsRowIndex by remember { mutableStateOf(-1) }
    // AI 字幕（全部设置项直接内联在主面板，不再有二级页）
    val aiBridge = ComposeDependencies.aiSubtitle
    val aiModelBridge = ComposeDependencies.aiModel
    var aiTranslation by remember { mutableStateOf(aiBridge?.translationConfig()) }
    var aiTesting by remember { mutableStateOf(false) }
    var aiTestResult by remember { mutableStateOf<String?>(null) }
    var aiInstalled by remember { mutableStateOf(aiModelBridge?.isInstalled() ?: false) }
    var aiDownloadError by remember { mutableStateOf<String?>(null) }
    /** 设置分组展开状态：默认全部收起（key = 组序号）。 */
    val settingsExpanded = remember { mutableStateMapOf<Int, Boolean>() }
    // 识别语种：列表由 AsrCatalog 驱动（含精简变体的独立条目）
    var aiLanguage by remember { mutableStateOf(aiBridge?.languageCode() ?: "zh") }
    val aiLanguageOptions = remember { runCatching { aiBridge?.languageOptions() }.getOrNull().orEmpty() }
    val aiLanguageLabel = aiLanguageOptions.firstOrNull { it.code == aiLanguage }?.label ?: stringResource(R.string.ai_lang_zh)
    // AI 字幕显示样式（设置面板与播放器弹窗共用 subtitleStyleState）
    val aiStyle = aiBridge?.subtitleStyleState?.value ?: com.onefilm.android.tv.compose.bridge.AiSubtitleStyle()
    fun applyAiStyle(block: (com.onefilm.android.tv.compose.bridge.AiSubtitleStyle) -> com.onefilm.android.tv.compose.bridge.AiSubtitleStyle) {
        val bridge = aiBridge ?: return
        bridge.setSubtitleStyle(block(bridge.subtitleStyle()))
    }
    // AI 翻译端点第二屏（MTranServer / 大模型）的草稿
    var aiEdName by remember { mutableStateOf("") }
    var aiEdUrl by remember { mutableStateOf("") }
    var aiEdKey by remember { mutableStateOf("") }
    var aiEdModel by remember { mutableStateOf("") }
    var aiEdError by remember { mutableStateOf<String?>(null) }
    var aiEdLoading by remember { mutableStateOf(false) }
    var aiEdLines by remember { mutableStateOf<List<ConfigLine>>(emptyList()) }
    var aiEdKeyCleared by remember { mutableStateOf(false) }
    // 一屏标题固定，不能跟着二屏填写的名称变化（与点播/直播接口一致）
    val aiMtranTitle = stringResource(R.string.settings_ai_mtran_title)
    val aiLlmTitle = stringResource(R.string.settings_ai_llm_title)
    var latestVersion by remember { mutableStateOf<String?>(null) }
    var latestVersionNotes by remember { mutableStateOf("") }
    var configMessage by remember { mutableStateOf<String?>(null) }
    var configMessageSuccess by remember { mutableStateOf(true) }
    var configMessageTitle by remember { mutableStateOf<String?>(null) }
    var messageType by remember { mutableStateOf(0) }
    val configRowFocus = remember { List(3) { FocusRequester() } }
    /** 「MTranServer字幕接口」「AI字幕模型接口」两行（messageType 4/5 用）。 */
    val aiEndpointFocus = remember { List(2) { FocusRequester() } }
    val danmakuApiFocus = remember { FocusRequester() }
    val epgRowFocus = remember { FocusRequester() }
    val startupRowFocus = remember { FocusRequester() }
    val blockWordsFocus = remember { FocusRequester() }
    val uaRowFocus = remember { FocusRequester() }
    val contactQrBringIntoView = remember { BringIntoViewRequester() }
    val listState = rememberLazyGridState()
    val firstSettingFocus = remember { FocusRequester() }
    val editFieldFocus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val resContext = LocalContext.current
    /**
     * 从二级页回到设置列表后，把目标行滚回可视区域再请求焦点。
     *
     * LazyVerticalGrid 只组合可视区域内的 item：列表回顶时靠后的行（自定义 UA、屏蔽词）
     * 不在组合树里，FocusRequester 没有附着，requestFocus() 会抛 IllegalStateException
     * 并被 runCatching 吞掉，表现就是「返回/保存后焦点不见了」。这里按进入编辑页时
     * 记录的下标滚回去，并在网格重新布局完成前重试几次，与接口行/弹幕行返回时的处理一致。
     */
    fun restoreRowFocus(index: Int, requester: FocusRequester) {
        scope.launch {
            delay(150)
            if (index >= 0) runCatching { listState.scrollToItem(index) }
            delay(60)
            repeat(6) {
                if (runCatching { requester.requestFocus() }.isSuccess) return@launch
                delay(60)
            }
        }
    }
    /**
     * 按消息/配置类型把焦点还给对应的设置行。
     *
     * <p>三种关闭路径（弹窗「知道了」、弹窗的返回/点外部、二屏返回）都必须走这里，
     * 否则会出现「只有某一条路能恢复焦点」的问题。
     */
    fun rowFocusFor(type: Int): FocusRequester? = when (type) {
        3 -> danmakuApiFocus
        4, 5 -> aiEndpointFocus.getOrNull(type - 4)
        8 -> epgRowFocus
        else -> configRowFocus.getOrNull(type)
    }

    fun restoreConfigRowFocus(type: Int) {
        val target = rowFocusFor(type) ?: return
        scope.launch {
            // 面板刚移除时目标行还没完成组合，先等一帧再要焦点，失败再补一次。
            delay(160)
            runCatching { target.requestFocus() }
            delay(120)
            runCatching { target.requestFocus() }
        }
    }
    BackHandler(enabled = panelMode) {
        when {
            // 系统返回与页内「返回」按钮走同一条恢复路径，否则 UA / 屏蔽词行会丢焦点。
            panelPage == 4 -> {
                panelPage = 0
                restoreRowFocus(uaRowIndex, uaRowFocus)
            }
            panelPage == 2 -> {
                panelPage = 0
                restoreRowFocus(blockWordsRowIndex, blockWordsFocus)
            }
            panelPage == 6 || panelPage == 7 -> {
                val type = if (panelPage == 6) 4 else 5
                panelPage = 0
                restoreConfigRowFocus(type)
            }
            panelPage == 1 -> {
                val type = editType
                if (configLoading) {
                    activeConfigLoadId++
                    dataSource.cancelConfigLoad(type ?: activeConfigLoadType)
                    configLoading = false
                }
                editType = null
                panelPage = 0
                if (type != null) restoreConfigRowFocus(type)
            }
            panelPage == 8 -> {
                panelPage = 0
                restoreConfigRowFocus(8)
            }
            panelPage != 0 -> panelPage = 0
            // 子页（网络接口/系统与外观…）用系统返回先回总览，而不是直接退出设置。
            settingsOpenCategory.value != -1 -> settingsOpenCategory.value = -1
            else -> onRequestClose()
        }
    }
    LaunchedEffect(Unit) {
        // 只请求一次初始焦点：反复请求会在用户已经向下移动后把焦点拽回第一项。
        delay(200)
        runCatching { configRowFocus[0].requestFocus() }
    }
    // 离开设置页时回到总览，避免下次进入停在上一次打开的子页。
    DisposableEffect(Unit) {
        onDispose { settingsOpenCategory.value = -1 }
    }
    // 子页不显示顶部品牌行（预览 05–15 都是「‹ 标题」直接起页）。
    LaunchedEffect(settingsOpenCategory.value) {
        onSubpageChanged(settingsOpenCategory.value >= 0)
    }
    LaunchedEffect(panelPage) {
        // 系统返回从二级编辑页回到列表时，把焦点还给原来的接口行。
        if (panelPage == 0) {
            val type = editType ?: return@LaunchedEffect
            restoreConfigRowFocus(type)
        }
    }
    LaunchedEffect(showContact) {
        // 二维码在“联系我们”上方展开后，把列表上滑，保证整张二维码完整可见。
        if (showContact) {
            delay(180)
            runCatching { contactQrBringIntoView.bringIntoView() }
        }
    }
    LaunchedEffect(Unit) {
        val label = runCatching { dataSource.refreshCacheSize() }.getOrNull().orEmpty()
        if (label.isNotBlank()) snapshot = snapshot.copy(cacheSizeLabel = label)
    }
    LaunchedEffect(Unit) {
        latestVersion = runCatching { dataSource.latestVersion() }.getOrNull().orEmpty()
        latestVersionNotes = runCatching { dataSource.latestVersionNotes() }.getOrNull().orEmpty()
    }
    // 分组默认收起时，必须主动把焦点给第 1 个标题，否则 TV 遥控器第一次按键无处落脚
    val touchDevice = LocalConfiguration.current.screenWidthDp < 600
    LaunchedEffect(panelMode) {
        if (!panelMode) return@LaunchedEffect
        if (touchDevice) return@LaunchedEffect
        repeat(6) {
            delay(120)
            if (runCatching { firstSettingFocus.requestFocus() }.isSuccess) return@LaunchedEffect
        }
    }

    LaunchedEffect(Unit) {
        ServerEventBridge.settings.collect { pushed ->
            val hint = when {
                panelPage == 8 -> "epg"
                panelPage == 1 && editType == 1 -> "live"
                panelPage == 1 && editType == 2 -> "wall"
                panelPage == 1 && editType == 3 -> "danmaku"
                panelPage == 6 -> "mtran"
                panelPage == 7 -> "llm"
                else -> "vod"
            }
            val decision = com.onefilm.android.tv.compose.bridge.RemotePushRules.classifyPushedSetting(pushed, hint)
            val text = decision.text
            when (decision.action) {
                com.onefilm.android.tv.compose.bridge.RemotePushRules.PushAction.SAVE_DANMAKU_API -> {
                    dataSource.setDanmakuApi(text)
                    snapshot = dataSource.load()
                }
                com.onefilm.android.tv.compose.bridge.RemotePushRules.PushAction.SAVE_EPG_URL -> {
                    if (panelPage == 8) {
                        // 当前正在 EPG 编辑页：只填草稿不跳页
                        epgDraft = text
                    } else {
                        dataSource.setEpgUrl(text)
                        snapshot = dataSource.load()
                    }
                }
                com.onefilm.android.tv.compose.bridge.RemotePushRules.PushAction.SAVE_AI_SETTING -> {
                    aiBridge?.let { bridge ->
                        when (decision.kind) {
                            com.onefilm.android.tv.compose.bridge.RemotePushRules.SettingKind.MTRAN_URL -> bridge.setMTranUrl(text)
                            com.onefilm.android.tv.compose.bridge.RemotePushRules.SettingKind.MTRAN_KEY -> bridge.setMTranToken(text)
                            com.onefilm.android.tv.compose.bridge.RemotePushRules.SettingKind.LLM_URL -> bridge.setApiBaseUrl(text)
                            com.onefilm.android.tv.compose.bridge.RemotePushRules.SettingKind.LLM_KEY -> bridge.setApiKey(text)
                            com.onefilm.android.tv.compose.bridge.RemotePushRules.SettingKind.LLM_MODEL -> bridge.setApiModel(text)
                            else -> Unit
                        }
                        aiTranslation = bridge.translationConfig()
                        when (decision.kind) {
                            com.onefilm.android.tv.compose.bridge.RemotePushRules.SettingKind.MTRAN_URL -> if (panelPage == 6) aiEdUrl = text
                            com.onefilm.android.tv.compose.bridge.RemotePushRules.SettingKind.MTRAN_KEY -> if (panelPage == 6) aiEdKey = text
                            com.onefilm.android.tv.compose.bridge.RemotePushRules.SettingKind.LLM_URL -> if (panelPage == 7) aiEdUrl = text
                            com.onefilm.android.tv.compose.bridge.RemotePushRules.SettingKind.LLM_KEY -> if (panelPage == 7) aiEdKey = text
                            com.onefilm.android.tv.compose.bridge.RemotePushRules.SettingKind.LLM_MODEL -> if (panelPage == 7) aiEdModel = text
                            else -> Unit
                        }
                    }
                }
                com.onefilm.android.tv.compose.bridge.RemotePushRules.PushAction.ADDRESS_DRAFT -> {
                    // 回归审计前正确行为：当前打开的是哪个接口编辑页就填进哪个草稿（不按 target 过滤丢弃、不跳页）
                    when (panelPage) {
                    8 -> {
                        epgNameDraft = decision.name
                        epgDraft = text
                        configError = null
                    }
                        6, 7 -> {
                            aiEdName = decision.name
                            aiEdUrl = text
                            configError = null
                        }
                        1 -> {
                            editName = decision.name
                            editUrl = text
                            configError = null
                        }
                        else -> Unit
                    }
                }
                // #key / #model 不写入接口 URL 明文框
                else -> Unit
            }
            // TV 端也给出收到推送的反馈
            TvosToast.show(resContext, resContext.getString(R.string.settings_push_received, pushed.name))
        }
    }

    fun refresh(change: SettingsDataSource.() -> Unit) {
        dataSource.change()
        snapshot = dataSource.load()
    }

    fun openConfig(type: Int, url: String) {
        editType = type
        editUrl = url
        editName = dataSource.configLines(type).firstOrNull { it.current }?.name.orEmpty()
        editLines = runCatching { dataSource.configLines(type) }.getOrDefault(emptyList())
        editDepotLines = if (type == 0) {
            runCatching { dataSource.depotLines() }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        editDepotTitle = runCatching { dataSource.depotName() }.getOrDefault("")
        configError = null
        qrBitmap = null
        scope.launch(kotlinx.coroutines.Dispatchers.Default) {
            val targetParam = when (type) {
            1 -> "live"
            2 -> "wall"
            3 -> "danmaku"
            else -> "vod"
        }
        val pushUrlStr = dataSource.configPushUrl().replace("target=vod", "target=$targetParam")
        val bmp = runCatching { dataSource.qrBitmap(pushUrlStr, 720) }.getOrNull()
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) { qrBitmap = bmp }
        }
        panelPage = 1
    }

    /** 打开 AI 翻译端点第二屏（6 = MTranServer，7 = 大模型）。 */
    fun openAiEndpoint(page: Int) {
        val cfg = aiBridge?.translationConfig() ?: return
        aiEdName = if (page == 6) cfg.mtranName else cfg.llmName
        aiEdUrl = if (page == 6) cfg.mtranUrl else cfg.baseUrl
        aiEdKey = if (page == 6) cfg.mtranToken else cfg.apiKey
        aiEdModel = if (page == 6) "" else cfg.model
        aiEdKeyCleared = false
        aiEdLines = runCatching { dataSource.configLines(if (page == 6) 4 else 5) }.getOrDefault(emptyList())
        aiEdError = null
        qrBitmap = null
        scope.launch(kotlinx.coroutines.Dispatchers.Default) {
            val bmp = runCatching { dataSource.qrBitmap(dataSource.configPushUrl().replace("target=vod", if (page == 6) "target=mtran" else "target=llm"), 720) }.getOrNull()
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) { qrBitmap = bmp }
        }
        panelPage = page
    }

    /** 把第二屏草稿写回设置（按点播接口的方式落成一条已保存线路）。 */
    fun applyAiEndpoint(page: Int): Boolean {
        val bridge = aiBridge ?: return false
        val type = if (page == 6) 4 else 5
        dataSource.saveEndpointLine(type, aiEdName.trim(), aiEdUrl.trim(), aiEdKey, if (page == 6) "" else aiEdModel)
        if (aiEdKeyCleared) dataSource.clearEndpointKey(type, aiEdUrl.trim())
        aiEdKeyCleared = false
        aiTranslation = bridge.translationConfig()
        return true
    }

    fun reportConfig(type: Int, label: String, ok: Boolean, message: String, title: String? = null) {
        messageType = type
        configMessageSuccess = ok
        configMessageTitle = title
        configMessage = if (ok) {
            message.ifBlank { resContext.getString(R.string.settings_load_ok, label) }
        } else {
            resContext.getString(R.string.settings_load_fail, label, message.ifBlank { resContext.getString(R.string.settings_check_url) })
        }
    }

    /**
     * 统一接口加载：15 秒超时后取消底层请求并弹出“重试 / 换线路 / 去配置”弹窗；
     * 加载失败 / 超时都保留原线路（底层事务式加载）。
     */
    fun runConfigLoad(
        type: Int,
        url: String,
        name: String,
        onStart: () -> Unit,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit,
    ) {
        val id = ++activeConfigLoadId
        activeConfigLoadType = type
        onStart()
        fun showFailure(message: String) {
            configLoadFailure = ConfigLoadFailureUi(
                type = type,
                url = url,
                name = name,
                timedOut = ConfigLoadMessages.isTimeout(message),
                detail = ConfigLoadMessages.shortError(message),
                retry = { runConfigLoad(type, url, name, onStart, onSuccess, onFailure) },
            )
        }
        val timeoutJob = scope.launch {
            delay(ConfigLoadMessages.TIMEOUT_MS)
            if (id != activeConfigLoadId) return@launch
            activeConfigLoadId++
            dataSource.cancelConfigLoad(type)
            val message = resContext.getString(R.string.settings_load_timeout)
            onFailure(message)
            showFailure(message)
        }
        dataSource.loadConfig(type, url, name) { ok, message ->
            if (id != activeConfigLoadId) return@loadConfig
            activeConfigLoadId++
            timeoutJob.cancel()
            if (ok) {
                configLoadFailure = null
                onSuccess()
            } else {
                onFailure(message.ifBlank { resContext.getString(R.string.settings_load_failed) })
                showFailure(message)
            }
        }
    }

    fun cancelConfigLoadUi(type: Int) {
        activeConfigLoadId++
        dataSource.cancelConfigLoad(if (type >= 0) type else activeConfigLoadType)
    }

    /** 行尾「加载」：用已保存的端点直接测连接（不改变当前选中的翻译服务）。 */
    fun testAiEndpoint(page: Int) {
        val bridge = aiBridge ?: return
        if (reloadingType != null) return
        val idx = if (page == 6) 4 else 5
        reloadingType = idx
        bridge.testTranslationProvider(if (page == 6) 1 else 2) { ok, detail ->
            reloadingType = null
            reportConfig(
                idx,
                if (page == 6) aiMtranTitle else aiLlmTitle,
                ok,
                detail,
                resContext.getString(R.string.settings_ai_test_title),
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (panelMode) {
                    Modifier
                } else {
                    Modifier.background(
                        Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.background,
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            ),
                        ),
                    )
                },
            )
            .padding(horizontal = 0.dp, vertical = 8.dp),
    ) {
        val type = editType
        when {
            panelPage == 1 && type != null -> ConfigEditPanel(
                type = type,
                name = editName,
                onNameChange = { editName = it },
                url = editUrl,
                onUrlChange = { editUrl = it },
                loading = configLoading,
                error = configError,
                qrBitmap = qrBitmap,
                firstFieldFocus = editFieldFocus,
                savedLines = editLines,
                depotLines = editDepotLines,
                depotTitle = editDepotTitle,
                onLoadSaved = { line ->
                    if (DanmakuSettingRules.isDanmakuType(type)) {
                        // 弹幕接口：直接应用弹幕端点并失效弹幕源缓存，绝不走点播/壁纸接口加载
                        dataSource.applyEndpointLine(3, line.url)
                        com.onefilm.android.tv.compose.feature.player.DanmakuController.invalidate()
                        snapshot = dataSource.load()
                        editLines = runCatching { dataSource.configLines(3) }.getOrDefault(emptyList())
                        editUrl = line.url
                        editName = line.name
                        editType = null
                        panelPage = 0
                        reportConfig(
                            3, resContext.getString(R.string.settings_danmaku_api), true,
                            resContext.getString(R.string.settings_danmaku_saved),
                            resContext.getString(R.string.settings_saved),
                        )
                        restoreConfigRowFocus(3)
                    } else runConfigLoad(
                        type, line.url, line.name,
                        onStart = {
                            configLoading = true
                            configError = null
                        },
                        onSuccess = {
                            configLoading = false
                            onConfigChanged()
                            snapshot = dataSource.load()
                            editType = null
                            panelPage = 0
                            reportConfig(type, line.name.ifBlank { line.url }, true, "")
                            restoreConfigRowFocus(type)
                        },
                        onFailure = { message ->
                            configLoading = false
                            configError = message
                        },
                    )
                },
                onDeleteSaved = deleteLineLabel@{ line ->
                    runCatching { dataSource.deleteConfigLine(type, line.url) }
                    editLines = runCatching { dataSource.configLines(type) }.getOrDefault(emptyList())
                    snapshot = dataSource.load()
                    if (DanmakuSettingRules.isDanmakuType(type)) {
                        // 弹幕删除只刷新弹幕端点，绝不触发 runConfigLoad 或碰壁纸设置
                        com.onefilm.android.tv.compose.feature.player.DanmakuController.invalidate()
                        val cur = editLines.firstOrNull { it.current } ?: editLines.firstOrNull()
                        editUrl = cur?.url.orEmpty()
                        editName = cur?.name.orEmpty()
                        return@deleteLineLabel
                    }
                    // 删掉的是当前接口：自动切到剩余列表的第一条，避免直接变成「无接口」
                    if (line.current) {
                        val next = editLines.firstOrNull()
                        if (next != null) {
                            runConfigLoad(
                                type, next.url, next.name,
                                onStart = {
                                    configLoading = true
                                    configError = null
                                },
                                onSuccess = {
                                    configLoading = false
                                    onConfigChanged()
                                    snapshot = dataSource.load()
                                    editLines = runCatching { dataSource.configLines(type) }
                                        .getOrDefault(emptyList())
                                },
                                onFailure = { message ->
                                    configLoading = false
                                    configError = message
                                },
                            )
                        }
                    }
                },
                onLoadDepot = { line ->
                    runConfigLoad(
                        0, line.url, line.name,
                        onStart = {
                            configLoading = true
                            configError = null
                        },
                        onSuccess = {
                            configLoading = false
                            onConfigChanged()
                            snapshot = dataSource.load()
                            editType = null
                            panelPage = 0
                            reportConfig(0, line.name.ifBlank { line.url }, true, "")
                            restoreConfigRowFocus(0)
                        },
                        onFailure = { message ->
                            configLoading = false
                            configError = message
                        },
                    )
                },
                onSave = {
                    if (DanmakuSettingRules.isDanmakuType(type)) {
                        dataSource.saveEndpointLine(3, editName.trim(), editUrl.trim(), "", "")
                        // 地址变了：清掉源缓存与正在进行的请求，避免继续用旧服务端的结果
                        com.onefilm.android.tv.compose.feature.player.DanmakuController.invalidate()
                        snapshot = dataSource.load()
                        editType = null
                        panelPage = 0
                        reportConfig(
                            3,
                            resContext.getString(R.string.settings_danmaku_api),
                            true,
                            resContext.getString(R.string.settings_danmaku_saved),
                            resContext.getString(R.string.settings_saved),
                        )
                        restoreConfigRowFocus(3)
                    } else {
                        runConfigLoad(
                            type, editUrl.trim(), editName.trim(),
                            onStart = {
                                configLoading = true
                                configError = null
                            },
                            onSuccess = {
                                configLoading = false
                                onConfigChanged()
                                snapshot = dataSource.load()
                                editType = null
                                panelPage = 0
                                restoreConfigRowFocus(type)
                            },
                            onFailure = { message ->
                                configLoading = false
                                configError = message
                            },
                        )
                    }
                },
                onBack = {
                    if (configLoading) {
                        cancelConfigLoadUi(editType ?: activeConfigLoadType)
                        configLoading = false
                    }
                    editType = null
                    panelPage = 0
                    restoreConfigRowFocus(type)
                },
                onReload = {
                    // 行内「加载」收进二屏（预览 05）：弹幕 API 走探活，其余类型直接加载该地址。
                    val target = editUrl.trim()
                    if (target.isBlank()) {
                        TvosToast.show(resContext, resContext.getString(R.string.settings_no_config_url))
                    } else if (DanmakuSettingRules.isDanmakuType(type)) {
                        scope.launch {
                            val result = runCatching { dataSource.probeDanmakuApi(target) }
                                .getOrElse {
                                    com.onefilm.android.tv.compose.bridge.DanmakuProbeResult(false, it.message.orEmpty())
                                }
                            TvosToast.show(
                                resContext,
                                resContext.getString(
                                    if (result.ok) R.string.settings_danmaku_probe_ok else R.string.settings_danmaku_probe_fail,
                                    result.detail,
                                ),
                            )
                        }
                    } else {
                        runConfigLoad(
                            type, target, editName.trim(),
                            onStart = {
                                configLoading = true
                                configError = null
                            },
                            onSuccess = {
                                configLoading = false
                                onConfigChanged()
                                snapshot = dataSource.load()
                                editLines = runCatching { dataSource.configLines(type) }.getOrDefault(emptyList())
                                reportConfig(type, editName.ifBlank { target }, true, "")
                            },
                            onFailure = { message ->
                                configLoading = false
                                configError = message
                            },
                        )
                    }
                },
            )
            panelPage == 4 -> UaEditPanel(
                value = uaDraft,
                onValueChange = { uaDraft = it },
                onSave = {
                    dataSource.setUa(uaDraft)
                    snapshot = dataSource.load()
                    panelPage = 0
                    TvosToast.show(resContext, resContext.getString(R.string.settings_saved))
                    restoreRowFocus(uaRowIndex, uaRowFocus)
                },
                onBack = {
                    panelPage = 0
                    restoreRowFocus(uaRowIndex, uaRowFocus)
                },
            )
            panelPage == 8 -> EpgEditPanel(
                name = epgNameDraft,
                onNameChange = { epgNameDraft = it },
                value = epgDraft,
                onValueChange = { epgDraft = it },
                saved = snapshot.epgSaved,
                qrBitmap = qrBitmap,
                onSelectSaved = { entry ->
                    dataSource.selectEpg(entry.url)
                    snapshot = dataSource.load()
                    epgNameDraft = entry.name
                    epgDraft = entry.url
                },
                onDeleteSaved = { entry ->
                    dataSource.deleteEpg(entry.url)
                    val next = dataSource.load()
                    snapshot = next
                    epgNameDraft = next.epgName
                    epgDraft = next.epgUrl
                },
                onSave = {
                    val trimmed = epgDraft.trim()
                    dataSource.saveEpg(epgNameDraft.trim(), trimmed)
                    val next = dataSource.load()
                    snapshot = next
                    panelPage = 0
                    val applied = next.epgUrl.trim() == trimmed
                    TvosToast.show(
                        resContext,
                        when {
                            !applied -> "EPG 保存未生效，请检查地址格式"
                            trimmed.isEmpty() -> "已清空 EPG 接口（将跟随直播接口）"
                            else -> resContext.getString(R.string.settings_saved)
                        },
                    )
                    restoreConfigRowFocus(8)
                },
                probing = reloadingEpg,
                onProbe = { target ->
                    if (!reloadingEpg) {
                        if (target.isBlank()) {
                            TvosToast.show(resContext, resContext.getString(R.string.settings_epg_probe_fail))
                        } else {
                            reloadingEpg = true
                            scope.launch {
                                val result = runCatching { dataSource.probeEpg(target.trim()) }
                                    .getOrElse { com.onefilm.android.tv.compose.bridge.DanmakuProbeResult(false, it.message.orEmpty()) }
                                reloadingEpg = false
                                val base = resContext.getString(if (result.ok) R.string.settings_epg_probe_ok else R.string.settings_epg_probe_fail)
                                TvosToast.show(resContext, if (result.detail.isBlank()) base else "$base · ${result.detail}")
                            }
                        }
                    }
                },
                onBack = {
                    panelPage = 0
                    restoreConfigRowFocus(8)
                },
            )
            panelPage == 2 -> BlockWordsEditPanel(
                value = blockWordsDraft,
                onValueChange = { blockWordsDraft = it },
                onSave = {
                    dataSource.setDanmakuBlockWords(blockWordsDraft.trim())
                    snapshot = dataSource.load()
                    panelPage = 0
                    restoreRowFocus(blockWordsRowIndex, blockWordsFocus)
                },
                onBack = {
                    panelPage = 0
                    restoreRowFocus(blockWordsRowIndex, blockWordsFocus)
                },
            )
            panelPage == 6 || panelPage == 7 -> {
                val aiPage = panelPage
                val aiType = if (aiPage == 6) 4 else 5
                AiEndpointPanel(
                    title = if (aiPage == 6) aiMtranTitle else aiLlmTitle,
                    name = aiEdName,
                    onNameChange = { aiEdName = it },
                    url = aiEdUrl,
                    onUrlChange = { aiEdUrl = it },
                    urlPlaceholder = if (aiPage == 6) {
                        stringResource(R.string.settings_ai_mtran_url_hint)
                    } else {
                        stringResource(R.string.settings_ai_llm_url_hint)
                    },
                    key = aiEdKey,
                    onKeyChange = {
                        aiEdKey = it
                        aiEdKeyCleared = false
                    },
                    keyPlaceholder = if (aiPage == 6) {
                        stringResource(R.string.settings_ai_mtran_key_hint)
                    } else {
                        stringResource(R.string.settings_ai_llm_key_hint)
                    },
                    hasKey = aiEdKey.isNotBlank(),
                    onClearKey = {
                        aiEdKey = ""
                        aiEdKeyCleared = true
                    },
                    model = if (aiPage == 6) null else aiEdModel,
                    onModelChange = if (aiPage == 6) {
                        null
                    } else {
                        { value: String -> aiEdModel = value }
                    },
                    modelPlaceholder = stringResource(R.string.settings_ai_llm_model_hint),
                    savedLines = aiEdLines,
                    qrBitmap = qrBitmap,
                    error = aiEdError,
                    loading = aiEdLoading,
                    firstFieldFocus = editFieldFocus,
                    onLoadSaved = { line ->
                        dataSource.applyEndpointLine(aiType, line.url)
                        aiTranslation = aiBridge?.translationConfig()
                        panelPage = 0
                        restoreConfigRowFocus(aiType)
                    },
                    onDeleteSaved = { line ->
                        dataSource.deleteConfigLine(aiType, line.url)
                        aiEdLines = runCatching { dataSource.configLines(aiType) }.getOrDefault(emptyList())
                        aiTranslation = aiBridge?.translationConfig()
                        if (line.current) {
                            val cfg = aiTranslation
                            aiEdName = if (aiType == 4) cfg?.mtranName.orEmpty() else cfg?.llmName.orEmpty()
                            aiEdUrl = if (aiType == 4) cfg?.mtranUrl.orEmpty() else cfg?.baseUrl.orEmpty()
                            aiEdKey = if (aiType == 4) cfg?.mtranToken.orEmpty() else cfg?.apiKey.orEmpty()
                            aiEdModel = if (aiType == 4) "" else cfg?.model.orEmpty()
                            aiEdKeyCleared = false
                        }
                    },
                    onSave = {
                        if (applyAiEndpoint(aiPage)) {
                            aiEdError = null
                            aiEdLines = runCatching { dataSource.configLines(aiType) }.getOrDefault(emptyList())
                            panelPage = 0
                            restoreConfigRowFocus(aiType)
                            reportConfig(
                                aiType,
                                if (aiPage == 6) aiMtranTitle else aiLlmTitle,
                                true,
                                resContext.getString(R.string.settings_ai_saved),
                                resContext.getString(R.string.settings_saved),
                            )
                        } else {
                            aiEdError = resContext.getString(R.string.settings_ai_unavailable)
                        }
                    },
                    onCancel = {
                        panelPage = 0
                        restoreConfigRowFocus(aiType)
                    },
                )
            }
            else -> {
                if (settingsOpenCategory.value < 0) {
                    // 总览：网络 / 系统 / 媒体 三个分组，每行带当前值摘要（预览 04）。
                    MobileSettingsOverview(
                        snapshot = snapshot,
                        aiEnabled = aiBridge?.isEnabled() ?: false,
                        savedAddressCount = savedAddressCount,
                        hasTokenEditor = onEditSubtitleToken != null,
                        onOpen = { settingsOpenCategory.value = it },
                    )
                } else Column(Modifier.fillMaxSize()) {
                MobileSettingsHeader(
                    title = settingsCategoryTitle(settingsOpenCategory.value),
                    onBack = { settingsOpenCategory.value = -1 },
                )
                // 跨端配置迁移/数据同步弹窗状态（手机原生弹窗）
                var mobileLanInput by remember { mutableStateOf<String?>(null) }
                var mobileLanAddrDraft by remember { mutableStateOf("") }
                var mobileLanTokenDraft by remember { mutableStateOf("") }
                var mobileBundleConfirm by remember { mutableStateOf<com.onefilm.android.tv.compose.bridge.ConfigBundleV1?>(null) }
                val mobileLanScope = rememberCoroutineScope()
                // 与 TV 同一套 2 列设置布局。
                MobileSettingsGroupList(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                ) {
            if (settingsOpenCategory.value == 1) {
            item(span = { GridItemSpan(maxLineSpan) }) {
            ConfigBlock(
                modifier = Modifier.fillMaxWidth(),
                title = stringResource(R.string.settings_vod_url),
                value = snapshot.configUrl,
                loading = reloadingType == 0,
                initialFocus = configRowFocus[0],
                onEdit = { openConfig(0, snapshot.configUrl) },
                onReload = {
                    val url = snapshot.configUrl
                    if (url.isNotBlank()) {
                        runConfigLoad(
                            0, url, "",
                            onStart = { reloadingType = 0 },
                            onSuccess = {
                                reloadingType = null
                                onConfigChanged()
                                snapshot = dataSource.load()
                                reportConfig(0, resContext.getString(R.string.settings_vod_url), true, "")
                            },
                            onFailure = { reloadingType = null },
                        )
                    } else {
                        reportConfig(0, resContext.getString(R.string.settings_vod_url), false, resContext.getString(R.string.settings_no_config_url))
                    }
                },
            )
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
            ConfigBlock(
                modifier = Modifier.fillMaxWidth(),
                title = stringResource(R.string.settings_live_url),
                value = snapshot.liveConfigUrl,
                loading = reloadingType == 1,
                initialFocus = configRowFocus[1],
                onEdit = { openConfig(1, snapshot.liveConfigUrl) },
                onReload = {
                    val url = snapshot.liveConfigUrl
                    if (url.isNotBlank()) {
                        runConfigLoad(
                            1, url, "",
                            onStart = { reloadingType = 1 },
                            onSuccess = {
                                reloadingType = null
                                onConfigChanged()
                                snapshot = dataSource.load()
                                reportConfig(1, resContext.getString(R.string.settings_live_url), true, "")
                            },
                            onFailure = { reloadingType = null },
                        )
                    } else {
                        reportConfig(1, resContext.getString(R.string.settings_live_url), false, resContext.getString(R.string.settings_no_config_url))
                    }
                },
            )
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
            ConfigBlock(
                modifier = Modifier.fillMaxWidth(),
                title = stringResource(R.string.settings_epg_url),
                value = snapshot.epgUrl.ifBlank { stringResource(R.string.settings_epg_follow) },
                loading = reloadingEpg,
                initialFocus = epgRowFocus,
                onEdit = {
                    epgNameDraft = snapshot.epgName
                    epgDraft = snapshot.epgUrl
                    qrBitmap = null
        scope.launch(kotlinx.coroutines.Dispatchers.Default) {
            val bmp = runCatching { dataSource.qrBitmap(dataSource.configPushUrl(), 720) }.getOrNull()
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main.immediate) { qrBitmap = bmp }
        }
                    panelPage = 8
                },
                onReload = {
                    if (!reloadingEpg) {
                        val target = snapshot.epgUrl.trim().ifEmpty { snapshot.liveConfigUrl.trim() }
                        if (target.isEmpty()) {
                            TvosToast.show(resContext, resContext.getString(R.string.settings_epg_probe_fail))
                            restoreConfigRowFocus(8)
                        } else {
                            reloadingEpg = true
                            scope.launch {
                                val result = runCatching { dataSource.probeEpg(target) }
                                    .getOrElse {
                                        com.onefilm.android.tv.compose.bridge.DanmakuProbeResult(false, it.message.orEmpty())
                                    }
                                reloadingEpg = false
                                val base = resContext.getString(
                                    if (result.ok) R.string.settings_epg_probe_ok else R.string.settings_epg_probe_fail,
                                )
                                val text = if (result.detail.isBlank()) base else "$base · ${result.detail}"
                                TvosToast.show(resContext, text)
                                // Toast 之后焦点不会自动回来，显式还给 EPG 行
                                restoreConfigRowFocus(8)
                            }
                        }
                    }
                },
            )
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
            ConfigBlock(
                modifier = Modifier.fillMaxWidth(),
                title = stringResource(R.string.settings_wall_url),
                value = snapshot.wallConfigUrl,
                loading = reloadingType == 2,
                initialFocus = configRowFocus[2],
                onEdit = { openConfig(2, snapshot.wallConfigUrl) },
                onReload = {
                    val url = snapshot.wallConfigUrl
                    if (url.isNotBlank()) {
                        runConfigLoad(
                            2, url, "",
                            onStart = { reloadingType = 2 },
                            onSuccess = {
                                reloadingType = null
                                onConfigChanged()
                                snapshot = dataSource.load()
                                reportConfig(2, resContext.getString(R.string.settings_wall_url), true, "")
                            },
                            onFailure = { reloadingType = null },
                        )
                    } else {
                        reportConfig(2, resContext.getString(R.string.settings_wall_url), false, resContext.getString(R.string.settings_no_config_url))
                    }
                },
            )
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
            ConfigBlock(
                modifier = Modifier.fillMaxWidth(),
                title = stringResource(R.string.settings_danmaku_api),
                value = snapshot.danmakuApi.ifBlank { stringResource(R.string.settings_danmaku_api_default) },
                loading = reloadingDanmaku,
                initialFocus = danmakuApiFocus,
                onEdit = {
                    openConfig(3, snapshot.danmakuApi)
                },
                onReload = {
                    if (!reloadingDanmaku) {
                        val target = snapshot.danmakuApi.trim()
                        if (target.isEmpty()) {
                            reportConfig(
                                3,
                                resContext.getString(R.string.settings_danmaku_api),
                                false,
                                resContext.getString(R.string.settings_danmaku_probe_empty),
                            )
                        } else {
                            reloadingDanmaku = true
                            scope.launch {
                                val result = runCatching { dataSource.probeDanmakuApi(target) }
                                    .getOrElse { error ->
                                        com.onefilm.android.tv.compose.bridge.DanmakuProbeResult(
                                            false,
                                            error.message.orEmpty(),
                                        )
                                    }
                                reloadingDanmaku = false
                                reportConfig(
                                    3,
                                    resContext.getString(R.string.settings_danmaku_api),
                                    result.ok,
                                    if (result.ok) {
                                        resContext.getString(R.string.settings_danmaku_probe_ok, result.detail)
                                    } else {
                                        resContext.getString(R.string.settings_danmaku_probe_fail, result.detail)
                                    },
                                )
                            }
                        }
                    }
                },
            )
            }
            // AI 翻译服务端点：与「点播接口」同一套（输入框 + 加载；点行进入第二屏）
            item(key = "settings-ai-mtran", span = { GridItemSpan(maxLineSpan) }) {
            ConfigBlock(
                modifier = Modifier.fillMaxWidth(),
                title = aiMtranTitle,
                value = aiTranslation?.mtranUrl.orEmpty(),
                loading = reloadingType == 4,
                initialFocus = aiEndpointFocus[0],
                onEdit = { openAiEndpoint(6) },
                onReload = { testAiEndpoint(6) },
            )
            }
            item(key = "settings-ai-llm", span = { GridItemSpan(maxLineSpan) }) {
            ConfigBlock(
                modifier = Modifier.fillMaxWidth(),
                title = aiLlmTitle,
                value = aiTranslation?.baseUrl.orEmpty(),
                loading = reloadingType == 5,
                initialFocus = aiEndpointFocus[1],
                onEdit = { openAiEndpoint(7) },
                onReload = { testAiEndpoint(7) },
            )
            }

                        item(span = { GridItemSpan(maxLineSpan) }, groupTitle = true) {
                MobileSettingsGroup("跨端协同（局域网同步/迁移）")
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                SettingsPanelRow {
                    ActionRow(
                        title = "跨端配置迁移",
                        value = "从对端导入非敏感配置",
                        onClick = { mobileLanInput = "bundle" },
                    )
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                SettingsPanelRow {
                    ActionRow(
                        title = "跨端数据同步",
                        value = "同步进度/收藏/历史",
                        onClick = { mobileLanInput = "sync" },
                    )
                }
            }
}
            if (settingsOpenCategory.value == 2) {
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ActionRow(
                    title = stringResource(R.string.settings_startup_title),
                    value = if (snapshot.startupTarget == 1) {
                        stringResource(R.string.settings_startup_live)
                    } else {
                        stringResource(R.string.settings_startup_vod)
                    },
                    modifier = Modifier.focusRequester(startupRowFocus),
                ) { showStartupDialog = true }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_theme_title),
                    subtitle = stringResource(R.string.settings_theme_default_hint),
                    options = listOf(
                        stringResource(R.string.settings_theme_light) to (snapshot.themeMode == 0),
                        stringResource(R.string.settings_theme_dark) to (snapshot.themeMode == 1),
                        stringResource(R.string.settings_theme_system) to (snapshot.themeMode == 2),
                    ),
                ) { index ->
                    refresh { setThemeMode(index) }
                    ThemeController.apply(index)
                }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ActionRow(stringResource(R.string.settings_wall_switch), snapshot.wallpaperLabel) { refresh { cycleWallpaper() } }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_poster_style_title),
                    subtitle = if (snapshot.posterStyle == 1) {
                        stringResource(R.string.settings_poster_style_horizontal)
                    } else {
                        stringResource(R.string.settings_poster_style_vertical)
                    },
                    options = listOf(
                        stringResource(R.string.settings_poster_style_vertical) to (snapshot.posterStyle == 0),
                        stringResource(R.string.settings_poster_style_horizontal) to (snapshot.posterStyle == 1),
                    ),
                ) { index ->
                    refresh { setPosterStyle(index) }
                    PosterStyleController.apply(index)
                    if (index == 1) showPosterStyleHint = true
                }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                SwitchRow(stringResource(R.string.settings_incognito), stringResource(R.string.settings_no_history), snapshot.incognito) {
                    refresh { setIncognito(it) }
                }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                // DoH：弹窗选择（与启动页同一套弹窗），第一项固定是「跟随配置」
                val dohPresets = remember(snapshot.dohLabel) {
                    runCatching { dataSource.dohOptions() }.getOrDefault(emptyList())
                }
                val followLabel = stringResource(R.string.settings_follow_config)
                val dohLabels = listOf(followLabel) + dohPresets.map { it.first }
                ChoiceRow(
                    title = "DoH",
                    subtitle = snapshot.dohLabel.ifBlank { followLabel },
                    options = dohLabels.mapIndexed { index, label ->
                        label to if (index == 0) snapshot.dohLabel.isBlank() else label == snapshot.dohLabel
                    },
                ) { index ->
                    if (index == 0) {
                        refresh { setDoh("") }
                    } else {
                        dohPresets.getOrNull(index - 1)?.let { preset ->
                            refresh { setDoh(preset.second) }
                        }
                    }
                }
            }
            }
            item(span = { GridItemSpan(maxLineSpan) }, standalone = true) {
                // 界面语言：分段控件 + 溢出胶囊（预览 07），不再就地展开长列表。
                val languageTags = com.onefilm.android.tv.compose.bridge.LanguageBridge.tags()
                val languageCurrent = com.onefilm.android.tv.compose.bridge.LanguageBridge.current()
                val segCount = minOf(4, languageTags.size)
                val currentIndex = languageTags.indexOf(languageCurrent)
                Column(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                    MobileSettingsGroup(stringResource(R.string.settings_language_title))
                    MobileSettingsSeg(
                        options = languageTags.take(segCount).map {
                            com.onefilm.android.tv.compose.bridge.LanguageBridge.labelOf(it).substringBefore(" / ")
                        },
                        selectedIndex = if (currentIndex < segCount) currentIndex else -1,
                        onSelect = { index ->
                            languageTags.getOrNull(index)?.let {
                                com.onefilm.android.tv.compose.bridge.LanguageBridge.apply(it)
                            }
                        },
                    )
                    if (languageTags.size > segCount) {
                        FlowRow(
                            Modifier.fillMaxWidth().padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            languageTags.drop(segCount).forEach { tag ->
                                MobileSettingsTag(
                                    text = com.onefilm.android.tv.compose.bridge.LanguageBridge.labelOf(tag).substringBefore(" / "),
                                    selected = tag == languageCurrent,
                                    onClick = { com.onefilm.android.tv.compose.bridge.LanguageBridge.apply(tag) },
                                )
                            }
                        }
                    }
                }
            }

            // AI 实时影视字幕同步翻译：全部设置项直接内联在主面板（与其它设置一致，不再进二级页）
            }
            if (settingsOpenCategory.value == 3) {
            item(key = "settings-ai-switch", span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                val aiReady = runCatching { dataSource.aiSubtitleAvailable() }.getOrDefault(false)
                SwitchRow(
                    title = stringResource(R.string.settings_ai_subtitle_enabled),
                    subtitle = stringResource(R.string.settings_ai_subtitle_enabled_hint),
                    checked = snapshot.aiSubtitleEnabled && aiReady,
                ) { on ->
                    if (on && !aiReady) {
                        TvosToast.show(resContext, "请先下载当前语种的识别模型后再开启实时识别（每次启动 App 默认关闭）")
                    } else {
                        dataSource.setAiSubtitleEnabled(on)
                        snapshot = dataSource.load()
                    }
                }
            }
            }
            // 识别语言 + 识别模型：状态框 + 行尾独立按钮框（与「网络接口」一致）
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_ai_language),
                    subtitle = aiLanguageLabel,
                    options = aiLanguageOptions.map { it.label to (it.code == aiLanguage) },
                ) { index ->
                    val option = aiLanguageOptions.getOrNull(index)
                    if (option != null && option.code != aiLanguage) {
                        aiLanguage = option.code
                        aiBridge?.setLanguage(option.code)
                        aiInstalled = aiModelBridge?.isInstalled() ?: false
                        aiDownloadError = null
                    }
                }
            }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                // 模型行只做信息展示，下载动作拆成下面的主按钮（预览 08）。
                SettingsPanelRow {
                    val downloadingModel = aiModelBridge?.downloading?.value ?: false
                    val modelText = when {
                        downloadingModel ->
                            aiLanguageLabel + " · 下载中 " + (aiModelBridge?.progressPct?.value ?: 0) + "%"
                        aiInstalled ->
                            aiLanguageLabel + " · 已安装 · %.1f MB".format((aiModelBridge?.installedBytes() ?: 0L) / 1048576.0)
                        else -> aiLanguageLabel + " · 未安装"
                    }
                    Row(
                        Modifier.fillMaxSize().padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.settings_ai_subtitle_model),
                            fontSize = 13.5.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = modelText,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }, standalone = true) {
                if (aiModelBridge != null) {
                    val downloadingModel = aiModelBridge.downloading.value
                    val totalMb = (aiModelBridge.totalBytes / 1048576L).toInt()
                    SettingsButton(
                        text = when {
                            downloadingModel -> aiModelBridge.progressPct.value.toString() + "%"
                            aiInstalled -> stringResource(R.string.settings_ai_subtitle_delete)
                            totalMb > 0 -> stringResource(R.string.settings_ai_download_pack, totalMb)
                            else -> stringResource(R.string.settings_ai_download_pack_plain)
                        },
                        primary = !aiInstalled,
                        danger = aiInstalled,
                        enabled = !downloadingModel,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (!downloadingModel) {
                                if (aiInstalled) {
                                    showDeleteAiModelConfirm = true
                                } else {
                                    aiDownloadError = null
                                    aiModelBridge.download(
                                        onProgress = { _, _ -> },
                                        onDone = { ok, message ->
                                            aiInstalled = ok
                                            aiDownloadError = message
                                        },
                                    )
                                }
                            }
                        },
                    )
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }, standalone = true) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.settings_ai_subtitle_privacy),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 2.dp),
                )
                val aiErr = aiDownloadError
                if (aiErr != null) {
                    Text(
                        stringResource(R.string.settings_ai_subtitle_failed, aiErr),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(start = 2.dp),
                    )
                } else if (aiModelBridge != null && !aiInstalled) {
                    Text(
                        stringResource(R.string.settings_ai_subtitle_unavailable),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(start = 2.dp),
                    )
                }
            }
            }
            val aiTr = aiTranslation
            if (aiBridge != null && aiTr != null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
            SettingsPanelRow {
                SwitchRow(
                    title = stringResource(R.string.settings_ai_subtitle_translate),
                    subtitle = stringResource(R.string.settings_ai_subtitle_translate_hint),
                    checked = aiTr.enabled,
                ) { on ->
                    aiBridge.setTranslationEnabled(on)
                    aiTestResult = null
                    aiTranslation = aiBridge.translationConfig()
                }
            }
            }
            if (aiTr.enabled) {
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_ai_subtitle_provider),
                    subtitle = aiProviderLabel(aiTr.provider),
                    options = listOf(
                        stringResource(R.string.settings_ai_subtitle_provider_default) to (aiTr.provider == 0),
                        stringResource(R.string.settings_ai_subtitle_provider_mtran) to (aiTr.provider == 1),
                        stringResource(R.string.settings_ai_subtitle_provider_openai) to (aiTr.provider == 2),
                        stringResource(R.string.settings_ai_subtitle_provider_tencent) to (aiTr.provider == 3),
                        stringResource(R.string.settings_ai_subtitle_provider_bing) to (aiTr.provider == 4),
                    ),
                ) { index ->
                    // 下标 → provider 值（目前一一对应，保留映射方便以后增删通道）。
                    aiBridge.setTranslationProvider(listOf(0, 1, 2, 3, 4).getOrElse(index) { 0 })
                    aiTestResult = null
                    aiTranslation = aiBridge.translationConfig()
                }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_ai_subtitle_mode),
                    subtitle = if (aiTr.mode == 1) {
                        stringResource(R.string.settings_ai_subtitle_mode_translated)
                    } else {
                        stringResource(R.string.settings_ai_subtitle_mode_bilingual)
                    },
                    options = listOf(
                        stringResource(R.string.settings_ai_subtitle_mode_bilingual) to (aiTr.mode == 0),
                        stringResource(R.string.settings_ai_subtitle_mode_translated) to (aiTr.mode == 1),
                    ),
                ) { index ->
                    aiBridge.setSubtitleMode(index)
                    aiTranslation = aiBridge.translationConfig()
                }
            }
            }
            if (aiTr.provider != 0) {
                item(span = { GridItemSpan(maxLineSpan) }, standalone = true) {
                    Text(
                        stringResource(R.string.settings_ai_endpoint_hint),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 2.dp),
                    )
                }
            }
            if (aiTr.provider == 2) {
                    item(span = { GridItemSpan(1) }) {
                    SettingsPanelRow {
                        SwitchRow(
                            title = stringResource(R.string.settings_ai_subtitle_thinking),
                            subtitle = stringResource(R.string.settings_ai_subtitle_thinking_hint),
                            checked = aiTr.thinking,
                        ) { on ->
                            aiBridge.setThinkingEnabled(on)
                            aiTranslation = aiBridge.translationConfig()
                        }
                    }
                    }
                    item(span = { GridItemSpan(1) }) {
                    SettingsPanelRow {
                        SwitchRow(
                            title = stringResource(R.string.settings_ai_subtitle_context),
                            subtitle = stringResource(R.string.settings_ai_subtitle_context_hint),
                            checked = aiTr.context,
                        ) { on ->
                            aiBridge.setContextEnabled(on)
                            aiTranslation = aiBridge.translationConfig()
                        }
                    }
                    }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ActionRow(
                    title = if (aiTesting) stringResource(R.string.settings_ai_subtitle_testing) else stringResource(R.string.settings_ai_subtitle_test),
                    value = aiTestResult.orEmpty(),
                    onClick = {
                        if (!aiTesting) {
                            aiTesting = true
                            aiTestResult = null
                            aiBridge.testTranslation { ok, detail ->
                                aiTesting = false
                                aiTestResult = (if (ok) "✓ " else "✗ ") + detail
                            }
                        }
                    },
                )
            }
            }
            item(span = { GridItemSpan(maxLineSpan) }, standalone = true) {
                Text(
                    stringResource(R.string.settings_ai_subtitle_test_hint),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 2.dp),
                )
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                val positions = listOf(
                    -40, -20, 0, 20, 40, 60, 80,
                    com.onefilm.android.tv.compose.bridge.AI_SUBTITLE_POSITION_CENTER,
                )
                val centered = aiStyle.offsetDp ==
                    com.onefilm.android.tv.compose.bridge.AI_SUBTITLE_POSITION_CENTER
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_ai_style_position),
                    subtitle = com.onefilm.android.tv.compose.bridge.aiSubtitlePositionLabel(aiStyle.offsetDp) +
                        (if (centered) "" else " dp"),
                    options = positions.map {
                        com.onefilm.android.tv.compose.bridge.aiSubtitlePositionLabel(it) to
                            (aiStyle.offsetDp == it)
                    },
                ) { index -> applyAiStyle { it.copy(offsetDp = positions[index]) } }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_ai_style_color),
                    subtitle = listOf(
                        stringResource(R.string.ai_color_white),
                        stringResource(R.string.ai_color_red),
                        stringResource(R.string.ai_color_green),
                        stringResource(R.string.ai_color_yellow),
                        stringResource(R.string.ai_color_random),
                    ).getOrElse(aiStyle.color) { "" },
                    options = listOf(
                        stringResource(R.string.ai_color_white) to (aiStyle.color == 0),
                        stringResource(R.string.ai_color_red) to (aiStyle.color == 1),
                        stringResource(R.string.ai_color_green) to (aiStyle.color == 2),
                        stringResource(R.string.ai_color_yellow) to (aiStyle.color == 3),
                        stringResource(R.string.ai_color_random) to (aiStyle.color == 4),
                    ),
                ) { index -> applyAiStyle { it.copy(color = index) } }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                val sizes = listOf(0.8f, 1.0f, 1.2f, 1.4f, 1.6f)
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_ai_style_size),
                    subtitle = "%.1fx".format(aiStyle.sizeScale),
                    options = sizes.map { "%.1fx".format(it) to (kotlin.math.abs(aiStyle.sizeScale - it) < 0.01f) },
                ) { index -> applyAiStyle { it.copy(sizeScale = sizes[index]) } }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_ai_style_stroke),
                    subtitle = listOf(
                        stringResource(R.string.ai_stroke_shadow),
                        stringResource(R.string.ai_stroke_outline),
                        stringResource(R.string.ai_stroke_none),
                    ).getOrElse(aiStyle.stroke) { "" },
                    options = listOf(
                        stringResource(R.string.ai_stroke_shadow) to (aiStyle.stroke == 0),
                        stringResource(R.string.ai_stroke_outline) to (aiStyle.stroke == 1),
                        stringResource(R.string.ai_stroke_none) to (aiStyle.stroke == 2),
                    ),
                ) { index -> applyAiStyle { it.copy(stroke = index) } }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_ai_style_bold),
                    subtitle = if (aiStyle.bold) stringResource(R.string.settings_on)
                    else stringResource(R.string.settings_off),
                    options = listOf(
                        stringResource(R.string.settings_off) to !aiStyle.bold,
                        stringResource(R.string.settings_on) to aiStyle.bold,
                    ),
                ) { index -> applyAiStyle { it.copy(bold = index == 1) } }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_ai_style_font),
                    subtitle = listOf(
                        stringResource(R.string.ai_font_default),
                        stringResource(R.string.ai_font_round),
                        stringResource(R.string.ai_font_serif),
                    ).getOrElse(aiStyle.font) { "" },
                    options = listOf(
                        stringResource(R.string.ai_font_default) to (aiStyle.font == 0),
                        stringResource(R.string.ai_font_round) to (aiStyle.font == 1),
                        stringResource(R.string.ai_font_serif) to (aiStyle.font == 2),
                    ),
                ) { index -> applyAiStyle { it.copy(font = index) } }
            }
            }
            }
            }

            }
            if (settingsOpenCategory.value == 4) {
            item(span = { GridItemSpan(maxLineSpan) }, standalone = true) {
                // 实时预览：同步字幕样式模式、颜色、描边粗细、字号与位置（与实际播放器字幕渲染口径一致）。
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF222428))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .height(110.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    val previewMode = snapshot.subtitleStyle
                    val previewColor = when {
                        previewMode != 2 -> Color.White
                        snapshot.subtitleColorLabel.startsWith("黄") -> Color(0xFFFFFF00)
                        snapshot.subtitleColorLabel.startsWith("青") -> Color(0xFF00E5FF)
                        snapshot.subtitleColorLabel.startsWith("绿") -> Color(0xFF76FF03)
                        snapshot.subtitleColorLabel.startsWith("橙") -> Color(0xFFFF9800)
                        else -> Color.White
                    }
                    val strokeW = when (previewMode) {
                        2 -> snapshot.subtitleEdgeWidth.coerceIn(0f, 6f)
                        1 -> 1.6f
                        else -> 0.8f
                    }
                    val sampleTxt = stringResource(R.string.settings_subtitle_preview_sample)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = (26f - snapshot.subtitlePosition.coerceIn(-20f, 40f) * 0.35f).coerceIn(8f, 36f).dp),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        if (strokeW > 0.05f) {
                            androidx.compose.material3.Text(
                                text = sampleTxt,
                                style = androidx.compose.ui.text.TextStyle(
                                    fontSize = (14f * snapshot.subtitleScale).sp,
                                    color = Color(0xFF111111),
                                    drawStyle = androidx.compose.ui.graphics.drawscope.Stroke(width = with(androidx.compose.ui.platform.LocalDensity.current) { (strokeW * 2.6f).dp.toPx() }, join = androidx.compose.ui.graphics.StrokeJoin.Round),
                                ),
                                textAlign = TextAlign.Center,
                            )
                        }
                        androidx.compose.material3.Text(
                            text = sampleTxt,
                            fontSize = (14f * snapshot.subtitleScale).sp,
                            color = previewColor,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_subtitle_position),
                    subtitle = snapshot.subtitlePosition.toInt().toString(),
                    options = listOf(-5f, 0f, 5f, 10f, 20f).map {
                        it.toInt().toString() to (snapshot.subtitlePosition == it)
                    },
                ) { index -> refresh { setSubtitlePosition(listOf(-5f, 0f, 5f, 10f, 20f)[index]) } }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ActionRow(stringResource(R.string.settings_subtitle_color), snapshot.subtitleColorLabel) { refresh { cycleSubtitleColor() } }
            }
            }
            if (onEditSubtitleToken != null) {
                item(span = { GridItemSpan(1) }) {
                SettingsPanelRow {
                    val tokenLabel = remember(subtitleTokenSavedVersion, snapshot) {
                        if (runCatching { dataSource.getSubtitleSearchToken() }.getOrNull().isNullOrBlank()) "未设置" else "已设置"
                    }
                    ActionRow(
                        title = "字幕搜索 Token",
                        value = tokenLabel,
                        onClick = { onEditSubtitleToken.invoke() },
                    )
                }
                }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_subtitle_outline),
                    options = listOf(0f, 1f, 2f, 4f).map {
                        "%.0f".format(it) to (snapshot.subtitleEdgeWidth == it)
                    },
                ) { index -> refresh { setSubtitleEdgeWidth(listOf(0f, 1f, 2f, 4f)[index]) } }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_subtitle_size),
                    subtitle = "%.1fx".format(snapshot.subtitleScale),
                    options = listOf(0.8f, 1.0f, 1.2f, 1.5f).map {
                        "%.1fx".format(it) to (snapshot.subtitleScale == it)
                    },
                ) { index -> refresh { setSubtitleScale(listOf(0.8f, 1.0f, 1.2f, 1.5f)[index]) } }
            }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_subtitle_style),
                    subtitle = stringResource(R.string.settings_style_choices),
                    options = listOf(
                        stringResource(R.string.settings_original) to (snapshot.subtitleStyle == 0),
                        stringResource(R.string.settings_system) to (snapshot.subtitleStyle == 1),
                        stringResource(R.string.settings_custom) to (snapshot.subtitleStyle == 2),
                    ),
                ) { index -> refresh { setSubtitleStyle(index) } }
            }
            }

            }
            if (settingsOpenCategory.value == 5) {
            item(span = { GridItemSpan(maxLineSpan) }, groupTitle = true) {
                MobileSettingsGroup(stringResource(R.string.settings_group_show))
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                SwitchRow(stringResource(R.string.settings_danmaku_show), stringResource(R.string.settings_load_danmaku), snapshot.danmakuShow) {
                    refresh { setDanmakuShow(it) }
                }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                SwitchRow(stringResource(R.string.settings_danmaku_load), stringResource(R.string.settings_danmaku_load_desc), snapshot.danmakuLoad) {
                    refresh { setDanmakuLoad(it) }
                }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                SwitchRow(stringResource(R.string.settings_danmaku_auto), stringResource(R.string.settings_danmaku_auto_desc), snapshot.danmakuAuto) {
                    refresh { setDanmakuAuto(it) }
                }
            }
            }
            item(span = { GridItemSpan(maxLineSpan) }, groupTitle = true) {
                MobileSettingsGroup(stringResource(R.string.settings_group_look))
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_danmaku_size),
                    options = listOf(0.8f, 1.0f, 1.2f, 1.5f).map {
                        "%.1fx".format(it) to (snapshot.danmakuScale == it)
                    },
                ) { index -> refresh { setDanmakuScale(listOf(0.8f, 1.0f, 1.2f, 1.5f)[index]) } }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_danmaku_opacity),
                    options = listOf(0f, 0.25f, 0.5f, 0.7f).map {
                        "${(it * 100).toInt()}%" to (snapshot.danmakuTransparency == it)
                    },
                ) { index -> refresh { setDanmakuTransparency(listOf(0f, 0.25f, 0.5f, 0.7f)[index]) } }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_danmaku_style),
                    options = listOf(
                        stringResource(R.string.settings_danmaku_style_stroke) to (snapshot.danmakuStyle == 1),
                        stringResource(R.string.settings_danmaku_style_shadow) to (snapshot.danmakuStyle == 2),
                        stringResource(R.string.settings_danmaku_style_projection) to (snapshot.danmakuStyle == 3),
                        stringResource(R.string.settings_danmaku_style_none) to (snapshot.danmakuStyle == 0),
                    ),
                ) { index -> refresh { setDanmakuStyle(listOf(1, 2, 3, 0)[index]) } }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_danmaku_color),
                    options = listOf(
                        stringResource(R.string.settings_danmaku_color_default) to (snapshot.danmakuColorMode == 0),
                        stringResource(R.string.settings_danmaku_color_override) to (snapshot.danmakuColorMode == 1),
                        stringResource(R.string.settings_danmaku_color_random) to (snapshot.danmakuColorMode == 2),
                        stringResource(R.string.settings_danmaku_color_colorful) to (snapshot.danmakuColorMode == 3),
                        stringResource(R.string.settings_danmaku_color_gradient) to (snapshot.danmakuColorMode == 4),
                    ),
                ) { index -> refresh { setDanmakuColorMode(index) } }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                SwitchRow(stringResource(R.string.settings_danmaku_bold), "", snapshot.danmakuBold) {
                    refresh { setDanmakuBold(it) }
                }
            }
            }
            item(span = { GridItemSpan(maxLineSpan) }, groupTitle = true) {
                MobileSettingsGroup(stringResource(R.string.settings_group_behavior))
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_danmaku_speed),
                    options = listOf(6000L, 8000L, 10000L).map {
                        "${it / 1000}s" to (snapshot.danmakuDurationMs == it)
                    },
                ) { index -> refresh { setDanmakuDuration(listOf(6000L, 8000L, 10000L)[index]) } }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_scroll_lines),
                    options = listOf(0, 4, 8, 12).map {
                        (if (it == 0) stringResource(R.string.settings_danmaku_auto_rows) else stringResource(R.string.settings_rows, it)) to (snapshot.danmakuLines == it)
                    },
                ) { index -> refresh { setDanmakuLines(listOf(0, 4, 8, 12)[index]) } }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_danmaku_top_lines),
                    options = listOf(0, 1, 2, 3, 5).map {
                        (if (it == 0) stringResource(R.string.settings_danmaku_auto_rows) else stringResource(R.string.settings_rows, it)) to (snapshot.danmakuTopLines == it)
                    },
                ) { index -> refresh { setDanmakuTopLines(listOf(0, 1, 2, 3, 5)[index]) } }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_danmaku_bottom_lines),
                    options = listOf(0, 1, 2, 3, 5).map {
                        (if (it == 0) stringResource(R.string.settings_danmaku_auto_rows) else stringResource(R.string.settings_rows, it)) to (snapshot.danmakuBottomLines == it)
                    },
                ) { index -> refresh { setDanmakuBottomLines(listOf(0, 1, 2, 3, 5)[index]) } }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_danmaku_time_offset),
                    options = listOf(-2000L, -1000L, 0L, 1000L, 2000L).map {
                        (if (it > 0) "+" else "") + "${it / 1000}s" to (snapshot.danmakuTimeOffsetMs == it)
                    },
                ) { index -> refresh { setDanmakuTimeOffsetMs(listOf(-2000L, -1000L, 0L, 1000L, 2000L)[index]) } }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_danmaku_max_on_screen),
                    options = listOf(50, 100, 150, 200, 300).map { "$it" to (snapshot.danmakuMaxOnScreen == it) },
                ) { index -> refresh { setDanmakuMaxOnScreen(listOf(50, 100, 150, 200, 300)[index]) } }
            }
            }
            item(key = "settings-block-words", span = { GridItemSpan(maxLineSpan) }) {
            SettingsPanelRow {
                ActionRow(
                    stringResource(R.string.settings_danmaku_block),
                    snapshot.danmakuBlockWords.ifBlank { stringResource(R.string.settings_not_set) },
                    modifier = Modifier.focusRequester(blockWordsFocus),
                ) {
                    // 记住本行在列表中的下标，返回时先用它滚回可视区域再要焦点。
                    blockWordsRowIndex = listState.layoutInfo.visibleItemsInfo
                        .firstOrNull { it.key == "settings-block-words" }?.index ?: -1
                    blockWordsDraft = snapshot.danmakuBlockWords
                    panelPage = 2
                }
            }
            }

            }
            if (settingsOpenCategory.value == 6) {
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                SwitchRow(
                    stringResource(R.string.settings_adblock),
                    stringResource(R.string.settings_adblock_desc),
                    snapshot.adblock,
                ) { enabled -> refresh { setAdblock(enabled) } }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                SwitchRow(
                    stringResource(R.string.settings_live_favorite),
                    stringResource(R.string.settings_live_favorite_desc),
                    snapshot.liveFavoriteEnabled,
                ) { enabled -> refresh { setLiveFavorite(enabled) } }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_player_engine),
                    subtitle = stringResource(R.string.settings_mpv_legacy),
                    options = listOf("Exo" to !snapshot.engineMpv, "MPV" to snapshot.engineMpv),
                ) { index ->
                    val targetMpv = index == 1
                    val mpvReady = runCatching { dataSource.isMpvAvailable() }.getOrDefault(false)
                    if (targetMpv && !mpvReady) {
                        TvosToast.show(resContext, "内置 MPV 内核当前不可用（最低需 Android 6.0），请继续使用 Exo")
                    } else {
                        refresh { setEngine(targetMpv) }
                    }
                }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_background_play),
                    subtitle = stringResource(R.string.settings_home_behavior),
                    options = listOf(
                        stringResource(R.string.settings_off) to (snapshot.background == 0),
                        stringResource(R.string.settings_background) to (snapshot.background == 1),
                        "PiP" to (snapshot.background == 2),
                    ),
                ) { index -> refresh { setBackground(index) } }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_buffer),
                    subtitle = stringResource(R.string.settings_seconds, snapshot.bufferSeconds),
                    options = listOf(1, 2, 5, 10).map {
                        "${it}s" to (snapshot.bufferSeconds == it)
                    },
                ) { index ->
                    if (snapshot.engineMpv) {
                        android.widget.Toast.makeText(resContext, "「缓冲区」仅对 Exo 引擎生效", android.widget.Toast.LENGTH_SHORT).show()
                    } else {
                        refresh { setBufferSeconds(listOf(1, 2, 5, 10)[index]) }
                    }
                }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_render_mode),
                    subtitle = "Surface / TextureView",
                    options = listOf("Surface" to !snapshot.renderTexture, "Texture" to snapshot.renderTexture),
                ) { index ->
                    if (snapshot.engineMpv) {
                        android.widget.Toast.makeText(resContext, "MPV 引擎固定使用 Surface 输出", android.widget.Toast.LENGTH_SHORT).show()
                    } else {
                        refresh { setRenderTexture(index == 1) }
                    }
                }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                SwitchRow(
                    stringResource(R.string.settings_tunnel),
                    if (snapshot.engineMpv) "隧道解码仅 Exo 引擎生效（当前为 MPV）" else stringResource(R.string.settings_need_surface),
                    snapshot.tunnel,
                    enabled = !snapshot.engineMpv,
                ) { refresh { setTunnel(it) } }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_dv_output),
                    subtitle = snapshot.dvPolicyLabel,
                    options = listOf(
                        "自动" to (snapshot.dvPolicyLabel == "自动"),
                        "强制支持" to (snapshot.dvPolicyLabel == "强制支持"),
                        "强制不支持" to (snapshot.dvPolicyLabel == "强制不支持"),
                    ),
                ) { index -> refresh { setDolbyVisionPolicy(index) } }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_play_timeout),
                    subtitle = stringResource(R.string.settings_seconds, snapshot.playTimeoutSeconds),
                    options = listOf(5, 10, 15, 20, 30, 45, 60)
                        .let { base -> if (snapshot.playTimeoutSeconds in base) base else (base + snapshot.playTimeoutSeconds).sorted() }
                        .map { it.toString() + "s" to (snapshot.playTimeoutSeconds == it) },
                ) { index ->
                    val secs = listOf(5, 10, 15, 20, 30, 45, 60)
                        .let { base -> if (snapshot.playTimeoutSeconds in base) base else (base + snapshot.playTimeoutSeconds).sorted() }
                        .getOrElse(index) { snapshot.playTimeoutSeconds }
                    refresh { setPlayTimeout(secs) }
                }
            }
            }

            }
            if (settingsOpenCategory.value == 7) {
            item(span = { GridItemSpan(maxLineSpan) }, standalone = true) {
                // 直通 / 软解是二选一，改分段控件（预览 12）。
                Column(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                    MobileSettingsGroup(stringResource(R.string.settings_audio_output))
                    MobileSettingsSeg(
                        options = listOf(
                            stringResource(R.string.settings_audio_passthrough_short),
                            stringResource(R.string.settings_audio_soft_short),
                        ),
                        selectedIndex = if (snapshot.audioPrefer) 1 else 0,
                        onSelect = { index ->
                            refresh {
                                setAudioPassThrough(index == 0)
                                setAudioPrefer(index == 1)
                            }
                        },
                    )
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }, groupTitle = true) {
                MobileSettingsGroup(stringResource(R.string.settings_group_compat))
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
            SettingsPanelRow {
                SwitchRow(
                    stringResource(R.string.settings_video_soft),
                    if (snapshot.engineMpv) "视频软解偏好仅 Exo 生效，MPV 请用播放菜单软硬解切换" else stringResource(R.string.settings_soft_video_hint),
                    snapshot.videoPrefer,
                    enabled = !snapshot.engineMpv,
                ) {
                    refresh { setVideoPrefer(it) }
                }
            }
            }

            }
            if (settingsOpenCategory.value == 8) {
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                // 线程数改「低/中/高」档位，括号里保留真实值（预览 13）。
                val bands = listOf(
                    stringResource(R.string.settings_thread_band_1),
                    stringResource(R.string.settings_thread_band_2),
                    stringResource(R.string.settings_thread_band_3),
                    stringResource(R.string.settings_thread_band_4),
                    stringResource(R.string.settings_thread_band_5),
                )
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_search_threads),
                    subtitle = stringResource(R.string.settings_threads_hint),
                    options = SEARCH_THREAD_OPTIONS.mapIndexed { index, value ->
                        bands.getOrElse(index) { value.toString() } + "（" + value + "）" to (snapshot.searchThreads == value)
                    },
                ) { index ->
                    refresh { setSearchThreads(SEARCH_THREAD_OPTIONS[index]) }
                }
            }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
            SettingsPanelRow {
                val sites = remember(snapshot.configUrl, showSearchSites) { dataSource.searchSites() }
                val enabledCount = sites.count { it.enabled }
                ActionRow(
                    title = stringResource(R.string.settings_search_sites),
                    value = when {
                        sites.isEmpty() -> stringResource(R.string.settings_not_loaded)
                        enabledCount == sites.size -> stringResource(R.string.settings_all_count, sites.size)
                        else -> "$enabledCount / ${sites.size}"
                    },
                ) { showSearchSites = true }
            }
            }
            item(span = { GridItemSpan(maxLineSpan) }, groupTitle = true) {
                MobileSettingsGroup(stringResource(R.string.settings_preload_group))
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                SwitchRow(stringResource(R.string.settings_enable_preload), stringResource(R.string.settings_legacy_preload_hint), snapshot.preloadEnabled) {
                    refresh { setPreloadEnabled(it) }
                }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                SwitchRow(stringResource(R.string.settings_preload_next), stringResource(R.string.settings_exo_only), snapshot.preloadNext) {
                    refresh { setPreloadNext(it) }
                }
            }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_preload_threads),
                    options = (1..4).map { "$it" to (snapshot.preloadThreads == it) },
                ) { index -> refresh { setPreloadThreads(index + 1) } }
            }
            }

            }
            if (settingsOpenCategory.value == 9) {
            item(span = { GridItemSpan(maxLineSpan) }, groupTitle = true) {
                MobileSettingsGroup(stringResource(R.string.settings_storage_short))
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                // 只读信息用 kv 行（预览 14）。
                MobileSettingsKv(stringResource(R.string.settings_cache_used), snapshot.cacheSizeLabel)
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_cache_size),
                    options = listOf(128, 256, 512, 1024).map {
                        "$it MB" to (snapshot.preloadSizeMb == it)
                    },
                ) { index -> refresh { setPreloadSizeMb(listOf(128, 256, 512, 1024)[index]) } }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                ExpandableChoiceRow(
                    title = stringResource(R.string.settings_cache_days),
                    options = listOf(7, 30, 60, 90).map {
                        stringResource(R.string.settings_days, it) to (snapshot.cacheDays == it)
                    },
                ) { index -> refresh { setCacheDays(listOf(7, 30, 60, 90)[index]) } }
            }
            }
            item(span = { GridItemSpan(maxLineSpan) }, standalone = true) {
                SettingsButton(
                    text = stringResource(R.string.settings_cache_clear) +
                        if (snapshot.cacheSizeLabel.isBlank()) "" else "（" + snapshot.cacheSizeLabel + "）",
                    danger = true,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { showClearCacheConfirm = true },
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }, groupTitle = true) {
                MobileSettingsGroup(stringResource(R.string.settings_diag))
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
            SettingsPanelRow {
                val context = LocalContext.current
                ActionRow(stringResource(R.string.settings_export_diag), stringResource(R.string.settings_write_download)) {
                    scope.launch {
                        val path = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            runCatching { dataSource.exportDiagnostics() }.getOrDefault("")
                        }
                        val message = if (path.isBlank()) resContext.getString(R.string.settings_export_failed) else resContext.getString(R.string.settings_exported, path)
                        TvosToast.show(context, message)
                        if (path.isNotBlank()) {
                            // 手机端支持通过系统分享面板发送诊断文件（FileProvider content:// URI，含读权限授权）
                            runCatching {
                                val uri = androidx.core.content.FileProvider.getUriForFile(
                                    context, "${context.packageName}.provider", java.io.File(path),
                                )
                                val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").apply {
                                    putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(android.content.Intent.createChooser(send, null))
                            }
                        }
                    }
                }
            }
            }
            item(key = "settings-ua", span = { GridItemSpan(maxLineSpan) }) {
            SettingsPanelRow {
                ActionRow(
                    title = stringResource(R.string.settings_custom_ua),
                    value = snapshot.ua.ifBlank { stringResource(R.string.common_default) },
                    modifier = Modifier.focusRequester(uaRowFocus),
                ) {
                    // 记住本行在列表中的下标，返回时先用它滚回可视区域再要焦点。
                    uaRowIndex = listState.layoutInfo.visibleItemsInfo
                        .firstOrNull { it.key == "settings-ua" }?.index ?: -1
                    uaDraft = snapshot.ua
                    panelPage = 4
                }
            }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
            SettingsPanelRow {
                ActionRow(stringResource(R.string.settings_reset_ua), stringResource(R.string.settings_clear_custom)) {
                    refresh { resetUa() }
                    TvosToast.show(resContext, resContext.getString(R.string.settings_reset_ua_done))
                }
            }
            }
            item(span = { GridItemSpan(maxLineSpan) }, groupTitle = true) {
                MobileSettingsGroup(stringResource(R.string.settings_group_update))
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                SwitchRow(
                    stringResource(R.string.settings_update_check),
                    stringResource(R.string.settings_update_check_hint),
                    snapshot.updateCheck,
                ) { refresh { setUpdateCheck(it) } }
            }
            }
            item(span = { GridItemSpan(1) }) {
            SettingsPanelRow {
                SwitchRow(
                    stringResource(R.string.settings_force_update),
                    stringResource(R.string.settings_force_update_hint),
                    snapshot.forceUpdate,
                ) { refresh { setForceUpdate(it) } }
            }
            }

            }
            if (settingsOpenCategory.value == 10) {
            val aboutHasUpdate = releaseVersionNewer(latestVersion.orEmpty(), snapshot.version)
            item(span = { GridItemSpan(maxLineSpan) }, standalone = true) {
                // 信息卡：版本 / 最新版本 / 渠道（预览 15）。
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    MobileSettingsKv(stringResource(R.string.settings_version_title), snapshot.version)
                    Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)))
                    MobileSettingsKv(
                        stringResource(R.string.settings_latest_version),
                        latestVersion?.takeIf { it.isNotBlank() } ?: "—",
                        valueColor = if (aboutHasUpdate) Color(0xFF1F8A4C) else null,
                        valueWeight = if (aboutHasUpdate) FontWeight.SemiBold else null,
                    )
                    Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)))
                    MobileSettingsKv(
                        stringResource(R.string.settings_channel),
                        snapshot.channel.takeIf { it.isNotBlank() }
                            ?: ("Mobile · " + (android.os.Build.SUPPORTED_ABIS.firstOrNull() ?: "—")),
                    )
                }
            }
            if (aboutHasUpdate) {
                item(span = { GridItemSpan(maxLineSpan) }, standalone = true) {
                    MobileUpdateNotesCard(
                        version = latestVersion.orEmpty(),
                        notes = latestVersionNotes,
                    )
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }, standalone = true) {
                SettingsButton(
                    text = stringResource(R.string.settings_update_check),
                    primary = true,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onCheckUpdate,
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                MobileSettingsRow(
                    title = stringResource(R.string.settings_official_site),
                    value = "film.onetv.de5.net",
                ) {
                    runCatching {
                        resContext.startActivity(
                            android.content.Intent(
                                android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse("https://film.onetv.de5.net/"),
                            ),
                        )
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                MobileSettingsRow(
                    title = stringResource(R.string.settings_github_project),
                    value = "github.com/Viciy2023/Onefilm",
                ) {
                    runCatching {
                        resContext.startActivity(
                            android.content.Intent(
                                android.content.Intent.ACTION_VIEW,
                                android.net.Uri.parse("https://github.com/Viciy2023/Onefilm"),
                            ),
                        )
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
            SettingsPanelRow {
                ActionRow(
                    stringResource(R.string.settings_contact_us),
                    stringResource(R.string.settings_contact_us_desc),
                ) { showContact = !showContact }
            }
            }
            item(span = { GridItemSpan(maxLineSpan) }, standalone = true) {
                if (showContact) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .bringIntoViewRequester(contactQrBringIntoView)
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.telegram_qr),
                            contentDescription = stringResource(R.string.settings_contact_qr_desc),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(220.dp),
                        )
                    }
            }
                }
                }
            }

                // 跨端协同输入地址弹窗（AppDialog useTvCanvas=false 自动采用 44dp 触控按钮与 16sp 输入框，色板随主题）
                val lanCtx = LocalContext.current
                mobileLanInput?.let { target ->
                    com.onefilm.android.tv.compose.design.component.AppDialog(
                        title = if (target == "bundle") "从局域网导入配置" else "跨端数据同步",
                        subtitle = "输入对方局域网地址（如 192.168.1.10:9978）",
                        onDismiss = { mobileLanInput = null },
                        useTvCanvas = false,
                        actions = {
                            SettingsButton(
                                text = stringResource(com.onefilm.android.tv.compose.R.string.settings_cancel),
                                onClick = { mobileLanInput = null },
                                modifier = Modifier.weight(1f),
                            )
                            SettingsButton(
                                text = stringResource(com.onefilm.android.tv.compose.R.string.settings_confirm),
                                primary = true,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val addr = mobileLanAddrDraft.trim()
                                    if (addr.isNotEmpty()) {
                                        mobileLanInput = null
                                        mobileLanAddrDraft = ""
                                        mobileLanScope.launch {
                                            if (target == "bundle") {
                                                val (bundle, err) = com.onefilm.android.tv.compose.bridge.LanSyncClient.fetchConfigBundle(addr)
                                                if (bundle != null) mobileBundleConfirm = bundle
                                                else TvosToast.show(lanCtx, err)
                                            } else {
                                                val (ok, msg) = com.onefilm.android.tv.compose.bridge.LanSyncClient.syncWithPeer(addr, mobileLanTokenDraft)
                                                if (ok) {
                                                    snapshot = dataSource.load()
                                                    onConfigChanged()
                                                }
                                                mobileLanTokenDraft = ""
                                                TvosToast.show(lanCtx, msg)
                                            }
                                        }
                                    }
                                },
                            )
                        },
                    ) {
                        var draft by remember { mutableStateOf(mobileLanAddrDraft) }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            com.onefilm.android.tv.compose.design.component.PanTextField(
                                value = draft,
                                onValueChange = { draft = it; mobileLanAddrDraft = it },
                                placeholder = "192.168.1.10:9978",
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (target == "sync") {
                                var tokenIn by remember { mutableStateOf(mobileLanTokenDraft) }
                                var localToken by remember { mutableStateOf(com.onefilm.android.tv.compose.bridge.LanSyncClient.localPairToken()) }
                                com.onefilm.android.tv.compose.design.component.PanTextField(
                                    value = tokenIn,
                                    onValueChange = { tokenIn = it; mobileLanTokenDraft = it },
                                    placeholder = "对方 Token（选填，Token 不一致时填写）",
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("本机 Token：${localToken.take(8)}…", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                                    SettingsButton(text = "重置", onClick = {
                                        localToken = com.onefilm.android.tv.compose.bridge.LanSyncClient.resetPairToken()
                                    })
                                }
                            }
                        }
                    }
                }

                if (showDeleteAiModelConfirm) {
                    com.onefilm.android.tv.compose.design.component.AppDialog(
                        title = "删除识别模型？",
                        subtitle = "将删除「" + aiLanguageLabel + "」模型文件，删除后再次使用该语种识别需要重新下载。",
                        onDismiss = { showDeleteAiModelConfirm = false },
                        useTvCanvas = false,
                        actions = {
                            SettingsButton(text = stringResource(R.string.settings_cancel), onClick = { showDeleteAiModelConfirm = false }, modifier = Modifier.weight(1f))
                            SettingsButton(text = "删除", danger = true, onClick = {
                                showDeleteAiModelConfirm = false
                                runCatching { aiModelBridge?.delete() }
                                aiInstalled = aiModelBridge?.isInstalled() ?: false
                                snapshot = dataSource.load()
                            }, modifier = Modifier.weight(1f))
                        },
                    ) {}
                }

                mobileBundleConfirm?.let { bundle ->
                    val summary = remember(bundle) { com.onefilm.android.tv.compose.bridge.ConfigBundleRules.summaryLineDomains(bundle) }
                    com.onefilm.android.tv.compose.design.component.AppDialog(
                        title = "确认导入配置包？",
                        subtitle = "将导入 ${bundle.vodLines.size} 条点播、${bundle.liveLines.size} 条直播线路（不含密钥）",
                        onDismiss = { mobileBundleConfirm = null },
                        useTvCanvas = false,
                        actions = {
                            SettingsButton(
                                text = stringResource(com.onefilm.android.tv.compose.R.string.settings_cancel),
                                onClick = { mobileBundleConfirm = null },
                                modifier = Modifier.weight(1f),
                            )
                            SettingsButton(
                                text = "导入",
                                primary = true,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    mobileBundleConfirm = null
                                    mobileLanScope.launch {
                                        val msg = com.onefilm.android.tv.compose.bridge.LanSyncClient.applyConfigBundle(dataSource, bundle)
                                        snapshot = dataSource.load()
                                        onConfigChanged()
                                        TvosToast.show(lanCtx, msg)
                                    }
                                },
                            )
                        },
                    ) {
                        summary.take(10).forEach { s ->
                            Text("• $s", color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

        }
        }
        }
        }


    if (showSearchSites) {
        SearchSitesDialog(
            sites = dataSource.searchSites(),
            onToggle = { key, enabled -> dataSource.setSearchSiteEnabled(key, enabled) },
            onAll = { enabled -> dataSource.setAllSearchSites(enabled) },
            onDismiss = {
                showSearchSites = false
                snapshot = dataSource.load()
            },
        )
    }

    if (showStartupDialog) {
        val startupFirstFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            delay(60)
            runCatching { startupFirstFocus.requestFocus() }
        }
        val closeStartup = {
            showStartupDialog = false
            scope.launch {
                delay(150)
                runCatching { startupRowFocus.requestFocus() }
            }
        }
        SettingsDialog(
            onDismiss = { closeStartup() },
            width = 360.dp,
            padding = 18.dp,
        ) {
            Text(
                text = stringResource(R.string.settings_startup_title),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.settings_startup_hint),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                MobileSettingsTag(
                    text = stringResource(R.string.settings_startup_vod),
                    selected = snapshot.startupTarget == 0,
                    onClick = {
                        refresh { setStartupTarget(0) }
                        closeStartup()
                    },
                )
                MobileSettingsTag(
                    text = stringResource(R.string.settings_startup_live),
                    selected = snapshot.startupTarget == 1,
                    onClick = {
                        refresh { setStartupTarget(1) }
                        closeStartup()
                    },
                )
            }
            Spacer(Modifier.height(18.dp))
            SettingsButton(
                text = stringResource(R.string.settings_got_it),
                modifier = Modifier.fillMaxWidth(),
                primary = true,
                onClick = { closeStartup() },
            )
        }
    }

    if (showClearCacheConfirm) {
        val clearCancelFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            delay(60)
            runCatching { clearCancelFocus.requestFocus() }
        }
        SettingsDialog(
            onDismiss = { showClearCacheConfirm = false },
            width = 380.dp,
            padding = 18.dp,
        ) {
            Text(stringResource(R.string.settings_clear_cache_confirm), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            SettingsDialogMessage(stringResource(R.string.settings_clear_cache_hint))
            Spacer(Modifier.height(18.dp))
            SettingsDialogActions {
                SettingsButton(
                    text = stringResource(R.string.settings_cancel),
                    onClick = { showClearCacheConfirm = false },
                    modifier = Modifier.weight(1f).focusRequester(clearCancelFocus),
                )
                SettingsButton(
                    text = stringResource(R.string.settings_clear),
                    dangerSolid = true,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (clearingCacheState.value) return@SettingsButton
                        clearingCacheState.value = true
                        showClearCacheConfirm = false
                        scope.launch {
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                runCatching { dataSource.clearCache() }
                            }
                            snapshot = dataSource.load().copy(cacheSizeLabel = resContext.getString(R.string.settings_calculating))
                            val label = runCatching { dataSource.refreshCacheSize() }.getOrNull().orEmpty()
                            if (label.isNotBlank()) snapshot = snapshot.copy(cacheSizeLabel = label)
                            clearingCacheState.value = false
                        }
                    },
                )
            }
        }
    }

    if (showPosterStyleHint) {
        SettingsDialog(
            onDismiss = { showPosterStyleHint = false },
            width = 420.dp,
            padding = 18.dp,
        ) {
            Text(
                text = stringResource(R.string.settings_poster_style_hint),
                fontSize = 16.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(18.dp))
            SettingsDialogActions {
                SettingsButton(
                    text = stringResource(R.string.settings_got_it),
                    primary = true,
                    modifier = Modifier.weight(1f),
                    onClick = { showPosterStyleHint = false },
                )
            }
        }
    }

    configLoadFailure?.let { failure ->
        val retryFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            delay(60)
            runCatching { retryFocus.requestFocus() }
        }
        SettingsDialog(
            onDismiss = {
                configLoadFailure = null
                restoreConfigRowFocus(failure.type)
            },
            width = 360.dp,
            padding = 18.dp,
        ) {
            val label = failure.name.ifBlank { failure.url }
            Text(
                text = stringResource(
                    if (failure.timedOut) R.string.config_line_load_timeout_title
                    else R.string.config_line_load_failed_title,
                ),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            SettingsDialogMessage(
                if (failure.timedOut) {
                    stringResource(R.string.config_line_load_timeout_message, label)
                } else {
                    stringResource(R.string.config_line_load_failed_message, label, failure.detail)
                },
                error = true,
            )
            Spacer(Modifier.height(18.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SettingsButton(
                    text = stringResource(R.string.config_line_retry),
                    primary = true,
                    modifier = Modifier.weight(1f).focusRequester(retryFocus),
                    onClick = {
                        val retry = failure.retry
                        configLoadFailure = null
                        retry?.invoke()
                    },
                )
                SettingsButton(
                    text = stringResource(R.string.config_line_change),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        configLoadFailure = null
                        if (panelPage != 1) openConfig(failure.type, failure.url)
                    },
                )
                SettingsButton(
                    text = stringResource(R.string.config_line_go_config),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        configLoadFailure = null
                        openConfig(failure.type, failure.url)
                    },
                )
            }
        }
    }

    configMessage?.let { message ->
        val messageFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            delay(60)
            runCatching { messageFocus.requestFocus() }
        }
        SettingsDialog(
            onDismiss = {
                configMessage = null
                configMessageTitle = null
                restoreConfigRowFocus(messageType)
            },
            width = 360.dp,
            padding = 18.dp,
        ) {
            Text(
                text = configMessageTitle ?: if (configMessageSuccess) stringResource(R.string.settings_loaded) else stringResource(R.string.settings_load_failed),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            SettingsDialogMessage(message, error = !configMessageSuccess)
            Spacer(Modifier.height(18.dp))
            SettingsDialogActions {
                SettingsButton(
                    text = stringResource(R.string.settings_got_it),
                    primary = true,
                    modifier = Modifier.weight(1f).focusRequester(messageFocus),
                    onClick = {
                        configMessage = null
                        restoreConfigRowFocus(messageType)
                    },
                )
            }
        }
    }
}

@Composable
private fun ConfigEditPanel(
    type: Int,
    name: String,
    onNameChange: (String) -> Unit,
    url: String,
    onUrlChange: (String) -> Unit,
    loading: Boolean,
    error: String?,
    qrBitmap: android.graphics.Bitmap?,
    firstFieldFocus: FocusRequester,
    savedLines: List<ConfigLine>,
    depotLines: List<ConfigLine>,
    depotTitle: String,
    onLoadSaved: (ConfigLine) -> Unit,
    onDeleteSaved: (ConfigLine) -> Unit,
    onLoadDepot: (ConfigLine) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    onReload: () -> Unit,
) {
    // 触屏设备不自动聚焦输入框，避免进入编辑页就弹出软键盘遮挡内容。
    var showQr by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<PickerLine?>(null) }
    val pickerLines = remember(savedLines, depotLines) {
        depotLines.map { PickerLine(it.name, it.url, it.current, deletable = false) } +
            savedLines.map { PickerLine(it.name, it.url, it.current) }
    }
    // 删除线路必须先确认（不再点一下就删）
    pendingDelete?.let { line ->
        SettingsConfirmDialog(
            title = stringResource(R.string.settings_delete_line_confirm),
            message = line.name.ifBlank { line.url },
            confirmText = stringResource(R.string.common_delete),
            onConfirm = {
                pendingDelete = null
                savedLines.firstOrNull { it.url == line.url }?.let { onDeleteSaved(it) }
            },
            onDismiss = { pendingDelete = null },
        )
    }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MobileSettingsHeader(
            title = stringResource(R.string.settings_saved_lines),
            onBack = onBack,
            trailing = { QrFoldButton(visible = qrBitmap != null) { showQr = true } },
        )
        SavedLinesPicker(
            lines = pickerLines,
            enabled = !loading,
            modifier = Modifier.weight(1f),
            onSelect = { line ->
                val saved = savedLines.firstOrNull { it.url == line.url }
                val depot = depotLines.firstOrNull { it.url == line.url }
                when {
                    saved != null -> onLoadSaved(saved)
                    depot != null -> onLoadDepot(depot)
                }
            },
            onDelete = { line -> pendingDelete = line },
        )
        ConfigTextField(
            value = name,
            onValueChange = onNameChange,
            placeholder = stringResource(R.string.settings_line_name),
            fieldModifier = Modifier.focusRequester(firstFieldFocus),
        )
        ConfigTextField(
            value = url,
            onValueChange = onUrlChange,
            placeholder = stringResource(R.string.settings_config_url),
        )
        error?.takeIf { it.isNotBlank() }?.let {
            Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SettingsButton(
                text = if (loading) stringResource(R.string.settings_loading) else stringResource(R.string.settings_load),
                onClick = onReload,
                enabled = !loading && url.isNotBlank(),
                modifier = Modifier.weight(1f),
            )
            SettingsButton(
                text = if (loading) stringResource(R.string.settings_saving) else stringResource(R.string.settings_save),
                onClick = onSave,
                enabled = !loading && url.isNotBlank(),
                primary = true,
                modifier = Modifier.weight(2f),
            )
        }
    }
    if (showQr) {
        qrBitmap?.let { bitmap ->
            QrDialog(bitmap) { showQr = false }
        }
    }
}

/**
 * AI 翻译端点第二屏（MTranServer / 大模型）。
 *
 * <p>布局与「点播接口」第二屏一致：名称 / 地址 / 密钥（/ 模型）/ 二维码推送 / 返回·保存·取消。
 */
@Composable
private fun AiEndpointPanel(
    title: String,
    name: String,
    onNameChange: (String) -> Unit,
    url: String,
    onUrlChange: (String) -> Unit,
    urlPlaceholder: String,
    key: String,
    onKeyChange: (String) -> Unit,
    keyPlaceholder: String,
    hasKey: Boolean,
    onClearKey: () -> Unit,
    model: String?,
    onModelChange: ((String) -> Unit)?,
    modelPlaceholder: String,
    savedLines: List<ConfigLine>,
    qrBitmap: android.graphics.Bitmap?,
    error: String?,
    loading: Boolean,
    firstFieldFocus: FocusRequester,
    onLoadSaved: (ConfigLine) -> Unit,
    onDeleteSaved: (ConfigLine) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    // 与「点播接口」二屏一致：进入后把焦点放到第一个输入框，否则 TV 遥控器无处落脚
    val touch = LocalConfiguration.current.screenWidthDp < 600
    val keyFieldFocus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    var showQr by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<PickerLine?>(null) }
    val pickerLines = remember(savedLines) {
        savedLines.map { PickerLine(it.name, it.url, it.current) }
    }
    pendingDelete?.let { line ->
        SettingsConfirmDialog(
            title = stringResource(R.string.settings_delete_line_confirm),
            message = line.name.ifBlank { line.url },
            confirmText = stringResource(R.string.common_delete),
            onConfirm = {
                pendingDelete = null
                savedLines.firstOrNull { it.url == line.url }?.let { onDeleteSaved(it) }
            },
            onDismiss = { pendingDelete = null },
        )
    }
    LaunchedEffect(Unit) {
        if (touch) return@LaunchedEffect
        delay(120)
        runCatching { firstFieldFocus.requestFocus() }
    }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MobileSettingsHeader(
            title = title,
            onBack = onCancel,
            trailing = { QrFoldButton(visible = qrBitmap != null) { showQr = true } },
        )
        SavedLinesPicker(
            lines = pickerLines,
            enabled = !loading,
            modifier = Modifier.weight(1f),
            onSelect = { line ->
                savedLines.firstOrNull { it.url == line.url }?.let { onLoadSaved(it) }
            },
            onDelete = { line -> pendingDelete = line },
        )
        ConfigTextField(
            value = name,
            onValueChange = onNameChange,
            placeholder = stringResource(R.string.settings_line_name),
            fieldModifier = Modifier.focusRequester(firstFieldFocus),
        )
        ConfigTextField(
            value = url,
            onValueChange = onUrlChange,
            placeholder = urlPlaceholder,
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                ConfigTextField(
                    value = key,
                    onValueChange = onKeyChange,
                    placeholder = keyPlaceholder,
                    fieldModifier = Modifier.focusRequester(keyFieldFocus),
                    password = true,
                )
            }
            if (hasKey) {
                // 与已保存线路的「删除」同款按钮，放在 KEY 输入框同一行右侧
                Box(
                    modifier = Modifier
                        .padding(top = 22.dp)
                        .width(96.dp)
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                        .clickable(enabled = !loading) {

                        onClearKey()
                        // 按钮清空后会消失，显式把焦点还给 KEY 输入框，避免遥控器焦点丢失
                        scope.launch {
                            delay(60)
                            runCatching { keyFieldFocus.requestFocus() }
                        }
                    
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = stringResource(R.string.settings_clear_key), fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        if (model != null && onModelChange != null) {
            ConfigTextField(
                value = model,
                onValueChange = onModelChange,
                placeholder = modelPlaceholder,
            )
        }
        error?.takeIf { it.isNotBlank() }?.let {
            Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SettingsButton(
                text = stringResource(R.string.settings_cancel),
                onClick = onCancel,
                enabled = !loading,
                modifier = Modifier.weight(1f),
            )
            SettingsButton(
                text = if (loading) stringResource(R.string.settings_saving)
                else stringResource(R.string.settings_save),
                onClick = onSave,
                enabled = !loading && url.isNotBlank(),
                primary = true,
                modifier = Modifier.weight(2f),
            )
        }
    }
    if (showQr) {
        qrBitmap?.let { bitmap -> QrDialog(bitmap) { showQr = false } }
    }
}

/** 接口/UA 编辑页的输入框：与设置列表里的设置项同一套背景、圆角、边框和聚焦态。 */
@Composable
private fun ConfigTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    fieldModifier: Modifier = Modifier,
    password: Boolean = false,
) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            text = placeholder,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
        )
    var passwordVisible by remember { mutableStateOf(false) }
    MobileInputRow(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
                    visualTransformation = if (password && !passwordVisible) {
                        PasswordVisualTransformation()
                    } else {
                        VisualTransformation.None
                    },
                    modifier = fieldModifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                    decorationBox = { inner -> Box(contentAlignment = Alignment.CenterStart) { inner() } },
                )
            }
            if (password) {
                Box(
                    Modifier
                        .sizeIn(minWidth = 44.dp, minHeight = 44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { passwordVisible = !passwordVisible }
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (passwordVisible) "隐藏" else "显示",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
    }
}

/**
 * 已保存线路 / 仓库线路的一行：
 * 左侧是「载入」行（可聚焦，确定键载入），右侧是独立的「删除」按钮（同样可聚焦），
 * 与网络接口第一页的「加载」按钮保持一致的交互。
 */
@Composable
private fun SavedLineRow(
    name: String,
    url: String,
    enabled: Boolean,
    current: Boolean = false,
    /** 当前项也提供删除按钮（EPG 只有一条时也要能清空）。 */
    deleteOnCurrent: Boolean = false,
    modifier: Modifier = Modifier,
    onLoad: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsPanelRow(Modifier.weight(1f).height(52.dp)) {
            Row(
                modifier
                    .fillMaxWidth()
                    // clickable 放在内容里（与其它设置项一致），外层的 onFocusChanged 才能观察到焦点并高亮边框。
                    .clickable(enabled = enabled, onClick = onLoad)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 名字与 URL 同一行：名字保留约 1/3 宽度，URL 占其余并截断。
                val hasName = name.isNotBlank() && name != url
                Text(
                    if (hasName) name else url,
                    fontSize = 13.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(if (hasName) 0.38f else 1f),
                )
                if (hasName) {
                    Text(
                        url,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(0.62f).padding(start = 6.dp),
                    )
                }
            }
        }
        if (current && deleteOnCurrent && onDelete != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 与删除按钮同一套外观，选中态高亮；只作状态，不抢焦点
                TvTagButton(
                    text = stringResource(R.string.common_current),
                    modifier = Modifier.width(72.dp),
                    selected = true,
                    readOnly = true,
                    onClick = {},
                )
                TvTagButton(
                    text = stringResource(R.string.common_delete),
                    modifier = Modifier.width(72.dp),
                    enabled = enabled,
                    danger = true,
                    onClick = { onDelete() },
                )
            }
        } else if (current) {
            // 「当前」与删除按钮同一套外观，选中态高亮；不可聚焦，宽度一致保证各行对齐。
            TvTagButton(
                text = stringResource(R.string.common_current),
                modifier = Modifier.width(72.dp),
                selected = true,
                readOnly = true,
                onClick = {},
            )
        } else if (onDelete != null) {
            TvTagButton(
                text = stringResource(R.string.common_delete),
                modifier = Modifier.width(72.dp),
                enabled = enabled,
                danger = true,
                onClick = { onDelete() },
            )
        }
    }
}

/** 选择框里的一条已保存线路（ConfigLine 与 EpgEntry 统一成这个结构）。 */
private data class PickerLine(
    val name: String,
    val url: String,
    val current: Boolean,
    val deletable: Boolean = true,
)

/**
 * 已保存线路选择框：占据页面剩余高度，内部自己滚动。
 * 每行保留「当前」标记与红色「删除」，保证线路很多时不用把整页拉长。
 */
@Composable
private fun SavedLinesPicker(
    lines: List<PickerLine>,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onSelect: (PickerLine) -> Unit,
    onDelete: (PickerLine) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.settings_saved_lines) + "（" + lines.size + "）",
            fontSize = 12.sp,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(start = 6.dp, bottom = 6.dp, top = 4.dp),
        )
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface)
                .border(1.dp, colors.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
        ) {
            if (lines.isEmpty()) {
                Text(
                    text = stringResource(R.string.settings_saved_lines_empty),
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(lines.size) { index ->
                        val line = lines[index]
                        if (index > 0) {
                            Box(Modifier.fillMaxWidth().height(1.dp).background(colors.outlineVariant.copy(alpha = 0.3f)))
                        }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clickable(enabled = enabled) { onSelect(line) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(20.dp)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(if (line.current) colors.onSurface else Color.Transparent)
                                    .border(2.dp, if (line.current) colors.onSurface else colors.onSurfaceVariant, androidx.compose.foundation.shape.CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (line.current) {
                                    Text("✓", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colors.background)
                                }
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = line.name.ifBlank { line.url },
                                    fontSize = 14.sp,
                                    fontWeight = if (line.current) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = colors.onSurface,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = line.url,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                            if (line.current) {
                                Box(
                                    Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(colors.surfaceVariant)
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.common_current),
                                        fontSize = 11.sp,
                                        color = colors.onSurface,
                                    )
                                }
                            }
                            if (line.deletable) {
                                Box(
                                    Modifier
                                        .heightIn(min = 40.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(enabled = enabled) { onDelete(line) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(R.string.common_delete),
                                        fontSize = 12.sp,
                                        color = colors.error,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 二维码弹窗：从「…」打开，避免和表单抢高度。 */
@Composable
private fun QrDialog(bitmap: android.graphics.Bitmap, onDismiss: () -> Unit) {
    SettingsDialog(onDismiss = onDismiss, width = 300.dp) {
        Text(
            text = stringResource(R.string.settings_config_qr),
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(12.dp))
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = stringResource(R.string.settings_config_qr),
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(220.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.settings_scan_hint),
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        SettingsButton(
            text = stringResource(R.string.settings_got_it),
            modifier = Modifier.fillMaxWidth(),
            primary = true,
            onClick = onDismiss,
        )
    }
}

/** 页头右侧的「…」：展开二维码。 */
@Composable
private fun QrFoldButton(visible: Boolean, onClick: () -> Unit) {
    if (!visible) return
    Text(
        text = "…",
        fontSize = 18.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 2.dp),
    )
}

@Composable
private fun EpgEditPanel(
    name: String,
    onNameChange: (String) -> Unit,
    value: String,
    onValueChange: (String) -> Unit,
    saved: List<EpgEntry>,
    qrBitmap: android.graphics.Bitmap?,
    onSelectSaved: (EpgEntry) -> Unit,
    onDeleteSaved: (EpgEntry) -> Unit,
    onSave: () -> Unit,
    probing: Boolean,
    onProbe: (String) -> Unit,
    onBack: () -> Unit,
) {
    val fieldFocus = remember { FocusRequester() }
    var showQr by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<PickerLine?>(null) }
    val pickerLines = remember(saved) {
        saved.map { PickerLine(it.name, it.url, it.current) }
    }
    pendingDelete?.let { line ->
        SettingsConfirmDialog(
            title = stringResource(R.string.settings_delete_line_confirm),
            message = line.name.ifBlank { line.url },
            confirmText = stringResource(R.string.common_delete),
            onConfirm = {
                pendingDelete = null
                saved.firstOrNull { it.url == line.url }?.let { onDeleteSaved(it) }
            },
            onDismiss = { pendingDelete = null },
        )
    }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MobileSettingsHeader(
            title = stringResource(R.string.settings_epg_url),
            onBack = onBack,
            trailing = { QrFoldButton(visible = qrBitmap != null) { showQr = true } },
        )
        SavedLinesPicker(
            lines = pickerLines,
            enabled = true,
            modifier = Modifier.weight(1f),
            onSelect = { line ->
                saved.firstOrNull { it.url == line.url }?.let { onSelectSaved(it) }
            },
            onDelete = { line -> pendingDelete = line },
        )
        ConfigTextField(
            value = name,
            onValueChange = onNameChange,
            placeholder = stringResource(R.string.settings_epg_name),
            fieldModifier = Modifier.focusRequester(fieldFocus),
        )
        ConfigTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = stringResource(R.string.settings_config_url),
        )
        Text(
            stringResource(R.string.settings_epg_hint),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 2.dp),
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SettingsButton(
                text = stringResource(R.string.settings_cancel),
                onClick = onBack,
                modifier = Modifier.weight(1f),
            )
            SettingsButton(
                text = stringResource(R.string.settings_epg_probe_btn),
                onClick = { if (!probing) onProbe(value) },
                modifier = Modifier.weight(1f),
            )
            SettingsButton(
                text = stringResource(R.string.settings_save),
                onClick = onSave,
                primary = true,
                modifier = Modifier.weight(2f),
            )
        }
    }
    if (showQr) {
        qrBitmap?.let { bitmap -> QrDialog(bitmap) { showQr = false } }
    }
}

@Composable
private fun UaEditPanel(
    value: String,
    onValueChange: (String) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
) {
    val fieldFocus = remember { FocusRequester() }
    val touch = LocalConfiguration.current.screenWidthDp < 600
    LaunchedEffect(Unit) {
        if (touch) return@LaunchedEffect
        delay(150)
        runCatching { fieldFocus.requestFocus() }
    }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MobileSettingsHeader(
            title = stringResource(R.string.settings_custom_ua),
            onBack = onBack,
        )
        ConfigTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = stringResource(R.string.settings_custom_ua),
            fieldModifier = Modifier.focusRequester(fieldFocus),
        )
        Text(
            stringResource(R.string.settings_ua_hint),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 2.dp),
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SettingsButton(
                text = stringResource(R.string.settings_cancel),
                onClick = onBack,
                modifier = Modifier.weight(1f),
            )
            SettingsButton(
                text = stringResource(R.string.settings_save),
                onClick = onSave,
                primary = true,
                modifier = Modifier.weight(2f),
            )
        }
    }
}

@Composable
private fun aiProviderLabel(provider: Int): String = when (provider) {
    1 -> stringResource(R.string.settings_ai_subtitle_provider_mtran)
    2 -> stringResource(R.string.settings_ai_subtitle_provider_openai)
    3 -> stringResource(R.string.settings_ai_subtitle_provider_tencent)
    4 -> stringResource(R.string.settings_ai_subtitle_provider_bing)
    else -> stringResource(R.string.settings_ai_subtitle_provider_default)
}

@Composable
private fun SettingsButton(
    text: String,
    onClick: () -> Unit,
    primary: Boolean = false,
    enabled: Boolean = true,
    danger: Boolean = false,
    dangerSolid: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    val bg = when {
        !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        primary -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.surface
    }
    val fg = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        primary -> MaterialTheme.colorScheme.background
        dangerSolid || danger -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier
            .height(44.dp)
            .clip(shape)
            .background(bg)
            .then(
                when {
                    primary -> Modifier
                    dangerSolid -> Modifier.border(1.dp, MaterialTheme.colorScheme.error, shape)
                    else -> Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), shape)
                },
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

/** 弹窗说明文字：13sp / 行高 18 / 居中（与预览一致）。 */
@Composable
private fun SettingsDialogMessage(text: String, error: Boolean = false) {
    Text(
        text = text,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = if (error) MaterialTheme.colorScheme.error
        else MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

/** 弹窗按钮行：占满宽度、等分、8dp 间距。 */
@Composable
private fun SettingsDialogActions(content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** 统一确认弹窗：取消在左、破坏性操作在右（实色红）。 */
@Composable
private fun SettingsConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    SettingsDialog(onDismiss = onDismiss, width = 340.dp) {
        Text(
            text = title,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        SettingsDialogMessage(message)
        Spacer(Modifier.height(18.dp))
        SettingsDialogActions {
            SettingsButton(
                text = stringResource(R.string.settings_cancel),
                modifier = Modifier.weight(1f),
                onClick = onDismiss,
            )
            SettingsButton(
                text = confirmText,
                modifier = Modifier.weight(1f),
                dangerSolid = true,
                onClick = onConfirm,
            )
        }
    }
}

@Composable
private fun BlockWordsEditPanel(
    value: String,
    onValueChange: (String) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
) {
    val fieldFocus = remember { FocusRequester() }
    val touch = LocalConfiguration.current.screenWidthDp < 600
    LaunchedEffect(Unit) {
        if (touch) return@LaunchedEffect
        delay(150)
        runCatching { fieldFocus.requestFocus() }
    }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MobileSettingsHeader(
            title = stringResource(R.string.settings_danmaku_block),
            onBack = onBack,
        )
        CompactTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = stringResource(R.string.settings_keywords_hint),
            modifier = Modifier.fillMaxWidth().focusRequester(fieldFocus),
        )
        Text(
            stringResource(R.string.settings_keywords_hint),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsButton(
                text = stringResource(R.string.settings_cancel),
                onClick = onBack,
                modifier = Modifier.weight(1f),
            )
            SettingsButton(
                text = stringResource(R.string.settings_save),
                onClick = onSave,
                primary = true,
                modifier = Modifier.weight(2f),
            )
        }
    }
}

/** 设置子页页头：‹ 返回 + 标题（预览 05–15）。 */
@Composable
private fun MobileSettingsHeader(
    title: String,
    onBack: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().height(46.dp).padding(start = 8.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .widthIn(min = 64.dp)
                .heightIn(min = 44.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onBack)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = "‹", fontSize = 22.sp, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.width(4.dp))
            Text(text = "设置", fontSize = 14.sp, color = MaterialTheme.colorScheme.onBackground)
        }
        Text(
            text = title,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        Box(
            Modifier.widthIn(min = 64.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            trailing?.invoke()
        }
    }
}

/** 子页标题：分类序号 → 标题文案（与总览行同名）。 */
@Composable
private fun settingsCategoryTitle(index: Int): String = when (index) {
    1 -> stringResource(R.string.settings_network)
    2 -> stringResource(R.string.settings_appearance)
    3 -> stringResource(R.string.settings_ai_subtitle_short)
    4 -> stringResource(R.string.settings_subtitle)
    5 -> stringResource(R.string.settings_danmaku)
    6 -> stringResource(R.string.settings_playback)
    7 -> stringResource(R.string.settings_audio)
    8 -> stringResource(R.string.settings_search)
    9 -> stringResource(R.string.settings_storage)
    10 -> stringResource(R.string.settings_about)
    else -> ""
}

/** 分组小标题：12.5sp、三级文字色、字距 1（预览 04/10/12/13/14）。 */
@Composable
private fun MobileSettingsGroup(title: String) {
    Text(
        text = title,
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(start = 6.dp, top = 4.dp, bottom = 2.dp),
    )
}

/** 列表行：52dp / 圆角 14 / fill 底，左标题 + 右值 + ›（预览 04/05）。 */
@Composable
private fun MobileSettingsRow(
    title: String,
    value: String = "",
    onClick: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val inCard = LocalInsideSettingsGroupCard.current
    val outerMod = if (inCard) Modifier.fillMaxWidth() else Modifier
        .fillMaxWidth()
        .heightIn(min = 50.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(colors.surface)
        .border(1.dp, colors.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
    Row(
        outerMod
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = onClick != null,
                onClick = { onClick?.invoke() },
            )
            .padding(horizontal = 14.dp, vertical = if (inCard) 11.dp else 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, fontSize = 14.sp, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.weight(1f))
        if (value.isNotBlank()) {
            Text(value, fontSize = 12.5.sp, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 10.dp).widthIn(max = 165.dp))
        }
        if (onClick != null) {
            Spacer(Modifier.width(5.dp))
            Text("›", fontSize = 14.sp, color = colors.onSurfaceVariant)
        }
    }
}

/** 只读 kv 行：无底色，左键右值（预览 14/15）。 */
@Composable
private fun MobileSettingsKv(
    title: String,
    value: String,
    valueColor: Color? = null,
    valueWeight: FontWeight? = null,
) {
    val colors = MaterialTheme.colorScheme
    val inCard = LocalInsideSettingsGroupCard.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = if (inCard) 14.dp else 0.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, fontSize = 14.sp, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.width(10.dp))
        Text(
            value,
            fontSize = 12.5.sp,
            color = valueColor ?: colors.onSurfaceVariant,
            fontWeight = valueWeight,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 关于-更新说明卡（手机版）：检测到新版本时显示在版本信息卡下方、检查更新按钮上方。
 * 默认折叠成摘要，点「展开全部更新说明」展开；内容多时在说明区域内上下滑动。
 */
@Composable
private fun MobileUpdateNotesCard(
    version: String,
    notes: String,
    modifier: Modifier = Modifier,
) {
    val blocks = remember(notes) { parseReleaseNotes(notes) }
    var expanded by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val surfaceColor = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface
    val variant = MaterialTheme.colorScheme.onSurfaceVariant
    val bodyColor = onSurface.copy(alpha = 0.82f)
    val amber = Color(0xFFF5B515)
    val badgeText = if (surfaceColor.luminance() < 0.5f) Color(0xFFFFD066) else Color(0xFF7A5400)
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(surfaceColor)
            .border(1.dp, amber.copy(alpha = 0.75f), shape)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_update_found, version),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Text(
                text = stringResource(R.string.settings_update_notes),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = badgeText,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(amber.copy(alpha = 0.22f))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        Box(Modifier.fillMaxWidth()) {
            Column(
                modifier = if (expanded) {
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                        .verticalScroll(scroll)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 92.dp)
                        .clipToBounds()
                },
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (blocks.isEmpty()) {
                    Text(
                        text = stringResource(R.string.settings_update_found, version),
                        fontSize = 12.5.sp,
                        lineHeight = 19.sp,
                        color = variant,
                    )
                } else {
                    blocks.forEach { block ->
                        when (block.kind) {
                            ReleaseNoteKind.HEADING -> Text(
                                text = block.text,
                                fontSize = 12.5.sp,
                                lineHeight = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = onSurface,
                            )
                            ReleaseNoteKind.PARAGRAPH -> Text(
                                text = block.text,
                                fontSize = 12.5.sp,
                                lineHeight = 19.sp,
                                color = bodyColor,
                            )
                            ReleaseNoteKind.BULLET -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "·",
                                    fontSize = 12.5.sp,
                                    lineHeight = 19.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = variant,
                                )
                                Text(
                                    text = block.text,
                                    fontSize = 12.5.sp,
                                    lineHeight = 19.sp,
                                    color = bodyColor,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.settings_update_notes_source),
                        fontSize = 11.sp,
                        color = variant.copy(alpha = 0.7f),
                    )
                }
            }
            if (!expanded) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(24.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, surfaceColor))),
                )
            }
        }
        if (expanded && scroll.maxValue > 0) {
            Text(
                text = stringResource(R.string.settings_update_notes_scroll_hint),
                fontSize = 11.sp,
                color = variant.copy(alpha = 0.75f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(
                    if (expanded) R.string.settings_update_collapse else R.string.settings_update_expand,
                ),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = variant,
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = if (expanded) "⌃" else "⌄",
                fontSize = 11.sp,
                color = variant.copy(alpha = 0.75f),
            )
        }
    }
}

/** 分段控件：容器圆角 14、段高 32、选中段卡片底（预览 07/12/20）。 */
@Composable
private fun MobileSettingsSeg(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                Modifier
                    .weight(1f)
                    .height(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onSelect(index) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 胶囊标签（分段溢出时用）：高 32 / 圆角 16（预览 07）。 */
@Composable
private fun MobileSettingsTag(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 44.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .height(32.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                fontSize = 12.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

/** 设置总览：网络 / 媒体 / 系统 三组，行只显示摘要数量（不再显示某一项的当前值）。 */
@Composable
private fun MobileSettingsOverview(
    snapshot: SettingsSnapshot,
    aiEnabled: Boolean,
    savedAddressCount: Int,
    hasTokenEditor: Boolean = true,
    onOpen: (Int) -> Unit,
) {
    val aiTrOn = ComposeDependencies.aiSubtitle?.translationConfig()?.enabled ?: false
    val aiProv = ComposeDependencies.aiSubtitle?.translationConfig()?.provider ?: -1
    val softOk = runCatching { ComposeDependencies.settingsDataSource.isSoftDecodeAvailable() }.getOrDefault(true)
    val cntFor = { id: Int -> settingsItemCount(id, aiTranslateOn = aiTrOn, aiProvider = aiProv, hasTokenEditor = hasTokenEditor, softDecodeOk = softOk) }
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 12.dp),
    ) {
        Text(
            text = "设置",
            fontSize = 32.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.6).sp,
            color = colors.onBackground,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 8.dp),
        )

        data class OvRow(val id: Int, val icon: androidx.compose.ui.graphics.vector.ImageVector, val title: String, val value: String)
        data class OvGroup(val label: String, val rows: List<OvRow>)

        val groups = listOf(
            OvGroup(
                stringResource(R.string.settings_group_network),
                listOf(
                    OvRow(1, Icons.Outlined.Cloud, stringResource(R.string.settings_network), stringResource(R.string.settings_saved_count, savedAddressCount)),
                ),
            ),
            OvGroup(
                stringResource(R.string.settings_group_media),
                listOf(
                    OvRow(3, Icons.Outlined.AutoAwesome, stringResource(R.string.settings_ai_subtitle_short), stringResource(R.string.settings_items_count, cntFor(3))),
                    OvRow(4, Icons.Outlined.ClosedCaption, stringResource(R.string.settings_subtitle), stringResource(R.string.settings_items_count, cntFor(4))),
                    OvRow(5, Icons.Outlined.ChatBubbleOutline, stringResource(R.string.settings_danmaku), stringResource(R.string.settings_items_count, cntFor(5))),
                    OvRow(6, Icons.Outlined.PlayCircleOutline, stringResource(R.string.settings_playback), stringResource(R.string.settings_items_count, cntFor(6))),
                    OvRow(7, Icons.Outlined.VolumeUp, stringResource(R.string.settings_audio), stringResource(R.string.settings_items_count, cntFor(7))),
                    OvRow(8, Icons.Outlined.Search, stringResource(R.string.settings_search), stringResource(R.string.settings_items_count, cntFor(8))),
                ),
            ),
            OvGroup(
                stringResource(R.string.settings_group_system),
                listOf(
                    OvRow(2, Icons.Outlined.Palette, stringResource(R.string.settings_appearance), stringResource(R.string.settings_items_count, cntFor(2))),
                    OvRow(9, Icons.Outlined.Storage, stringResource(R.string.settings_storage), stringResource(R.string.settings_items_count, cntFor(9))),
                    OvRow(10, Icons.Outlined.Info, stringResource(R.string.settings_about), stringResource(R.string.settings_items_count, cntFor(10))),
                ),
            ),
        )

        groups.forEach { group ->
            MobileSettingsGroup(group.label)
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
            ) {
                group.rows.forEachIndexed { index, item ->
                    if (index > 0) {
                        Box(
                            Modifier
                                .padding(start = 52.dp)
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(colors.outlineVariant.copy(alpha = 0.3f)),
                        )
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(onClick = { onOpen(item.id) })
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(colors.surfaceVariant),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = colors.onSurface,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Text(
                            text = item.title,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Normal,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = item.value,
                            fontSize = 12.5.sp,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 150.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("›", fontSize = 15.sp, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "壹影 OneFilm · 界面与功能由 OneFilm 提供",
            fontSize = 11.sp,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * 每个子页的「设置项」数量（总览行显示「共 N 项设置」）：
 * 按各子页当前的基础布局逐项数出来，条件出现的项（如翻译开启后的更多行）不计入。
 */
private fun settingsItemCount(index: Int, aiTranslateOn: Boolean = false, aiProvider: Int = -1, hasTokenEditor: Boolean = false, softDecodeOk: Boolean = true): Int = when (index) {
    1 -> 7 + 2  // 点播/直播/EPG/壁纸/弹幕/MTranServer/AI 字幕模型 + 跨端迁移/同步 2 行
    2 -> 7      // 启动页/外观主题/壁纸切换/海报样式/隐身模式/DoH/界面语言（壁纸切换已恢复显示）
    3 -> {
        // 实时识别/识别语言/模型状态行/模型下载按钮/字幕翻译/测试翻译/字幕位置/颜色/大小/描边/加粗/字体（12 行基础）
        var n = 12
        if (aiTranslateOn) n += 2  // 翻译服务、字幕样式（双语/译文）
        if (aiProvider == 2) n += 2 // 思考模式、上下文（仅大模型显示）
        n
    }
    4 -> 5 + (if (hasTokenEditor) 1 else 0)  // 位置/颜色/Token/描边/大小/样式
    5 -> 15
    6 -> 9
    7 -> 1 + (if (softDecodeOk) 1 else 0)    // 输出方式直通/软解 + 视频偏软解（有软解库时显示）
    8 -> 5
    9 -> 9   // 缓存占用(只读)/缓存大小/历史/清缓存/导出/自定义UA/重置UA/检查/强制升级 = 9 行
    10 -> 5  // 版本三合一卡1 + 检查更新按钮1 + 官网/GitHub/联系我们 = 5 行
    else -> 0
}

/** 接口地址 → 只显示主机名（总览/行摘要用）。 */
private fun hostOf(url: String): String {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return ""
    val noScheme = trimmed.substringAfter("://", trimmed)
    return noScheme.substringBefore('/').takeIf { it.isNotBlank() } ?: trimmed
}

/**
 * 设置行（非输入）：44dp / 圆角 12 / fill 底，**无描边**。
 * 只有真正可输入的控件用 [MobileInputRow]（带 1dp 描边）。
 */
@Composable
private fun SettingsPanelRow(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val inCard = LocalInsideSettingsGroupCard.current
    if (inCard) {
        Box(
            Modifier.fillMaxWidth().heightIn(min = 48.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            CompositionLocalProvider(LocalContentColor provides colors.onSurface) {
                content()
            }
        }
    } else {
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface)
                .border(1.dp, colors.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.CenterStart,
        ) {
            CompositionLocalProvider(LocalContentColor provides colors.onSurface) {
                content()
            }
        }
    }
}

/** 输入行：46dp / 圆角 12 / fill 底 + 1dp 描边（聚焦 2dp），只有输入框带边框。 */
@Composable
private fun MobileInputRow(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .onFocusChanged { focused = it.hasFocus }
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .border(
                if (focused) 2.dp else 1.dp,
                if (focused) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                RoundedCornerShape(10.dp),
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            content()
        }
    }
}

@Composable
private fun ConfigBlock(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    loading: Boolean,
    onEdit: () -> Unit,
    onReload: () -> Unit,
    initialFocus: FocusRequester? = null,
) {
    // 行内不再放「加载」按钮（预览 05：一行只有一个进入编辑的动作），
    // 加载动作收进二屏的编辑页；这里保留 onReload 参数只为不改调用点。
    val editFocus = remember { FocusRequester() }
    val rowFocus = initialFocus ?: editFocus
    SettingsPanelRow(modifier) {
        ActionRow(
            title = title,
            value = hostOf(value).ifBlank { stringResource(R.string.settings_not_configured) },
            modifier = Modifier.focusRequester(rowFocus),
            onClick = onEdit,
        )
    }
}

@Composable
private fun ConfigRow(
    title: String,
    value: String,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier
            .fillMaxSize()
            .onFocusChanged { focused = it.isFocused }
            .background(
                if (focused) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent,
                RoundedCornerShape(8.dp),
            )
            .border(
                2.dp,
                if (focused) MaterialTheme.colorScheme.primary else Color.Transparent,
                RoundedCornerShape(8.dp),
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onEdit,
            )
            .padding(horizontal = 10.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(24.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                value.ifBlank { stringResource(R.string.settings_not_configured) },
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(4.dp))
        Text("›", fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ConfigLoadButton(
    loading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TvTagButton(
        text = if (loading) stringResource(R.string.settings_loading) else stringResource(R.string.settings_load),
        modifier = modifier,
        enabled = enabled && !loading,
        onClick = onClick,
    )
}

@Composable
private fun CompactTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurface,
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f))
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                RoundedCornerShape(10.dp),
            )
            .padding(
                horizontal = 12.dp,
                vertical = if (compact) 8.dp else 12.dp,
            ),
        decorationBox = { inner ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (value.isBlank()) {
                    Text(
                        placeholder,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                inner()
            }
        },
    )
}

private data class ConfigLoadFailureUi(
    val type: Int,
    val url: String,
    val name: String,
    val timedOut: Boolean,
    val detail: String,
    val retry: (() -> Unit)?,
)

@Composable
private fun SettingsDialog(
    onDismiss: () -> Unit,
    width: Dp,
    padding: Dp = 18.dp,
    maxWidth: Dp = 340.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    // 统一弹窗：卡片圆角 20 / 内距 18 / 描边 / 默认最大宽 340（与 MOBILE 其它弹窗一致）
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier.fillMaxSize().padding(22.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                ),
                modifier = Modifier.fillMaxWidth().widthIn(max = width.coerceAtMost(maxWidth)).imePadding(),
            ) {
                Column(
                    Modifier.padding(padding).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    content = content,
                )
            }
        }
    }
}

@Composable
private fun SettingBar(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(
                        MaterialTheme.colorScheme.surface,
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    ),
                ),
            )
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                RoundedCornerShape(10.dp),
            ),
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            content()
        }
    }
}

@Composable
private fun ExpandableChoiceRow(
    title: String,
    subtitle: String? = null,
    options: List<Pair<String, Boolean>>,
    onSelect: (Int) -> Unit,
) {
    // 手机上不再就地展开（会撑破双列网格），统一走弹窗选择。
    ChoiceRow(title = title, subtitle = subtitle, options = options, onSelect = onSelect)
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clickable(enabled = enabled) { onChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 15.sp)
            }
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.background,
                checkedTrackColor = MaterialTheme.colorScheme.onSurface,
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = MaterialTheme.colorScheme.surface,
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                uncheckedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
        )
    }
}

@Composable
private fun ChoiceRow(
    title: String,
    subtitle: String? = null,
    options: List<Pair<String, Boolean>>,
    onSelect: (Int) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    var dialogVisible by remember { mutableStateOf(false) }
    var draftIndex by remember { mutableIntStateOf(options.indexOfFirst { it.second }) }
    val firstOptionFocus = remember { FocusRequester() }
    val selectedLabel = options.firstOrNull { it.second }?.first ?: stringResource(R.string.settings_not_selected)
    LaunchedEffect(dialogVisible) {
        if (dialogVisible) {
            delay(80)
            runCatching { firstOptionFocus.requestFocus() }
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clickable {
                draftIndex = options.indexOfFirst { it.second }
                dialogVisible = true
            }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            selectedLabel,
            fontSize = 12.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 160.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text("›", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    if (dialogVisible) {
        val longList = options.size > 8
        SettingsDialog(
            onDismiss = { dialogVisible = false },
            width = if (longList) 380.dp else 340.dp,
            padding = if (longList) 16.dp else 18.dp,
            maxWidth = if (longList) 380.dp else 340.dp,
        ) {
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                SettingsDialogMessage(subtitle)
            }
            Spacer(Modifier.height(14.dp))
            if (longList) {
                // 语种很多：按可用宽度自适应 4 列或 3 列，列表区域可上下滑动，底部按钮始终可见。
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val gap = 6.dp
                    val chipPadding = 3.dp
                    val maxLabelLen = options.maxOfOrNull { it.first.length } ?: 0
                    val labelWidth = (maxLabelLen * 10.5f).dp
                    val columns = if (labelWidth + chipPadding * 2 <= (maxWidth - gap * 3) / 4) 4 else 3
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 400.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        options.chunked(columns).forEachIndexed { rowIndex, row ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(gap),
                            ) {
                                row.forEachIndexed { colIndex, (label, _) ->
                                    val index = rowIndex * columns + colIndex
                                    val selected = draftIndex == index
                                    Box(
                                        Modifier
                                            .weight(1f)
                                            .heightIn(min = 40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (selected) MaterialTheme.colorScheme.onSurface
                                                else MaterialTheme.colorScheme.surfaceVariant,
                                            )
                                            .then(
                                                if (index == 0) Modifier.focusRequester(firstOptionFocus)
                                                else Modifier,
                                            )
                                            .clickable { draftIndex = index }
                                            .padding(horizontal = chipPadding),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 10.5.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (selected) MaterialTheme.colorScheme.background
                                            else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            } else {
Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState())
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
                ) {
                    options.forEachIndexed { index, (label, _) ->
                        val selected = draftIndex == index
                        if (index > 0) {
                            Box(
                                Modifier
                                    .padding(start = 14.dp)
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
                            )
                        }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .then(if (index == 0) Modifier.focusRequester(firstOptionFocus) else Modifier)
                                .clickable { draftIndex = index }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = label,
                                fontSize = 14.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (selected) {
                                Spacer(Modifier.width(8.dp))
                                Text("✓", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            SettingsDialogActions {
                SettingsButton(
                    text = stringResource(R.string.settings_cancel),
                    modifier = Modifier.weight(1f),
                    onClick = { dialogVisible = false },
                )
                SettingsButton(
                    text = stringResource(R.string.settings_done),
                    primary = true,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (draftIndex >= 0) onSelect(draftIndex)
                        dialogVisible = false
                    },
                )
            }
        }
    }
}

@Composable
private fun SettingChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Box(
        modifier
            .then(
                if (focusRequester != null) Modifier.focusRequester(focusRequester)
                else Modifier,
            )
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    selected -> MaterialTheme.colorScheme.onSurface
                    focused -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                    else -> MaterialTheme.colorScheme.surfaceVariant
                },
            )
            .border(
                if (focused) 2.dp else 1.dp,
                when {
                    focused && selected -> MaterialTheme.colorScheme.background
                    focused -> MaterialTheme.colorScheme.onSurface
                    selected -> MaterialTheme.colorScheme.onSurface
                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                },
                RoundedCornerShape(8.dp),
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 12.5.sp,
            color = if (selected) MaterialTheme.colorScheme.background
            else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ActionRow(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (value.isNotBlank()) {
            Spacer(Modifier.width(10.dp))
            Text(
                value,
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 160.dp),
            )
            Spacer(Modifier.width(5.dp))
        }
        Text("›", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun InfoRow(title: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(10.dp))
        Text(value, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End, modifier = Modifier.widthIn(max = 165.dp))
    }
}

@Composable
private fun InfoRowFull(title: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(10.dp))
        Text(value, fontSize = 12.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End, modifier = Modifier.widthIn(max = 180.dp))
    }
}

@Composable
private fun SearchSitesDialog(
    sites: List<SearchSiteItem>,
    onToggle: (String, Boolean) -> Unit,
    onAll: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val states = remember(sites) {
        mutableStateMapOf<String, Boolean>().apply {
            sites.forEach { put(it.key, it.enabled) }
        }
    }
    val colors = MaterialTheme.colorScheme
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.36f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                )
                .imePadding(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                color = colors.background,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.settings_search_sites),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onBackground,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.settings_selected_count, states.count { it.value }, sites.size),
                            fontSize = 12.5.sp,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.settings_search_sites_hint),
                        fontSize = 11.5.sp,
                        color = colors.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    sites.forEach { states[it.key] = true }
                                    onAll(true)
                                }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(stringResource(R.string.settings_select_all), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground)
                        }
                        Box(
                            Modifier
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    sites.forEach { states[it.key] = false }
                                    onAll(false)
                                }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(stringResource(R.string.settings_select_none), fontSize = 13.sp, color = colors.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    if (sites.isEmpty()) {
                        Text(
                            text = stringResource(R.string.settings_no_search_site),
                            fontSize = 12.sp,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 16.dp),
                        )
                    } else {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(max = 420.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surface)
                                .border(1.dp, colors.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                .verticalScroll(rememberScrollState()),
                        ) {
                            sites.forEachIndexed { index, site ->
                                if (index > 0) {
                                    Box(Modifier.padding(start = 14.dp).fillMaxWidth().height(1.dp).background(colors.outlineVariant.copy(alpha = 0.3f)))
                                }
                                SiteToggleRow(
                                    site = site,
                                    checked = states[site.key] == true,
                                    onToggle = {
                                        val next = !(states[site.key] == true)
                                        states[site.key] = next
                                        onToggle(site.key, next)
                                    },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    SettingsButton(
                        text = stringResource(R.string.settings_done),
                        primary = true,
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun SiteToggleRow(
    site: SearchSiteItem,
    checked: Boolean,
    modifier: Modifier = Modifier,
    onToggle: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                site.name.ifBlank { site.key },
                fontSize = 14.sp,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (site.key.isNotBlank() && site.key != site.name) {
                Spacer(Modifier.height(2.dp))
                Text(
                    site.key,
                    fontSize = 11.sp,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.background,
                checkedTrackColor = colors.onSurface,
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = colors.surface,
                uncheckedTrackColor = colors.surfaceVariant,
                uncheckedBorderColor = colors.outlineVariant,
            ),
        )
    }
}

@Composable
private fun DialogAction(label: String, onClick: () -> Unit) {
    TvTagButton(text = label, onClick = onClick)
}


private val LocalInsideSettingsGroupCard = androidx.compose.runtime.compositionLocalOf { false }

private class MobileSpanScope {
    val maxLineSpan: Int get() = 1
}

private class MobileListEntry(
    val key: Any?,
    val groupTitle: Boolean,
    val standalone: Boolean,
    val content: @Composable () -> Unit,
)

/** 收集当前组合条件下真实出现的 item（非 @Composable 函数：仅收集 @Composable lambda，不在收集阶段组合）。 */
private class MobileListScope {
    val entries = mutableListOf<MobileListEntry>()

    fun item(
        key: Any? = null,
        span: (MobileSpanScope.() -> GridItemSpan)? = null,
        groupTitle: Boolean = false,
        standalone: Boolean = false,
        content: @Composable () -> Unit,
    ) {
        entries.add(MobileListEntry(key, groupTitle, standalone, content))
    }
}

private data class MobileRenderBlock(
    val kind: Int, // 0=groupTitle, 1=groupCard, 2=standalone
    val title: MobileListEntry? = null,
    val rows: List<MobileListEntry> = emptyList(),
    val single: MobileListEntry? = null,
)

@Composable
private fun MobileSettingsGroupCard(rows: List<MobileListEntry>) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surface)
            .border(1.dp, colors.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
    ) {
        CompositionLocalProvider(LocalInsideSettingsGroupCard provides true) {
            rows.forEachIndexed { index, rowEntry ->
                rowEntry.content()
                if (index < rows.lastIndex) {
                    Box(
                        Modifier
                            .padding(start = 14.dp)
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(colors.outlineVariant.copy(alpha = 0.32f)),
                    )
                }
            }
        }
    }
}

@Composable
private fun MobileSettingsGroupList(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: MobileListScope.() -> Unit,
) {
    val scope = MobileListScope()
    scope.content()
    val blocks = mutableListOf<MobileRenderBlock>()
    var pendingRows = mutableListOf<MobileListEntry>()
    fun flushRows() {
        if (pendingRows.isNotEmpty()) {
            blocks.add(MobileRenderBlock(kind = 1, rows = pendingRows))
            pendingRows = mutableListOf()
        }
    }
    for (e in scope.entries) {
        when {
            e.groupTitle -> {
                flushRows()
                blocks.add(MobileRenderBlock(kind = 0, title = e))
            }
            e.standalone -> {
                flushRows()
                blocks.add(MobileRenderBlock(kind = 2, single = e))
            }
            else -> pendingRows.add(e)
        }
    }
    flushRows()

    LazyColumn(
        modifier = modifier,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(blocks.size) { idx ->
            val block = blocks[idx]
            when (block.kind) {
                0 -> if (block.title != null) {
                    Column(Modifier.fillMaxWidth().padding(start = 8.dp, top = 6.dp, bottom = 0.dp)) {
                        CompositionLocalProvider(LocalInsideSettingsGroupCard provides false) {
                            block.title.content()
                        }
                    }
                }
                2 -> if (block.single != null) {
                    Box(Modifier.fillMaxWidth().padding(vertical = 3.dp, horizontal = 2.dp)) {
                        CompositionLocalProvider(LocalInsideSettingsGroupCard provides false) {
                            block.single.content()
                        }
                    }
                }
                else -> MobileSettingsGroupCard(block.rows)
            }
        }
    }
}

