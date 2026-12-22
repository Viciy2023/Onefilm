package com.onefilm.android.tv.compose.feature.lines

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.onefilm.android.tv.compose.R
import com.onefilm.android.tv.compose.bridge.ConfigLine
import com.onefilm.android.tv.compose.bridge.ConfigLoadMessages
import com.onefilm.android.tv.compose.bridge.SettingsDataSource
import com.onefilm.android.tv.compose.design.ThemeController
import com.onefilm.android.tv.compose.design.tvos.LocalTvosPalette
import com.onefilm.android.tv.compose.design.tvos.TvosActionButton
import com.onefilm.android.tv.compose.design.tvos.TvosButtonStyle
import com.onefilm.android.tv.compose.design.tvos.TvosFocusable
import com.onefilm.android.tv.compose.design.tvos.TvosLineLoadErrorDialog
import com.onefilm.android.tv.compose.design.tvos.TvosTheme
import kotlinx.coroutines.delay

/** 线路页：只重画 UI，切换/删除回调与 dataSource 保持不变。 */
@Composable
fun LinesScreen(
    dataSource: SettingsDataSource,
    onDone: () -> Unit,
    onConfigChanged: () -> Unit = {},
    onOpenConfig: (() -> Unit)? = null,
) {
    var depotName by remember { mutableStateOf(dataSource.depotName()) }
    fun currentLines(): List<ConfigLine> =
        dataSource.depotLines().ifEmpty { dataSource.allConfigLines() }
    var lines by remember { mutableStateOf(currentLines()) }
    var pendingDeleteLine by remember { mutableStateOf<com.onefilm.android.tv.compose.bridge.ConfigLine?>(null) }
    var loadingKey by remember { mutableStateOf<String?>(null) }
    var activeLine by remember { mutableStateOf<ConfigLine?>(null) }
    var activeType by remember { mutableStateOf(0) }
    var requestId by remember { mutableStateOf(0) }
    var errorDialog by remember { mutableStateOf(false) }
    var errorLine by remember { mutableStateOf<ConfigLine?>(null) }
    var errorTimedOut by remember { mutableStateOf(false) }
    var errorDetail by remember { mutableStateOf("") }
    val firstLineFocus = remember { FocusRequester() }

    fun cancelActive() {
        if (loadingKey != null || activeLine != null) {
            requestId++
            dataSource.cancelConfigLoad(activeType)
            loadingKey = null
            activeLine = null
        }
    }

    fun startLoad(line: ConfigLine) {
        if (loadingKey != null) return
        val id = ++requestId
        loadingKey = line.key()
        activeLine = line
        activeType = line.type
        errorDialog = false
        val onResult: (Boolean, String) -> Unit = { ok, message ->
            if (id == requestId) {
                loadingKey = null
                activeLine = null
                if (ok) {
                    errorLine = null
                    onConfigChanged()
                    onDone()
                } else {
                    errorLine = line
                    errorTimedOut = ConfigLoadMessages.isTimeout(message)
                    errorDetail = ConfigLoadMessages.shortError(message)
                    errorDialog = true
                }
            }
        }
        when {
            line.type == 1 -> dataSource.loadConfig(1, line.url, line.name, onResult)
            depotName.isNotBlank() -> dataSource.selectDepotLine(line.url, line.name, onResult)
            else -> dataSource.loadConfig(line.type, line.url, line.name, onResult)
        }
    }

    LaunchedEffect(loadingKey, requestId) {
        if (loadingKey == null) return@LaunchedEffect
        val id = requestId
        val line = activeLine ?: return@LaunchedEffect
        delay(ConfigLoadMessages.TIMEOUT_MS)
        if (id != requestId || loadingKey == null) return@LaunchedEffect
        requestId++
        dataSource.cancelConfigLoad(line.type)
        loadingKey = null
        activeLine = null
        errorLine = line
        errorTimedOut = true
        errorDetail = ""
        errorDialog = true
    }

    LaunchedEffect(errorDialog) {
        if (!errorDialog) {
            delay(80)
            runCatching { firstLineFocus.requestFocus() }
        }
    }

    fun refresh() {
        depotName = dataSource.depotName()
        lines = currentLines()
    }

    LaunchedEffect(Unit) { refresh() }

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
            if (loadingKey != null) {
                cancelActive()
                onDone()
            } else {
                onDone()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        TvosTheme(darkTheme = dark) {
            val p = LocalTvosPalette.current
            Column(
                Modifier
                    .width(1100.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(p.panel.copy(alpha = com.onefilm.android.tv.compose.design.tvos.TvosOpacity.alpha))
                    .padding(horizontal = 36.dp, vertical = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.detail_lines),
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                        color = p.label,
                    )
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = if (depotName.isBlank()) {
                            stringResource(R.string.lines_count, lines.size)
                        } else {
                            stringResource(R.string.lines_depot, depotName) + " · " + stringResource(R.string.lines_count, lines.size)
                        },
                        fontSize = 25.sp,
                        color = p.label2,
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(
                        text = stringResource(R.string.lines_hint),
                        fontSize = 25.sp,
                        color = p.label2,
                    )
                    Spacer(Modifier.weight(1f))
                }

                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp)),
                ) {
                    Text(
                        text = "仓库线路",
                        fontSize = 25.sp,
                        color = p.label2,
                        modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 10.dp),
                    )
                    if (lines.isEmpty()) {
                        Text(
                            text = if (depotName.isBlank()) {
                                stringResource(R.string.lines_empty_hint)
                            } else {
                                stringResource(R.string.lines_no_line)
                            },
                            fontSize = 28.sp,
                            color = p.label2,
                            modifier = Modifier.padding(20.dp),
                        )
                    } else {
                        LazyColumn(
                            // 列表高度比面板其它页矮一档：线路弹层在电视/手机上都不该顶满屏幕
                            // （原来 600dp，加头尾约 760dp，手机上占屏高 88%；改 480dp 后约 74%）。
                            modifier = Modifier.fillMaxWidth().height(480.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            itemsIndexed(lines, key = { _, line -> line.key() }) { index, line ->
                                LineRow(
                                    line = line,
                                    loading = loadingKey == line.key(),
                                    enabled = loadingKey == null,
                                    focusRequester = if (index == 0) firstLineFocus else null,
                                    onPick = {
                                        if (loadingKey == null) {
                                            startLoad(line)
                                        }
                                    },
                                    onDelete = {
                                        if (loadingKey == null) {
                                            pendingDeleteLine = line
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

            }
        }
    }

    if (errorDialog) {
        val line = errorLine
        val label = line?.name?.takeIf { it.isNotBlank() } ?: line?.url.orEmpty()
        TvosLineLoadErrorDialog(
            title = stringResource(
                if (errorTimedOut) R.string.config_line_load_timeout_title
                else R.string.config_line_load_failed_title,
            ),
            message = if (errorTimedOut) {
                stringResource(R.string.config_line_load_timeout_message, label)
            } else {
                stringResource(R.string.config_line_load_failed_message, label, errorDetail)
            },
            onRetry = {
                errorDialog = false
                line?.let { startLoad(it) }
            },
            onChangeLine = { errorDialog = false },
            onOpenConfig = {
                errorDialog = false
                if (onOpenConfig != null) {
                    onOpenConfig()
                } else {
                    onDone()
                }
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
                refresh()
                onConfigChanged()
                pendingDeleteLine = null
            },
            onDismiss = { pendingDeleteLine = null },
        )
    }
}

@Composable
private fun LineRow(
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
            focusScale = 1f,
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
private fun LineSeparator() {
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
