package com.onefilm.android.tv.compose.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 隐藏式左侧抽屉。
 *
 * 颜色统一走 MaterialTheme（跟随设置里的简约 / 暗黑 / 跟随系统），
 * 不再使用固定 tvOS 暗色调色板，避免浅色主题下仍是黑面板。
 */
@Composable
fun TvDrawer(
    currentRoute: String?,
    configOpen: Boolean,
    linesOpen: Boolean,
    settingsOpen: Boolean,
    firstFocus: FocusRequester? = null,
    onHistory: () -> Unit,
    onFavorites: () -> Unit,
    onNetdisk: () -> Unit,
    onConfig: () -> Unit,
    onLines: () -> Unit,
    onSettings: () -> Unit,
) {
    val shape = RoundedCornerShape(topEnd = 20.dp, bottomEnd = 20.dp)
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .navigationBarsPadding()
            .width(160.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f), shape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        GroupLabel("内容")
        DrawerRow(
            label = "历史",
            icon = Icons.Outlined.History,
            selected = currentRoute == Routes.HISTORY,
            focusRequester = firstFocus,
            onClick = onHistory,
        )
        DrawerRow(
            label = "收藏",
            icon = Icons.Outlined.Star,
            selected = currentRoute == Routes.LIBRARY,
            onClick = onFavorites,
        )
        DrawerRow(
            label = "网盘",
            icon = Icons.Outlined.Cloud,
            selected = currentRoute == Routes.NETDISK,
            onClick = onNetdisk,
        )
        Spacer(
            Modifier
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .fillMaxWidth()
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        )
        GroupLabel("系统")
        DrawerRow(
            label = "配置",
            icon = Icons.Outlined.Tune,
            selected = configOpen,
            onClick = onConfig,
        )
        DrawerRow(
            label = "线路",
            icon = Icons.Outlined.SwapHoriz,
            selected = linesOpen,
            onClick = onLines,
        )
        DrawerRow(
            label = "设置",
            icon = Icons.Outlined.Settings,
            selected = settingsOpen,
            onClick = onSettings,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = "三横/MENU 呼出 · 返回关闭",
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp, top = 4.dp),
        )
    }
}

@Composable
private fun GroupLabel(text: String) {
    Text(
        text = text,
        fontSize = 10.sp,
        letterSpacing = 1.2.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 8.dp, top = 6.dp, bottom = 1.dp),
    )
}

@Composable
private fun DrawerRow(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val background = when {
        focused -> MaterialTheme.colorScheme.onSurface
        selected -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
        else -> Color.Transparent
    }
    val foreground = if (focused) {
        MaterialTheme.colorScheme.background
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(background)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .focusable(interactionSource = interaction)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = foreground,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            fontSize = 16.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
