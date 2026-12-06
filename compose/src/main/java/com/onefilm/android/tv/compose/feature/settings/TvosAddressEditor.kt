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
) {
    val p = LocalTvosPalette.current
    // 外层右栏已经是滚动容器，这里不再套第二层 verticalScroll。
    Column(
        modifier = Modifier.fillMaxWidth(),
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
            TvosSectionTitle("已保存的线路")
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
                    if (key.isNotBlank() && !readOnlyFields) {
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
                    Text("地址不能为空", style = TvosType.hint.copy(fontSize = 15.sp), color = Color(0xFFFF453A))
                }
                Text(
                    "按 OK 调出输入法；电视没有输入法时，请用扫码推送或载入已保存线路",
                    style = TvosType.hint.copy(fontSize = 14.sp),
                    color = p.label3,
                )
                message?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        style = TvosType.hint.copy(fontSize = 16.sp),
                        color = if (messageIsError) Color(0xFFFF453A) else p.label2,
                    )
                }
            }

            if (qrBitmap != null) {
                Column(
                    modifier = Modifier.width(190.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "配置二维码",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(152.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White)
                            .padding(4.dp),
                    )
                    Text(
                        text = qrHint.ifBlank { "扫码打开配置页推送地址" },
                        style = TvosType.hint.copy(fontSize = 14.sp),
                        color = p.label2,
                    )
                }
            } else {
                Column(Modifier.width(190.dp)) {
                    Text("二维码不可用", style = TvosType.hint.copy(fontSize = 15.sp), color = p.label3)
                    Text("服务未启动时无法扫码推送", style = TvosType.hint.copy(fontSize = 14.sp), color = p.label3)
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
    Text(text, style = TvosType.small.copy(fontSize = 18.sp), color = p.label2, modifier = Modifier.padding(top = 4.dp))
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
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TvosFocusable(
            modifier = Modifier.weight(1f),
            enabled = enabled,
            selected = line.current,
            shape = RoundedCornerShape(12.dp),
            selectedColor = p.sel,
            onClick = onLoad,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 76.dp)
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = line.name.ifBlank { line.url },
                        style = TvosType.value.copy(fontSize = 24.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = line.url,
                        style = TvosType.hint.copy(fontSize = 16.sp),
                        color = p.label2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (line.hasKey) {
                    Text(
                        text = "已存密钥",
                        style = TvosType.hint.copy(fontSize = 14.sp),
                        color = p.label2,
                        modifier = Modifier
                            .border(1.dp, p.label3, RoundedCornerShape(10.dp))
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
                if (line.current) {
                    Text(
                        text = "当前",
                        style = TvosType.hint.copy(fontSize = 15.sp),
                        color = p.label2,
                        modifier = Modifier
                            .border(1.dp, p.label3, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
                Text("载入", style = TvosType.hint.copy(fontSize = 17.sp), color = p.label2)
            }
        }
        if (showDelete) {
            TvosFocusable(
                enabled = enabled,
                shape = RoundedCornerShape(12.dp),
                onClick = onDelete,
            ) {
                Text(
                    text = "删除",
                    style = TvosType.hint.copy(fontSize = 17.sp),
                    color = Color(0xFFFF453A),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 26.dp),
                )
            }
        }
    }
}

/** 表单字段：标签 112 + 输入框；聚焦时弹系统输入法。 */
@Composable
internal fun TvosField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    password: Boolean = false,
    focusable: Boolean = true,
) {
    val p = LocalTvosPalette.current
    var focused by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 80.dp)
            .clip(shape)
            .background(if (focused) p.card else p.sel, shape)
            .border(if (focused) 2.dp else 1.dp, if (focused) p.focus else p.track, shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = tvosText(label),
            style = TvosType.hint.copy(fontSize = 19.sp),
            color = p.label2,
            modifier = Modifier.width(112.dp).padding(start = 18.dp),
        )
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(fontSize = 21.sp, color = p.label),
            cursorBrush = SolidColor(p.focus),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            modifier = modifier
                .weight(1f)
                .focusProperties { canFocus = focusable }
                .onFocusChanged { focused = it.isFocused }
                // 聚焦不自动弹输入法（空列表时焦点会落在字段上，弹窗会挡住整页）；按 OK 才调出。
                // ↑↓ 交给焦点系统而不是光标：单行输入框会吞掉上下键，导致字段之间走不动。
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.DirectionUp -> {
                            focusManager.moveFocus(FocusDirection.Up)
                            true
                        }
                        Key.DirectionDown -> {
                            focusManager.moveFocus(FocusDirection.Down)
                            true
                        }
                        Key.DirectionCenter, Key.Enter -> {
                            runCatching { keyboard?.show() }
                            true
                        }
                        else -> false
                    }
                }
                .padding(end = 18.dp),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isBlank()) {
                        Text(
                            text = placeholder,
                            style = TvosType.hint.copy(fontSize = 17.sp),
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
            style = TvosType.hint.copy(fontSize = 16.sp),
            color = Color(0xFFFF453A),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        )
    }
}
