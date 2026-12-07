@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.onefilm.android.tv.compose.feature.search

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.onefilm.android.tv.compose.design.ThemeController
import com.onefilm.android.tv.compose.design.tvos.LocalTvosPalette
import com.onefilm.android.tv.compose.design.tvos.TvosFocusable
import com.onefilm.android.tv.compose.design.tvos.TvosTheme
import com.onefilm.android.tv.compose.R
import com.onefilm.android.tv.compose.bridge.MediaCard
import com.onefilm.android.tv.compose.bridge.SearchRank
import com.onefilm.android.tv.compose.design.PosterStyleController
import com.onefilm.android.tv.compose.design.component.PosterCard
import com.onefilm.android.tv.compose.design.component.TvTagButton
import com.onefilm.android.tv.compose.navigation.TvBrandRow
import kotlinx.coroutines.delay
import androidx.compose.ui.res.stringResource

private object SearchFocusState {
    var query: String? = null
    var cardKey: String? = null
}

@Composable
fun SearchScreen(
    state: SearchUiState,
    onSearch: (String) -> Unit,
    onRetry: () -> Unit,
    onCardClick: (MediaCard) -> Unit,
    history: List<String> = emptyList(),
    hot: List<String> = emptyList(),
    rankings: List<SearchRank> = emptyList(),
    suggestions: List<String> = emptyList(),
    initialQuery: String? = null,
    focusToken: Int = 0,
    onQueryChange: (String) -> Unit = {},
    onClearHistory: () -> Unit = {},
) {
    var query by remember(initialQuery) { mutableStateOf(initialQuery.orEmpty()) }
    val hasInitialQuery = !initialQuery.isNullOrBlank()
    // 原版判定：Idle 且无外部关键词才是搜索落地页。
    val landing = state is SearchUiState.Idle && !hasInitialQuery
    val dark = when (ThemeController.mode) {
        0 -> false
        1 -> true
        else -> isSystemInDarkTheme()
    }

    if (landing) {
        TvosTheme(darkTheme = dark) {
            val p = LocalTvosPalette.current
            Row(
                Modifier.fillMaxSize().background(p.canvas)
                    .padding(start = 80.dp, end = 80.dp, top = 28.dp, bottom = 56.dp),
                horizontalArrangement = Arrangement.spacedBy(26.dp),
            ) {
                // 左栏：搜索框 + 动作 + 常驻键盘
                Column(
                    Modifier.weight(0.39f).fillMaxHeight()
                        .clip(RoundedCornerShape(18.dp))
                        .background(p.panel)
                        .padding(24.dp),
                ) {
                    SearchField(query)
                    Spacer(Modifier.height(12.dp))
                    ActionRow(
                        onSearch = { if (query.isNotBlank()) onSearch(query) },
                        onRemote = { if (query.isNotBlank()) onSearch(query) },
                        onClear = {
                            query = ""
                            onQueryChange("")
                        },
                        onDelete = {
                            if (query.isNotEmpty()) {
                                query = query.dropLast(1)
                                onQueryChange(query)
                            }
                        },
                    )
                    Spacer(Modifier.height(16.dp))
                    TvKeyboard(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        onKey = {
                            query += it
                            onQueryChange(query)
                        },
                    )
                }

                // 右栏：历史/热搜/榜单 → 输入后变匹配结果（不承载搜索结果页）
                Column(
                    Modifier.weight(1f).fillMaxHeight()
                        .clip(RoundedCornerShape(18.dp))
                        .background(p.panel)
                        .padding(24.dp),
                ) {
                    when {
                        query.isBlank() -> BrowseContent(
                            history = history,
                            hot = hot,
                            rankings = rankings,
                            onSearch = onSearch,
                            onClearHistory = onClearHistory,
                        )
                        else -> MatchContent(
                            query = query,
                            suggestions = suggestions,
                            onSearch = onSearch,
                        )
                    }
                }
            }
        }
    } else {
        // 独立搜索结果页：包 TvosTheme，按 1920 画布缩放；左栏 300 = 15.6%，与预览一致。
        TvosTheme(darkTheme = dark) {
            val p = LocalTvosPalette.current
            Column(
                Modifier.fillMaxSize().background(p.canvas)
                    .padding(start = 80.dp, end = 80.dp, top = 28.dp, bottom = 80.dp),
            ) {
                SearchResults(
                    state = state,
                    focusToken = focusToken,
                    onCardClick = onCardClick,
                    onRetry = onRetry,
                )
            }
        }
    }
}

