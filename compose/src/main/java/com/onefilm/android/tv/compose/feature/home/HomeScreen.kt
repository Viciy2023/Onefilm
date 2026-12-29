package com.onefilm.android.tv.compose.feature.home

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.lazy.rememberLazyListState
import com.onefilm.android.tv.compose.design.tvos.TvosActionButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import com.onefilm.android.tv.compose.bridge.HomeCategory
import com.onefilm.android.tv.compose.bridge.HomeSection
import com.onefilm.android.tv.compose.bridge.MediaCard
import com.onefilm.android.tv.compose.design.component.HeroBanner
import com.onefilm.android.tv.compose.design.component.PosterItem
import com.onefilm.android.tv.compose.design.PosterStyleController
import com.onefilm.android.tv.compose.design.component.PosterCard
import com.onefilm.android.tv.compose.design.component.SectionRow
import com.onefilm.android.tv.compose.design.component.TvHeroBlock
import com.onefilm.android.tv.compose.R
import androidx.compose.ui.res.stringResource

@Composable
fun HomeScreen(
    state: HomeUiState,
    onRetry: () -> Unit,
    onCardClick: (MediaCard) -> Unit,
    onCategoryClick: (HomeCategory) -> Unit = {},
    onOpenConfig: () -> Unit = {},
    firstActionFocus: FocusRequester? = null,
    isTv: Boolean = false,
) {
    // 首页并入 tvOS 画布（1920 基准）：与分类/搜索/设置共用一套单位。
    val dark = when (com.onefilm.android.tv.compose.design.ThemeController.mode) {
        0 -> false
        1 -> true
        else -> androidx.compose.foundation.isSystemInDarkTheme()
    }
    com.onefilm.android.tv.compose.design.tvos.TvosTheme(darkTheme = dark) {
        if (isTv) {
            // TV：外壳常驻，状态切换淡入；首帧即框架+卡片同步出现
            Crossfade(targetState = state, animationSpec = tween(240), label = "home-content") { current ->
                HomeStateContent(current, true, onRetry, onCardClick, onCategoryClick, onOpenConfig, firstActionFocus)
            }
        } else {
            HomeStateContent(state, false, onRetry, onCardClick, onCategoryClick, onOpenConfig, firstActionFocus)
        }
    }
}

@Composable
private fun HomeStateContent(
    state: HomeUiState,
    isTv: Boolean,
    onRetry: () -> Unit,
    onCardClick: (MediaCard) -> Unit,
    onCategoryClick: (HomeCategory) -> Unit,
    onOpenConfig: () -> Unit,
    firstActionFocus: FocusRequester?,
) {
    when (state) {
        HomeUiState.Loading -> if (isTv) {
            TvContentLoading()
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                com.onefilm.android.tv.compose.design.component.AppLoadingState()
            }
        }
        HomeUiState.Empty -> TvEmptyState(
            onOpenConfig = onOpenConfig,
            onRetry = onRetry,
            firstActionFocus = firstActionFocus,
        )
        is HomeUiState.Error -> StatusMessage(state.message.ifBlank { stringResource(R.string.home_load_failed) }, onRetry)
        is HomeUiState.Content ->
            if (isTv) TvHomeContent(state, onCardClick) else HomeContent(state, onCardClick, onCategoryClick)
    }
}

/**
 * TV 首页内容区占位：外壳（侧栏/品牌行/分类栏）已经渲染，这里只覆盖右侧卡片区，
 * 避免整屏跳变。
 */
@Composable
private fun TvContentLoading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(R.drawable.app_logo),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.width(360.dp).alpha(0.18f),
            )
            Spacer(Modifier.height(36.dp))
            CircularProgressIndicator(
                modifier = Modifier.width(52.dp).height(52.dp),
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 4.dp,
            )
            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.home_loading),
                fontSize = 26.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * 未配置接口时的引导页：直接铺在主页面背景上，不使用弹窗/卡片容器。
 *
 * - LOGO 作为整页背景水印（30% 透明度）；
 * - 标题 40sp、正文 20sp/34sp 行高，适配电视观看距离；
 * - 两个动作复用「接口分类标签」样式（18dp 圆角 + surface 底色 + 扁高度），
 *   焦点态叠加 2dp 主色描边与缩放，保证遥控器可见性。
 */
