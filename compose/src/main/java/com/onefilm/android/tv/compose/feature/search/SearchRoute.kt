package com.onefilm.android.tv.compose.feature.search

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.onefilm.android.tv.compose.bridge.MediaCard
import com.onefilm.android.tv.compose.bridge.SearchDataSource
import com.onefilm.android.tv.compose.bridge.SearchMetaDataSource
import com.onefilm.android.tv.compose.bridge.SearchRank
import com.onefilm.android.tv.compose.bridge.ServerEventBridge
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SearchRoute(
    focusToken: Int = 0,
    dataSource: SearchDataSource,
    metaDataSource: SearchMetaDataSource,
    onCardClick: (MediaCard) -> Unit,
    initialQuery: String? = null,
    onResultVisibilityChange: (Boolean) -> Unit = {},
) {
    val viewModel: SearchViewModel = viewModel(
        factory = viewModelFactory { initializer { SearchViewModel(dataSource) } },
    )
    val state by viewModel.state.collectAsState()
    var suggestions by remember { mutableStateOf(emptyList<String>()) }
    var hot by remember { mutableStateOf(metaDataSource.hot()) }
    var history by remember { mutableStateOf(metaDataSource.history()) }
    var rankings by remember { mutableStateOf<List<SearchRank>>(emptyList()) }
    var suggestJob by remember { mutableStateOf<Job?>(null) }
    LaunchedEffect(Unit) {
        hot = metaDataSource.refreshHot()
        rankings = metaDataSource.refreshRankings()
    }
    // 远程搜索统一由各主壳（TV/Mobile）消费 ServerEventBridge.pendingSearchQuery 后导航到搜索页带词搜索，
    // 不再仅在停留在 SearchRoute 时才能收到（原 replay=0 SharedFlow 离开本页即丢词）。
    LaunchedEffect(initialQuery) {
        val keyword = initialQuery?.trim().orEmpty()
        if (keyword.isNotEmpty() && !viewModel.hasSession(keyword)) {
            metaDataSource.record(keyword)
            viewModel.search(keyword)
        }
    }
    LaunchedEffect(state) {
        onResultVisibilityChange(state !is SearchUiState.Idle)
    }
    val scope = rememberCoroutineScope()
    // 搜索结果态按返回先回搜索输入界面（含外部带 q 进入的结果页）；Idle 搜索框态放行给外层回主页。
    com.onefilm.android.tv.compose.host.RegisterBackIntercept(enabled = true) {
        if (state !is SearchUiState.Idle) {
            SearchSession.cancel()
            true
        } else {
            false
        }
    }
    SearchScreen(
        state = state,
        onSearch = { keyword ->
            metaDataSource.record(keyword)
            history = metaDataSource.history()
            viewModel.search(keyword)
        },
        onRetry = viewModel::retry,
        onCardClick = onCardClick,
        history = history,
        hot = hot,
        rankings = rankings,
        suggestions = suggestions,
        initialQuery = initialQuery,
        focusToken = focusToken,
        onQueryChange = { q ->
            suggestJob?.cancel()
            if (q.isBlank()) {
                suggestions = emptyList()
            } else {
                suggestJob = scope.launch {
                    delay(250)
                    suggestions = metaDataSource.suggest(q)
                }
            }
        },
        onClearHistory = {
            metaDataSource.clearHistory()
            history = emptyList()
        },
    )
}