@Composable
private fun SearchField(query: String) {
    val p = LocalTvosPalette.current
    TvosFocusable(
        modifier = Modifier.fillMaxWidth().height(64.dp),
        shape = RoundedCornerShape(15.dp),
        baseColor = p.sel,
        focusScale = 1.0f,
        contentAlignment = Alignment.CenterStart,
        onClick = {},
    ) {
        val fg = LocalContentColor.current
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = if (query.isBlank()) p.label3 else fg,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = query.ifBlank { stringResource(R.string.search_hint) },
                fontSize = 24.sp,
                color = if (query.isBlank()) p.label3 else fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (query.isNotBlank()) {
                Box(Modifier.width(3.dp).height(28.dp).background(fg))
            }
        }
    }
}

@Composable
private fun ActionRow(
    onSearch: () -> Unit,
    onRemote: () -> Unit,
    onClear: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        TvActionButton(stringResource(R.string.search_action), Modifier.weight(1f), true, onSearch)
        TvActionButton(stringResource(R.string.search_remote), Modifier.weight(1f), false, onRemote)
        TvActionButton(stringResource(R.string.search_clear), Modifier.weight(1f), false, onClear)
        TvActionButton(stringResource(R.string.search_delete), Modifier.weight(1f), false, onDelete)
    }
}

@Composable
private fun TvActionButton(
    label: String,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    onClick: () -> Unit,
) {
    val p = LocalTvosPalette.current
    TvosFocusable(
        modifier = modifier.height(56.dp).tvKeyClick(onClick),
        shape = RoundedCornerShape(12.dp),
        baseColor = if (primary) p.focus else p.sel,
        baseForeground = if (primary) p.focusFg else p.label,
        focusScale = 1.0f,
        contentAlignment = Alignment.Center,
        onClick = onClick,
    ) {
        Text(
            text = label,
            fontSize = 20.sp,
            fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Normal,
            color = LocalContentColor.current,
            maxLines = 1,
        )
    }
}

@Composable
private fun TvKeyboard(
    modifier: Modifier = Modifier,
    onKey: (String) -> Unit,
) {
    val keys = ('A'..'Z').map { it.toString() } + (0..9).map { it.toString() }
    val firstKeyFocus = remember { FocusRequester() }
    // 键盘常驻；进入页面焦点直接落在 A。
    LaunchedEffect(Unit) {
        delay(80)
        runCatching { firstKeyFocus.requestFocus() }
    }
    Column(modifier.fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        keys.chunked(6).forEachIndexed { rowIndex, row ->
            Row(
                Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                row.forEachIndexed { colIndex, key ->
                    val keyModifier = Modifier.weight(1f).fillMaxHeight().then(
                        if (rowIndex == 0 && colIndex == 0) {
                            Modifier.focusRequester(firstKeyFocus)
                        } else {
                            Modifier
                        },
                    )
                    TvKey(key, keyModifier) { onKey(key) }
                }
            }
        }
    }
}

@Composable
private fun TvKey(key: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalTvosPalette.current
    TvosFocusable(
        modifier = modifier.tvKeyClick(onClick),
        shape = RoundedCornerShape(12.dp),
        baseColor = p.sel,
        focusScale = 1.0f,
        contentAlignment = Alignment.Center,
        onClick = onClick,
    ) {
        Text(
            text = key,
            fontSize = 24.sp,
            color = LocalContentColor.current,
        )
    }
}

@Composable
private fun BrowseContent(
    history: List<String>,
    hot: List<String>,
    rankings: List<SearchRank>,
    onSearch: (String) -> Unit,
    onClearHistory: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        SectionGroup(
            title = stringResource(R.string.search_history),
            words = history,
            onSearch = onSearch,
            action = if (history.isNotEmpty()) stringResource(R.string.search_clear) else null,
            onAction = onClearHistory,
            emptyText = stringResource(R.string.search_history_empty),
        )
        SectionGroup(
            title = stringResource(R.string.search_hot),
            words = hot.take(30),
            onSearch = onSearch,
            hint = stringResource(R.string.search_source_updated),
        )
        rankings.forEach { rank ->
            SectionGroup(
                title = rank.title,
                words = rank.words.take(30),
                onSearch = onSearch,
            )
        }
    }
}

