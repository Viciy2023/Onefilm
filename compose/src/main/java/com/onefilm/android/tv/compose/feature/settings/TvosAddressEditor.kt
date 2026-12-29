package com.onefilm.android.tv.compose.feature.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onefilm.android.tv.compose.bridge.ConfigLine
import com.onefilm.android.tv.compose.design.tvos.LocalTvosPalette
import com.onefilm.android.tv.compose.design.tvos.TvosField
import com.onefilm.android.tv.compose.design.tvos.TvosActionButton
import com.onefilm.android.tv.compose.design.tvos.TvosButtonStyle
import com.onefilm.android.tv.compose.design.tvos.TvosFocusable
import com.onefilm.android.tv.compose.design.tvos.TvosType
import com.onefilm.android.tv.compose.design.tvos.tvosText

/**
 * 网络接口 / 地址二屏（tvOS）。
 *
 * 对应设计 `docs/tvos/2026-12-05-settings-tvos.md` §2.1：
 * 分区标题 → 仓库线路（载入）→ 已保存线路（载入 / 删除）→ 名称 · 地址（· 密钥 · 模型）
 * + 右侧二维码 → 返回 / 保存 / 取消。
 *
 * 这里只做 UI，读写全部由 [TvosSettingsScreen] 调 `SettingsDataSource` 完成。
 *
 * 为什么不用 `PanFieldRow` / `PanTextField`：那套是设置列表里的行内控件（34dp 高），
 * 二屏是独立编辑页，设计稿给了 80dp 字段、112 标签、190 二维码列的规格，两者尺寸与层级不同。
 */
@Composable
fun TvosAddressEditor(
    showKey: Boolean,
    showModel: Boolean,
    name: String,
    onNameChange: (String) -> Unit,
    url: String,
    onUrlChange: (String) -> Unit,
    key: String,
    onKeyChange: (String) -> Unit,
    model: String,
    onModelChange: (String) -> Unit,
    depotTitle: String,
    depotLines: List<ConfigLine>,
    savedLines: List<ConfigLine>,
    qrBitmap: android.graphics.Bitmap?,
    qrHint: String,
    loading: Boolean,
    message: String?,
    messageIsError: Boolean,
    saving: Boolean,
    onLoadDepot: (ConfigLine) -> Unit,
    onLoadSaved: (ConfigLine) -> Unit,
    onDeleteSaved: (ConfigLine) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    onBack: () -> Unit,
    onClearKey: () -> Unit,
    firstFieldFocus: FocusRequester,
    firstSavedFocus: FocusRequester,
    firstDepotFocus: FocusRequester,
    /** 调试：字段不可聚焦，焦点顺序变成 返回 → 保存 → 取消（手机输入法会抢方向键）。 */
    readOnlyFields: Boolean = false,
    hasStoredKey: Boolean = false,
    urlFieldFocus: androidx.compose.ui.focus.FocusRequester? = null,
    modifier: Modifier = Modifier,
) {
    val p = LocalTvosPalette.current
    // 使用调用方传入的 modifier（保留父容器 weight 高度约束），内部列表限高滚动，保证底部保存/返回按钮始终可见不被挤出
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (depotLines.isNotEmpty()) {
            TvosSectionTitle(depotTitle.ifBlank { "仓库线路" })
            depotLines.forEachIndexed { index, line ->
                TvosLineRow(
                    line = line,
                    enabled = !loading,
                    showDelete = false,
                    modifier = if (index == 0) Modifier.focusRequester(firstDepotFocus) else Modifier,
                    onLoad = { onLoadDepot(line) },
                    onDelete = {},
                )
            }
        }

        if (savedLines.isNotEmpty()) {
            // 自适应高度：占满标题与地址区之外剩余的一屏空间，超出只在框内滚动。
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                savedLines.forEachIndexed { index, line ->
                    TvosLineRow(
                        line = line,
                        enabled = !loading,
                        showDelete = true,
                        modifier = if (index == 0) Modifier.focusRequester(firstSavedFocus) else Modifier,
                        onLoad = { onLoadSaved(line) },
                        onDelete = { onDeleteSaved(line) },
                    )
                }
            }
        }

        TvosSectionTitle("接口地址")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TvosField(
                    focusable = !readOnlyFields,
                    label = "名称",
                    value = name,
                    onValueChange = onNameChange,
                    placeholder = "可留空，默认用接口名称",
                    modifier = Modifier.focusRequester(firstFieldFocus),
                )
                TvosField(
                    focusable = !readOnlyFields,
                    label = "地址",
                    value = url,
                    onValueChange = onUrlChange,
                    placeholder = "http://…/config.json",
                    modifier = if (urlFieldFocus != null) Modifier.focusRequester(urlFieldFocus) else Modifier,
                )
                if (showKey) {
                    TvosField(
                        focusable = !readOnlyFields,
                        label = "密钥",
                        value = key,
                        onValueChange = onKeyChange,
                        placeholder = "留空表示沿用已保存的密钥",
                        password = true,
                    )
                    if (hasStoredKey && !readOnlyFields) {
                        TvosInlineAction("清除已保存的密钥", enabled = !loading, onClick = onClearKey)
                    }
                }
                if (showModel) {
                    TvosField(
                        focusable = !readOnlyFields,
                        label = "模型",
                        value = model,
                        onValueChange = onModelChange,
                        placeholder = "例如 deepseek-chat",
                    )
                }
                if (url.isBlank() && !loading) {
                    Text("地址不能为空", style = TvosType.hint.copy(fontSize = 25.sp), color = Color(0xFFFF453A))
                }
                Text(
                    "按 OK 调出输入法；电视没有输入法时，请用扫码推送或载入已保存线路",
                    style = TvosType.hint.copy(fontSize = 25.sp),
                    color = p.label3,
                )
                message?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        style = TvosType.hint.copy(fontSize = 25.sp),
                        color = if (messageIsError) Color(0xFFFF453A) else p.label2,
                    )
                }
            }

            if (qrBitmap != null) {
                // 二维码高度对齐右侧「名称 + 地址」两个输入框加中间 8dp 间隔（80+8+80=168dp）。
                Box(
                    modifier = Modifier.width(190.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "配置二维码",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(168.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White)
                            .padding(4.dp),
                    )
                }
            } else {
                Column(Modifier.width(190.dp)) {
                    Text("二维码不可用", style = TvosType.hint.copy(fontSize = 25.sp), color = p.label3)
                    Text("服务未启动时无法扫码推送", style = TvosType.hint.copy(fontSize = 25.sp), color = p.label3)
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TvosActionButton(
                text = "返回",
                onClick = onBack,
                enabled = !loading && !saving,
                modifier = if (readOnlyFields) Modifier.focusRequester(firstFieldFocus) else Modifier,
            )
            Spacer(Modifier.weight(1f))
            TvosActionButton(
                text = if (saving) "保存中…" else "保存",
                onClick = onSave,
                enabled = !loading && !saving && url.isNotBlank(),
                style = TvosButtonStyle.Primary,
            )
            TvosActionButton(text = "取消", onClick = onCancel, enabled = !loading && !saving)
        }
    }
}

