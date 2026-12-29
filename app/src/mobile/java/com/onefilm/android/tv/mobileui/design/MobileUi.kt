package com.onefilm.android.tv.mobileui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * MOBILE 统一 UI 组件（只做展示，不含任何业务逻辑）。
 *
 * 规格来源：`docs/tvos/2026-12-08-mobile-ui-plan.md` 第 3、4 节，
 * 预览：`docs/tvos/verify/S13-mobile/preview-mobile-redesign.html`。
 *
 * 命名统一 `MobileXxx`，只放在 `app/src/mobile`，不得被 TV 端引用（见 AGENTS 第 3 节）。
 */

/** 明暗两套色板；用背景亮度判断，避免与设置里的主题开关耦合。 */
data class MobileColors(
    val page: Color,
    val card: Color,
    val fill: Color,
    val fill2: Color,
    val text: Color,
    val text2: Color,
    val text3: Color,
    val line: Color,
    val line2: Color,
    val sel: Color,
    val selFg: Color,
    val danger: Color,
    val ok: Color,
)

@Composable
fun rememberMobileColors(): MobileColors {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (dark) {
        MobileColors(
            page = Color(0xFF0E0E10), card = Color(0xFF1C1C1E),
            fill = Color(0xFF2C2C2E), fill2 = Color(0xFF3A3A3C),
            text = Color(0xFFF5F5F7), text2 = Color(0xFF9A9AA0), text3 = Color(0xFF8E8E93),
            line = Color(0x1AFFFFFF), line2 = Color(0x2EFFFFFF),
            sel = Color(0xFFF5F5F7), selFg = Color(0xFF0A0A0B),
            danger = Color(0xFFFF6961), ok = Color(0xFF30D158),
        )
    } else {
        MobileColors(
            page = Color(0xFFF2F2F7), card = Color(0xFFFFFFFF),
            fill = Color(0xFFECECF1), fill2 = Color(0xFFE3E3E9),
            text = Color(0xFF1C1C1E), text2 = Color(0xFF6B6B70), text3 = Color(0xFF8E8E93),
            line = Color(0x14000000), line2 = Color(0x24000000),
            sel = Color(0xFF1C1C1E), selFg = Color(0xFFFFFFFF),
            danger = Color(0xFFD70015), ok = Color(0xFF1E9E4A),
        )
    }
}

/** 胶囊标签：未选中=浅底+描边；选中=反色实底。 */
@Composable
fun MobileTag(
    text: String,
    selected: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val c = rememberMobileColors()
    val shape = RoundedCornerShape(16.dp)
    // 外层 44dp 触控热区 + 内层 32dp 视觉胶囊，兼顾 Apple 视觉与 ≥44dp 点击热区
    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .height(32.dp)
                .clip(shape)
                .background(if (selected) c.sel else c.fill)
                .then(if (selected) Modifier else Modifier.border(1.dp, c.line, shape))
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                color = if (selected) c.selFg else c.text,
                fontSize = 12.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** 按钮三级：主（填充）/ 次（浅底描边）/ 文字 / 危险（红字）。 */
enum class MobileButtonStyle { Primary, Secondary, Text, Danger }

@Composable
fun MobileButton(
    text: String,
    modifier: Modifier = Modifier,
    style: MobileButtonStyle = MobileButtonStyle.Primary,
    enabled: Boolean = true,
    height: Dp = 44.dp,
    onClick: () -> Unit,
) {
    val c = rememberMobileColors()
    val shape = RoundedCornerShape(12.dp)
    val bg = when {
        !enabled -> c.fill.copy(alpha = 0.5f)
        style == MobileButtonStyle.Primary -> c.sel
        style == MobileButtonStyle.Secondary -> c.card
        else -> Color.Transparent
    }
    val fg = when {
        !enabled -> c.text2
        style == MobileButtonStyle.Primary -> c.selFg
        style == MobileButtonStyle.Danger -> c.danger
        else -> c.text
    }
    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(bg)
            .then(
                if (style == MobileButtonStyle.Secondary || style == MobileButtonStyle.Danger) {
                    Modifier.border(1.dp, c.line2, shape)
                } else {
                    Modifier
                },
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = if (style == MobileButtonStyle.Text) 8.dp else 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

/** 分段控件：容器圆角 14、内距 4；段高 32、圆角 10、选中段卡片底（预览 07/12/20）。 */
@Composable
fun MobileSegmented(
    options: List<String>,
    selectedIndex: Int,
    modifier: Modifier = Modifier,
    onSelect: (Int) -> Unit,
) {
    val c = rememberMobileColors()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.fill)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                Modifier
                    .weight(1f)
                    .height(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) c.card else Color.Transparent)
                    .clickable(onClick = { onSelect(index) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) c.text else c.text2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 设置磁贴：左 label、右侧 value + ›。 */
@Composable
fun MobileTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val c = rememberMobileColors()
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .height(44.dp)
            .clip(shape)
            .background(c.fill)
            .border(1.dp, c.line, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = c.text,
            fontSize = 13.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.weight(1f))
        if (value.isNotBlank()) {
            Text(
                text = value,
                color = c.text2,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        if (onClick != null) {
            Text(text = "›", color = c.text3, fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp))
        }
    }
}

/** 分组小标题（设置页用）。 */
@Composable
fun MobileGroupLabel(text: String, modifier: Modifier = Modifier, trailing: String? = null) {
    val c = rememberMobileColors()
    Row(
        modifier = modifier.fillMaxWidth().padding(start = 2.dp, top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = text, color = c.text3, fontSize = 12.5.sp, letterSpacing = 1.sp)
        if (!trailing.isNullOrBlank()) {
            Spacer(Modifier.weight(1f))
            Text(text = trailing, color = c.text3, fontSize = 12.sp)
        }
    }
}

/** 表单字段：label 在上、值在下（只读展示版，交互版由调用方包输入框）。 */
@Composable
fun MobileFieldRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    placeholder: Boolean = false,
) {
    val c = rememberMobileColors()
    Column(modifier = modifier) {
        Text(text = label, color = c.text3, fontSize = 12.5.sp, letterSpacing = 0.5.sp)
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(c.fill)
                .border(1.dp, c.line, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = value,
                color = if (placeholder) c.text3 else c.text,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** 子页页头：‹ 返回 + 标题 + 右侧可选动作（预览 03/05–15 统一）。 */
@Composable
fun MobilePageHeader(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = rememberMobileColors()
    Row(
        modifier = modifier.fillMaxWidth().padding(start = 6.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onBack)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(text = "‹", color = c.text, fontSize = 20.sp)
            }
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = title,
            color = c.text,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

/** 空状态：图标 + 标题 + 说明 + 主操作。 */@Composable
fun MobileEmptyState(
    icon: String,
    title: String,
    description: String,
    actionLabel: String? = null,
    modifier: Modifier = Modifier,
    onAction: (() -> Unit)? = null,
) {
    val c = rememberMobileColors()
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(c.fill),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = icon, fontSize = 26.sp, color = c.text2)
        }
        Spacer(Modifier.height(12.dp))
        Text(text = title, color = c.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(text = description, color = c.text2, fontSize = 13.sp, lineHeight = 19.sp)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            MobileButton(text = actionLabel, onClick = onAction)
        }
    }
}