@Composable
private fun TvEmptyState(
    onOpenConfig: () -> Unit,
    onRetry: () -> Unit,
    firstActionFocus: FocusRequester? = null,
) {
    val scheme = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val centerY = maxHeight / 2
        // 字标：正好压在屏幕中心（上下左右居中），用 App 启动页字母跳完的定格图。
        Image(
            painter = painterResource(R.drawable.mark_onefilm),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .align(Alignment.Center)
                // 略高于屏幕正中：给下方文案腾出空间（用户 2026-12-08 指定）。
                .offset(y = (-40).dp)
                .height(130.dp),
        )
        // 文案：从「屏幕中心 + 字标半高 65 + 44」开始往下排。
        // 用 maxHeight 算中心，20:9 手机（画布只有 864dp 高）也不会溢出或与字标重叠。
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = centerY + 69.dp, start = 96.dp, end = 96.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.home_welcome_eyebrow),
                fontSize = 22.sp,
                letterSpacing = 2.sp,
                color = scheme.onSurface.copy(alpha = 0.55f),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.home_welcome_title),
                fontSize = 56.sp,
                lineHeight = 64.sp,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.home_welcome_body),
                fontSize = 26.sp,
                lineHeight = 40.sp,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(30.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                EmptyTagAction(
                    label = stringResource(R.string.home_action_config),
                    onClick = onOpenConfig,
                    focusRequester = firstActionFocus,
                    primary = true,
                )
                EmptyTagAction(
                    label = stringResource(R.string.home_action_retry),
                    onClick = onRetry,
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = stringResource(R.string.home_welcome_footer),
                fontSize = 20.sp,
                color = scheme.onSurfaceVariant.copy(alpha = 0.9f),
            )
        }
    }
}

/** 与「接口分类标签」保持一致的扁按钮。 */
@Composable
private fun EmptyTagAction(
    label: String,
    onClick: () -> Unit,
    focusRequester: FocusRequester? = null,
    primary: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(30.dp)
    val background = when {
        primary && focused -> scheme.surface
        primary -> scheme.primary
        focused -> scheme.primary
        else -> scheme.surfaceVariant.copy(alpha = 0.55f)
    }
    val foreground = when {
        primary && focused -> scheme.onSurface
        primary -> scheme.onPrimary
        focused -> scheme.onPrimary
        else -> scheme.onSurface
    }
    Box(
        modifier = Modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .height(60.dp)
            .clip(shape)
            .background(background)
            .border(
                width = if (focused) 4.dp else 2.dp,
                color = if (focused) scheme.primary else scheme.outline.copy(alpha = 0.35f),
                shape = shape,
            )
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = label }
            .padding(horizontal = 44.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 26.sp,
            fontWeight = FontWeight.Medium,
            color = foreground,
        )
    }
}
@Composable
private fun HomeContent(
    state: HomeUiState.Content,
    onCardClick: (MediaCard) -> Unit,
    onCategoryClick: (HomeCategory) -> Unit,
) {
    val feed = state.feed
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(40.dp),
    ) {
        feed.hero.firstOrNull()?.let { hero ->
            item(key = "hero") {
                HeroBanner(
                    title = hero.title,
                    description = hero.subtitle,
                    backdropUrl = hero.posterUrl,
                    onPlay = { onCardClick(hero) },
                    onDetails = { onCardClick(hero) },
                )
            }
        }
        if (feed.categories.isNotEmpty()) {
            item(key = "categories") {
                CategoryRail(feed.categories, onCategoryClick)
            }
        }
        for ((index, section) in feed.sections.withIndex()) {
            item(key = "section:$index:${section.key ?: section.title}") {
                val sectionTitle = section.displayTitle()
                SectionRow(
                    title = sectionTitle,
                    items = section.items.map { it.toPosterItem() },
                    onItemClick = { item ->
                        onCardClick(
                            MediaCard(
                                key = item.key,
                                id = item.id,
                                title = item.title,
                                subtitle = item.subtitle,
                                posterUrl = item.posterUrl,
                                landscapeUrl = item.landscapeUrl,
                            ),
                        )
                    },
                )
            }
        }
    }
}

