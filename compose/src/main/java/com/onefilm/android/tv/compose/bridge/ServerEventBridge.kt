package com.onefilm.android.tv.compose.bridge

import kotlinx.coroutines.flow.MutableSharedFlow

data class PushedSetting(
    val text: String,
    val name: String,
    /** 推送目标（如 PC 片源页的 vod / live）；空串表示按现有设置页当前接口处理。 */
    val target: String = "",
)

/** 旧版网页推送事件到 Compose 设置弹窗的桥接。 */
object ServerEventBridge {
    private val _settings = MutableSharedFlow<PushedSetting>(extraBufferCapacity = 4)
    val settings = _settings

    // 手机网页「远程搜索」推送的关键词；搜索页订阅后直接发起搜索。
    private val _search = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val search = _search

    fun pushSetting(text: String, name: String, target: String = "") {
        _settings.tryEmit(PushedSetting(text, name, target))
    }

    fun pushSearch(keyword: String) {
        _search.tryEmit(keyword)
    }
}
