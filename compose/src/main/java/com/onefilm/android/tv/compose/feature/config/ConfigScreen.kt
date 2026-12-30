package com.onefilm.android.tv.compose.feature.config

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.onefilm.android.tv.compose.R
import com.onefilm.android.tv.compose.bridge.ConfigLine
import com.onefilm.android.tv.compose.bridge.ConfigLoadMessages
import com.onefilm.android.tv.compose.bridge.ServerEventBridge
import com.onefilm.android.tv.compose.bridge.SettingsDataSource
import com.onefilm.android.tv.compose.design.ThemeController
import com.onefilm.android.tv.compose.design.tvos.LocalTvosPalette
import com.onefilm.android.tv.compose.design.tvos.TvosActionButton
import com.onefilm.android.tv.compose.design.tvos.TvosButtonStyle
import com.onefilm.android.tv.compose.design.tvos.TvosField
import com.onefilm.android.tv.compose.design.tvos.TvosFocusable
import com.onefilm.android.tv.compose.design.tvos.TvosLineLoadErrorDialog
import com.onefilm.android.tv.compose.design.tvos.TvosTheme
import kotlinx.coroutines.delay

/** 配置页：只重画 UI，dataSource 的读写与回调保持原样。 */
@Composable
fun ConfigScreen(
    dataSource: SettingsDataSource,
    onBack: () -> Unit,
    onDone: () -> Unit,
    onConfigChanged: () -> Unit = {},
) {
    var type by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var loadingLineKey by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var lines by remember { mutableStateOf(dataSource.allConfigLines()) }
    var pendingDeleteLine by remember { mutableStateOf<com.onefilm.android.tv.compose.bridge.ConfigLine?>(null) }
    val firstLineFocus = remember { FocusRequester() }
    val resContext = LocalContext.current
    var activeLine by remember { mutableStateOf<ConfigLine?>(null) }
    var activeType by remember { mutableStateOf(0) }
    var activeUrl by remember { mutableStateOf("") }
    var activeName by remember { mutableStateOf("") }
    var requestId by remember { mutableStateOf(0) }
    var errorDialog by remember { mutableStateOf(false) }
    var errorTimedOut by remember { mutableStateOf(false) }
    var errorDetail by remember { mutableStateOf("") }
    var errorLabel by remember { mutableStateOf("") }
    var errorWasLinePick by remember { mutableStateOf(false) }

    fun cancelActive() {
        if (loading || loadingLineKey != null) {
            requestId++
            dataSource.cancelConfigLoad(activeType)
            loading = false
            loadingLineKey = null
            activeLine = null
        }
    }

    fun startLoad(
        targetType: Int,
        targetUrl: String,
        targetName: String,
        line: ConfigLine?,
        fromLinePick: Boolean,
    ) {
        if (loading || loadingLineKey != null) return
        val id = ++requestId
        activeType = targetType
        activeUrl = targetUrl
        activeName = targetName
        activeLine = line
        error = null
        errorDialog = false
        if (line != null) loadingLineKey = line.key() else loading = true
        dataSource.loadConfig(targetType, targetUrl, targetName) { ok, message ->
            if (id != requestId) return@loadConfig
            loading = false
            loadingLineKey = null
            activeLine = null
            if (ok) {
                onConfigChanged()
                onDone()
            } else {
                error = message
                errorLabel = targetName.ifBlank { targetUrl }
                errorTimedOut = ConfigLoadMessages.isTimeout(message)
                errorDetail = ConfigLoadMessages.shortError(message)
                errorWasLinePick = fromLinePick
                errorDialog = true
            }
        }
    }

    LaunchedEffect(loading, loadingLineKey, requestId) {
        if (!loading && loadingLineKey == null) return@LaunchedEffect
        val id = requestId
        delay(ConfigLoadMessages.TIMEOUT_MS)
        if (id != requestId || (!loading && loadingLineKey == null)) return@LaunchedEffect
        requestId++
        dataSource.cancelConfigLoad(activeType)
        val wasLinePick = activeLine != null
        loading = false
        loadingLineKey = null
        activeLine = null
        errorLabel = activeName.ifBlank { activeUrl }
        errorTimedOut = true
        errorDetail = ""
        errorWasLinePick = wasLinePick
        errorDialog = true
    }
    val pushUrl = remember { dataSource.configPushUrl() }
    val qrBitmap by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(initialValue = null, pushUrl) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            if (pushUrl.isBlank()) null else runCatching { dataSource.qrBitmap(pushUrl, 640) }.getOrNull()
        }
    }

    fun refreshLines() {
        lines = dataSource.allConfigLines()
    }

    LaunchedEffect(Unit) {
        refreshLines()
        ServerEventBridge.settings.collect { pushed ->
            val decision = com.onefilm.android.tv.compose.bridge.RemotePushRules.classifyPushedSetting(pushed)
            // 只接收地址草稿类推送，EPG/弹幕/MTRAN/LLM/#key 专用键绝不写进接口地址草稿
            if (decision.action == com.onefilm.android.tv.compose.bridge.RemotePushRules.PushAction.ADDRESS_DRAFT &&
                (decision.target == "vod" || decision.target == "live" || decision.target.isBlank())
            ) {
                name = decision.name
                url = decision.text
                error = null
            }
        }
    }

    LaunchedEffect(Unit) {
        dataSource.detectConfigKinds()
        refreshLines()
    }

    LaunchedEffect(lines) {
        if (lines.isNotEmpty()) {
            delay(80)
            runCatching { firstLineFocus.requestFocus() }
        }
    }

    val dark = when (ThemeController.mode) {
        0 -> false
        1 -> true
        else -> isSystemInDarkTheme()
    }

    Dialog(
        onDismissRequest = {
            if (loading || loadingLineKey != null) cancelActive()
            onBack()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        TvosTheme(darkTheme = dark) {
            val p = LocalTvosPalette.current
            Column(
                Modifier
                    .width(1320.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(p.panel.copy(alpha = com.onefilm.android.tv.compose.design.tvos.TvosOpacity.alpha))
                    .padding(horizontal = 32.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "配置",
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                        color = p.label,
                    )
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = stringResource(R.string.config_scan_push_hint),
                        fontSize = 25.sp,
                        color = p.label2,
                    )
                    Spacer(Modifier.weight(1f))
                }

                Text(
                    text = stringResource(
                        R.string.config_tip,
                        pushUrl.ifBlank { stringResource(R.string.config_push_off) },
                    ),
                    fontSize = 25.sp,
                    lineHeight = 30.sp,
                    color = p.label2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    Modifier.fillMaxWidth().height(400.dp),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                ) {
                    // 二维码白卡
                    Column(
                        Modifier
                            .width(400.dp)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White)
                            .padding(horizontal = 24.dp, vertical = 26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.config_scan_title),
                            fontSize = 28.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF1C1C1E),
                        )
                        Spacer(Modifier.height(14.dp))
                        val qrBmp = qrBitmap
                        if (qrBmp != null) {
                            Image(
                                bitmap = qrBmp.asImageBitmap(),
                                contentDescription = stringResource(R.string.config_qr_desc),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.size(320.dp),
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.config_qr_failed),
                                fontSize = 25.sp,
                                color = Color(0xFF3A3A3C),
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = pushUrl,
                            fontSize = 20.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFF3A3A3C),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    // 接口线路：每行一张 p.sel 卡片（与首页数据源弹窗一致），不再用分隔线。
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(18.dp)),
                    ) {
                        Text(
                            text = stringResource(R.string.config_lines_title),
                            fontSize = 25.sp,
                            color = p.label2,
                            modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 10.dp),
                        )
                        if (lines.isEmpty()) {
                            Text(
                                text = stringResource(R.string.config_no_lines),
                                fontSize = 28.sp,
                                color = p.label2,
                                modifier = Modifier.padding(20.dp),
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                itemsIndexed(lines, key = { _, line -> line.key() }) { index, line ->
                                    ConfigLineRow(
                                        line = line,
                                        loading = loadingLineKey == line.key(),
                                        enabled = loadingLineKey == null && !loading,
                                        focusRequester = if (index == 0) firstLineFocus else null,
                                        onPick = {
                                            if (loadingLineKey == null && !loading) {
                                                type = line.type
                                                name = line.name
                                                url = line.url
                                                error = null
                                                startLoad(line.type, line.url, line.name, line, true)
                                            }
                                        },
                                        onDelete = {
                                            if (loadingLineKey == null && !loading) {
                                                pendingDeleteLine = line
                                            }
                                        },
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.config_scan_push_note),
                            fontSize = 25.sp,
                            lineHeight = 30.sp,
                            color = p.label2,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        )
                    }
                }

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TvosField(
                        label = "线路名称",
                        value = name,
                        onValueChange = { name = it },
                        placeholder = stringResource(R.string.config_line_name_hint),
                        modifier = Modifier.weight(1f),
                        stacked = true,
                    )
                    TvosField(
                        label = "接口 URL",
                        value = url,
                        onValueChange = { url = it },
                        placeholder = stringResource(R.string.config_url_hint),
                        modifier = Modifier.weight(1f),
                        stacked = true,
                    )
                    TvosActionButton(
                        text = if (loading) {
                            stringResource(R.string.settings_loading)
                        } else {
                            stringResource(R.string.config_save_and_load)
                        },
                        enabled = !loading && loadingLineKey == null,
                        style = TvosButtonStyle.Primary,
                        height = 80.dp,
                        minWidth = 232.dp,
                        onClick = {
                            if (url.isBlank()) {
                                error = resContext.getString(R.string.config_url_required)
                            } else {
                                startLoad(type, url.trim(), name.trim(), null, false)
                            }
                        },
                    )
                }

                error?.let {
                    Text(
                        text = it,
                        fontSize = 25.sp,
                        color = p.red,
                    )
                }
            }
        }
    }

    if (errorDialog) {
        TvosLineLoadErrorDialog(
            title = stringResource(
                if (errorTimedOut) R.string.config_line_load_timeout_title
                else R.string.config_line_load_failed_title,
            ),
            message = if (errorTimedOut) {
                stringResource(R.string.config_line_load_timeout_message, errorLabel)
            } else {
                stringResource(R.string.config_line_load_failed_message, errorLabel, errorDetail)
            },
            onRetry = {
                errorDialog = false
                startLoad(activeType, activeUrl, activeName, activeLine, errorWasLinePick)
            },
            onChangeLine = { errorDialog = false },
            onOpenConfig = {
                errorDialog = false
            },
        )
    }

    // 删除线路前统一走共享确认弹窗。
    pendingDeleteLine?.let { line ->
        com.onefilm.android.tv.compose.design.tvos.TvosConfirmDialog(
            title = "删除线路",
            message = "确定删除「${line.name.ifBlank { line.url }}」吗？",
            confirmLabel = stringResource(R.string.common_delete),
            confirmStyle = TvosButtonStyle.Danger,
            onConfirm = {
                dataSource.deleteConfigLine(line.type, line.url)
                refreshLines()
                onConfigChanged()
                pendingDeleteLine = null
            },
            onDismiss = { pendingDeleteLine = null },
        )
    }
}