private fun MediaCard.toPosterItem() = PosterItem(
    key = key,
    id = id,
    title = title,
    posterUrl = posterUrl,
    subtitle = subtitle,
    landscapeUrl = landscapeUrl,
)

@Composable
private fun TvHomeContent(
    state: HomeUiState.Content,
    onCardClick: (MediaCard) -> Unit,
) {
    val section = state.feed.sections.firstOrNull { it.key == "recommend" && it.items.isNotEmpty() }
        ?: state.feed.sections.firstOrNull { it.items.isNotEmpty() }
    if (section == null) {
        // 配置中心这类站点没有推荐影片：给一句引导，避免整页空白
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.home_no_recommend),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 32.sp,
                textAlign = TextAlign.Center,
            )
        }
        return
    }
    val horizontal = PosterStyleController.horizontal
    // 横版模式首行：左侧英雄卡（2 列 × 2 行）+ 右侧 2×2 四张普通卡；其余条目继续普通网格。
    val ordered = if (horizontal) {
        (state.feed.hero + section.items).distinctBy { "${it.key}@${it.id}" }
    } else {
        section.items
    }
    val hero = if (horizontal) ordered.firstOrNull() else null
    val sideCards = if (hero != null) ordered.drop(1).take(4) else emptyList()
    val rest = ordered.drop(if (hero != null) 1 + sideCards.size else 0)
    LazyVerticalGrid(
        columns = GridCells.Fixed(if (horizontal) 4 else 6),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(if (horizontal) 24.dp else 32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        if (hero != null) {
            item(key = "home-hero", span = { GridItemSpan(maxLineSpan) }) {
                TvHeroBlock(
                    hero = hero,
                    sideCards = sideCards,
                    onCardClick = onCardClick,
                )
            }
        }
        gridItemsIndexed(
            items = rest,
            key = { index, card -> "${card.key}:${card.id}:$index" },
        ) { _, item ->
            PosterCard(
                title = item.title,
                posterUrl = item.posterUrl,
                subtitle = item.subtitle,
                landscapeUrl = item.landscapeUrl,
                modifier = Modifier.fillMaxWidth(),
                onClick = { onCardClick(item) },
            )
        }
    }
}

@Composable
private fun CategoryRail(
    categories: List<HomeCategory>,
    onCategoryClick: (HomeCategory) -> Unit,
) {
    Column {
        Text(
            text = stringResource(R.string.home_category),
            style = MaterialTheme.typography.headlineMedium.copy(fontSize = 56.sp, lineHeight = 72.sp),
            modifier = Modifier.padding(horizontal = 32.dp),
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            contentPadding = PaddingValues(horizontal = 32.dp),
        ) {
            itemsIndexed(
                items = categories,
                key = { index, category -> "${category.key}:${category.id}:$index" },
            ) { _, category ->
                Text(
                    text = category.name.ifBlank { stringResource(R.string.detail_unnamed) },
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 28.sp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(36.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = com.onefilm.android.tv.compose.design.tvos.TvosOpacity.alpha.coerceIn(0.72f, 1f)))
                        .clickable { onCategoryClick(category) }
                        .padding(horizontal = 32.dp, vertical = 18.dp),
                )
            }
        }
    }
}

@Composable
private fun CenterMessage(message: String, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            content()
            Spacer(Modifier.height(24.dp))
            Text(message, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 32.sp, lineHeight = 48.sp))
        }
    }
}

@Composable
private fun StatusMessage(message: String, onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(message, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 32.sp, lineHeight = 48.sp))
            Spacer(Modifier.height(24.dp))
            TvosActionButton(text = stringResource(R.string.detail_retry), onClick = onRetry)
        }
    }
}

/** 首页分区标题：合成分区按稳定 key 取本地化文案，接口分区沿用后端标题。 */
@Composable
private fun HomeSection.displayTitle(): String = when (key) {
    "history" -> stringResource(R.string.home_section_history)
    "favorites" -> stringResource(R.string.home_section_favorites)
    "recommend" -> stringResource(R.string.home_section_recommend)
    else -> title
}
