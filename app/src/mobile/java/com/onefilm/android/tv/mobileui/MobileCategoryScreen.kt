package com.onefilm.android.tv.mobileui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.onefilm.android.tv.R
import com.onefilm.android.tv.compose.bridge.CategoryDataSource
import com.onefilm.android.tv.compose.bridge.CategoryFilterGroup
import com.onefilm.android.tv.compose.bridge.HomeCategory
import com.onefilm.android.tv.compose.bridge.MediaCard

import kotlinx.coroutines.launch

private const val MIN_ROWS = 4
private val TARGET_ROW_HEIGHT = 190.dp

@Composable
fun MobileCategoryScreen(
    category: HomeCategory,
    dataSource: CategoryDataSource,
    onBack: () -> Unit,
    onCardClick: (MediaCard) -> Unit,
) {
    // folder 层级栈：栈底为进入时的分类；点 folder 卡下钻，返回先弹栈
    var stack by remember(category.key, category.id) { mutableStateOf(listOf(category)) }
    val currentCat = stack.last()

    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf(false) }
    var items by remember { mutableStateOf<List<MediaCard>>(emptyList()) }
    var pageNum by remember { mutableIntStateOf(1) }
    var hasMore by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var loadMoreError by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var selectedFilters by remember(category.key, category.id) {
        mutableStateOf<Map<String, String>>(emptyMap())
    }
    var filterGroups by remember(category.key, category.id) {
        mutableStateOf<List<CategoryFilterGroup>>(emptyList())
    }
    var showFilters by remember(category.key, category.id) { mutableStateOf(false) }

    fun handleBack() {
        when {
            showFilters -> showFilters = false
            stack.size > 1 -> stack = stack.dropLast(1)
            else -> onBack()
        }
    }

    BackHandler(enabled = true) { handleBack() }

    LaunchedEffect(currentCat.key, currentCat.id, retry, selectedFilters) {
        loading = true
        loadError = false
        loadingMore = false
        loadMoreError = false
        pageNum = 1
        runCatching {
            dataSource.load(key = currentCat.key, tid = currentCat.id, page = 1, selected = selectedFilters)
        }.fold(
            onSuccess = { page ->
                items = page.items
                filterGroups = page.filters
                hasMore = page.hasMore
                loading = false
            },
            onFailure = {
                loading = false
                loadError = true
            },
        )
    }

    val scope = androidx.compose.runtime.rememberCoroutineScope()

    suspend fun loadMore() {
        if (loading || loadingMore || !hasMore) return
        loadingMore = true
        loadMoreError = false
        val next = pageNum + 1
        runCatching {
            dataSource.load(key = currentCat.key, tid = currentCat.id, page = next, selected = selectedFilters)
        }.onSuccess { page ->
            items = (items + page.items).distinctBy { "${it.key}:${it.id}" }
            pageNum = next
            hasMore = page.hasMore
            loadMoreError = false
        }.onFailure {
            loadMoreError = true
        }
        loadingMore = false
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 6.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "‹",
                fontSize = 20.sp,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { handleBack() }
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = if (stack.size > 1) stack.drop(1).joinToString(" / ") { it.name.ifBlank { it.id } } else currentCat.name.ifBlank { stringResource(R.string.mobile_category) },
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (filterGroups.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.mobile_filter),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showFilters = true }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }
        }
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            loadError -> Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.mobile_category_load_failed), color = MaterialTheme.colorScheme.onSurfaceVariant)
                com.onefilm.android.tv.mobileui.design.MobileButton(
                    text = stringResource(R.string.mobile_retry),
                    style = com.onefilm.android.tv.mobileui.design.MobileButtonStyle.Secondary,
                    modifier = Modifier.padding(top = 12.dp),
                    onClick = { retry++ },
                )
            }
            else -> {
                val onItemClick: (MediaCard) -> Unit = { card ->
                    if (card.folder) stack = stack + HomeCategory(card.key, card.id, card.title)
                    else onCardClick(card)
                }
                val loadMoreFooter: @Composable () -> Unit = {
                    Box(
                        Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (loadingMore) {
                            CircularProgressIndicator(modifier = Modifier.height(24.dp).width(24.dp))
                        } else if (loadMoreError) {
                            com.onefilm.android.tv.mobileui.design.MobileButton(
                                text = stringResource(R.string.mobile_category_load_failed) + " · " + stringResource(R.string.mobile_retry),
                                style = com.onefilm.android.tv.mobileui.design.MobileButtonStyle.Secondary,
                                onClick = { scope.launch { loadMore() } },
                            )
                        } else {
                            LaunchedEffect(items.size, pageNum, hasMore) { if (hasMore) loadMore() }
                        }
                    }
                }
                if (com.onefilm.android.tv.compose.design.PosterStyleController.horizontal) {
                    com.onefilm.android.tv.mobileui.component.MobileLandscapeGrid(
                        items = items,
                        onCardClick = onItemClick,
                        footer = if (hasMore) loadMoreFooter else null,
                    )
                } else LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(items, key = { index, card -> "$index:${card.key}:${card.id}" }) { _, card ->
                        com.onefilm.android.tv.mobileui.component.MobilePosterCardFill(
                            card = card,
                            onClick = { onItemClick(card) },
                        )
                    }
                    if (hasMore) {
                        item(key = "load_more_footer", span = { GridItemSpan(maxLineSpan) }) {
                            loadMoreFooter()
                        }
                    }
                }
            }
        }
    }

    if (showFilters && filterGroups.isNotEmpty()) {
        MobileCategoryFilterOverlay(
            groups = filterGroups,
            selected = selectedFilters,
            onApply = {
                selectedFilters = it
                showFilters = false
            },
            onDismiss = { showFilters = false },
        )
    }
}

@Composable
private fun MobileCategoryFilterOverlay(
    groups: List<CategoryFilterGroup>,
    selected: Map<String, String>,
    onApply: (Map<String, String>) -> Unit,
    onDismiss: () -> Unit,
) {
    // 草稿态：只有点「完成」才回写触发请求；返回/点遮罩只关浮层不改条件
    var draft by remember(selected) { mutableStateOf(selected) }
    BackHandler(enabled = true) { onDismiss() }
    val colors = com.onefilm.android.tv.mobileui.design.rememberMobileColors()
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                color = colors.card,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.mobile_filter_title),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.text,
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 430.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        groups.forEach { group ->
                            item(key = "group:${group.key}") {
                                Text(
                                    text = group.name.ifBlank { group.key },
                                    fontSize = 12.5.sp,
                                    color = colors.text3,
                                )
                            }
                            item(key = "options:${group.key}") {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(group.options, key = { it.value }) { option ->
                                        val checked = draft[group.key] == option.value
                                        com.onefilm.android.tv.mobileui.design.MobileTag(
                                            text = option.name.ifBlank { option.value },
                                            selected = checked,
                                            onClick = {
                                                draft = if (checked) draft - group.key
                                                else draft + (group.key to option.value)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        com.onefilm.android.tv.mobileui.design.MobileButton(
                            text = stringResource(R.string.mobile_filter_reset),
                            modifier = Modifier.weight(1f),
                            style = com.onefilm.android.tv.mobileui.design.MobileButtonStyle.Secondary,
                            onClick = { draft = emptyMap() },
                        )
                        com.onefilm.android.tv.mobileui.design.MobileButton(
                            text = stringResource(R.string.mobile_filter_done),
                            modifier = Modifier.weight(1f),
                            style = com.onefilm.android.tv.mobileui.design.MobileButtonStyle.Primary,
                            onClick = { onApply(draft) },
                        )
                    }
                }
            }
        }
    }
}
