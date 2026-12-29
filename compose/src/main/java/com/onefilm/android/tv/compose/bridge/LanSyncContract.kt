package com.onefilm.android.tv.compose.bridge

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName

/** 跨端收藏同步项：bizKey 固定为 "key\nid"（不含本机 Room cid），deleted=true 为删除墓碑防复活。 */
data class SyncFavItem(
    @SerializedName("bizKey") val bizKey: String = "",
    @SerializedName("key") val key: String = "",
    @SerializedName("id") val id: String = "",
    @SerializedName("title") val title: String = "",
    @SerializedName("poster") val poster: String? = "",
    @SerializedName("updatedAt") val updatedAt: Long = 0L,
    @SerializedName("deleted") val deleted: Boolean = false,
)

data class SyncHistItem(
    @SerializedName("bizKey") val bizKey: String = "",
    @SerializedName("key") val key: String = "",
    @SerializedName("id") val id: String = "",
    @SerializedName("title") val title: String = "",
    @SerializedName("poster") val poster: String? = "",
    @SerializedName("flag") val flag: String = "",
    @SerializedName("episodeName") val episodeName: String = "",
    @SerializedName("episodeUrl") val episodeUrl: String = "",
    @SerializedName("positionMs") val positionMs: Long = 0L,
    @SerializedName("durationMs") val durationMs: Long = 0L,
    @SerializedName("updatedAt") val updatedAt: Long = 0L,
    @SerializedName("deleted") val deleted: Boolean = false,
)

data class SyncSnapshot(
    @SerializedName("version") val version: Int = 1,
    @SerializedName("favorites") val favorites: List<SyncFavItem> = emptyList(),
    @SerializedName("history") val history: List<SyncHistItem> = emptyList(),
)

data class SyncEnvelopeRequest(
    @SerializedName("token") val token: String = "",
    @SerializedName("deviceName") val deviceName: String = "",
    @SerializedName("snapshot") val snapshot: SyncSnapshot = SyncSnapshot(),
)

/**
 * 纯合并规则（无 Android 依赖，可直接 JVM 单测）：
 * 相同 bizKey 比较 updatedAt（大者胜，相等时墓碑优先防删除复活）；不同 bizKey 取并集。
 * 结果列表含墓碑项，便于原样回传给对端传播删除；本地落库时自行过滤 deleted=false。
 */
object LanSyncMerger {

    @JvmStatic
    fun bizKey(key: String, id: String): String = "$key\n$id"

    @JvmStatic
    fun mergeFavorites(local: List<SyncFavItem>, remote: List<SyncFavItem>): List<SyncFavItem> {
        val map = LinkedHashMap<String, SyncFavItem>()
        for (item in local) {
            val k = item.bizKey.ifBlank { bizKey(item.key, item.id) }
            map[k] = item.copy(bizKey = k)
        }
        for (item in remote) {
            val k = item.bizKey.ifBlank { bizKey(item.key, item.id) }
            val cur = map[k]
            val norm = item.copy(bizKey = k)
            if (cur == null || norm.updatedAt > cur.updatedAt || (norm.updatedAt == cur.updatedAt && norm.deleted && !cur.deleted)) {
                map[k] = norm
            }
        }
        return map.values.toList()
    }

    @JvmStatic
    fun mergeHistory(local: List<SyncHistItem>, remote: List<SyncHistItem>): List<SyncHistItem> {
        val map = LinkedHashMap<String, SyncHistItem>()
        for (item in local) {
            val k = item.bizKey.ifBlank { bizKey(item.key, item.id) }
            map[k] = item.copy(bizKey = k)
        }
        for (item in remote) {
            val k = item.bizKey.ifBlank { bizKey(item.key, item.id) }
            val cur = map[k]
            val norm = item.copy(bizKey = k)
            if (cur == null || norm.updatedAt > cur.updatedAt || (norm.updatedAt == cur.updatedAt && norm.deleted && !cur.deleted)) {
                map[k] = norm
            }
        }
        return map.values.toList()
    }
}

/** 常用非敏感配置迁移包（绝不包含 Cookie / 密码 / Token 等密钥字段）。 */
data class ConfigBundleLine(
    @SerializedName("name") val name: String = "",
    @SerializedName("url") val url: String = "",
)

data class ConfigBundleV1(
    @SerializedName("version") val version: Int = 1,
    @SerializedName("vodLines") val vodLines: List<ConfigBundleLine> = emptyList(),
    @SerializedName("liveLines") val liveLines: List<ConfigBundleLine> = emptyList(),
    @SerializedName("danmakuApi") val danmakuApi: String = "",
    @SerializedName("epgUrl") val epgUrl: String = "",
)

