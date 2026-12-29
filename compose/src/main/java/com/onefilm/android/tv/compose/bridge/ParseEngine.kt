package com.onefilm.android.tv.compose.bridge

/** 解析引擎条目：name 用于展示，god=true 表示配置里的「神解析」（并行尝试全部引擎）。 */
data class ParseEntry(val name: String, val god: Boolean = false)

/** 解析结果：成功时给出可播放直链与请求头，失败时 url 为空。 */
data class ParseOutcome(val url: String, val headers: Map<String, String> = emptyMap()) {
    val isSuccess: Boolean get() = url.isNotBlank()

    companion object {
        val failure = ParseOutcome("")
    }
}

/**
 * 网页地址解析：把站点播放页交给旧的 ParseJob（解析接口 / 站点脚本 / WebView 嗅探），
 * 换回可直接播放的直链。Compose 播放器只依赖这个接口。
 */
interface ParseEngine {
    /** 设备是否有可用 WebView；没有时解析接口仍可能工作，但网页嗅探不可用。 */
    val available: Boolean

    /** 配置里的解析引擎（含「神解析」）。 */
    fun engines(): List<ParseEntry>

    /**
     * 解析网页地址。
     *
     * @param engine 引擎名称；为空表示使用配置里的默认解析。
     * @param headers 站点请求头（Referer/UA），解析接口需要时一并带上。
     * @param flag 线路名，神解析按线路筛选引擎时使用。
     * @param siteKey 站点 key，用于取站点的 click 脚本。
     */
    suspend fun parse(
        url: String,
        engine: String? = null,
        headers: Map<String, String> = emptyMap(),
        flag: String = "",
        siteKey: String = "",
    ): ParseOutcome

    /**
     * 带 spider playUrl 解析路由前缀的解析入口（默认委托普通 parse 保持 PC/旧实现兼容）。
     * routePrefix 支持原生 ParseJob 识别的 `json:<接口>` / `parse:<引擎名>` 等前缀。
     */
    suspend fun parseWithRoute(
        url: String,
        engine: String? = null,
        headers: Map<String, String> = emptyMap(),
        flag: String = "",
        siteKey: String = "",
        routePrefix: String = "",
    ): ParseOutcome = parse(url, engine, headers, flag, siteKey)
}
