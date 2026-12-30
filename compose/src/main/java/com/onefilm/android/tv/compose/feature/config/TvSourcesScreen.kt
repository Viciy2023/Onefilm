package com.onefilm.android.tv.compose.feature.config

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onefilm.android.tv.compose.R
import com.onefilm.android.tv.compose.bridge.ConfigLine
import com.onefilm.android.tv.compose.bridge.ConfigLoadMessages
import com.onefilm.android.tv.compose.bridge.ServerEventBridge
import com.onefilm.android.tv.compose.bridge.SettingsDataSource
import com.onefilm.android.tv.compose.design.ThemeController
import com.onefilm.android.tv.compose.design.tvos.LocalTvosPalette
import com.onefilm.android.tv.compose.design.tvos.TvosActionButton
import com.onefilm.android.tv.compose.design.tvos.TvosButtonStyle
import com.onefilm.android.tv.compose.design.tvos.TvosConfirmDialog
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.FocusDirection
import com.onefilm.android.tv.compose.design.tvos.TvosFocusStyle
import com.onefilm.android.tv.compose.design.tvos.TvosFocusable
import com.onefilm.android.tv.compose.design.tvos.TvosLineLoadErrorDialog
import com.onefilm.android.tv.compose.design.tvos.TvosTheme
import kotlinx.coroutines.delay

/**
 * TV / LITE 专属「片源」整页（配置 + 线路合并，2×2 四象限等大均匀布局）。
 *
 * 只重画 UI 布局，业务读写完全复用现有 SettingsDataSource 方法：
 * - 左上点播列表：configLines(0)；右上直播列表：configLines(1)（与设置面板「网络接口」一致）；
 * - 切换/保存：loadConfig(0/1, url, name, callback)（仓库子线路沿用 selectDepotLine），成功后留在本页刷新；
 * - 删除：deleteConfigLine(type, url) + 统一确认弹窗；加载超时与失败走原 TvosLineLoadErrorDialog。
 */
