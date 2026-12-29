@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.onefilm.android.tv.compose.feature.category


import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.onefilm.android.tv.compose.design.tvos.TvosActionButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.onefilm.android.tv.compose.bridge.CategoryFilterGroup
import com.onefilm.android.tv.compose.bridge.CategoryPage
import com.onefilm.android.tv.compose.bridge.MediaCard
import androidx.compose.foundation.isSystemInDarkTheme
import com.onefilm.android.tv.compose.design.PosterStyleController
import com.onefilm.android.tv.compose.design.ThemeController
import com.onefilm.android.tv.compose.design.tvos.LocalTvosPalette
import com.onefilm.android.tv.compose.design.tvos.TvosActionButton
import com.onefilm.android.tv.compose.design.tvos.TvosButtonStyle
import com.onefilm.android.tv.compose.design.tvos.TvosFocusable
import com.onefilm.android.tv.compose.design.tvos.TvosTheme
import com.onefilm.android.tv.compose.design.tvos.TvosType
import com.onefilm.android.tv.compose.design.component.PosterCard
import com.onefilm.android.tv.compose.R
import androidx.compose.ui.res.stringResource

@Composable
fun CategoryScreen(
    title: String,
    state: CategoryUiState,
    selectedFilters: Map<String, String>,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onCardClick: (MediaCard) -> Unit,
    onToggleFilter: (filterKey: String, value: String, selected: Boolean) -> Unit,
    onLoadMore: () -> Unit,
) {
    var showFilters by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        CategoryFilterController.show.collect { showFilters = true }
    }
    BackHandler(enabled = showFilters) { showFilters = false }

    val dark = when (ThemeController.mode) {
        0 -> false
        1 -> true
        else -> isSystemInDarkTheme()
    }
    TvosTheme(darkTheme = dark) {
    when (state) {
        CategoryUiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            com.onefilm.android.tv.compose.design.component.AppLoadingState()
        }
        is CategoryUiState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(state.message.ifBlank { stringResource(R.string.category_load_failed) }, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(12.dp))
                TvosActionButton(text = stringResource(R.string.detail_retry), onClick = onRetry)
            }
        }
        is CategoryUiState.Content -> CategoryContent(
            page = state.page,
            selectedFilters = selectedFilters,
            showFilters = showFilters,
            onDismissFilters = { showFilters = false },
            onCardClick = onCardClick,
            onToggleFilter = onToggleFilter,
            onLoadMore = onLoadMore,
            endReached = state.endReached,
            loadingMore = state.loadingMore,
            loadMoreError = state.loadMoreError,
        )
    }
    }
}