@Composable
private fun TvosSectionTitle(text: String) {
    val p = LocalTvosPalette.current
    Text(text, style = TvosType.small.copy(fontSize = 28.sp), color = p.label2, modifier = Modifier.padding(top = 4.dp))
}

/** 已保存 / 仓库线路一行：整行可载入，右侧独立「删除」块。 */
@Composable
private fun TvosLineRow(
    line: ConfigLine,
    enabled: Boolean,
    showDelete: Boolean,
    modifier: Modifier = Modifier,
    onLoad: () -> Unit,
    onDelete: () -> Unit,
) {
    val p = LocalTvosPalette.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TvosFocusable(
            modifier = Modifier.weight(1f),
            enabled = enabled,
            selected = line.current,
            shape = RoundedCornerShape(12.dp),
            baseColor = p.card,
            selectedColor = p.icoBg,
            focusBackground = p.focus,
            focusForeground = p.focusFg,
            focusScale = 1.01f,
            onClick = onLoad,
        ) { focused ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 72.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(if (line.current) p.label else Color.Transparent)
                        .border(2.dp, if (line.current) p.label else p.label3, CircleShape),
                    contentAlignment = androidx.compose.ui.Alignment.Center,
                ) {
                    if (line.current) Text("✓", fontSize = 12.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = p.card)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        text = line.name.ifBlank { line.url },
                        style = TvosType.value.copy(fontSize = 24.sp),
                        color = if (focused) p.focusFg else p.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = line.url,
                        style = TvosType.hint.copy(fontSize = 19.sp),
                        color = if (focused) p.focusFg.copy(alpha = 0.75f) else p.label2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (line.hasKey) {
                    Text(
                        text = "已存密钥",
                        style = TvosType.hint.copy(fontSize = 18.sp),
                        color = if (focused) p.focusFg else p.label2,
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(p.icoBg)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                if (line.current) {
                    Text(
                        text = "当前",
                        style = TvosType.hint.copy(fontSize = 18.sp),
                        color = if (focused) p.focusFg else p.label,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(p.icoBg)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
        if (showDelete) {
            TvosFocusable(
                enabled = enabled,
                shape = RoundedCornerShape(10.dp),
                baseColor = p.icoBg,
                baseForeground = p.red,
                onClick = onDelete,
            ) { focused ->
                Text(
                    text = "删除",
                    style = TvosType.hint.copy(fontSize = 20.sp),
                    color = if (focused) p.focusFg else p.red,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                )
            }
        }
    }
}


/** 行内动作（如「清除已保存的密钥」），不占按钮行。 */
@Composable
private fun TvosInlineAction(text: String, enabled: Boolean, onClick: () -> Unit) {
    TvosFocusable(
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        onClick = onClick,
    ) {
        Text(
            text = text,
            style = TvosType.hint.copy(fontSize = 25.sp),
            color = Color(0xFFFF453A),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}
