package com.onefilm.android.tv.compose.feature.category

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.onefilm.android.tv.compose.bridge.CategoryDataSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class CategoryViewModel(
    private val key: String,
    private val tid: String,
    private val dataSource: CategoryDataSource,
) : ViewModel() {

    private val _state = MutableStateFlow<CategoryUiState>(
        CategoryCache.getState(key, tid) ?: CategoryUiState.Loading,
    )
    val state: StateFlow<CategoryUiState> = _state.asStateFlow()

    private val selected = linkedMapOf<String, String>()
    private val _selectedFilters = MutableStateFlow<Map<String, String>>(emptyMap())
    val selectedFilters: StateFlow<Map<String, String>> = _selectedFilters.asStateFlow()

    private var page = 1
    private var loading = false
    private var requestSeq = 0L
    private var loadJob: Job? = null

    fun retry() = load(reset = true)

    /** 进入页面时调用：已有缓存内容就直接用，不重新请求，避免闪 Loading。 */
    fun ensureLoaded() {
        if (_state.value is CategoryUiState.Content || loading) return
        load(reset = true)
    }

    fun toggleFilter(filterKey: String, value: String, selectedNow: Boolean) {
        if (selectedNow) selected[filterKey] = value else selected.remove(filterKey)
        _selectedFilters.value = selected.toMap()
        // 新筛选始终触发最新一次请求，不再被 loading 一刀切吞掉（旧协程取消+代次丢弃晚到结果）
        load(reset = true, keepContent = true)
    }

    fun loadMore() {
        val current = _state.value
        if (loading || current !is CategoryUiState.Content || current.endReached || current.loadingMore) return
        load(reset = false)
    }

    /** 一键重置全部筛选并只触发一次首页请求（避免逐个 toggleFilter 连发请求）。 */
    fun resetFilters() {
        if (selected.isEmpty()) return
        selected.clear()
        _selectedFilters.value = emptyMap()
        load(reset = true)
    }

    private fun load(reset: Boolean, keepContent: Boolean = false) {
        if (loadJob?.isActive == true && !reset) return
        loadJob?.cancel()
        val token = ++requestSeq
        val targetPage = if (reset) 1 else page + 1
        loading = true
        loadJob = viewModelScope.launch {
            try {
                if (reset && !keepContent && token == requestSeq) {
                    _state.value = CategoryUiState.Loading
                } else if (!reset && token == requestSeq) {
                    val cur = _state.value
                    if (cur is CategoryUiState.Content) {
                        _state.value = cur.copy(loadingMore = true, loadMoreError = false)
                    }
                }
                val pageData = dataSource.load(key, tid, targetPage, selected.toMap())
                // 旧慢响应：代次不符直接丢弃，不覆盖新筛选结果也不推进页码
                if (token != requestSeq) return@launch
                page = targetPage
                val previous = (_state.value as? CategoryUiState.Content)?.page
                // 部分接口忽略 page 参数、每页都返回同样内容：必须去重并终止，否则无限重复
                val fresh = if (reset || previous == null) {
                    pageData.items
                } else {
                    val existing = previous.items.mapTo(HashSet()) { it.key + ":" + it.id }
                    pageData.items.filter { (it.key + ":" + it.id) !in existing }
                }
                val merged = if (reset || previous == null) {
                    pageData
                } else {
                    pageData.copy(items = previous.items + fresh)
                }
                val content = CategoryUiState.Content(
                    page = merged,
                    loadingMore = false,
                    endReached = !pageData.hasMore || pageData.items.isEmpty() || (!reset && previous != null && fresh.isEmpty()),
                    loadMoreError = false,
                )
                _state.value = content
                // 筛选后的结果不写缓存：离开该分类再回来时应回到无筛选页面。
                if (selected.isEmpty()) {
                    CategoryCache.putState(key, tid, content)
                }
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                // 加载更多失败保留已加载内容并置 loadMoreError 供底部可聚焦重试，仅首页/筛选加载失败显示整页错误
                if (token == requestSeq) {
                    val cur = _state.value
                    if (!reset && cur is CategoryUiState.Content) {
                        _state.value = cur.copy(loadingMore = false, loadMoreError = true)
                    } else {
                        _state.value = CategoryUiState.Error()
                    }
                }
            } finally {
                if (token == requestSeq) loading = false
            }
        }
    }
}