@Composable
fun TvSourcesScreen(
    dataSource: SettingsDataSource,
    onConfigChanged: () -> Unit = {},
    onBack: () -> Unit = {},
) {
    val dark = when (ThemeController.mode) {
        0 -> false
        1 -> true
        else -> isSystemInDarkTheme()
    }
    TvosTheme(darkTheme = dark) {
        val p = LocalTvosPalette.current
        val context = LocalContext.current

        var vodLines by remember { mutableStateOf(runCatching { dataSource.configLines(0) }.getOrDefault(emptyList())) }
        var liveLines by remember { mutableStateOf(runCatching { dataSource.configLines(1) }.getOrDefault(emptyList())) }
        var depotName by remember { mutableStateOf(runCatching { dataSource.depotName() }.getOrDefault("")) }

        var vodName by remember { mutableStateOf("") }
        var vodUrl by remember { mutableStateOf("") }
        var liveName by remember { mutableStateOf("") }
        var liveUrl by remember { mutableStateOf("") }
        var vodMessage by remember { mutableStateOf<String?>(null) }
        var vodMessageError by remember { mutableStateOf(false) }
        var liveMessage by remember { mutableStateOf<String?>(null) }
        var liveMessageError by remember { mutableStateOf(false) }

        var loading by remember { mutableStateOf(false) }
        var loadingLineKey by remember { mutableStateOf<String?>(null) }
        var activeType by remember { mutableIntStateOf(0) }
        var activeUrl by remember { mutableStateOf("") }
        var activeName by remember { mutableStateOf("") }
        var activeLine by remember { mutableStateOf<ConfigLine?>(null) }
        var activeFromAdd by remember { mutableStateOf(false) }
        var requestId by remember { mutableIntStateOf(0) }

        var errorDialog by remember { mutableStateOf(false) }
        var errorTimedOut by remember { mutableStateOf(false) }
        var errorDetail by remember { mutableStateOf("") }
        var errorLabel by remember { mutableStateOf("") }

        var pendingDelete by remember { mutableStateOf<ConfigLine?>(null) }
        // 当前正在配置的草稿目标（0 点播 / 1 直播）：用于网页扫码推送填入当前正在看/操作的配置卡。
        var activeDraftType by remember { mutableIntStateOf(0) }

        val firstLineFocus = remember { FocusRequester() }
        val vodSaveFocus = remember { FocusRequester() }

        fun refresh() {
            vodLines = runCatching { dataSource.configLines(0) }.getOrDefault(emptyList())
            liveLines = runCatching { dataSource.configLines(1) }.getOrDefault(emptyList())
            depotName = runCatching { dataSource.depotName() }.getOrDefault("")
        }

        fun cancelActive() {
            if (loading || loadingLineKey != null) {
                requestId++
                runCatching { dataSource.cancelConfigLoad(activeType) }
                loading = false
                loadingLineKey = null
            }
        }

        fun startLoad(
            type: Int,
            targetUrl: String,
            targetName: String,
            line: ConfigLine?,
            fromAdd: Boolean,
        ) {
            if (loading || loadingLineKey != null) return
            val id = ++requestId
            activeType = type
            activeUrl = targetUrl
            activeName = targetName
            activeLine = line
            activeFromAdd = fromAdd
            errorDialog = false
            if (line != null) loadingLineKey = line.key() else loading = true
            if (fromAdd) {
                if (type == 1) { liveMessage = "正在加载直播接口…"; liveMessageError = false }
                else { vodMessage = "正在加载点播接口…"; vodMessageError = false }
            }
            val onResult: (Boolean, String) -> Unit = { ok, message ->
                if (id == requestId) {
                    loading = false
                    loadingLineKey = null
                    if (ok) {
                        refresh()
                        onConfigChanged()
                        if (fromAdd) {
                            if (type == 1) {
                                liveName = ""; liveUrl = ""
                                liveMessage = "已保存并加载"; liveMessageError = false
                            } else {
                                vodName = ""; vodUrl = ""
                                vodMessage = "已保存并加载"; vodMessageError = false
                            }
                        }
                    } else {
                        if (fromAdd) {
                            if (type == 1) { liveMessage = message.ifBlank { "加载失败" }; liveMessageError = true }
                            else { vodMessage = message.ifBlank { "加载失败" }; vodMessageError = true }
                        }
                        errorLabel = targetName.ifBlank { targetUrl }
                        errorTimedOut = ConfigLoadMessages.isTimeout(message)
                        errorDetail = ConfigLoadMessages.shortError(message)
                        errorDialog = true
                    }
                }
            }
            when {
                type == 1 -> dataSource.loadConfig(1, targetUrl, targetName, onResult)
                depotName.isNotBlank() && line != null -> dataSource.selectDepotLine(targetUrl, targetName, onResult)
                else -> dataSource.loadConfig(type, targetUrl, targetName, onResult)
            }
        }

        LaunchedEffect(loading, loadingLineKey, requestId) {
            if (!loading && loadingLineKey == null) return@LaunchedEffect
            val id = requestId
            delay(ConfigLoadMessages.TIMEOUT_MS)
            if (id != requestId || (!loading && loadingLineKey == null)) return@LaunchedEffect
            requestId++
            runCatching { dataSource.cancelConfigLoad(activeType) }
            loading = false
            loadingLineKey = null
            if (activeFromAdd) {
                if (activeType == 1) { liveMessage = "加载超时"; liveMessageError = true }
                else { vodMessage = "加载超时"; vodMessageError = true }
            }
            errorLabel = activeName.ifBlank { activeUrl }
            errorTimedOut = true
            errorDetail = ""
            errorDialog = true
        }

        LaunchedEffect(Unit) {
            refresh()
            runCatching { dataSource.detectConfigKinds() }
            kotlinx.coroutines.delay(120)
            refresh()
            // 空列表时初始焦点放在按钮上而非输入框，避免进入页面立即弹出软键盘遮挡四象限。
            if (vodLines.isNotEmpty()) runCatching { firstLineFocus.requestFocus() }
            else runCatching { vodSaveFocus.requestFocus() }
            ServerEventBridge.settings.collect { pushed ->
                val draftHint = if (activeDraftType == 1) "live" else "vod"
                val decision = com.onefilm.android.tv.compose.bridge.RemotePushRules.classifyPushedSetting(pushed, draftHint)
                // 只消费地址草稿决策，且 target 必须匹配当前点播/直播（推送其它接口的 target 绝不误写进来）
                if (decision.action == com.onefilm.android.tv.compose.bridge.RemotePushRules.PushAction.ADDRESS_DRAFT) {
                    if (decision.target != "vod" && decision.target != "live") return@collect
                    val toLive = decision.target == "live"
                    if (toLive) {
                        liveUrl = decision.text
                        if (decision.name.isNotBlank()) liveName = decision.name
                        liveMessage = null; liveMessageError = false
                    } else {
                        vodUrl = decision.text
                        if (decision.name.isNotBlank()) vodName = decision.name
                        vodMessage = null; vodMessageError = false
                    }
                }
            }
        }

        LaunchedEffect(errorDialog) {
            if (!errorDialog) {
                delay(80)
                if (vodLines.isNotEmpty()) runCatching { firstLineFocus.requestFocus() }
            }
        }

        DisposableEffect(Unit) {
            onDispose { cancelActive() }
        }

        BackHandler(enabled = true) {
            if (loading || loadingLineKey != null) cancelActive()
            onBack()
        }

        val vodCurrent = vodLines.firstOrNull { it.current }?.name.orEmpty().ifBlank { "未配置" }
        val liveCurrent = liveLines.firstOrNull { it.current }?.name.orEmpty().ifBlank { "未配置" }
        val pushUrl = remember { runCatching { dataSource.configPushUrl() }.getOrDefault("") }
        val qrBitmap by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(initialValue = null, pushUrl) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                if (pushUrl.isBlank()) null else runCatching { dataSource.qrBitmap(pushUrl, 512) }.getOrNull()
            }
        }
        val actionsEnabled = !loading && loadingLineKey == null

        // 与历史/收藏一致：根容器保持透明透出底层壁纸，卡片按「主题透明度」做半透明毛玻璃。
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 48.dp, vertical = 14.dp),
        ) {
            // 页头：标题 + 副标题 + 默认线路胶囊
            Row(
                Modifier.fillMaxWidth().height(56.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = "片源", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = p.label)
                Spacer(Modifier.width(16.dp))
                Text(
                    text = "管理点播与直播线路，点按切换默认线路 · 手机扫码免输入",
                    fontSize = 19.sp,
                    color = p.label2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.weight(1f))
                TvSourcePill("点播默认", vodCurrent)
                Spacer(Modifier.width(12.dp))
                TvSourcePill("直播默认", liveCurrent)
            }

            Spacer(Modifier.height(12.dp))

            // 2×2 四象限等大网格
            Column(
                Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    TvSourceLineCard(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        title = "点播线路",
                        hint = "用于首页、搜索与播放解析 · OK 切换默认",
                        lines = vodLines,
                        loadingKey = loadingLineKey,
                        actionsEnabled = actionsEnabled,
                        firstLineFocus = firstLineFocus,
                        onPick = { line ->
                            activeDraftType = 0
                            if (line.current) {
                                refresh()
                            } else {
                                startLoad(line.type, line.url, line.name, line, fromAdd = false)
                            }
                        },
                        onDelete = { line -> if (actionsEnabled) pendingDelete = line },
                    )
                    TvSourceLineCard(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        title = "直播线路",
                        hint = "用于电视直播频道与节目单 · 点按切换默认",
                        lines = liveLines,
                        loadingKey = loadingLineKey,
                        actionsEnabled = actionsEnabled,
                        firstLineFocus = null,
                        onPick = { line ->
                            activeDraftType = 1
                            if (line.current) {
                                refresh()
                            } else {
                                startLoad(line.type, line.url, line.name, line, fromAdd = false)
                            }
                        },
                        onDelete = { line -> if (actionsEnabled) pendingDelete = line },
                    )
                }

                Row(
                    Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    TvSourceAddCard(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        saveFocus = vodSaveFocus,
                        title = "添加点播线路",
                        hint = "点播接口 · 新增 JSON 点播线路并立即加载",
                        name = vodName,
                        onNameChange = { vodName = it; vodMessage = null },
                        urlLabel = "接口 URL",
                        url = vodUrl,
                        onUrlChange = { vodUrl = it; vodMessage = null },
                        urlPlaceholder = "请输入接口 URL",
                        loading = loading && activeType == 0,
                        enabled = actionsEnabled,
                        message = vodMessage,
                        messageIsError = vodMessageError,
                        qrTitle = "点播配置二维码",
                        qrBitmap = qrBitmap,
                        qrHint = "手机扫码打开配置页，推送后填入本卡",
                        onCardFocus = { activeDraftType = 0 },
                        onSave = {
                            activeDraftType = 0
                            if (vodUrl.isBlank()) {
                                vodMessage = context.getString(R.string.config_url_required)
                                vodMessageError = true
                            } else {
                                startLoad(0, vodUrl.trim(), vodName.trim(), null, fromAdd = true)
                            }
                        },
                    )
                    TvSourceAddCard(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        saveFocus = null,
                        title = "添加直播线路",
                        hint = "直播接口 · 新增直播线路并立即加载",
                        name = liveName,
                        onNameChange = { liveName = it; liveMessage = null },
                        urlLabel = "接口 URL",
                        url = liveUrl,
                        onUrlChange = { liveUrl = it; liveMessage = null },
                        urlPlaceholder = "请输入直播接口 URL",
                        loading = loading && activeType == 1,
                        enabled = actionsEnabled,
                        message = liveMessage,
                        messageIsError = liveMessageError,
                        qrTitle = "直播配置二维码",
                        qrBitmap = qrBitmap,
                        qrHint = "手机扫码打开配置页，推送后填入直播卡",
                        onCardFocus = { activeDraftType = 1 },
                        onSave = {
                            activeDraftType = 1
                            if (liveUrl.isBlank()) {
                                liveMessage = context.getString(R.string.config_url_required)
                                liveMessageError = true
                            } else {
                                startLoad(1, liveUrl.trim(), liveName.trim(), null, fromAdd = true)
                            }
                        },
                    )
                }
            }
        }

        pendingDelete?.let { line ->
            TvosConfirmDialog(
                title = "删除线路",
                message = "确定删除「${line.name.ifBlank { line.url }}」吗？",
                confirmLabel = stringResource(R.string.common_delete),
                confirmStyle = TvosButtonStyle.Danger,
                onConfirm = {
                    runCatching { dataSource.deleteConfigLine(line.type, line.url) }
                    pendingDelete = null
                    refresh()
                    onConfigChanged()
                },
                onDismiss = { pendingDelete = null },
            )
        }

        if (errorDialog) {
            TvosLineLoadErrorDialog(
                title = stringResource(
                    if (errorTimedOut) R.string.config_line_load_timeout_title else R.string.config_line_load_failed_title,
                ),
                message = if (errorTimedOut) {
                    stringResource(R.string.config_line_load_timeout_message, errorLabel)
                } else {
                    stringResource(R.string.config_line_load_failed_message, errorLabel, errorDetail)
                },
                onRetry = {
                    val retryType = activeType
                    val retryFromAdd = activeFromAdd
                    val rUrl = activeUrl
                    val rName = activeName
                    errorDialog = false
                    startLoad(retryType, rUrl, rName, if (retryFromAdd) null else activeLine, retryFromAdd)
                },
                onChangeLine = { errorDialog = false },
                onOpenConfig = { errorDialog = false },
            )
        }
    }
}

