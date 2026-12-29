package com.onefilm.android.tv.compose.bridge

import android.content.Context
import android.net.Uri
import android.widget.Toast
import android.content.SharedPreferences
import com.onefilm.android.tv.compose.bridge.ComposeDependencies
import com.onefilm.android.tv.compose.bridge.NetdiskDataSource
import com.onefilm.android.tv.compose.bridge.NetdiskDrive
import com.onefilm.android.tv.compose.bridge.NetdiskEntry
import com.onefilm.android.tv.compose.bridge.NetdiskPlayback
import com.onefilm.android.tv.compose.bridge.NetdiskPlaybackRules
import com.onefilm.android.tv.compose.feature.player.PlaybackEpisode
import com.onefilm.android.tv.compose.feature.player.PlaybackSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Android 网盘连播队列与历史恢复支持（TV / LITE / Mobile 共用业务层，不含任何 UI 布局）。
 * - 队列元素 url 统一存原始 entry.path（不存过期临时签名直链），由 AppPlaybackResolver 对 `_netdisk` 实时 resolve；
 * - path → driveId 映射落 Prefers，恢复历史时优先锁定原盘，避免多盘盲 resolve 串盘；
 * - 历史恢复优先读 history.episodeUrl 定位最后观看的集并恢复 positionMs。
 */
object NetdiskPlaybackSupport {

    private const val MAP_PREF_KEY = "netdisk_path_drives_v1"
    private const val MAP_MAX_ENTRIES = 400

    private val mapLock = Any()

    @Volatile
    private var appContext: Context? = null

    @JvmStatic
    fun init(context: Context) {
        appContext = context.applicationContext
    }

    private fun sp(): SharedPreferences? =
        appContext?.getSharedPreferences("onefilm_netdisk_map", Context.MODE_PRIVATE)

    fun recordPathDrive(path: String, driveId: Int) {
        if (path.isBlank() || driveId <= 0) return
        val sp = sp() ?: return
        synchronized(mapLock) {
            runCatching {
                val obj = JSONObject(sp.getString(MAP_PREF_KEY, "{}") ?: "{}")
                obj.remove(path)
                obj.put(path, driveId)
                while (obj.length() > MAP_MAX_ENTRIES) {
                    val first = obj.keys().next() ?: break
                    obj.remove(first)
                }
                sp.edit().putString(MAP_PREF_KEY, obj.toString()).apply()
            }
        }
    }

    fun driveIdOf(path: String): Int? = synchronized(mapLock) {
        val sp = sp() ?: return null
        runCatching {
            val obj = JSONObject(sp.getString(MAP_PREF_KEY, "{}") ?: "{}")
            if (obj.has(path)) obj.optInt(path).takeIf { it > 0 } else null
        }.getOrNull()
    }

    data class ResolvedNetdisk(
        val drive: NetdiskDrive,
        val playback: NetdiskPlayback,
    )

    /** 先返回映射锁定盘再返回其它盘。 */
    private fun orderedCandidateDrives(drives: List<NetdiskDrive>, path: String): List<NetdiskDrive> {
        val mappedId = driveIdOf(path)
        if (mappedId == null) return drives
        val mapped = drives.firstOrNull { it.id == mappedId } ?: return drives
        return listOf(mapped) + drives.filter { it.id != mappedId }
    }

    /** 粗筛候选盘是否可能包含 path（本地盘比根前缀，WebDAV/Alist 无路径根则都需要父目录列表验证）。 */
    private fun mightOwnPath(drive: NetdiskDrive, path: String): Boolean {
        val raw = path.removePrefix("file://")
        if (drive.type == 0) {
            val rootUri = runCatching { org.json.JSONObject(drive.configJson).optString("uri") }.getOrDefault("").orEmpty()
            if (rootUri.startsWith("file://")) {
                val rootFs = rootUri.removePrefix("file://").trimEnd('/')
                return raw.startsWith("$rootFs/") || raw == rootFs
            }
            // SAF content:// tree uri：只能由 listEntries 验证
            return path.startsWith("content://") || rootUri.startsWith("content://")
        }
        return true
    }

