package com.onefilm.android.tv.compose.design.tvos

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay

/**
 * 文本编辑弹窗（TVOS 共享组件）。
 *
 * 输入框复用 [TvosField]（与设置面板同一套外观），不再引入 Material3 OutlinedTextField。
 * 弹层是独立窗口，必须重新提供 palette / 主题，否则简约主题下会变回深色。
 *
 * 弹幕屏蔽词、自定义 UA、网盘字段等任何「短文本输入」都必须走这里。
 */
@Composable
fun TvosTextEditDialog(
    title: String,
    hint: String,
    initial: String,
    placeholder: String,
    confirmLabel: String = "保存",
    password: Boolean = false,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    settingsStyle: Boolean = false,
) {
    val isDark = LocalTvosIsDark.current
    var draft by remember { mutableStateOf(initial) }
    val fieldFocus = remember { FocusRequester() }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        TvosTheme(darkTheme = isDark) {
            val p = LocalTvosPalette.current
            val shape = RoundedCornerShape(if (settingsStyle) 18.dp else 16.dp)
            Column(
                modifier = Modifier
                    .width(if (settingsStyle) 760.dp else 820.dp)
                    .clip(shape)
                    .background(p.card, shape)
                    .border(1.dp, p.ring, shape)
                    .padding(horizontal = if (settingsStyle) 32.dp else 26.dp, vertical = if (settingsStyle) 26.dp else 22.dp),
                verticalArrangement = Arrangement.spacedBy(if (settingsStyle) 14.dp else 12.dp),
            ) {
                Text(tvosText(title), style = TvosType.heading.copy(fontSize = if (settingsStyle) 28.sp else 30.sp), color = p.label)
                Text(hint, style = TvosType.hint.copy(fontSize = if (settingsStyle) 22.sp else 25.sp), color = p.label2)
                TvosField(
                    label = "内容",
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = placeholder,
                    password = password,
                    modifier = Modifier.focusRequester(fieldFocus),
                )
                Spacer(Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvosActionButton(
                        text = "取消",
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                    TvosActionButton(
                        text = confirmLabel,
                        onClick = { onConfirm(draft.trim()) },
                        style = TvosButtonStyle.Primary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        delay(80)
        runCatching { fieldFocus.requestFocus() }
    }
}