@Composable
private fun ConfigLineRow(
    line: ConfigLine,
    loading: Boolean,
    enabled: Boolean,
    focusRequester: FocusRequester? = null,
    onPick: () -> Unit,
    onDelete: () -> Unit,
) {
    val p = LocalTvosPalette.current
    val canAct = enabled && !loading
    Row(
        Modifier.fillMaxWidth().height(60.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TvosFocusable(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
            shape = RoundedCornerShape(10.dp),
            focusScale = 1.0f,
            baseColor = p.sel,
            selectedColor = p.sel,
            enabled = canAct,
            contentAlignment = Alignment.CenterStart,
            onClick = onPick,
        ) {
            val fg = androidx.compose.material3.LocalContentColor.current
            val kindLabel = when (line.kind) {
                2 -> stringResource(R.string.config_multi_repo)
                1 -> stringResource(R.string.config_single_repo)
                else -> "线路"
            }
            val typeLabel = if (line.type == 1) {
                stringResource(R.string.config_live_tag)
            } else {
                "点播"
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (loading) stringResource(R.string.settings_loading) else line.name.ifBlank { line.url },
                    fontSize = 30.sp,
                    fontWeight = if (line.current) FontWeight.SemiBold else FontWeight.Medium,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "$kindLabel-$typeLabel",
                    fontSize = 25.sp,
                    color = fg.copy(alpha = 0.62f),
                    maxLines = 1,
                )
                if (line.current) {
                    Spacer(Modifier.width(8.dp))
                    Text("✓", fontSize = 28.sp, color = fg.copy(alpha = 0.62f))
                }
            }
        }
        TvosFocusable(
            modifier = Modifier.height(40.dp),
            shape = RoundedCornerShape(10.dp),
            baseColor = Color.Transparent,
            baseForeground = p.red,
            focusBackground = p.red,
            focusForeground = Color.White,
            focusScale = 1f,
            enabled = canAct,
            contentAlignment = Alignment.Center,
            onClick = onDelete,
        ) {
            Text(
                text = stringResource(R.string.common_delete),
                fontSize = 28.sp,
                color = androidx.compose.material3.LocalContentColor.current,
                modifier = Modifier.padding(horizontal = 14.dp),
            )
        }
    }
}

@Composable
private fun ConfigSeparator() {
    val p = LocalTvosPalette.current
    Box(
        Modifier
            .padding(start = 20.dp)
            .fillMaxWidth()
            .height(1.dp)
            .background(p.sep),
    )
}

private fun ConfigLine.key(): String = "$type|$url|$name"
