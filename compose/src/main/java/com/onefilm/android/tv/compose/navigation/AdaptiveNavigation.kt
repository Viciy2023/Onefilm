package com.onefilm.android.tv.compose.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.onefilm.android.tv.compose.R

@Composable
fun AdaptiveNavigation(
    isTv: Boolean,
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    showTabs: Boolean = true,
    tvHeader: (@Composable () -> Unit)? = null,
    sidebar: (@Composable () -> Unit)? = null,
    categoryBar: (@Composable () -> Unit)? = null,
    transparentBackground: Boolean = false,
    wallpaper: (@Composable () -> Unit)? = null,
    drawerOpen: Boolean = false,
    drawer: (@Composable () -> Unit)? = null,
    onDrawerClose: () -> Unit = {},
    onMenuKey: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val items = listOf(
        Routes.HOME to stringResource(R.string.nav_home),
        Routes.SEARCH to stringResource(R.string.nav_search),
        Routes.LIBRARY to stringResource(R.string.nav_favorites),
        Routes.LIVE to stringResource(R.string.nav_live),
        Routes.SETTINGS to stringResource(R.string.nav_settings),
    )
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = if (transparentBackground) Color.Transparent else MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        wallpaper?.invoke()
        if (isTv) {
            Box(
                Modifier
                    .fillMaxSize()
                    .onPreviewKeyEvent { event ->
                        // 遥控器 MENU 键呼出左侧抽屉（隐藏式）。
                        if (event.type == androidx.compose.ui.input.key.KeyEventType.KeyDown &&
                            event.key == androidx.compose.ui.input.key.Key.Menu
                        ) {
                            onMenuKey()
                            true
                        } else false
                    },
            ) {
            Column(Modifier.fillMaxSize()) {
                if (tvHeader != null) {
                    tvHeader()
                    // 顶栏下方横向细分隔线：与 TvTopBar 内部竖分隔线同款 outline(0.35) 风格。
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    )
                } else if (showTabs) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 48.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                    ) {
                        items.forEach { (route, label) ->
                            NavTab(label = label, selected = currentRoute == route) { onNavigate(route) }
                        }
                    }
                }
                if (sidebar != null) {
                    Row(Modifier.weight(1f)) {
                        sidebar()
                        Column(Modifier.weight(1f)) {
                            categoryBar?.invoke()
                            Box(Modifier.weight(1f).statusBarsPadding()) { content() }
                        }
                    }
                } else {
                    Column(Modifier.weight(1f)) {
                        categoryBar?.invoke()
                        Box(Modifier.weight(1f).statusBarsPadding()) {
                            content()
                            if (drawerOpen && drawer != null) {
                                // 抽屉只在内容区（顶栏下方、紧贴分隔线下方）展开，顶栏保持可见。
                                val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                                val drawerDark = when (com.onefilm.android.tv.compose.design.ThemeController.mode) {
                                    0 -> false
                                    1 -> true
                                    else -> androidx.compose.foundation.isSystemInDarkTheme()
                                }
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = if (drawerDark) 0.38f else 0.24f))
                                        .clickable(interactionSource = interaction, indication = null, onClick = onDrawerClose),
                                )
                                Box(
                                    Modifier
                                        .align(Alignment.TopStart)
                                        .padding(start = 20.dp, top = 0.dp)
                                        .onPreviewKeyEvent { event ->
                                            if (event.type == androidx.compose.ui.input.key.KeyEventType.KeyDown &&
                                                event.key == androidx.compose.ui.input.key.Key.Menu
                                            ) {
                                                onDrawerClose()
                                                true
                                            } else false
                                        },
                                ) { drawer() }
                                androidx.activity.compose.BackHandler(enabled = true) { onDrawerClose() }
                            }
                        }
                    }
                }
            }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).statusBarsPadding()) { content() }
                if (showTabs) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        items.forEach { (route, label) ->
                            NavTab(label = label, selected = currentRoute == route) { onNavigate(route) }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun NavTab(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.titleMedium,
        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
    )
}
