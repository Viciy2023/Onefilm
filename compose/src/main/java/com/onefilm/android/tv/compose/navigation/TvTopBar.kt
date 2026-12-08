package com.onefilm.android.tv.compose.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onefilm.android.tv.compose.R
import com.onefilm.android.tv.compose.bridge.HomeCategory
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 首页顶栏（2026-12-06 方案）：
 *
 * `ONEFILM · 搜索 · 直播 │ 主页 · 接口分类 · 时钟`
 *
 * - 设置/收藏/历史/配置/线路/网盘全部移到左侧栏；
 * - 搜索与直播使用与分类标签相同的字号（17sp），不额外加粗，焦点反色；
 * - 分类标签左右滚动，不要求一屏放下全部接口分类。
 */
@Composable
fun TvTopBar(
    currentRoute: String?,
    brand: String,
    categories: List<HomeCategory>,
    selectedCategoryKey: String?,
    selectedCategoryId: String?,
    onNavigate: (String) -> Unit,
    onLive: () -> Unit,
    onMenu: () -> Unit = {},
    focusMenuToken: Int = 0,
    onCategory: (HomeCategory) -> Unit,
    onHomeClick: () -> Unit = {},
    hasCategoryFilters: (HomeCategory) -> Boolean = { false },
    onHomeFocused: (Boolean) -> Unit = {},
    focusHomeToken: Int = 0,
    /**
     * 非空时走「简单顶栏」：中间只显示「首页 + 页面标题」，不渲染接口分类。
     * 设置/历史/收藏/网盘/搜索这些页面用，避免分类标签抢焦点并在焦点移入时切页。
     */
    pageTitle: String? = null,
) {
    val p = MaterialTheme.colorScheme
    val menuFocus = remember { FocusRequester() }
    val searchFocus = remember { FocusRequester() }
    val liveFocus = remember { FocusRequester() }
    val homeFocus = remember { FocusRequester() }
    var clock by remember { mutableStateOf(currentClockText()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(20_000)
            clock = currentClockText()
        }
    }
    LaunchedEffect(focusMenuToken) {
        if (focusMenuToken > 0) {
            delay(80)
            runCatching { menuFocus.requestFocus() }
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        TvTopHamburger(onClick = onMenu, modifier = Modifier.focusRequester(menuFocus))
        Text(
            text = brand,
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 2.4.sp,
            color = p.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp, end = 12.dp),
        )
        TvTopIconTab(
            icon = androidx.compose.material.icons.Icons.Outlined.Search,
            description = stringResource(R.string.nav_search),
            selected = currentRoute?.startsWith("search") == true,
            modifier = Modifier.focusRequester(searchFocus),
            leftFocus = menuFocus,
            rightFocus = liveFocus,
        ) { onNavigate(Routes.SEARCH) }
        TvTopTextTab(
            label = stringResource(R.string.nav_live),
            selected = false,
            modifier = Modifier.focusRequester(liveFocus),
            leftFocus = searchFocus,
            rightFocus = homeFocus,
        ) { onLive() }
        // 分隔线：左侧是页面动作，右侧是内容分类。
        Box(
            Modifier
                .padding(horizontal = 2.dp)
                .width(1.dp)
                .height(26.dp)
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        )
        Box(Modifier.weight(1f)) {
            if (pageTitle != null) {
                // 简单顶栏（设置/历史/收藏/网盘/搜索）：首页仍在原位置，页面标题紧贴其右。
                // 不渲染接口分类，避免分类标签抢焦点并在焦点移入时自动切页。
                Row(
                    modifier = Modifier.padding(start = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TvTopTextTab(
                        label = stringResource(R.string.category_home),
                        selected = false,
                        modifier = Modifier.focusRequester(homeFocus),
                        leftFocus = liveFocus,
                    ) { onNavigate(Routes.HOME) }
                    TvTopTextTab(
                        label = pageTitle,
                        selected = true,
                    ) {}
                }
            } else {
                TvCategoryBar(
                    currentRoute = currentRoute,
                    categories = categories,
                    selectedCategoryKey = selectedCategoryKey,
                    selectedCategoryId = selectedCategoryId,
                    onNavigate = onNavigate,
                    onCategory = onCategory,
                    onHomeClick = onHomeClick,
                    hasCategoryFilters = hasCategoryFilters,
                    onHomeFocused = onHomeFocused,
                    leftFocus = liveFocus,
                    focusHomeToken = focusHomeToken,
                    firstChipFocus = homeFocus,
                )
            }
        }
        Text(
            text = clock,
            fontSize = 17.sp,
            color = p.onSurfaceVariant,
            modifier = Modifier.padding(start = 10.dp),
        )
    }
}

/** ONEFILM 左侧三横：呼出隐藏的左侧抽屉。 */
@Composable
private fun TvTopHamburger(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Box(
        modifier = modifier
            .size(38.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (focused) p.onSurface else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.Menu,
            contentDescription = "菜单",
            tint = if (focused) p.background else p.onSurface,
            modifier = Modifier.size(22.dp),
        )
    }
}

/** 与分类标签同字号（17sp）的文字动作：焦点反色，选中加粗。 */
@Composable
private fun TvTopTextTab(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    leftFocus: FocusRequester? = null,
    rightFocus: FocusRequester? = null,
    onClick: () -> Unit,
) {
    val p = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val content = if (focused) p.background else p.onSurface
    Box(
        modifier = modifier
            .focusProperties {
                if (leftFocus != null) left = leftFocus
                if (rightFocus != null) right = rightFocus
            }
            .height(38.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (focused) p.onSurface else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 17.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = content,
            maxLines = 1,
        )
    }
}

private fun currentClockText(): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

/** 与文字动作同尺寸的图标动作（搜索）：焦点反色，逻辑与文字版一致。 */
@Composable
private fun TvTopIconTab(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    leftFocus: FocusRequester? = null,
    rightFocus: FocusRequester? = null,
    onClick: () -> Unit,
) {
    val p = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val content = if (focused) p.background else p.onSurface
    Box(
        modifier = modifier
            .focusProperties {
                if (leftFocus != null) left = leftFocus
                if (rightFocus != null) right = rightFocus
            }
            .size(38.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (focused) p.onSurface else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = content,
            modifier = Modifier.size(22.dp),
        )
    }
}
