package com.onefilm.android.tv.composebridge

import com.onefilm.android.tv.api.config.VodConfig
import com.onefilm.android.tv.bean.History
import com.onefilm.android.tv.compose.bridge.PlaybackHistoryInfo
import com.onefilm.android.tv.compose.bridge.PlaybackHistoryStore
import com.onefilm.android.tv.db.AppDatabase
import com.onefilm.android.tv.setting.Setting
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * 播放历史 Store：非 suspend 接口保持不变。
 *
 * 写入策略：位置快照后提交单线程 IO 执行器串行落库（保证后写覆盖先写、不乱序），
 * 同时把最新快照放入 pendingSnapshots；find 优先读内存快照，落库完成后原子移除再回读 DB。
 * 这样既不阻塞主线程 Room 写入，又不会出现「刚 save 完立刻 find 到旧进度」或「退出后进度丢失」。
 * 调用线程变更前的 cid 与 fullKey 全部快照进不可变对象，后台线程不再读取可变全局配置。
 */
class AppPlaybackHistoryStore : PlaybackHistoryStore {

    private val ioExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "history-store-io").apply { isDaemon = true }
    }
    private val pendingSnapshots = ConcurrentHashMap<String, HistorySnapshot>()

    private data class HistorySnapshot(
        val fullKey: String,
        val cid: Int,
        val title: String,
        val poster: String?,
        val flag: String,
        val episodeName: String,
        val rawSpeed: Float,
        val rawOpeningMs: Long,
        val rawEndingMs: Long,
        val info: PlaybackHistoryInfo,
    )

    override fun find(key: String, id: String): PlaybackHistoryInfo? {
        // 隐身模式：不读取也不恢复历史
        if (Setting.isIncognito()) return null
        val cid = VodConfig.getCid()
        val fullKey = buildHistoryFullKey(key, id, cid)
        pendingSnapshots[fullKey]?.let { return it.info }
        val history = runCatching { AppDatabase.get().getHistoryDao().find(cid, fullKey) }.getOrNull()
            ?: return null
        return PlaybackHistoryInfo(
            positionMs = history.position.coerceAtLeast(0L),
            durationMs = history.duration.coerceAtLeast(0L),
            episodeUrl = history.episodeUrl,
            speed = history.speed.takeIf { it > 0f } ?: 1f,
            openingMs = history.opening.coerceAtLeast(0L),
            endingMs = history.ending.coerceAtLeast(0L),
        )
    }

    override fun save(
        key: String,
        id: String,
        title: String,
        poster: String?,
        flag: String,
        episodeName: String,
        episodeUrl: String,
        positionMs: Long,
        durationMs: Long,
        speed: Float,
        openingMs: Long,
        endingMs: Long,
    ) {
        // 隐身模式：不写入历史
        if (Setting.isIncognito()) return
        // positionMs == 0 合法：自然播完显式归零（看完标记）时必须能落库，否则重进仍从片尾续播
        if (positionMs < 0L || durationMs <= 0L) return
        val cid = VodConfig.getCid()
        val snapshot = HistorySnapshot(
            fullKey = buildHistoryFullKey(key, id, cid),
            cid = cid,
            title = title,
            poster = poster,
            flag = flag,
            episodeName = episodeName,
            rawSpeed = speed,
            rawOpeningMs = openingMs,
            rawEndingMs = endingMs,
            info = PlaybackHistoryInfo(
                positionMs = positionMs,
                durationMs = durationMs,
                episodeUrl = episodeUrl,
                speed = speed.takeIf { it > 0f } ?: 1f,
                openingMs = openingMs,
                endingMs = endingMs,
            ),
        )
        pendingSnapshots[snapshot.fullKey] = snapshot

        ioExecutor.execute {
            try {
                val info = snapshot.info
                val history = AppDatabase.get().getHistoryDao().find(snapshot.cid, snapshot.fullKey)
                    ?: History().apply {
                        setKey(snapshot.fullKey)
                        setCid(snapshot.cid)
                    }
                history.apply {
                    setVodName(snapshot.title)
                    setVodPic(snapshot.poster)
                    setVodFlag(snapshot.flag)
                    setVodRemarks(snapshot.episodeName)
                    setEpisodeUrl(info.episodeUrl)
                    setPosition(info.positionMs)
                    setDuration(info.durationMs)
                    setCreateTime(System.currentTimeMillis())
                    setSpeed(snapshot.rawSpeed)
                    setOpening(snapshot.rawOpeningMs)
                    setEnding(snapshot.rawEndingMs)
                }
                history.save()
            } catch (t: Throwable) {
                android.util.Log.w("AppHistory", "persist history failed", t)
            } finally {
                // 只有 map 中仍是当前这份快照时才移除，防止删掉排队在后面的更新快照
                pendingSnapshots.remove(snapshot.fullKey, snapshot)
            }
        }
    }

    /** 预留同步刷盘点：退出播放强关进程前可调用，等待排队写入落库完成或超时。 */
    fun flush(timeoutMs: Long = 2000L): Boolean {
        if (ioExecutor.isShutdown) return false
        val latch = CountDownLatch(1)
        return try {
            ioExecutor.execute { latch.countDown() }
            latch.await(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (t: Throwable) {
            false
        }
    }

    companion object {
        /** 与原 fullKey 格式保持一致：siteKey@@@vodId@@@cid。 */
        internal fun buildHistoryFullKey(key: String, id: String, cid: Int): String = "$key@@@$id@@@$cid"
    }
}
