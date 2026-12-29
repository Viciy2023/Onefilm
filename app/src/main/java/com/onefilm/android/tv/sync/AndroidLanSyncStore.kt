package com.onefilm.android.tv.sync

import com.github.catvod.utils.Prefers
import com.onefilm.android.tv.compose.bridge.ConfigBundleLine
import com.onefilm.android.tv.compose.bridge.ConfigBundleV1
import com.onefilm.android.tv.compose.bridge.DiagSanitizer
import com.onefilm.android.tv.compose.bridge.LanSyncMerger
import com.onefilm.android.tv.compose.bridge.SyncEnvelopeRequest
import com.onefilm.android.tv.compose.bridge.SyncFavItem
import com.onefilm.android.tv.compose.bridge.SyncHistItem
import com.onefilm.android.tv.compose.bridge.SyncSnapshot
import com.google.gson.Gson
import com.onefilm.android.tv.App
import com.onefilm.android.tv.api.config.VodConfig
import com.onefilm.android.tv.bean.Config
import com.onefilm.android.tv.bean.History
import com.onefilm.android.tv.bean.Keep
import com.onefilm.android.tv.db.AppDatabase
import com.onefilm.android.tv.compose.bridge.ComposeDependencies
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Android 端局域网同步 / 配置迁移 / 诊断包本地持久与存储适配（被 Nano 的 LanBridgeProcess 调用）。
 * 所有方法由 NanoHTTPD 后台 worker 线程同步调用；落库完成后在主线程递增 ComposeDependencies.libraryRevision。
 */
object AndroidLanSyncStore {

    private const val SYNC_TOKEN_KEY = "lan_sync_token"
    private const val TOMBSTONE_KEY = "lan_sync_tombstones_v1"
    private val gson = Gson()

    // 一次性诊断下载令牌：token -> (诊断文本, 过期时间戳 ms)
    private val diagTokens = ConcurrentHashMap<String, Pair<String, Long>>()

