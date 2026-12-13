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
    // 手机网页「远程搜索」推送：收到关键词后按本地搜索同一路径处理。
    LaunchedEffect(Unit) {
        ServerEventBridge.search.collect { pushed ->
            val keyword = pushed.trim()
            if (keyword.isNotEmpty()) {
                metaDataSource.record(keyword)
                history = metaDataSource.history()
                viewModel.search(keyword)
            }
        }
    }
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
    // 从搜索页搜索进入结果页时，返回先回搜索页；外部带 q 进入的结果页返回上一页。
    BackHandler(enabled = initialQuery.isNullOrBlank() && state !is SearchUiState.Idle) {
        SearchSession.cancel()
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
