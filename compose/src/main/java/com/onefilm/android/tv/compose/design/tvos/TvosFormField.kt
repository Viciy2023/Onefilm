package com.onefilm.android.tv.compose.design.tvos

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 表单字段：标签 112 + 输入框；聚焦时按 OK 弹系统输入法（TVOS 共享组件）。
 *
 * - ↑↓ 交给焦点系统而不是光标：单行输入框会吞掉上下键，导致字段之间走不动；
 * - 聚焦不自动弹输入法，避免空列表时焦点落在字段上把整页挡住；
 * - 密码字段走 [PasswordVisualTransformation]。
 *
 * 任何 TV/LITE 页面的文本输入行都必须复用它，不得再引入 Material3 OutlinedTextField。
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
) {
    val p = LocalTvosPalette.current
    var focused by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val shape = RoundedCornerShape(12.dp)
    if (stacked) {
        Column(
            Modifier
                .then(modifier)
                .height(80.dp)
                .clip(shape)
                .background(if (focused) p.card else p.sel, shape)
                .border(if (focused) 2.dp else 1.dp, if (focused) p.focus else p.track, shape)
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = tvosText(label),
                style = TvosType.hint.copy(fontSize = 25.sp),
                color = p.label2,
            )
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(fontSize = 30.sp, color = p.label),
                cursorBrush = SolidColor(p.focus),
                visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusProperties { canFocus = focusable }
                    .onFocusChanged { focused = it.isFocused }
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
        return
    }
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
            style = TvosType.hint.copy(fontSize = 28.sp),
            color = p.label2,
            modifier = Modifier.width(112.dp).padding(start = 18.dp),
        )
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(fontSize = 30.sp, color = p.label),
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