@Composable
private fun SectionGroup(
    title: String,
    words: List<String>,
    onSearch: (String) -> Unit,
    action: String? = null,
    onAction: (() -> Unit)? = null,
    hint: String? = null,
    emptyText: String? = null,
) {
    val p = LocalTvosPalette.current
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                fontSize = 26.sp,
                fontWeight = FontWeight.SemiBold,
                color = p.label,
            )
            if (hint != null) {
                Spacer(Modifier.width(12.dp))
                Text(hint, fontSize = 15.sp, color = p.label2)
            }
            Spacer(Modifier.weight(1f))
            if (action != null && onAction != null) {
                TvosFocusable(
                    modifier = Modifier.height(44.dp).tvKeyClick(onAction),
                    shape = RoundedCornerShape(10.dp),
                    onClick = onAction,
                ) {
                    Text(
                        text = action,
                        fontSize = 18.sp,
                        color = LocalContentColor.current,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        if (words.isEmpty()) {
            if (emptyText != null) {
                Text(emptyText, fontSize = 19.sp, color = p.label2)
            }
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                words.forEach { word ->
                    WordChip(word, onSearch)
                }
            }
        }
    }
}

@Composable
private fun WordChip(text: String, onSearch: (String) -> Unit) {
    val p = LocalTvosPalette.current
    TvosFocusable(
        modifier = Modifier.height(56.dp).tvKeyClick { onSearch(text) },
        shape = RoundedCornerShape(12.dp),
        baseColor = p.sel,
        focusScale = 1.0f,
        contentAlignment = Alignment.Center,
        onClick = { onSearch(text) },
    ) {
        Text(
            text = text,
            fontSize = 20.sp,
            color = LocalContentColor.current,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 18.dp),
        )
    }
}

@Composable
private fun MatchContent(
    query: String,
    suggestions: List<String>,
    onSearch: (String) -> Unit,
) {
    val p = LocalTvosPalette.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.search_match_result),
                fontSize = 26.sp,
                fontWeight = FontWeight.SemiBold,
                color = p.label,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = query,
                fontSize = 18.sp,
                color = p.label2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (suggestions.isEmpty()) {
            Text(
                text = stringResource(R.string.search_matching),
                fontSize = 19.sp,
                color = p.label2,
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                suggestions.take(40).forEach { word ->
                    WordChip(word, onSearch)
                }
            }
        }
    }
}

/** 短焦点块的 D-pad 中心键显式处理，避免 OK 落到别的节点。 */
private fun Modifier.tvKeyClick(onClick: () -> Unit): Modifier = onPreviewKeyEvent { event ->
    if (event.type == KeyEventType.KeyDown &&
        (event.key == Key.DirectionCenter || event.key == Key.Enter)
    ) {
        onClick()
        true
    } else {
        false
    }
}

