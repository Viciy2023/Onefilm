package com.onefilm.android.tv.compose.design.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onefilm.android.tv.compose.design.tvos.LocalTvosPalette
import kotlinx.coroutines.delay

/**
 * 统一弹窗里的按钮（tvOS 规格）：高 56、圆角 12、22sp。
 *
 * 次要按钮平时 14% 白底，聚焦时实底反色；主按钮始终实底反色。
 * 颜色取 [LocalTvosPalette]，随 App 主题（简约 / 暗黑 / 跟随系统）。
 *
 * @param autoFocus 打开弹窗后自动把遥控器焦点放到这个按钮上（TV 端必需）。
 */
/** 手机原生密度弹窗（AppDialog useTvCanvas=false）置 true，把按钮收敛到触控尺寸，不影响 TV/PC 默认规格。 */
val LocalCompactDialogControls = androidx.compose.runtime.compositionLocalOf { false }

@Composable
fun AppDialogAction(
    label: String,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    enabled: Boolean = true,
    autoFocus: Boolean = false,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit,
) {
    val p = LocalTvosPalette.current
    val compact = LocalCompactDialogControls.current
    val internal = remember { FocusRequester() }
    val requester = focusRequester ?: internal
    var focused by remember { mutableStateOf(false) }
    val highlighted = enabled && focused
    val shape = RoundedCornerShape(12.dp)
    val background = when {
        !enabled -> p.track.copy(alpha = 0.6f)
        primary -> p.focus
        highlighted -> p.focus
        else -> p.sel
    }
    val foreground = when {
        !enabled -> p.label3
        primary || highlighted -> p.focusFg
        else -> p.label
    }
    Box(
        modifier
            .height(if (compact) 44.dp else 56.dp)
            .focusRequester(requester)
            .clip(shape)
            .background(background)
            .border(
                width = if (highlighted && primary) 2.dp else 1.dp,
                color = if (primary) p.focus else p.ring,
                shape = shape,
            )
            .onFocusChanged { if (enabled) focused = it.isFocused }
            .clickable(enabled = enabled, onClick = onClick)
            .then(if (compact) Modifier.padding(horizontal = 10.dp) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = if (compact) 15.sp else 26.sp,
            fontWeight = FontWeight.Medium,
            color = foreground,
            maxLines = 1,
        )
    }
    if (autoFocus) {
        LaunchedEffect(Unit) {
            delay(60)
            runCatching { requester.requestFocus() }
        }
    }
}
