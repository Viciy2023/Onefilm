package com.onefilm.android.tv.composebridge

import com.onefilm.android.tv.api.config.VodConfig
import com.onefilm.android.tv.bean.Keep
import com.onefilm.android.tv.compose.bridge.FavoriteStore
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * 收藏 Store：全表扫描改为 KeepDao 主键单查（type=0 AND cid AND key），DB 写入放到单线程 IO 执行器。
 *
 * 为什么保留内存覆盖表（pendingOverrides）：
 * 接口是非 suspend 且调用方（DetailRoute / PlaybackSession）在 toggle() 返回后会立刻同步调 isFavorite() 刷新 UI。
 * 若 toggle 单纯异步落库，紧随其后的 isFavorite 会读到旧值导致心形回跳。
 * 写入前先把目标状态放入 pendingOverrides，DB 写提交后仅当覆盖值未被后续点击更新时才移除，
 * 之后 isFavorite 走主键查询即可读到刚提交的新值。
 */
class AppFavoriteStore : FavoriteStore {

    private val ioExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "favorite-store-io").apply { isDaemon = true }
    }
    private val pendingOverrides = ConcurrentHashMap<String, Boolean>()

    override fun isFavorite(key: String, id: String): Boolean {
        val cid = VodConfig.getCid()
        val fullKey = buildKeepFullKey(key, id, cid)
        pendingOverrides[fullKey]?.let { return it }
        return runCatching { Keep.find(cid, fullKey) != null }.getOrDefault(false)
    }

    override fun toggle(key: String, id: String, siteName: String, title: String, posterUrl: String?) {
        val cid = VodConfig.getCid()
        val fullKey = buildKeepFullKey(key, id, cid)
        val target = !isFavorite(key, id)
        pendingOverrides[fullKey] = target

        // 站点名等配置信息在调用线程先快照成普通字符串，避免后台线程读配置时的并发/切源差异
        val resolvedSiteName = siteName.ifBlank {
            runCatching { VodConfig.get().getSite(key)?.name.orEmpty() }.getOrDefault("")
        }
        val safeTitle = title
        val safePoster = posterUrl.orEmpty()

        ioExecutor.execute {
            try {
                val existing = runCatching { Keep.find(cid, fullKey) }.getOrNull()
                if (!target) {
                    existing?.delete()
                } else {
                    val item = existing ?: Keep().apply {
                        setKey("$key@@@$id")
                        setType(0)
                    }
                    item.apply {
                        setSiteName(resolvedSiteName)
                        setVodName(safeTitle)
                        setVodPic(safePoster)
                        setCreateTime(System.currentTimeMillis())
                    }
                    item.save(cid)
                }
            } catch (t: Throwable) {
                android.util.Log.w("AppFavorite", "persist toggle failed", t)
            } finally {
                pendingOverrides.remove(fullKey, target)
            }
        }
    }

    companion object {
        /** 与 Keep.save(cid) 内部拼接规则（AppDatabase.SYMBOL = "@@@"）完全一致的主键格式。 */
        internal fun buildKeepFullKey(key: String, id: String, cid: Int): String = "$key@@@$id@@@$cid"
    }
}
