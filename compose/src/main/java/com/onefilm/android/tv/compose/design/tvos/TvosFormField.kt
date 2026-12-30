package com.onefilm.android.tv.compose.design.tvos

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController

/**
 * 表单字段：标签 + 输入框（TV/LITE/PC 统一）。
 *
 * D-pad 行为（2026-12-30 按电视真机反馈修订）：
 * - 默认焦点落在外层 `TvosFocusable` 卡片上（普通容器，不是 TextField），上下移动【绝不自动弹出输入法】；
 * - 按 OK（确认键）才进入文本编辑态并把焦点交给内部 `BasicTextField` 弹出输入法；
 * - 编辑态按返回键收起输入法并退回外层卡片（焦点仍停在当前输入框上，不会掉回左栏）；
 * - 支持传入 [focusRequester] / [upFocus] / [downFocus] 绑定显式焦点链，防止跨容器上下键几何搜索跳到左栏。
 *
 * PC 鼠标用户点击卡片即触发 `onClick` 直接进入编辑态，输入习惯不变。
 */
@Composable
fun TvosField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    password: Boolean = false,
    focusable: Boolean = true,
    stacked: Boolean = false,
    focusRequester: FocusRequester? = null,
    upFocus: FocusRequester? = null,
    downFocus: FocusRequester? = null,
    onMoveLeft: (() -> Unit)? = null,
) {
    val p = LocalTvosPalette.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val shape = RoundedCornerShape(12.dp)

    // editing = true 表示用户已按 OK / 鼠标点击，焦点交给内部 BasicTextField
    var editing by remember { mutableStateOf(false) }
    var cardFocused by remember { mutableStateOf(false) }
    val outerFocus = remember { FocusRequester() }
    val innerFocus = remember { FocusRequester() }
    val effectiveOuterFocus = focusRequester ?: outerFocus

    // 当外部焦点链（例如 bottom 按钮向上）请求到外层卡时，外层卡持有焦点；editing 下外部按下离开再退回
    LaunchedEffect(editing) {
        if (editing) {
            runCatching { innerFocus.requestFocus() }
            runCatching { keyboard?.show() }
        }
    }

    fun exitEditing(restoreCard: Boolean) {
        editing = false
        runCatching { keyboard?.hide() }
        focusManager.clearFocus(force = false)
        if (restoreCard && focusable) {
            runCatching { effectiveOuterFocus.requestFocus() }
        }
    }

    // 编辑态按返回键：收起键盘，焦点退回当前输入框外层卡
    androidx.activity.compose.BackHandler(enabled = editing) {
        exitEditing(restoreCard = true)
    }

    // 外层 highlight 由内嵌 lambda 的 focused 参数直接渲染

    // 显式 up/down 通过 focusProperties 声明焦点目标，并在 onPreviewKeyEvent 中兜底拦截执行

    if (stacked) {
        TvosFocusable(
            modifier = modifier
                .then(
                    Modifier.focusProperties {
                        if (upFocus != null) up = upFocus
                        if (downFocus != null) down = downFocus
                    },
                )
                .onFocusChanged { cardFocused = it.isFocused }
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .onPreviewKeyEventForField(
                    leftHandler = onMoveLeft,
                    downHandler = downFocus?.let { target -> { exitEditing(restoreCard = false); runCatching { target.requestFocus() }; true } },
                    upHandler = upFocus?.let { target -> { exitEditing(restoreCard = false); runCatching { target.requestFocus() }; true } },
                ),
            enabled = focusable,
            focusable = focusable,
            focusScale = 1.0f,
            shape = shape,
            onClick = { editing = true },
        ) { f ->
            val hi = editing || f
            Column(
                Modifier
                    .height(80.dp)
                    .fillMaxWidth()
                    .clip(shape)
                    .background(if (hi) p.card else p.sel, shape)
                    .border(if (hi) 2.dp else 1.dp, if (hi) p.focus else p.track, shape)
                    .padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(text = tvosText(label), style = TvosType.hint.copy(fontSize = 25.sp), color = p.label2)
                InnerField(
                    value = value,
                    onValueChange = onValueChange,
                    placeholder = placeholder,
                    password = password,
                    p = p,
                    editing = editing,
                    innerFocus = innerFocus,
                    onExitEdit = { exitEditing(restoreCard = true) },
                )
            }
        }
        return
    }

    TvosFocusable(
        modifier = modifier
            .then(
                Modifier.focusProperties {
                    if (upFocus != null) up = upFocus
                    if (downFocus != null) down = downFocus
                },
            )
            .onFocusChanged { cardFocused = it.isFocused }
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onPreviewKeyEventForField(
                leftHandler = onMoveLeft,
                downHandler = downFocus?.let { target -> { exitEditing(restoreCard = false); runCatching { target.requestFocus() }; true } },
                upHandler = upFocus?.let { target -> { exitEditing(restoreCard = false); runCatching { target.requestFocus() }; true } },
            ),
        enabled = focusable,
        focusable = focusable,
        focusScale = 1.0f,
        shape = shape,
        onClick = { if (focusable) editing = true },
    ) { f ->
        val hi = editing || f
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 80.dp)
                .clip(shape)
                .background(if (hi) p.card else p.sel, shape)
                .border(if (hi) 2.dp else 1.dp, if (hi) p.focus else p.track, shape),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = tvosText(label),
                style = TvosType.hint.copy(fontSize = 28.sp),
                color = p.label2,
                modifier = Modifier.width(148.dp).padding(start = 18.dp),
            )
            Box(Modifier.weight(1f).padding(end = 18.dp)) {
                InnerField(
                    value = value,
                    onValueChange = onValueChange,
                    placeholder = placeholder,
                    password = password,
                    p = p,
                    editing = editing,
                    innerFocus = innerFocus,
                    onExitEdit = { exitEditing(restoreCard = true) },
                )
            }
        }
    }
}

private fun Modifier.onPreviewKeyEventForField(
    leftHandler: (() -> Unit)?,
    downHandler: (() -> Boolean)?,
    upHandler: (() -> Boolean)?,
): Modifier = this.onPreviewKeyEvent { event ->
    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
    when (event.key) {
        Key.DirectionLeft -> if (leftHandler != null) { leftHandler(); true } else false
        Key.DirectionDown -> downHandler?.invoke() ?: false
        Key.DirectionUp -> upHandler?.invoke() ?: false
        else -> false
    }
}

@Composable
private fun InnerField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    password: Boolean,
    p: TvosPalette,
    editing: Boolean,
    innerFocus: FocusRequester,
    onExitEdit: () -> Unit,
) {
    Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.fillMaxWidth()) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(fontSize = 30.sp, color = p.label),
            cursorBrush = SolidColor(p.focus),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(innerFocus)
                .focusProperties { canFocus = editing }
                .onFocusChanged { fs ->
                    if (!fs.isFocused && editing) {
                        // 焦点被系统其它界面（如输入法完成关闭）移走时回到卡片，保证 D-pad 可用
                    }
                }
                .onPreviewKeyEventForField(
                    leftHandler = null,
                    downHandler = { onExitEdit(); true },
                    upHandler = { onExitEdit(); true },
                )
                .padding(top = 2.dp),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isBlank()) {
                        Text(
                            text = placeholder,
                            style = TvosType.hint.copy(fontSize = 25.sp),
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
