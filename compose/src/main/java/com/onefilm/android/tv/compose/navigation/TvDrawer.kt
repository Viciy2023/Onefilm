package com.onefilm.android.tv.compose.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onefilm.android.tv.compose.design.tvos.LocalTvosPalette
import com.onefilm.android.tv.compose.design.tvos.TvosFocusable

/**
 * 首页左侧隐藏抽屉（2026-12-06 方案）。
 *
 * 规格来自 apple-design 评审后的预览 `docs/tvos/preview/home-sidebar-tvos.html`：
 * - 只在顶栏下方展开，宽 160dp（1920 画布约 16.7%），不遮挡品牌与分类；
 * - 两组：内容（历史/收藏/网盘）、系统（配置/线路/设置）；
 * - 焦点 = 白底深字 + 1.02 放大；选中 = 14% 白底 + 加粗；
 * - 底部固定提示「三横/MENU 呼出，返回或点击遮罩关闭」。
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
    val p = LocalTvosPalette.current
    val shape = RoundedCornerShape(topEnd = 20.dp, bottomEnd = 20.dp)
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .navigationBarsPadding()
            .width(160.dp)
            .clip(shape)
            .background(p.card)
            .border(1.dp, p.ring, shape)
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
                .background(p.sep),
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
            color = p.label3,
            modifier = Modifier.padding(start = 8.dp, top = 4.dp),
        )
    }
}

@Composable
private fun GroupLabel(text: String) {
    val p = LocalTvosPalette.current
    Text(
        text = text,
        fontSize = 10.sp,
        letterSpacing = 1.2.sp,
        color = p.label3,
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
    val p = LocalTvosPalette.current
    TvosFocusable(
        modifier = if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier,
        selected = selected,
        shape = RoundedCornerShape(11.dp),
        selectedColor = p.sel,
        focusScale = 1.02f,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = LocalContentColor.current,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                fontSize = 16.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = LocalContentColor.current,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