    private fun readTombstones(): MutableMap<String, Long> {
        val map = LinkedHashMap<String, Long>()
        runCatching {
            val obj = org.json.JSONObject(Prefers.getString(TOMBSTONE_KEY, "{}") ?: "{}")
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optLong(k, 0L)
            }
        }
        return map
    }

    private fun writeTombstones(map: MutableMap<String, Long>) {
        runCatching {
            while (map.size > 1000) {
                val first = map.keys.first()
                map.remove(first)
            }
            val obj = org.json.JSONObject()
            map.forEach { (k, v) -> obj.put(k, v) }
            Prefers.put(TOMBSTONE_KEY, obj.toString())
        }
    }

    private fun fullKey(key: String, id: String, cid: Int): String = "$key@@@$id@@@$cid"

    @JvmStatic
    fun localSnapshot(): SyncSnapshot {
        val cid = VodConfig.getCid()
        val tombstones = readTombstones()
        val favs = runCatching { Keep.getVod() }.getOrDefault(emptyList())
            .mapNotNull { k ->
                val key = k.siteKey.orEmpty()
                val id = k.vodId.orEmpty()
                if (key.isBlank() && id.isBlank()) return@mapNotNull null
                SyncFavItem(
                    bizKey = LanSyncMerger.bizKey(key, id),
                    key = key, id = id,
                    title = k.vodName.orEmpty(),
                    poster = k.vodPic,
                    updatedAt = runCatching { k.createTime }.getOrDefault(System.currentTimeMillis()),
                    deleted = false,
                )
            }
        val hists = runCatching { History.get(cid) }.getOrDefault(emptyList())
            .mapNotNull { h ->
                val key = h.siteKey.orEmpty()
                val id = h.vodId.orEmpty()
                if (key.isBlank() && id.isBlank()) return@mapNotNull null
                SyncHistItem(
                    bizKey = LanSyncMerger.bizKey(key, id),
                    key = key, id = id,
                    title = h.vodName.orEmpty(),
                    poster = h.vodPic,
                    flag = h.vodFlag.orEmpty(),
                    episodeName = h.vodRemarks.orEmpty(),
                    episodeUrl = h.episodeUrl.orEmpty(),
                    positionMs = h.position.coerceAtLeast(0L),
                    durationMs = h.duration.coerceAtLeast(0L),
                    updatedAt = runCatching { h.createTime }.getOrDefault(System.currentTimeMillis()),
                    deleted = false,
                )
            }
        val favWithTombs = ArrayList(favs)
        tombstones.forEach { (bk, ts) ->
            if (favWithTombs.none { it.bizKey == bk }) {
                val parts = bk.split('\n')
                favWithTombs.add(SyncFavItem(bizKey = bk, key = parts.getOrElse(0) { "" }, id = parts.getOrElse(1) { "" }, updatedAt = ts, deleted = true))
            }
        }
        return SyncSnapshot(1, favWithTombs, hists)
    }

    /** 校验同步 Token 并执行合并落库，返回合并后的完整快照。 */
    @JvmStatic
    fun handleSyncRequest(rawBody: String): Pair<Boolean, String> {
        val req = runCatching { gson.fromJson(rawBody, SyncEnvelopeRequest::class.java) }.getOrNull()
            ?: return false to "invalid sync json"
        val token = req.token.orEmpty().trim()
        val savedToken = Prefers.getString(SYNC_TOKEN_KEY, "").orEmpty().trim()
        if (savedToken.isEmpty() && token.isNotEmpty()) {
            Prefers.put(SYNC_TOKEN_KEY, token)
        } else if (savedToken.isNotEmpty() && savedToken != token) {
            return false to "token mismatch"
        }
        val merged = mergeRemoteSnapshot(req.snapshot ?: SyncSnapshot())
        val resp = gson.toJson(mapOf("code" to 0, "snapshot" to merged))
        return true to resp
    }

    fun mergeRemoteSnapshot(remote: SyncSnapshot): SyncSnapshot {
        val cid = VodConfig.getCid()
        val local = localSnapshot()
        val mergedFavs = LanSyncMerger.mergeFavorites(local.favorites, remote.favorites)
        val mergedHists = LanSyncMerger.mergeHistory(local.history, remote.history)
        val tombstones = readTombstones()

        for (f in mergedFavs) {
            val bk = f.bizKey.ifBlank { LanSyncMerger.bizKey(f.key, f.id) }
            if (f.deleted) {
                runCatching { Keep.find(cid, fullKey(f.key, f.id, cid))?.delete() }
                val cur = tombstones[bk] ?: 0L
                if (f.updatedAt >= cur) tombstones[bk] = f.updatedAt
            } else {
                // 若本地墓碑时间比该活记录新，保持墓碑不复活（LanSyncMerger 同 key 墓碑优先已处理相等时间戳）
                val tombTs = tombstones[bk] ?: 0L
                if (tombTs > f.updatedAt) continue
                tombstones.remove(bk)
                runCatching {
                    val fk = fullKey(f.key, f.id, cid)
                    val item = Keep.find(cid, fk) ?: Keep().apply { setType(0); setKey("${f.key}@@@${f.id}") }
                    item.setSiteName(runCatching { VodConfig.get().getSite(f.key)?.name.orEmpty() }.getOrDefault(""))
                    item.setVodName(f.title)
                    item.setVodPic(f.poster)
                    item.setCreateTime(f.updatedAt.takeIf { it > 0 } ?: System.currentTimeMillis())
                    item.save(cid)
                }
            }
        }
        for (h in mergedHists) {
            val bk = h.bizKey.ifBlank { LanSyncMerger.bizKey(h.key, h.id) }
            val fk = fullKey(h.key, h.id, cid)
            if (h.deleted) {
                runCatching { AppDatabase.get().getHistoryDao().find(cid, fk)?.delete() }
                val cur = tombstones["h:$bk"] ?: 0L
                if (h.updatedAt >= cur) tombstones["h:$bk"] = h.updatedAt
            } else {
                if ((tombstones["h:$bk"] ?: 0L) > h.updatedAt) continue
                tombstones.remove("h:$bk")
                runCatching {
                    val info = History().apply {
                        setKey(fk)
                        setCid(cid)
                        setVodName(h.title)
                        setVodPic(h.poster)
                        setVodFlag(h.flag)
                        setVodRemarks(h.episodeName)
                        setEpisodeUrl(h.episodeUrl)
                        setPosition(h.positionMs)
                        setDuration(h.durationMs)
                        setCreateTime(h.updatedAt.takeIf { it > 0 } ?: System.currentTimeMillis())
                    }
                    // History 以完整 key 字符串为主键，save() 冲突覆盖即可
                    info.save()
                }
            }
        }
        writeTombstones(tombstones)
        bumpRevision()
        // 返回给对端的快照附带墓碑项以传播删除（把 h: 前缀历史墓碑也合并进返回快照）
        return localSnapshot().let { snap ->
            val respFav = snap.favorites
            val allTombs = readTombstones()
            val extraHistTombs = ArrayList<SyncHistItem>()
            allTombs.forEach { (k, ts) ->
                if (k.startsWith("h:")) {
                    val realKey = k.removePrefix("h:")
                    if (snap.history.none { it.bizKey == realKey }) {
                        val parts = realKey.split('\n')
                        extraHistTombs.add(SyncHistItem(bizKey = realKey, key = parts.getOrElse(0) { "" }, id = parts.getOrElse(1) { "" }, updatedAt = ts, deleted = true))
                    }
                }
            }
            SyncSnapshot(1, respFav, snap.history + extraHistTombs)
        }
    }

    private fun bumpRevision() {
        runCatching {
            App.post { ComposeDependencies.libraryRevision.intValue++ }
        }
    }

    @JvmStatic
    fun buildConfigBundle(): String {
        fun lines(type: Int): List<ConfigBundleLine> = runCatching {
            Config.getAll(type).map { c ->
                ConfigBundleLine(
                    name = c.desc.orEmpty().ifBlank { c.url.orEmpty() },
                    url = com.onefilm.android.tv.compose.bridge.ConfigBundleRules.stripSensitiveQueryParams(c.url.orEmpty()),
                )
            }
        }.getOrDefault(emptyList())
        val bundle = ConfigBundleV1(
            version = 1,
            vodLines = lines(0),
            liveLines = lines(1),
            danmakuApi = com.onefilm.android.tv.compose.bridge.ConfigBundleRules.stripSensitiveQueryParams(
                com.onefilm.android.tv.setting.DanmakuSetting.getApiUrl().orEmpty(),
            ),
            epgUrl = com.onefilm.android.tv.compose.bridge.ConfigBundleRules.stripSensitiveQueryParams(
                runCatching { com.onefilm.android.tv.compose.bridge.ComposeDependencies.settingsDataSource.epgUrlNow() }.getOrDefault(""),
            ),
        )
        return gson.toJson(bundle)
    }

    @JvmStatic
    fun buildRedactedDiagText(): String {
        val sb = StringBuilder()
        sb.append("OneFilm 诊断摘要（已脱敏）\n")
        sb.append("Package: ").append(runCatching { App.get().packageName }.getOrDefault("?")).append('\n')
        sb.append("Version: ").append(runCatching { App.get().packageManager.getPackageInfo(App.get().packageName, 0).versionName }.getOrDefault("?")).append('\n')
        sb.append("Device: ").append(android.os.Build.MANUFACTURER).append(' ').append(android.os.Build.MODEL).append(" SDK ").append(android.os.Build.VERSION.SDK_INT).append('\n')
        sb.append("Config URL: ").append(DiagSanitizer.redactUrlQuerySecrets(VodConfig.getUrl().orEmpty())).append('\n')
        sb.append("Danmaku API: ").append(DiagSanitizer.redactUrlQuerySecrets(com.onefilm.android.tv.setting.DanmakuSetting.getApiUrl().orEmpty())).append('\n')
        sb.append("EPG URL: ").append(DiagSanitizer.redactUrlQuerySecrets(runCatching { ComposeDependencies.settingsDataSource.epgUrlNow() }.getOrDefault(""))).append('\n')
        sb.append("Runtime mem: max=").append(Runtime.getRuntime().maxMemory() / (1024 * 1024)).append("MB total=")
            .append(Runtime.getRuntime().totalMemory() / (1024 * 1024)).append("MB free=")
            .append(Runtime.getRuntime().freeMemory() / (1024 * 1024)).append("MB\n")
        sb.append("Config bundle preview:\n").append(buildConfigBundle()).append('\n')
        return sb.toString()
    }

    @JvmStatic
    fun createDiagTicket(): String {
        val token = UUID.randomUUID().toString().replace("-", "")
        val now = System.currentTimeMillis()
        diagTokens[token] = Pair(buildRedactedDiagText(), now + 5 * 60_000L)
        // 顺便清理过期项
        val it = diagTokens.entries.iterator()
        while (it.hasNext()) {
            if (it.next().value.second < now) it.remove()
        }
        return token
    }

    @JvmStatic
    fun consumeDiagTicket(token: String): String? {
        val entry = diagTokens.remove(token) ?: return null
        if (entry.second < System.currentTimeMillis()) return null
        return entry.first
    }
}
