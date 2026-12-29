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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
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
import androidx.compose.material.icons.outlined.Folder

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
    sourcesOpen: Boolean,
    settingsOpen: Boolean,
    firstFocus: FocusRequester? = null,
    onHistory: () -> Unit,
    onFavorites: () -> Unit,
    onNetdisk: () -> Unit,
    onSources: () -> Unit,
    onSettings: () -> Unit,
    onLocalFiles: (() -> Unit)? = null,
) {
    val dark = when (ThemeController.mode) {
        0 -> false
        1 -> true
        else -> isSystemInDarkTheme()
    }
    val p = if (dark) TvosDarkPalette else TvosLightPalette
    // 已确认窄面板预览：四角统一圆角、高度自适应包住 5 项，不拉成通高长条。
    val shape = RoundedCornerShape(16.dp)
    // 高不透明度底板：防止底图海报白色片名透过面板与「片源」等菜单文字重叠。
    val drawerAlpha = maxOf(com.onefilm.android.tv.compose.design.tvos.TvosOpacity.alpha, 0.96f)
    Column(
        modifier = Modifier
            // 预览宽 148px（1280 舞台）换算约 112.dp，比原 160.dp 窄约 30%。
            .width(112.dp)
            .shadow(elevation = 24.dp, shape = shape, clip = false)
            .clip(shape)
            .background(p.panel.copy(alpha = drawerAlpha))
            .border(1.dp, p.ring, shape)
            .padding(horizontal = 8.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        // LITE 包在「系统」分组标题右侧显示版本徽标（运行期按包名判断，两端共用一份代码）
        val isLite = LocalContext.current.packageName.endsWith(".lite")
        GroupLabel(stringResource(R.string.drawer_group_content), p)
        DrawerRow(
            label = stringResource(R.string.nav_history),
            icon = Icons.Outlined.History,
            selected = currentRoute == Routes.HISTORY,
            focusRequester = firstFocus,
            palette = p,
            onClick = onHistory,
        )
        DrawerRow(
            label = stringResource(R.string.nav_favorites),
            icon = Icons.Outlined.Star,
            selected = currentRoute == Routes.LIBRARY,
            palette = p,
            onClick = onFavorites,
        )
        DrawerRow(
            label = stringResource(R.string.nav_netdisk),
            icon = Icons.Outlined.Cloud,
            selected = currentRoute == Routes.NETDISK,
            palette = p,
            onClick = onNetdisk,
        )
        if (onLocalFiles != null) {
            DrawerRow(
                label = stringResource(R.string.nav_local_files),
                icon = Icons.Outlined.Folder,
                selected = currentRoute == Routes.LOCAL_FILES,
                palette = p,
                onClick = { onLocalFiles?.invoke() },
            )
        }
        Spacer(
            Modifier
                .padding(horizontal = 5.dp, vertical = 4.dp)
                .fillMaxWidth()
                .height(1.dp)
                .background(p.sep),
        )
        GroupLabel(stringResource(R.string.drawer_group_system), p, badge = if (isLite) "LITE" else null)
        DrawerRow(
            label = stringResource(R.string.drawer_sources),
            icon = Icons.Outlined.Tune,
            selected = sourcesOpen,
            palette = p,
            onClick = onSources,
        )
        DrawerRow(
            label = stringResource(R.string.nav_settings),
            icon = Icons.Outlined.Settings,
            selected = settingsOpen,
            palette = p,
            onClick = onSettings,
        )
        Spacer(Modifier.height(7.dp))
        // 底部紧凑 MENU 键帽徽章：窄面板内单行不折行。
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(p.icoBg)
                .padding(horizontal = 5.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            val keyShape = RoundedCornerShape(3.dp)
            Text(
                text = "MENU",
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                color = p.label2,
                maxLines = 1,
                modifier = Modifier
                    .clip(keyShape)
                    .background(p.panel)
                    .border(1.dp, p.ring, keyShape)
                    .padding(horizontal = 3.dp, vertical = 1.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = stringResource(R.string.drawer_close_compact),
                fontSize = 10.sp,
                color = p.label2,
                maxLines = 1,
            )
        }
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
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(background)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .focusable(interactionSource = interaction)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = foreground,
            modifier = Modifier.size(17.dp),
        )
        Text(
            text = label,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