private fun ConfigLine.key(): String = "${type}_${url}"

/**
 * 片源页专用紧凑输入框（贴合已确认预览：上方 18sp 标签 + 下方 52dp 输入框）。
 * 与 TV 原生输入框一致的交互：聚焦不自动弹键盘，按 OK 调输入法，↑↓ 交给焦点系统。
 */
@Composable
private fun TvSourceCompactField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
) {
    val p = LocalTvosPalette.current
    var focused by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val shape = RoundedCornerShape(12.dp)

    Column(Modifier.fillMaxWidth()) {
        Text(text = label, fontSize = 18.sp, color = p.label2, maxLines = 1)
        Spacer(Modifier.height(5.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(fontSize = 20.sp, color = p.label),
            cursorBrush = SolidColor(p.focus),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(shape)
                .background(if (focused) p.card else p.sel, shape)
                .border(if (focused) 2.dp else 1.dp, if (focused) p.focus else p.track, shape)
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.DirectionUp -> { focusManager.moveFocus(FocusDirection.Up); true }
                        Key.DirectionDown -> { focusManager.moveFocus(FocusDirection.Down); true }
                        Key.DirectionCenter, Key.Enter -> { runCatching { keyboard?.show() }; true }
                        else -> false
                    }
                },
            decorationBox = { inner ->
                Box(
                    Modifier.fillMaxSize().padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isBlank()) {
                        Text(
                            text = placeholder,
                            fontSize = 18.sp,
                            color = p.label3,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    inner()
                }
            },
        )
    }
}

