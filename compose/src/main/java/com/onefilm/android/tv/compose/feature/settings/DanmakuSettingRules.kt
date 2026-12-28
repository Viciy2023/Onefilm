package com.onefilm.android.tv.compose.feature.settings

/** 弹幕设置类型与弹幕地址列表分隔纯逻辑（供设置页 type 分支路由与 JVM 单测复用）。 */
object DanmakuSettingRules {
    const val TYPE_DANMAKU = 3
    private val URL_SPLIT = Regex("[\\n\\r;；]+")

    @JvmStatic
    fun isDanmakuType(type: Int): Boolean = type == TYPE_DANMAKU

    /** 多弹幕地址按换行/分号分隔：不拆 URL 内部的 `,` 或 `&` 查询参数。 */
    @JvmStatic
    fun splitDanmakuUrls(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(URL_SPLIT).map { it.trim() }.filter { it.isNotEmpty() }
    }

    /** 弹幕探活/保存入口只接受 http(s) 地址。 */
    @JvmStatic
    fun isValidDanmakuHttpUrl(url: String?): Boolean {
        val u = url?.trim().orEmpty()
        return u.startsWith("http://", ignoreCase = true) || u.startsWith("https://", ignoreCase = true)
    }
}
