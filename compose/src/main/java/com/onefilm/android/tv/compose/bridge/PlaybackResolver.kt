package com.onefilm.android.tv.compose.bridge

/** 同一集可选的播放地址（清晰度 / 备用地址）。name 为空表示默认。 */
data class PlayOption(val name: String, val url: String)

/** 外挂字幕透传项（纯数据字段，跨端 bridge 通用）。 */
data class ResolvedSubtitleItem(
    val name: String = "",
    val url: String = "",
    val lang: String = "",
    val format: String = "",
)

/** 播放时随地址一起透传给内核的 DRM / 格式 / 外挂字幕参数。 */
data class ResolvedPlaybackExtras(
    val format: String = "",
    val drmType: String = "",
    val drmKey: String = "",
    val drmHeaders: Map<String, String> = emptyMap(),
    val drmForceKey: Boolean = false,
    val subs: List<ResolvedSubtitleItem> = emptyList(),
)

/** 解析后的播放地址：直链 + 站点请求头；needParse 表示还要再经过解析引擎。 */
data class ResolvedPlayback(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val needParse: Boolean = false,
    /** 站点返回的多地址列表；只有一个时也保留，便于播放器显示名称。 */
    val options: List<PlayOption> = emptyList(),
    /** spider/site 指定的解析路由前缀（如 json: / parse: 开头），空串表示走默认解析。 */
    val parseRoute: String = "",
    val format: String = "",
    val drmType: String = "",
    val drmKey: String = "",
    val drmHeaders: Map<String, String> = emptyMap(),
    val drmForceKey: Boolean = false,
    val subs: List<ResolvedSubtitleItem> = emptyList(),
) {
    fun toPlayExtras(): ResolvedPlaybackExtras = ResolvedPlaybackExtras(
        format = format,
        drmType = drmType,
        drmKey = drmKey,
        drmHeaders = drmHeaders,
        drmForceKey = drmForceKey,
        subs = subs,
    )
}

/** 把选集地址解析为真实地址（走旧 SiteApi.playerContent）。 */
interface PlaybackResolver {
    suspend fun resolve(key: String, flag: String, episodeUrl: String): ResolvedPlayback?
}