    private suspend fun verifyAndResolve(drive: NetdiskDrive, path: String, ds: NetdiskDataSource, skipListCheck: Boolean): ResolvedNetdisk? {
        if (!mightOwnPath(drive, path)) return null
        val entry = NetdiskEntry(
            name = path.substringAfterLast('/').ifBlank { path },
            path = path,
            isDirectory = false,
            fileUrl = null,
        )
        if (!skipListCheck) {
            // 非映射盘先列父目录确认文件真实存在，防止 Alist/WebDAV 盲拼 URL 串到错盘
            val parent = NetdiskPlaybackRules.parentPathOf(path)
            val siblings = runCatching { ds.listEntries(drive, parent, 1) }.getOrNull() ?: return null
            val found = siblings.firstOrNull { !it.isDirectory && (it.path == path || it.name == entry.name) }
                ?: return null
            val resolvedFound = runCatching { ds.resolve(drive, found) }.getOrNull()
            if (resolvedFound != null && resolvedFound.url.isNotBlank()) {
                recordPathDrive(found.path, drive.id)
                return ResolvedNetdisk(drive, resolvedFound)
            }
            return null
        }
        return runCatching { ds.resolve(drive, entry) }.getOrNull()
            ?.takeIf { it.url.isNotBlank() }
            ?.let {
                recordPathDrive(path, drive.id)
                ResolvedNetdisk(drive, it)
            }
    }

    /** 实时解析网盘文件新鲜地址与请求头（供 AppPlaybackResolver 的 `_netdisk` 分支调用）。 */
    suspend fun resolveFresh(path: String): NetdiskPlayback? = withContext(Dispatchers.IO) {
        val target = path.trim()
        if (target.isEmpty()) return@withContext null
        // 本地 file:// 若已可直接播放则优先直返（resolveFresh 仍需记录盘信息供建目录队列）
        val ds = runCatching { ComposeDependencies.netdiskDataSource }.getOrNull() ?: return@withContext null
        val drives = runCatching { ds.listDrives() }.getOrDefault(emptyList())
        if (drives.isEmpty()) {
            return@withContext localDirectFallback(target)
        }
        val ordered = orderedCandidateDrives(drives, target)
        val mappedId = driveIdOf(target)
        for (d in ordered) {
            val skipList = d.id == mappedId
            val r = verifyAndResolve(d, target, ds, skipList)
            if (r != null) return@withContext r.playback
        }
        localDirectFallback(target)
    }

    private fun localDirectFallback(path: String): NetdiskPlayback? {
        if (!path.startsWith("file://") && !path.startsWith("content://")) return null
        return NetdiskPlayback(url = path)
    }

    private suspend fun findDriveAndResolve(target: String, ds: NetdiskDataSource): ResolvedNetdisk? {
        val drives = runCatching { ds.listDrives() }.getOrDefault(emptyList())
        val mappedId = driveIdOf(target)
        for (d in orderedCandidateDrives(drives, target)) {
            val r = verifyAndResolve(d, target, ds, skipListCheck = d.id == mappedId)
            if (r != null) return r
        }
        if (target.startsWith("file://") || target.startsWith("content://")) {
            // 本地文件即使不在已配置根目录下，只要能通过当前盘根目录验证或存在本地文件也可播放
            for (d in drives.filter { it.type == 0 }) {
                runCatching { ds.resolve(d, NetdiskEntry(target.substringAfterLast('/'), target, false, null)) }
                    .getOrNull()?.let {
                        if (it.url.isNotBlank()) {
                            recordPathDrive(target, d.id)
                            return ResolvedNetdisk(d, it)
                        }
                    }
            }
        }
        return null
    }

    data class FolderQueue(
        val episodes: List<PlaybackEpisode>,
        val targetIndex: Int,
        val targetName: String,
        val targetPath: String,
    )

    /** 构建当前目录视频连播队列（纯 path 队列 + 当前盘映射登记）。 */
    suspend fun buildFolderQueue(
        clicked: NetdiskEntry,
        currentDrive: NetdiskDrive?,
        siblings: List<NetdiskEntry>,
    ): FolderQueue = withContext(Dispatchers.IO) {
        if (currentDrive != null) {
            siblings.forEach { e ->
                if (!e.isDirectory) recordPathDrive(e.path, currentDrive.id)
            }
            recordPathDrive(clicked.path, currentDrive.id)
        }
        val videos = NetdiskPlaybackRules.filterPlayableVideos(siblings)
        val list: List<NetdiskEntry> = when {
            videos.any { it.path == clicked.path } -> videos
            else -> listOf(clicked)
        }
        val idx = list.indexOfFirst { it.path == clicked.path }.coerceIn(0, (list.size - 1).coerceAtLeast(0))
        val episodes = list.map { PlaybackEpisode(it.name.ifBlank { "视频" }, it.path) }
        FolderQueue(episodes, idx, clicked.name.ifBlank { "网盘视频" }, clicked.path)
    }

