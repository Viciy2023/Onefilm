package com.onefilm.android.tv.mobileui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onefilm.android.tv.compose.bridge.CategoryDataSource
import com.onefilm.android.tv.compose.bridge.CategoryFilterGroup
import com.onefilm.android.tv.compose.bridge.CategoryPage
import com.onefilm.android.tv.compose.bridge.HomeCategory
import com.onefilm.android.tv.compose.bridge.MediaCard
import com.onefilm.android.tv.mobileui.component.MobileHorizontalGrid
import com.onefilm.android.tv.R

private sealed interface MobileCategoryState {
    data object Loading : MobileCategoryState
    data object Error : MobileCategoryState
    data class Content(val page: CategoryPage) : MobileCategoryState
}

/** 分类页最少行数；屏幕更高（平板）时按可用高度自动增加行数。 */
private const val MIN_ROWS = 4

/** 目标行高，用来换算行数：手机约 4 行，平板会自动变多。 */
private val TARGET_ROW_HEIGHT = 190.dp

@Composable
fun MobileCategoryScreen(
    category: HomeCategory,
    dataSource: CategoryDataSource,
    onBack: () -> Unit,
    onCardClick: (MediaCard) -> Unit,
) {
    var state by remember(category.key, category.id) {
        mutableStateOf<MobileCategoryState>(MobileCategoryState.Loading)
    }
    var retry by remember { mutableIntStateOf(0) }
    var selectedFilters by remember(category.key, category.id) {
        mutableStateOf<Map<String, String>>(emptyMap())
    }
    var filterGroups by remember(category.key, category.id) {
        mutableStateOf<List<CategoryFilterGroup>>(emptyList())
    }
    var showFilters by remember(category.key, category.id) { mutableStateOf(false) }
    LaunchedEffect(category.key, category.id, retry, selectedFilters) {
        state = MobileCategoryState.Loading
        state = runCatching {
            dataSource.load(
                key = category.key,
                tid = category.id,
                selected = selectedFilters,
            )
        }.fold(
            onSuccess = {
                filterGroups = it.filters
                MobileCategoryState.Content(it)
            },
            onFailure = { MobileCategoryState.Error },
        )
    }
    val availableFilters = filterGroups

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) { Text(stringResource(R.string.mobile_back)) }
            Text(
                text = category.name.ifBlank { stringResource(R.string.mobile_category) },
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.weight(1f))
            if (availableFilters.isNotEmpty()) {
                TextButton(onClick = { showFilters = true }) { Text(stringResource(R.string.mobile_filter)) }
            }
        }
        when (val current = state) {
            MobileCategoryState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            MobileCategoryState.Error -> Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.mobile_category_load_failed), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = { retry++ }, modifier = Modifier.padding(top = 12.dp)) {
                    Text(stringResource(R.string.mobile_retry))
                }
            }
            is MobileCategoryState.Content -> {
                if (com.onefilm.android.tv.compose.design.PosterStyleController.horizontal) {
                    // 横版海报：一行两列，行数随可用高度滚动。
                    com.onefilm.android.tv.mobileui.component.MobileLandscapeGrid(
                        items = current.page.items,
                        onCardClick = onCardClick,
                    )
                } else BoxWithConstraints(Modifier.fillMaxSize()) {
                    // 统一的左右滑动网格：4 行起步（平板按高度自动加行），左右连续滑动，不分页。
                    val rowGap = 8.dp
                    val colGap = 8.dp
                    val rows = ((maxHeight - 16.dp) / TARGET_ROW_HEIGHT).toInt().coerceAtLeast(MIN_ROWS)
                    val rowHeight = ((maxHeight - rowGap * (rows - 1) - 16.dp) / rows)
                        .coerceAtLeast(96.dp)
                    val cardWidth = (rowHeight * 2f / 3f).coerceAtLeast(72.dp)
                    MobileHorizontalGrid(
                        items = current.page.items,
                        rows = rows,
                        rowHeight = rowHeight,
                        cardWidth = cardWidth,
                        rowGap = rowGap,
                        colGap = colGap,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        onCardClick = onCardClick,
                    )
                }
            }
        }
    }

    if (showFilters && availableFilters.isNotEmpty()) {
        MobileCategoryFilterDialog(
            groups = availableFilters,
            selected = selectedFilters,
            onSelect = { selectedFilters = it },
            onDismiss = { showFilters = false },
        )
    }
}

@Composable
private fun MobileCategoryFilterDialog(
    groups: List<CategoryFilterGroup>,
    selected: Map<String, String>,
    onSelect: (Map<String, String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = com.onefilm.android.tv.mobileui.design.rememberMobileColors()
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        androidx.compose.foundation.layout.Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.42f))
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            androidx.compose.material3.Surface(
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                color = colors.card,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    androidx.compose.foundation.layout.Box(
                        Modifier
                            .width(38.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(colors.line2)
                            .align(Alignment.CenterHorizontally),
                    )
                    Spacer(Modifier.height(12.dp))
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
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    item(key = "options:${group.key}") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(group.options, key = { it.value }) { option ->
                                val checked = selected[group.key] == option.value
                                // 统一胶囊：选中=深色填充 + 白字（与首页分类、继续观看同一套）
                                com.onefilm.android.tv.mobileui.design.MobileTag(
                                    text = option.name.ifBlank { option.value },
                                    selected = checked,
                                    onClick = {
                                        onSelect(
                                            if (checked) selected - group.key
                                            else selected + (group.key to option.value),
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        com.onefilm.android.tv.mobileui.design.MobileButton(
                            text = stringResource(R.string.mobile_filter_reset),
                            modifier = Modifier.weight(1f),
                            style = com.onefilm.android.tv.mobileui.design.MobileButtonStyle.Secondary,
                            onClick = { onSelect(emptyMap()) },
                        )
                        com.onefilm.android.tv.mobileui.design.MobileButton(
                            text = stringResource(R.string.mobile_filter_done),
                            modifier = Modifier.weight(1f),
                            style = com.onefilm.android.tv.mobileui.design.MobileButtonStyle.Primary,
                            onClick = onDismiss,
                        )
                    }
                }
            }
        }
    }
}