@Composable
private fun TvSourcePill(label: String, value: String) {
    val p = LocalTvosPalette.current
    Row(
        modifier = Modifier
            .height(38.dp)
            .clip(RoundedCornerShape(19.dp))
            .background(p.panel.copy(alpha = com.onefilm.android.tv.compose.design.tvos.TvosOpacity.alpha))
            .border(1.dp, p.ring, RoundedCornerShape(19.dp))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(p.green))
        Spacer(Modifier.width(8.dp))
        Text(text = "$label · ", fontSize = 17.sp, color = p.label2, maxLines = 1)
        Text(
            text = value,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = p.label,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(170.dp),
        )
    }
}

@Composable
private fun TvSourceLineCard(
    modifier: Modifier,
    title: String,
    hint: String,
    lines: List<ConfigLine>,
    loadingKey: String?,
    actionsEnabled: Boolean,
    firstLineFocus: FocusRequester?,
    onPick: (ConfigLine) -> Unit,
    onDelete: (ConfigLine) -> Unit,
) {
    val p = LocalTvosPalette.current
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .clip(shape)
            .background(p.panel.copy(alpha = com.onefilm.android.tv.compose.design.tvos.TvosOpacity.alpha))
            .border(1.dp, p.ring, shape)
            .padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(text = title, fontSize = 25.sp, fontWeight = FontWeight.Bold, color = p.label)
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(p.icoBg)
                    .padding(horizontal = 10.dp, vertical = 2.dp),
            ) {
                Text(text = "${lines.size} 条", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = p.label2)
            }
            Spacer(Modifier.weight(1f))
            if (lines.any { it.current }) {
                Text(text = "✓ 当前默认已勾选", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = p.green)
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(text = hint, fontSize = 17.sp, color = p.label2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(10.dp))

        if (lines.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(text = "暂无已保存线路，可通过下方表单或扫码添加", fontSize = 20.sp, color = p.label3)
            }
        } else {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                lines.forEach { line ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        val isLoadingThis = loadingKey != null && loadingKey == line.key()
                        val itemModifier = Modifier.weight(1f).height(62.dp)
                            .let { m -> if (firstLineFocus != null && line == lines.first()) m.focusRequester(firstLineFocus) else m }
                        TvosFocusable(
                            modifier = itemModifier,
                            enabled = actionsEnabled,
                            selected = line.current,
                            selectedColor = p.sel,
                            baseColor = Color.Transparent,
                            focusStyle = TvosFocusStyle.Pill,
                            focusScale = 1.01f,
                            shape = RoundedCornerShape(12.dp),
                            onClick = { if (actionsEnabled) onPick(line) },
                            contentAlignment = Alignment.CenterStart,
                        ) { focused ->
                            Row(
                                Modifier.fillMaxWidth().background(if (focused) Color.Transparent else p.sel, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val fg = if (focused) p.focusFg else p.label
                                val subFg = if (focused) p.focusFg.copy(alpha = 0.7f) else p.label3
                                Box(
                                    Modifier.size(24.dp).clip(CircleShape).background(if (line.current) p.green else Color.Transparent)
                                        .border(2.dp, if (line.current) p.green else subFg, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (line.current) Text("✓", fontSize = 15.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = if (isLoadingThis) "${line.name}（加载中…）" else line.name.ifBlank { line.url },
                                        fontSize = 21.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = fg,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = line.url,
                                        fontSize = 14.sp,
                                        color = subFg,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Box(
                            Modifier.clip(RoundedCornerShape(8.dp)).background(p.icoBg)
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = if (line.type == 0) (if (line.kind == 1) "单仓" else if (line.kind == 2) "多仓" else "点播") else "直播",
                                fontSize = 14.sp,
                                color = p.label2,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        if (line.current) {
                            Box(
                                Modifier.clip(RoundedCornerShape(8.dp))
                                    .background(p.green.copy(alpha = 0.15f))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(text = "默认", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = p.green)
                            }
                            Spacer(Modifier.width(6.dp))
                        }
                        TvosFocusable(
                            modifier = Modifier.width(68.dp).height(44.dp),
                            enabled = actionsEnabled,
                            focusStyle = TvosFocusStyle.Ring,
                            shape = RoundedCornerShape(10.dp),
                            contentAlignment = Alignment.Center,
                            onClick = { if (actionsEnabled) onDelete(line) },
                        ) { focused ->
                            Box(
                                Modifier.fillMaxSize().background(if (focused) p.red else Color.Transparent, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "删除",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (focused) Color.White else p.red,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvSourceAddCard(
    modifier: Modifier,
    saveFocus: FocusRequester?,
    title: String,
    hint: String,
    name: String,
    onNameChange: (String) -> Unit,
    urlLabel: String,
    url: String,
    onUrlChange: (String) -> Unit,
    urlPlaceholder: String,
    loading: Boolean,
    enabled: Boolean,
    message: String?,
    messageIsError: Boolean,
    qrTitle: String,
    qrBitmap: android.graphics.Bitmap?,
    qrHint: String,
    onCardFocus: () -> Unit,
    onSave: () -> Unit,
) {
    val p = LocalTvosPalette.current
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .clip(shape)
            .background(p.panel.copy(alpha = com.onefilm.android.tv.compose.design.tvos.TvosOpacity.alpha))
            .border(1.dp, p.ring, shape)
            .onFocusChanged { if (it.hasFocus) onCardFocus() }
            .padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = title, fontSize = 25.sp, fontWeight = FontWeight.Bold, color = p.label)
            Spacer(Modifier.width(14.dp))
            Text(text = hint, fontSize = 17.sp, color = p.label2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(8.dp))

        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Column(Modifier.weight(1f).fillMaxHeight()) {
                TvSourceCompactField(
                    label = "线路名称",
                    value = name,
                    onValueChange = onNameChange,
                    placeholder = "请输入线路名称",
                )
                Spacer(Modifier.height(10.dp))
                TvSourceCompactField(
                    label = urlLabel,
                    value = url,
                    onValueChange = onUrlChange,
                    placeholder = urlPlaceholder,
                )
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = if (saveFocus != null) Modifier.focusRequester(saveFocus) else Modifier) {
                        TvosActionButton(
                            text = if (loading) "加载中…" else "保存并加载",
                            onClick = onSave,
                            style = TvosButtonStyle.Primary,
                            enabled = enabled && !loading,
                            minWidth = 170.dp,
                            height = 50.dp,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = message ?: "URL 必填，保存后立即切换默认线路",
                        fontSize = 15.sp,
                        color = if (message == null) p.label3 else if (messageIsError) p.red else p.green,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 20.sp,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Column(
                Modifier.width(156.dp).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(text = qrTitle, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = p.label, maxLines = 1)
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier.size(128.dp).clip(RoundedCornerShape(12.dp)).background(Color.White).padding(7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = qrTitle,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Text("二维码\n不可用", fontSize = 14.sp, color = Color.Gray, textAlign = TextAlign.Center)
                    }
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    text = qrHint,
                    fontSize = 12.sp,
                    color = p.label3,
                    textAlign = TextAlign.Center,
                    lineHeight = 16.sp,
                    maxLines = 2,
                )
            }
        }
    }
}
