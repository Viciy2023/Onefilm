package com.onefilm.android.tv.compose.design.tvos

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

enum class TvosFocusStyle {
    /** 反色胶囊：整行/整块换底，用于列表、分段、选项。 */
    Pill,

    /** 描边环：背景不动，3dp 反色描边 + 抬升，用于按钮。 */
    Ring,
}

/**
 * tvOS 统一焦点容器。
 *
 * - Pill：聚焦时底色 = focus（暗黑白 / 简约黑），文字 = focusFg；
 * - Ring：聚焦时 3dp 描边 + 抬升，适合按钮，避免与主按钮混淆；
 * - 未聚焦时可选 [selectedColor] / [baseColor]，用于“已选中”或按钮底色。
 */
@Composable
fun TvosFocusable(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    /** 是否参与焦点遍历；false 只影响焦点，不改变外观（enabled=false 会置灰）。 */
    focusable: Boolean = true,
    selected: Boolean = false,
    shape: Shape = RoundedCornerShape(12.dp),
    focusStyle: TvosFocusStyle = TvosFocusStyle.Pill,
    focusScale: Float = 1.015f,
    selectedColor: Color? = null,
    baseColor: Color? = null,
    baseForeground: Color? = null,
    focusBackground: Color? = null,
    focusForeground: Color? = null,
    showOutline: Boolean = false,
    focusRingColor: Color? = null,
    contentAlignment: Alignment = Alignment.TopStart,
    contentDescription: String? = null,
    onClick: () -> Unit,
    content: @Composable (focused: Boolean) -> Unit,
) {
    val p = LocalTvosPalette.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()

    val background = when {
        !enabled -> p.track.copy(alpha = 0.6f)
        focused && focusStyle == TvosFocusStyle.Pill -> focusBackground ?: p.focus
        selected -> selectedColor ?: p.sel
        else -> baseColor ?: Color.Transparent
    }
    val foreground = when {
        !enabled -> p.label3
        focused -> focusForeground ?: if (focusStyle == TvosFocusStyle.Pill) p.focusFg else p.label
        else -> baseForeground ?: p.label
    }
    // 焦点环画在按钮外侧，中间留 3dp 间隙：白底按钮在暗色主题下也能看见白环。
    val ringWidth = when {
        focusStyle == TvosFocusStyle.Ring && focused -> 3.dp
        showOutline -> 1.dp
        else -> 0.dp
    }
    val ringColor = if (focusStyle == TvosFocusStyle.Ring && focused) (focusRingColor ?: p.focus) else p.ring

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = if (focused) focusScale else 1f
                scaleY = if (focused) focusScale else 1f
                // 不用投影：手机上 8dp 也会被看成一条灰色长条（筛选条件标签最明显）。
                shadowElevation = 0f
                this.shape = shape
                clip = false
            }
            .then(if (ringWidth > 0.dp) Modifier.border(ringWidth, ringColor, shape) else Modifier)
            .padding(ringWidth)
            .clip(shape)
            .background(background, shape)
            .focusProperties { canFocus = focusable }
            // clickable 必须在 focusable 外层：焦点节点收到 D-pad 中心键后向上冒泡，
            // 顺序反过来（focusable 在外）按键传不到 clickable，中心键会失效。
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .focusable(enabled = enabled, interactionSource = interaction)
            .semantics(mergeDescendants = true) {
                if (contentDescription != null) this.contentDescription = contentDescription
            },
        contentAlignment = contentAlignment,
    ) {
        CompositionLocalProvider(LocalContentColor provides foreground) {
            content(focused)
        }
    }
}