    /** 网盘页点击文件：按目录队列原生 playEpisode 起播（队列 url 存 path，playEpisode 内部经 resolver 实时解析）。 */
    suspend fun playEntryInFolder(
        context: Context,
        clickedPlayback: NetdiskPlayback,
        clicked: NetdiskEntry,
        currentDrive: NetdiskDrive?,
        allEntries: List<NetdiskEntry>,
        overrideStartMs: Long? = null,
    ): Boolean {
        val queue = buildFolderQueue(clicked, currentDrive, allEntries)
        val startMs = overrideStartMs ?: 0L
        withContext(Dispatchers.Main) {
            PlaybackSession.setQueue(
                key = "_netdisk",
                id = clicked.path,
                vodTitle = queue.targetName,
                vodPoster = null,
                flag = "netdisk",
                episodes = queue.episodes,
                index = queue.targetIndex,
            )
            PlaybackSession.playEpisode(
                context = context,
                index = queue.targetIndex,
                resolver = ComposeDependencies.playbackResolver,
                overrideStartMs = startMs,
            )
        }
        return true
    }

    /** 历史点击 `_netdisk` 卡片：重解析新鲜地址、恢复进度与目录连播队列，返回是否成功起播。 */
    suspend fun resumeFromHistory(context: Context, cardId: String): Boolean {
        if (cardId.isBlank()) return false
        val ds = runCatching { ComposeDependencies.netdiskDataSource }.getOrNull() ?: return false
        return resumeFromHistoryInner(context, cardId, ds)
    }

    private data class ResumePlan(
        val queue: FolderQueue,
        val resumeMs: Long,
        val historyId: String,
    )

    private suspend fun resumeFromHistoryInner(context: Context, cardId: String, ds: NetdiskDataSource): Boolean {
        val plan: ResumePlan? = withContext(Dispatchers.IO) {
            val history = runCatching { ComposeDependencies.playbackHistoryStore.find("_netdisk", cardId) }.getOrNull()
            val targetPath = if (NetdiskPlaybackRules.isUsableStoredPath(history?.episodeUrl)) {
                history!!.episodeUrl
            } else {
                cardId
            }
            val found = findDriveAndResolve(targetPath, ds)
            if (found == null) {
                // 本地直链兜底（例如已移出网盘配置的单文件路径）
                val local = localDirectFallback(targetPath)
                if (local == null) return@withContext null
                val resumeMs = history?.positionMs?.coerceAtLeast(0L) ?: 0L
                return@withContext ResumePlan(
                    FolderQueue(listOf(PlaybackEpisode(targetPath.substringAfterLast('/'), targetPath)), 0, targetPath.substringAfterLast('/'), targetPath),
                    resumeMs,
                    cardId,
                )
            }
            val parent = NetdiskPlaybackRules.parentPathOf(targetPath)
            val listed = runCatching { ds.listEntries(found.drive, parent, 1) }.getOrDefault(emptyList())
            listed.forEach { e -> if (!e.isDirectory) recordPathDrive(e.path, found.drive.id) }
            val videos = NetdiskPlaybackRules.filterPlayableVideos(listed)
            val queueList = if (videos.any { it.path == targetPath }) videos
                else listOf(NetdiskEntry(targetPath.substringAfterLast('/'), targetPath, false))
            val idx = queueList.indexOfFirst { it.path == targetPath }.coerceAtLeast(0)
            val resumeMs = history?.positionMs?.coerceAtLeast(0L) ?: 0L
            ResumePlan(
                FolderQueue(queueList.map { PlaybackEpisode(it.name.ifBlank { "视频" }, it.path) }, idx, queueList[idx].name, targetPath),
                resumeMs,
                cardId,
            )
        }
        if (plan == null) {
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "未找到该网盘文件或对应网盘已删除，无法恢复播放", Toast.LENGTH_LONG).show()
            }
            return false
        }
        withContext(Dispatchers.Main) {
            PlaybackSession.setQueue(
                key = "_netdisk",
                id = plan.historyId,
                vodTitle = plan.queue.targetName,
                vodPoster = null,
                flag = "netdisk",
                episodes = plan.queue.episodes,
                index = plan.queue.targetIndex,
            )
            PlaybackSession.playEpisode(
                context = context,
                index = plan.queue.targetIndex,
                resolver = ComposeDependencies.playbackResolver,
                overrideStartMs = plan.resumeMs,
            )
        }
        return true
    }
}
