package com.onefilm.android.tv.composebridge

import com.onefilm.android.tv.api.SiteApi
import com.onefilm.android.tv.compose.bridge.PlayOption
import com.onefilm.android.tv.compose.bridge.NetdiskPlaybackSupport
import com.onefilm.android.tv.compose.bridge.PlaybackResolver
import com.onefilm.android.tv.compose.bridge.ResolvedPlayback
import com.onefilm.android.tv.utils.Sniffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AppPlaybackResolver : PlaybackResolver {
    override suspend fun resolve(key: String, flag: String, episodeUrl: String): ResolvedPlayback? =
        withContext(Dispatchers.IO) {
            if (key == "_netdisk") {
                // 网盘队列元素存原始 entry.path，每次起播/切集/预载实时解析新鲜直链与 headers
                val fresh = NetdiskPlaybackSupport.resolveFresh(episodeUrl)
                return@withContext fresh?.let { ResolvedPlayback(url = it.url, headers = it.headers, needParse = false) }
            }
            if ((key == "local_media" || key == "push_agent") &&
                (episodeUrl.startsWith("content://") || episodeUrl.startsWith("file://"))
            ) {
                // 本地媒体 content:// / file:// 直链直接交 Exo，不走站点 playerContent 也不走网页解析
                return@withContext ResolvedPlayback(url = episodeUrl, headers = emptyMap(), needParse = false)
            }
            runCatching {
                var result = SiteApi.playerContent(key, flag, episodeUrl)
                // 站点要求网页登录授权：拉起 AppWebLogin（手机走 MobileWebLoginActivity）等用户登录后重试一次
                val web = result.takeWeb() ?: result.web?.takeIf { it.isValid }
                if (web != null || result.hasWeb()) {
                    val loginTarget = web ?: result.getWeb()
                    val loggedIn = loginTarget != null && AppWebLogin.login(loginTarget)
                    if (!loggedIn) {
                        withContext(Dispatchers.Main) {
                            android.widget.Toast.makeText(
                                com.onefilm.android.tv.App.get(),
                                "网页登录未完成或已取消，无法继续播放",
                                android.widget.Toast.LENGTH_SHORT,
                            ).show()
                        }
                        return@runCatching null
                    }
                    result = SiteApi.playerContent(key, flag, episodeUrl)
                    val retryWeb = result.takeWeb()
                    if (retryWeb != null) {
                        val again = AppWebLogin.login(retryWeb)
                        if (!again) return@runCatching null
                        result = SiteApi.playerContent(key, flag, episodeUrl)
                    }
                }
                // 提取后的原始媒体/网页地址（不含 playUrl 解析路由前缀；realUrl 会把 playUrl 拼在前面导致解析目标串味）
                val mediaUrl = runCatching { result.url?.v() }.getOrNull().orEmpty()
                    .ifBlank { result.realUrl.orEmpty() }
                if (mediaUrl.isBlank() || mediaUrl.equals("null", ignoreCase = true)) return@runCatching null
                val drm = result.drm
                // 只按 spider/站点明确返回的 parse/jx（needParse()）决定二次解析；严禁叠加 isUseParse()：
                // 全局 flags 含「哔哩哔哩」等名称，isUseParse() 会把 spider 已解析出的直链误判送网页解析器拼出 HTML 页导致 Source error。
                val needParseFlag = result.needParse() || (key == SiteApi.PUSH && isWebPage(mediaUrl))
                ResolvedPlayback(
                    url = mediaUrl,
                    headers = result.header,
                    // 站点标记了 parse/jx、flag 命中配置需要解析(useParse)，或者推送来的不是直链视频，都需要再过解析引擎
                    needParse = needParseFlag,
                    options = optionsOf(result),
                    parseRoute = result.playUrl.orEmpty(),
                    format = result.format.orEmpty(),
                    drmType = drm?.type.orEmpty(),
                    drmKey = drm?.key.orEmpty(),
                    drmHeaders = drm?.header ?: emptyMap(),
                    drmForceKey = drm?.isForceKey ?: false,
                    subs = result.subs.orEmpty().map {
                        com.onefilm.android.tv.compose.bridge.ResolvedSubtitleItem(
                            name = it.name.orEmpty(),
                            url = it.url.orEmpty(),
                            lang = it.lang.orEmpty(),
                            format = it.format.orEmpty(),
                        )
                    },
                )
            }.onFailure {
                android.util.Log.e("PlaybackResolver", "resolve failed", it)
            }.getOrNull()
        }

    /** 站点的多地址（清晰度/备用源）原样带出，供播放器切换。 */
    private fun optionsOf(result: com.onefilm.android.tv.bean.Result): List<PlayOption> {
        val values = runCatching { result.url.values }.getOrDefault(emptyList())
        val list = values.mapNotNull { value ->
            val v = value.v.orEmpty()
            if (v.isBlank()) null else PlayOption(value.n.orEmpty(), v)
        }
        return list
    }

    /** 推送来的 http(s) 地址不是直链视频时，按网页地址走解析引擎（.ts/.mov 等常见直链后缀不误判网页）。 */
    private fun isWebPage(url: String): Boolean {
        val lower = url.lowercase(java.util.Locale.US)
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
        if (DIRECT_MEDIA_EXTS.any { ext -> lower.substringBefore('?').substringBefore('#').endsWith(ext) }) return false
        return runCatching { !Sniffer.isVideoFormat(url) }.getOrDefault(true)
    }

    private val DIRECT_MEDIA_EXTS = listOf(
        ".ts", ".m2ts", ".mov", ".avi", ".mpg", ".mpeg", ".m4v", ".wmv", ".webm", ".vob", ".ogv",
        ".aac", ".m4b", ".ogg", ".opus", ".wav", ".wma",
    )
}
