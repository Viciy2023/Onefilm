package com.onefilm.android.tv.compose.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onefilm.android.tv.compose.R
import com.onefilm.android.tv.compose.design.ThemeController
import com.onefilm.android.tv.compose.design.tvos.TvosDarkPalette
import com.onefilm.android.tv.compose.design.tvos.TvosLightPalette
import com.onefilm.android.tv.compose.design.tvos.TvosPalette

/**
 * 隐藏式左侧抽屉。
 *
 * 颜色与所有 tvOS 弹层/面板共用同一套 palette（简约 = TvosLightPalette，
 * 暗黑 = TvosDarkPalette，跟随系统按系统深浅），不再用 MaterialTheme 的
 * surface（#2C2C2E），避免面板比主题亮一档、显得很重。
 *
 * 视觉对齐 `docs/tvos/preview/home-sidebar-tvos.html`：
 * panel = rgba(28,28,30,.98)、右侧 1px 描边、24dp 投影。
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
    val dark = when (ThemeController.mode) {
        0 -> false
        1 -> true
        else -> isSystemInDarkTheme()
    }
    val p = if (dark) TvosDarkPalette else TvosLightPalette
    val shape = RoundedCornerShape(topEnd = 20.dp, bottomEnd = 20.dp)
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .navigationBarsPadding()
            .width(160.dp)
            // 投影在裁剪外，让面板与内容分层，不再像一块实心板贴在画面上。
            .shadow(elevation = 20.dp, shape = shape, clip = false)
            .clip(shape)
            // 底色与页面底板一致（p.canvas），不再用 p.panel 亮一档；
            // 透明度跟随「主题透明度」设置（默认 92%），代价是半透明时会被底下的内容轻微染色。
            .background(p.canvas.copy(alpha = com.onefilm.android.tv.compose.design.tvos.TvosOpacity.alpha))
            .border(1.dp, p.ring, shape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        // LITE 包在「系统」分组标题右侧显示版本徽标（运行期按包名判断，两端共用一份代码）
        val isLite = LocalContext.current.packageName.endsWith(".lite")
        GroupLabel(stringResource(R.string.drawer_group_content), p)
        DrawerRow(
            label = "历史",
            icon = Icons.Outlined.History,
            selected = currentRoute == Routes.HISTORY,
            focusRequester = firstFocus,
            palette = p,
            onClick = onHistory,
        )
        DrawerRow(
            label = "收藏",
            icon = Icons.Outlined.Star,
            selected = currentRoute == Routes.LIBRARY,
            palette = p,
            onClick = onFavorites,
        )
        DrawerRow(
            label = "网盘",
            icon = Icons.Outlined.Cloud,
            selected = currentRoute == Routes.NETDISK,
            palette = p,
            onClick = onNetdisk,
        )
        Spacer(
            Modifier
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .fillMaxWidth()
                .height(1.dp)
                .background(p.sep),
        )
        GroupLabel("系统", p, badge = if (isLite) "LITE" else null)
        DrawerRow(
            label = "配置",
            icon = Icons.Outlined.Tune,
            selected = configOpen,
            palette = p,
            onClick = onConfig,
        )
        DrawerRow(
            label = "线路",
            icon = Icons.Outlined.SwapHoriz,
            selected = linesOpen,
            palette = p,
            onClick = onLines,
        )
        DrawerRow(
            label = "设置",
            icon = Icons.Outlined.Settings,
            selected = settingsOpen,
            palette = p,
            onClick = onSettings,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = stringResource(R.string.drawer_hint),
            fontSize = 10.sp,
            color = p.label3,
            modifier = Modifier.padding(start = 8.dp, top = 4.dp),
        )
    }
}

@Composable
private fun GroupLabel(text: String, p: TvosPalette, badge: String? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            letterSpacing = 1.2.sp,
            color = p.label3,
        )
        if (!badge.isNullOrBlank()) {
            val tagShape = RoundedCornerShape(6.dp)
            Text(
                text = badge,
                fontSize = 10.sp,
                letterSpacing = 1.2.sp,
                color = p.label3,
                modifier = Modifier
                    .clip(tagShape)
                    .border(1.dp, p.ring, tagShape)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun DrawerRow(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    palette: TvosPalette,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    // 焦点才用实底反色；选中态用 14% 白（暗黑）/ 8% 黑（简约），避免整行过亮显得重。
    val background = when {
        focused -> palette.focus
        selected -> palette.sel
        else -> Color.Transparent
    }
    val foreground = when {
        focused -> palette.focusFg
        selected -> palette.label
        else -> palette.label2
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