@Composable
private fun SearchResults(
    state: SearchUiState,
    focusToken: Int = 0,
    onCardClick: (MediaCard) -> Unit,
    onRetry: () -> Unit = {},
) {
    val content = state as? SearchUiState.Content
    val items = content?.items.orEmpty()
    val sites = remember(content?.keyword, items.size) {
        items.map { it.siteName?.takeIf { name -> name.isNotBlank() } ?: it.key }
            .filter { it.isNotBlank() }
            .distinct()
    }
    var selectedSite by remember(content?.keyword) { mutableStateOf<String?>(null) }
    val visibleItems = if (selectedSite == null) items else items.filter {
        (it.siteName?.takeIf { name -> name.isNotBlank() } ?: it.key) == selectedSite
    }
    val cardFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    var restoreComplete by remember(focusToken) { mutableStateOf(false) }
    var autoFocusedKeyword by remember { mutableStateOf<String?>(null) }
    val restoringCard = !restoreComplete &&
        SearchFocusState.cardKey != null &&
        SearchFocusState.query == content?.keyword
    LaunchedEffect(focusToken, content?.keyword, visibleItems.size, selectedSite) {
        if (SearchFocusState.query != content?.keyword) {
            SearchFocusState.cardKey = null
        }
        val target = SearchFocusState.cardKey
        if (target != null && SearchFocusState.query == content?.keyword) {
            // Compose navigation restores focus late on some TV devices.
            // Retry briefly so returning from detail lands on the card again.
            repeat(8) {
                runCatching { cardFocusRequesters[target]?.requestFocus() }
                delay(60)
            }
            restoreComplete = true
        } else {
            restoreComplete = true
            // 新关键词的首批结果到达后，把初始焦点从左侧站点栏移到第一张卡片。
            // 只在关键词变化时执行一次，切换站点筛选不会反复抢焦点。
            val keyword = content?.keyword
            if (keyword != null && visibleItems.isNotEmpty() && autoFocusedKeyword != keyword) {
                autoFocusedKeyword = keyword
                delay(120)
                val firstKey = "${visibleItems.first().key}:${visibleItems.first().id}"
                runCatching { cardFocusRequesters[firstKey]?.requestFocus() }
            }
        }
    }

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(
            Modifier
                .width(300.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surface),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.search_source),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = content?.let { "${it.completed}/${it.total}" } ?: "",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 15.sp,
                )
            }
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            ) {
                SiteButton(
                    text = stringResource(R.string.search_show_all),
                    selected = selectedSite == null,
                    focusEnabled = !restoringCard,
                    onClick = { selectedSite = null },
                )
                sites.forEachIndexed { index, site ->
                    if (index >= 0) {
                        Box(
                            Modifier
                                .padding(start = 16.dp)
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        )
                    }
                    SiteButton(
                        text = site,
                        selected = selectedSite == site,
                        focusEnabled = !restoringCard,
                        onClick = { selectedSite = site },
                    )
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxHeight()) {
            when (state) {
                SearchUiState.Idle, SearchUiState.Loading -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) { com.onefilm.android.tv.compose.design.component.AppLoadingState() }
                is SearchUiState.Empty -> Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        stringResource(R.string.search_no_result, state.keyword),
                        fontSize = 32.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        stringResource(R.string.search_empty_hint),
                        fontSize = 20.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                is SearchUiState.Error -> Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        stringResource(R.string.search_error),
                        fontSize = 32.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        state.message.ifBlank { stringResource(R.string.search_load_failed) },
                        fontSize = 20.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = onRetry) {
                        Text(stringResource(R.string.detail_retry), fontSize = 20.sp)
                    }
                }
                is SearchUiState.Content -> LazyVerticalGrid(
                    columns = GridCells.Fixed(if (PosterStyleController.horizontal) 4 else 5),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (PosterStyleController.horizontal) 12.dp else 16.dp),
                    verticalArrangement = Arrangement.spacedBy(if (PosterStyleController.horizontal) 12.dp else 22.dp),
                ) {
                    itemsIndexed(
                        items = visibleItems,
                        key = { index, card -> "${card.key}:${card.id}:$index" },
                    ) { _, card ->
                        val cardKey = "${card.key}:${card.id}"
                        val requester = cardFocusRequesters.getOrPut(cardKey) { FocusRequester() }
                        PosterCard(
                            title = card.title,
                            posterUrl = card.posterUrl,
                            landscapeUrl = card.landscapeUrl,
                            subtitle = card.subtitle,
                            modifier = Modifier.fillMaxWidth().focusRequester(requester),
                            sourceLabel = card.siteName?.takeIf { it.isNotBlank() } ?: card.key,
                            onClick = {
                                SearchFocusState.query = content?.keyword
                                SearchFocusState.cardKey = cardKey
                                onCardClick(card)
                            },
                            titleSize = if (PosterStyleController.horizontal) 24.sp else 27.sp,
                            subtitleSize = 17.sp,
                            sourceSize = 15.sp,
                            focusScale = 1.06f,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SiteButton(
    text: String,
    selected: Boolean,
    focusEnabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Box(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                when {
                    focused -> MaterialTheme.colorScheme.onSurface
                    selected -> MaterialTheme.colorScheme.surfaceVariant
                    else -> Color.Transparent
                },
            )
            .focusProperties { canFocus = focusEnabled }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = text,
                color = when {
                    focused -> MaterialTheme.colorScheme.background
                    else -> MaterialTheme.colorScheme.onSurface
                },
                fontSize = 19.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Text(
                    text = "✓",
                    color = if (focused) {
                        MaterialTheme.colorScheme.background
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontSize = 17.sp,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
        }
    }
}