object ConfigBundleRules {
    private val gson = Gson()
    private val SECRET_QUERY_KEYS = setOf(
        "token", "key", "apikey", "api_key", "sign", "auth", "authorization", "password", "passwd",
        "secret", "access_token", "cookie", "tokenid", "access_key", "private_key",
    )

    /** 导出配置迁移包时整对移除敏感 query 参数并剥离 userInfo 密码（保留其余参数编码不变）。 */
    @JvmStatic
    fun stripSensitiveQueryParams(url: String): String {
        var raw = url.trim()
        if (raw.isEmpty()) return ""
        // 去除 http://user:pass@host 中的 user:pass@
        raw = raw.replace(Regex("^(https?://)[^/@\\s]+@", RegexOption.IGNORE_CASE), "$1")
        val qIdx = raw.indexOf('?')
        if (qIdx < 0) return raw
        val base = raw.substring(0, qIdx)
        val fragIdx = raw.indexOf('#', qIdx)
        val query = if (fragIdx > qIdx) raw.substring(qIdx + 1, fragIdx) else raw.substring(qIdx + 1)
        val frag = if (fragIdx > qIdx) raw.substring(fragIdx) else ""
        val kept = query.split('&').filter { pair ->
            if (pair.isBlank()) false
            else {
                val eq = pair.indexOf('=')
                val k = (if (eq > 0) pair.substring(0, eq) else pair).lowercase(java.util.Locale.US)
                k !in SECRET_QUERY_KEYS
            }
        }
        return if (kept.isEmpty()) base + frag else base + "?" + kept.joinToString("&") + frag
    }

    @JvmStatic
    fun parse(json: String): ConfigBundleV1? = runCatching {
        gson.fromJson(json, ConfigBundleV1::class.java)
    }.getOrNull()?.takeIf { it.version == 1 }

    @JvmStatic
    fun domainOf(url: String): String = runCatching {
        val u = java.net.URI(url)
        (u.host ?: url).orEmpty()
    }.getOrDefault(url)

    @JvmStatic
    fun summaryLineDomains(bundle: ConfigBundleV1): List<String> {
        val out = ArrayList<String>()
        bundle.vodLines.forEach { out.add("点播 · ${it.name} (${domainOf(it.url)})") }
        bundle.liveLines.forEach { out.add("直播 · ${it.name} (${domainOf(it.url)})") }
        if (bundle.danmakuApi.isNotBlank()) out.add("弹幕接口 (${domainOf(bundle.danmakuApi)})")
        if (bundle.epgUrl.isNotBlank()) out.add("EPG (${domainOf(bundle.epgUrl)})")
        return out
    }

    @JvmStatic
    fun importResultSummary(requested: Int, succeeded: Int, failedUrls: List<String>): String {
        val failed = (requested - succeeded).coerceAtLeast(failedUrls.size)
        if (requested == 0) return "配置包内没有可导入的线路"
        return if (failed == 0 && failedUrls.isEmpty()) {
            "${requested} 条线路全部导入成功（已恢复当前使用线路）"
        } else {
            val sample = failedUrls.take(2).joinToString("、") { domainOf(it) }
            buildString {
                append("线路导入完成：共 ${requested} 条，成功 ${succeeded} 条，失败 ${failed} 条")
                if (sample.isNotEmpty()) append("（失败：$sample）")
            }
        }
    }
}

/** 诊断摘要 URL 脱敏：query 中的 token/key/sign 等敏感参数值一律替换为 ***。 */
object DiagSanitizer {
    private val SECRET_KEYS = setOf("token", "key", "apikey", "api_key", "sign", "auth", "authorization", "password", "passwd", "secret", "access_token", "cookie")

    @JvmStatic
    fun redactUrlQuerySecrets(url: String): String {
        val raw = url.trim()
        if (raw.isEmpty()) return ""
        val qIdx = raw.indexOf('?')
        if (qIdx < 0) return raw
        val base = raw.substring(0, qIdx)
        val fragIdx = raw.indexOf('#', qIdx)
        val query = if (fragIdx > qIdx) raw.substring(qIdx + 1, fragIdx) else raw.substring(qIdx + 1)
        val frag = if (fragIdx > qIdx) raw.substring(fragIdx) else ""
        val parts = query.split('&').map { pair ->
            val eq = pair.indexOf('=')
            if (eq <= 0) pair
            else {
                val k = pair.substring(0, eq)
                if (k.lowercase(java.util.Locale.US) in SECRET_KEYS) "$k=***" else pair
            }
        }
        return base + "?" + parts.joinToString("&") + frag
    }
}

