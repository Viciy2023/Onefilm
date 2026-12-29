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

    @JvmStatic
    fun resolveOutgoingToken(localToken: String, explicitToken: String): String {
        val explicit = explicitToken.trim()
        return if (explicit.isNotEmpty()) explicit else localToken.trim()
    }

    fun resetPairToken(): String {
        val gen = UUID.randomUUID().toString().replace("-", "")
        Prefers.put("lan_sync_token", gen)
        return gen
    }

    fun savePairToken(token: String) {
        val t = token.trim()
        if (t.isNotEmpty()) Prefers.put("lan_sync_token", t)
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

    /**
     * 用户确认后导入配置包（修复并发互取消）：
     * - 同类型逐条串行顺序加载，杜绝 VodConfig/LiveConfig 启动新任务时 cancelLoadTask 互踢导致不回调；
     * - 导入前记录用户原当前点播/直播线路 URL，全部导完后恢复加载原当前线路不被意外切走；
     * - 每条单独超时兜底（35s）防异常挂起，真实统计成功/失败条数。
     */
    suspend fun applyConfigBundle(ds: SettingsDataSource, bundle: ConfigBundleV1): String = withContext(Dispatchers.IO) {
        val origSnap = runCatching { ds.load() }.getOrNull()
        val origVodUrl = origSnap?.configUrl.orEmpty()
        val origLiveUrl = runCatching { ds.configLines(1).firstOrNull { it.current }?.url }.getOrNull().orEmpty()

        val vodList = bundle.vodLines.filter { it.url.isNotBlank() }.distinctBy { it.url }
        val liveList = bundle.liveLines.filter { it.url.isNotBlank() }.distinctBy { it.url }
        val requested = vodList.size + liveList.size
        var okCount = 0
        val failedUrls = ArrayList<String>()

        suspend fun loadOneAwait(type: Int, url: String, name: String): Boolean {
            val r = kotlinx.coroutines.withTimeoutOrNull(35_000L) {
                suspendCancellableCoroutine<Pair<Boolean, String>> { cont ->
                    val resumed = java.util.concurrent.atomic.AtomicBoolean(false)
                    runCatching {
                        ds.loadConfig(type, url, name) { ok, msg ->
                            if (resumed.compareAndSet(false, true) && cont.isActive) {
                                cont.resume(ok to msg)
                            }
                        }
                    }.onFailure {
                        if (resumed.compareAndSet(false, true) && cont.isActive) cont.resume(false to (it.message ?: "error"))
                    }
                }
            }
            if (r == null) {
                runCatching { ds.cancelConfigLoad(type) }
                return false
            }
            return r.first
        }

        // 串行执行：任何时刻同类型只有一条在加载，不会触发底层 pendingLoad 互取消
        for (l in vodList) {
            if (loadOneAwait(0, l.url, l.name)) okCount++ else failedUrls.add(l.url)
        }
        for (l in liveList) {
            if (loadOneAwait(1, l.url, l.name)) okCount++ else failedUrls.add(l.url)
        }
        if (bundle.danmakuApi.isNotBlank()) runCatching { ds.setDanmakuApi(bundle.danmakuApi) }
        if (bundle.epgUrl.isNotBlank()) runCatching { ds.setEpgUrl(bundle.epgUrl) }

        // 恢复原当前点播/直播线路（静默恢复原指向）
        try {
            if (origVodUrl.isNotBlank() && origVodUrl != vodList.lastOrNull()?.url) {
                kotlinx.coroutines.withTimeoutOrNull(35_000L) {
                    loadOneAwait(0, origVodUrl, "")
                }
            }
            if (origLiveUrl.isNotBlank()) {
                kotlinx.coroutines.withTimeoutOrNull(35_000L) {
                    loadOneAwait(1, origLiveUrl, "")
                }
            }
        } catch (_: Throwable) {
        }
        ConfigBundleRules.importResultSummary(requested, okCount, failedUrls)
    }

    /** 双向合并同步：支持显式指定对端 Token（解决双端已各自生成不同 Token 的 403 死锁）。 */
    suspend fun syncWithPeer(rawAddress: String, explicitToken: String = ""): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val base = normalizeBase(rawAddress)
        if (base.isBlank()) return@withContext false to "请输入对端地址（如 192.168.1.5:9978）"
        val outgoingToken = resolveOutgoingToken(localPairToken(), explicitToken)
        if (explicitToken.trim().isNotEmpty()) savePairToken(explicitToken)
        runCatching {
            val localJson = ComposeDependencies.lanSyncLocalSnapshotJsonProvider?.invoke()
            val snap = runCatching { if (localJson.isNullOrBlank()) null else gson.fromJson(localJson, SyncSnapshot::class.java) }.getOrNull() ?: SyncSnapshot()
            val bodyJson = gson.toJson(
                SyncEnvelopeRequest(token = outgoingToken, deviceName = android.os.Build.MODEL ?: "Android", snapshot = snap),
            )
            val req = Request.Builder()
                .url("$base/sync/v1")
                .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val serverMsg = runCatching { JsonParser.parseString(text).asJsonObject.get("msg")?.asString }.getOrNull()
                    val detail = serverMsg?.takeIf { it.isNotBlank() } ?: ("HTTP " + resp.code)
                    val friendly = if (resp.code == 403 || detail.contains("token", true)) {
                        "对端 Token 与本机不一致（$detail）。请在下方输入对方的同步 Token 后重试，或点击重置本机 Token"
                    } else {
                        "对端拒绝同步：$detail"
                    }
                    return@withContext false to friendly
                }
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
