package com.onefilm.android.tv.composebridge

import com.github.catvod.net.OkHttp
import com.onefilm.android.tv.api.DanmakuApi
import com.onefilm.android.tv.bean.Danmaku
import com.onefilm.android.tv.compose.bridge.DanmakuDataSource
import com.onefilm.android.tv.compose.bridge.DanmakuDisplayConfig
import com.onefilm.android.tv.compose.bridge.DanmakuSource
import com.onefilm.android.tv.player.danmaku.DanmakuResolver
import com.onefilm.android.tv.setting.DanmakuSetting
import androidx.media3.ui.danmaku.DanmakuConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

class AppDanmakuDataSource : DanmakuDataSource {

    companion object {
        /** 服务端冷抓取实测 6~72 秒，不能用默认 30 秒客户端。 */
        const val LOAD_TIMEOUT_MS = 45_000L

        /** 弹幕 XML 响应体最大读取字节数（8MB），防止超大 XML 一次性 body.string() 读爆内存。 */
        internal const val MAX_BODY_BYTES = 8 * 1024 * 1024

        /** 流式限长读取：最多读 maxBytes 字节后停止，按指定字符集解码（超出部分直接截断，后续不完整标签由解析器忽略）。 */
        internal fun readBodyLimited(
            input: java.io.InputStream,
            maxBytes: Int = MAX_BODY_BYTES,
            charset: java.nio.charset.Charset = Charsets.UTF_8,
        ): String {
            if (maxBytes <= 0) return ""
            val out = java.io.ByteArrayOutputStream(minOf(maxBytes, 64 * 1024))
            val buffer = ByteArray(minOf(8192, maxBytes))
            var total = 0
            while (total < maxBytes) {
                val count = input.read(buffer, 0, minOf(buffer.size, maxBytes - total))
                if (count < 0) break
                if (count == 0) continue
                out.write(buffer, 0, count)
                total += count
            }
            return String(out.toByteArray(), charset)
        }
    }

    override suspend fun search(name: String, episode: String): List<DanmakuSource> =
        suspendCancellableCoroutine { continuation ->
            DanmakuApi.search(
                name,
                episode,
                { items: List<Danmaku> ->
                    if (continuation.isActive) {
                        continuation.resume(items.map { DanmakuSource(it.name, it.url) })
                    }
                },
                {
                    if (continuation.isActive) continuation.resume(emptyList())
                },
            )
        }

    override suspend fun load(url: String): String? = withContext(Dispatchers.IO) {
        try {
            OkHttp.newCall(OkHttp.client(LOAD_TIMEOUT_MS), url).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                response.body?.let { body ->
                    readBodyLimited(body.byteStream(), MAX_BODY_BYTES).takeIf { it.isNotBlank() }
                }
            }
        } catch (t: Throwable) {
            android.util.Log.w("AppDanmaku", "load failed: $url", t)
            null
        }
    }

    override fun displayConfig(): DanmakuDisplayConfig = DanmakuDisplayConfig(
        show = DanmakuSetting.isShow(),
        scale = DanmakuSetting.getTextScale(),
        transparency = DanmakuSetting.getTransparency(),
        durationMs = DanmakuSetting.getDurationMs(),
        lines = DanmakuSetting.getMaxScrollLines(),
        blockWords = com.onefilm.android.tv.compose.feature.player.PlaybackLogicRules.parseBlockWords(
            com.github.catvod.utils.Prefers.getString("compose_danmaku_block_words") ?: "",
        ),
        load = DanmakuSetting.isLoad(),
        auto = DanmakuSetting.isAuto(),
        apiConfigured = DanmakuSetting.getEffectiveApiUrl()?.isNotBlank() == true,
    )

    override fun engineConfig(): DanmakuConfig = DanmakuSetting.getConfig()

    override fun cancel() {
        DanmakuApi.cancel()
    }

    override fun invalidateCache() {
        DanmakuResolver.resetCache()
    }
}
