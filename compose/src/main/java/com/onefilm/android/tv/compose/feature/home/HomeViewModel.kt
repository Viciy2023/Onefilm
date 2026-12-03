package com.onefilm.android.tv.compose.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.onefilm.android.tv.compose.bridge.HomeDataSource
import com.onefilm.android.tv.compose.bridge.HomeFeedCache
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class HomeViewModel(
    private val dataSource: HomeDataSource,
) : ViewModel() {

    private val _state = MutableStateFlow<HomeUiState>(
        HomeFeedCache.feed?.let { HomeUiState.Content(it) } ?: HomeUiState.Loading,
    )
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init {
        // 磁盘快照放到 IO 线程读取：读到就垫首帧，读不到再等网络
        viewModelScope.launch {
            val cached = runCatching { dataSource.cachedFeed() }.getOrNull() ?: return@launch
            if (_state.value is HomeUiState.Loading) _state.value = HomeUiState.Content(cached)
        }
    }

    fun retry() {
        viewModelScope.launch {
            if (_state.value !is HomeUiState.Content) _state.value = HomeUiState.Loading
            val result = runCatching { dataSource.load() }
            val feed = result.getOrNull()
            if (feed == null) {
                // 已有快照/内容时不要退回错误页，避免离线时把卡片清空
                if (_state.value !is HomeUiState.Content) _state.value = HomeUiState.Error()
                return@launch
            }
            val next = if (feed.hero.isEmpty() && feed.sections.isEmpty() && feed.categories.isEmpty()) {
                // 配置中心这类站点只返回分类、不返回影片，不能判成空首页
                HomeUiState.Empty
            } else {
                HomeUiState.Content(feed)
            }
            // 内容没变就不重组，避免刷新回来时闪烁/焦点抖动
            val current = _state.value
            if (current is HomeUiState.Content && next is HomeUiState.Content && current.feed == next.feed) {
                return@launch
            }
            _state.value = next
        }
    }
}
