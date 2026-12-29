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
    // 搜索结果页按一次返回直接回首页：不在此消费返回键（原拦截只把 state 置回 Idle，而带 initialQuery 时非落地态会把 Idle 画成加载占位，要按两次才回首页）。
    // 离开搜索路由到 HOME 时由 ComposeMainActivity 的 LaunchedEffect(route) 统一调用 SearchSession.cancel() 清理会话。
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