@Composable
private fun CategoryContent(
    page: CategoryPage,
    selectedFilters: Map<String, String>,
    showFilters: Boolean,
    onDismissFilters: () -> Unit,
    onCardClick: (MediaCard) -> Unit,
    onToggleFilter: (filterKey: String, value: String, selected: Boolean) -> Unit,
    onLoadMore: () -> Unit,
    endReached: Boolean,
    loadingMore: Boolean = false,
    loadMoreError: Boolean = false,
) {
    val gridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    LaunchedEffect(gridState, page.items.size, endReached, loadingMore, loadMoreError) {
        if (endReached || loadingMore || loadMoreError) return@LaunchedEffect
        androidx.compose.runtime.snapshotFlow {
            val info = gridState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            last >= (info.totalItemsCount - 4)
        }.collect { nearEnd ->
            if (nearEnd && gridState.layoutInfo.totalItemsCount > 0) onLoadMore()
        }
    }
    val firstFilterFocus = remember { FocusRequester() }
    LaunchedEffect(showFilters) {
        delay(120)
        if (showFilters) {
            runCatching { firstFilterFocus.requestFocus() }
        }
    }
    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(if (PosterStyleController.horizontal) 4 else 6),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(if (PosterStyleController.horizontal) 12.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(
                items = page.items,
                key = { index, card -> "${card.key}:${card.id}:$index" },
            ) { _, card ->
                PosterCard(
                    title = card.title,
                    posterUrl = card.posterUrl,
                    landscapeUrl = card.landscapeUrl,
                    subtitle = card.subtitle,
                    titleSize = 26.sp,
                    subtitleSize = 22.sp,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onCardClick(card) },
                )
            }
            if (!endReached) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        Modifier.fillMaxWidth().padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            loadMoreError -> TvosActionButton(
                                text = stringResource(R.string.detail_retry),
                                onClick = onLoadMore,
                            )
                            loadingMore -> CircularProgressIndicator()
                            else -> TvosActionButton(
                                text = stringResource(R.string.category_load_more),
                                onClick = onLoadMore,
                            )
                        }
                    }
                }
            }
        }

        if (showFilters && page.filters.isNotEmpty()) {
            // 筛选面板放在独立窗口（Dialog）里，返回键由面板窗口自己消费，
            // 关闭后活动窗口的焦点仍是打开面板前的分类标签，不会被带回主页。
            Dialog(
                onDismissRequest = onDismissFilters,
                properties = DialogProperties(
                    usePlatformDefaultWidth = false,
                    dismissOnClickOutside = false,
                    dismissOnBackPress = true,
                ),
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .onPreviewKeyEvent { event ->
                            val native = event.nativeKeyEvent
                            if (native.keyCode == android.view.KeyEvent.KEYCODE_BACK) {
                                if (native.action == android.view.KeyEvent.ACTION_UP) onDismissFilters()
                                true
                            } else {
                                false
                            }
                        },
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.42f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onDismissFilters,
                            ),
                    )
                    FilterBottomSheet(
                        filters = page.filters,
                        selectedFilters = selectedFilters,
                        onToggleFilter = onToggleFilter,
                        onDismiss = onDismissFilters,
                        firstOptionFocus = firstFilterFocus,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterBottomSheet(
    filters: List<CategoryFilterGroup>,
    selectedFilters: Map<String, String>,
    onToggleFilter: (filterKey: String, value: String, selected: Boolean) -> Unit,
    onDismiss: () -> Unit,
    firstOptionFocus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    BackHandler { onDismiss() }
    val dark = when (ThemeController.mode) {
        0 -> false
        1 -> true
        else -> isSystemInDarkTheme()
    }
    TvosTheme(darkTheme = dark) {
        val p = LocalTvosPalette.current
        val firstGroupIndex = filters.indexOfFirst { it.options.isNotEmpty() }
        val shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
        Column(
            modifier
                .clip(shape)
                .background(p.panel.copy(alpha = com.onefilm.android.tv.compose.design.tvos.TvosOpacity.alpha))
                .border(1.dp, p.ring, shape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(horizontal = 40.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            filters.forEachIndexed { groupIndex, group ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = group.name,
                        style = TvosType.body.copy(fontSize = 30.sp),
                        color = p.label3,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(130.dp),
                    )
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(end = 4.dp),
                    ) {
                        items(group.options.size) { optionIndex ->
                            val option = group.options[optionIndex]
                            val checked = selectedFilters[group.key] == option.value
                            FilterOption(
                                text = option.name.ifBlank { option.value },
                                selected = checked,
                                focusRequester = if (groupIndex == firstGroupIndex && optionIndex == 0) {
                                    firstOptionFocus
                                } else null,
                                onClick = { onToggleFilter(group.key, option.value, !checked) },
                            )
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TvosActionButton(
                    text = stringResource(R.string.settings_filter_reset),
                    onClick = {
                        selectedFilters.forEach { (key, value) ->
                            if (value.isNotBlank()) onToggleFilter(key, value, false)
                        }
                    },
                )
                Spacer(Modifier.width(16.dp))
                TvosActionButton(
                    text = stringResource(R.string.settings_done),
                    onClick = onDismiss,
                    style = TvosButtonStyle.Primary,
                )
            }
        }
    }
}
@Composable
private fun FilterOption(
    text: String,
    selected: Boolean,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit,
) {
    val p = LocalTvosPalette.current
    TvosFocusable(
        modifier = Modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
        selected = selected,
        shape = RoundedCornerShape(8.dp),
        focusScale = 1.02f,
        showOutline = !selected,
        contentDescription = text,
        onClick = onClick,
    ) {
        Box(
            Modifier
                .height(38.dp)
                .padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = TvosType.body.copy(
                    fontSize = 28.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = androidx.compose.material3.LocalContentColor.current,
                maxLines = 1,
            )
        }
    }
}
