package com.onefilm.android.tv.compose.bridge

import com.github.catvod.utils.Prefers
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.onefilm.android.tv.compose.bridge.SettingsDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/** 局域网跨端同步与配置迁移客户端（Android TV / Mobile / LITE 通用非 UI 业务层）。 */
object LanSyncClient {

    private val gson = Gson()
    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    fun localPairToken(): String {
        val cur = Prefers.getString("lan_sync_token", "").orEmpty().trim()
        if (cur.isNotEmpty()) return cur
        val gen = UUID.randomUUID().toString().replace("-", "")
        Prefers.put("lan_sync_token", gen)
        return gen
    }

    /** 规范化用户输入的对端地址（支持只填 IP、IP:端口 或完整 http:// 地址）。 */
    private fun normalizeBase(raw: String): String {
        var s = raw.trim()
        if (s.isEmpty()) return s
        if (!s.startsWith("http://", true) && !s.startsWith("https://", true)) s = "http://$s"
        while (s.endsWith('/')) s = s.dropLast(1)
        // 去掉末尾常见页面或接口路径，只保留 scheme://host:port 基地址
        return runCatching {
            val u = java.net.URI(s)
            val port = if (u.port > 0) u.port else 9978
            "${u.scheme}://${u.host}:$port"
        }.getOrDefault(s)
    }

    suspend fun fetchConfigBundle(rawAddress: String): Pair<ConfigBundleV1?, String> = withContext(Dispatchers.IO) {
        val base = normalizeBase(rawAddress)
        if (base.isBlank()) return@withContext null to "请输入对端地址（如 192.168.1.5:9978）"
        runCatching {
            val req = Request.Builder().url("$base/config-bundle.json").get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null to "拉取失败 HTTP ${resp.code}"
                val text = resp.body?.string().orEmpty()
                val bundle = ConfigBundleRules.parse(text)
                    ?: return@withContext null to "对端返回的配置包格式不支持"
                bundle to ""
            }
        }.getOrElse { null to ("网络错误：" + (it.message ?: "无法连接对端")) }
    }

    /** 用户确认后批量调用现有 loadConfig/setDanmakuApi/setEpgUrl 导入线路与非敏感配置。 */
    suspend fun applyConfigBundle(ds: SettingsDataSource, bundle: ConfigBundleV1): String = withContext(Dispatchers.Main) {
        var okCount = 0
        val lock = Any()
        suspend fun importOne(type: Int, url: String, name: String) {
            kotlinx.coroutines.suspendCancellableCoroutine { cont ->
                val once = java.util.concurrent.atomic.AtomicBoolean(false)
                val finish = {
                    if (once.compareAndSet(false, true)) {
                        runCatching { if (cont.isActive) cont.resume(Unit) }
                    }
                }
                runCatching {
                    ds.loadConfig(type, url, name) { ok, _ ->
                        if (ok) synchronized(lock) { okCount++ }
                        finish()
                    }
                }.onFailure { finish() }
            }
        }
        coroutineScope {
            val deferreds = ArrayList<kotlinx.coroutines.Deferred<Unit>>()
            bundle.vodLines.filter { it.url.isNotBlank() }.forEach { l ->
                deferreds.add(async { importOne(0, l.url, l.name) })
            }
            bundle.liveLines.filter { it.url.isNotBlank() }.forEach { l ->
                deferreds.add(async { importOne(1, l.url, l.name) })
            }
            withTimeoutOrNull(30_000L) {
                deferreds.forEach { runCatching { it.await() } }
            }
        }
        if (bundle.danmakuApi.isNotBlank()) runCatching { ds.setDanmakuApi(bundle.danmakuApi) }
        if (bundle.epgUrl.isNotBlank()) runCatching { ds.setEpgUrl(bundle.epgUrl) }
        "已提交导入并加载线路（成功 $okCount 条）及常用接口配置"
    }

    /** 双向合并同步：先把本机快照发给对端 /sync/v1 合并，再把对端返回的合并快照合并回本机落库。 */
    suspend fun syncWithPeer(rawAddress: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val base = normalizeBase(rawAddress)
        if (base.isBlank()) return@withContext false to "请输入对端地址（如 192.168.1.5:9978）"
        runCatching {
            val localJson = ComposeDependencies.lanSyncLocalSnapshotJsonProvider?.invoke()
            val snap = runCatching { if (localJson.isNullOrBlank()) null else gson.fromJson(localJson, SyncSnapshot::class.java) }.getOrNull() ?: SyncSnapshot()
            val bodyJson = gson.toJson(
                SyncEnvelopeRequest(token = localPairToken(), deviceName = android.os.Build.MODEL ?: "Android", snapshot = snap),
            )
            val req = Request.Builder()
                .url("$base/sync/v1")
                .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) return@withContext false to ("对端拒绝同步 HTTP " + resp.code)
                val root = runCatching { JsonParser.parseString(text).asJsonObject }.getOrNull()
                    ?: return@withContext false to "对端响应格式异常"
                if (root.get("code")?.asInt != 0) return@withContext false to (root.get("msg")?.asString ?: "同步失败")
                val remoteSnap = runCatching {
                    gson.fromJson(root.get("snapshot"), SyncSnapshot::class.java)
                }.getOrNull()
                if (remoteSnap != null) {
                    ComposeDependencies.lanSyncReceiveSnapshotJson?.invoke(gson.toJson(remoteSnap))
                }
                true to "跨端进度/收藏/历史同步完成"
            }
        }.getOrElse { false to ("同步失败：" + (it.message ?: "网络异常")) }
    }

}
