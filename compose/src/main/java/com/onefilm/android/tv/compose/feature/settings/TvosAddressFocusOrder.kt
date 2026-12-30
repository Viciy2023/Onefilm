package com.onefilm.android.tv.compose.feature.settings

/**
 * 地址编辑页右栏显式焦点链顺序（纯逻辑，供 UI 绑定 up/down 与单测复用）。
 *
 * 垂直主链顺序：线路行（由 UI 拼接）→ 名称 → 地址 → [密钥] → [清除密钥] → [模型] → 保存（底部主按钮）。
 * 底部按钮行横向顺序：返回 ↔ 保存 ↔ 取消。
 */
object TvosAddressFocusOrder {
    fun verticalFields(showKey: Boolean, showClearKey: Boolean, showModel: Boolean): List<String> {
        val list = mutableListOf("name", "url")
        if (showKey) {
            list.add("key")
            if (showClearKey) list.add("clearKey")
        }
        if (showModel) list.add("model")
        list.add("save")
        return list
    }

    fun lastInputBeforeBottom(showKey: Boolean, showClearKey: Boolean, showModel: Boolean): String =
        verticalFields(showKey, showClearKey, showModel).dropLast(1).lastOrNull() ?: "url"
}
