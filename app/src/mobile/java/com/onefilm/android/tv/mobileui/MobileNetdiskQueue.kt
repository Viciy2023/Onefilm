package com.onefilm.android.tv.mobileui

import android.content.Context
import android.widget.Toast
import androidx.media3.common.Player
import com.onefilm.android.tv.compose.bridge.ComposeDependencies
import com.onefilm.android.tv.compose.bridge.NetdiskDrive
import com.onefilm.android.tv.compose.bridge.NetdiskEntry
import com.onefilm.android.tv.compose.feature.player.PlaybackEpisode
import com.onefilm.android.tv.compose.feature.player.PlaybackSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 手机网盘播放队列与历史恢复（移动端专属）：
 * - 支持当前目录连续播放下一集（自然播完自动 resolve 下一文件）；
 * - 起播与历史点击进入均按历史 positionMs 恢复进度；
 * - 历史点击不直接信旧临时直链，而按 entry.path 向网盘接口重新解析新鲜地址。
 */
object MobileNetdiskQueue {
    @Volatile private var entries: List<NetdiskEntry> = emptyList()
    @Volatile private var drive: NetdiskDrive? = null
    @Volatile private var currentIndex: Int = -1
    private var attachedPlayer: Player? = null
    private val scope = CoroutineScope(Dispatchers.Main)

    private val endListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            // 退出网盘后监听器可能仍挂在共享播放器上：非网盘会话播完绝不触发旧网盘队列下一集
            if (playbackState == Player.STATE_ENDED && PlaybackSession.siteKey == "_netdisk") playNext()
        }
    }

    private fun attachListener() {
        val p = PlaybackSession.player ?: return
        if (attachedPlayer !== p) {
            runCatching { attachedPlayer?.removeListener(endListener) }
            attachedPlayer = p
            runCatching { p.addListener(endListener) }
        }
    }

    suspend fun playInFolder(context: Context, clickedPlayback: com.onefilm.android.tv.compose.bridge.NetdiskPlayback, clicked: NetdiskEntry, allEntries: List<NetdiskEntry>): Boolean {
        // 若已有当前盘 drive 则设置完整目录队列，当前点击文件直接用已解析的 clickedPlayback 起播（省一次 resolve）
        entries = allEntries.filter { !it.isDirectory }
        val idx = entries.indexOfFirst { it.path == clicked.path }.coerceAtLeast(0)
        currentIndex = idx
        if (drive == null) drive = runCatching { ComposeDependencies.netdiskDataSource.listDrives().firstOrNull() }.getOrNull()
        val d = drive
        if (d == null) {
            playSingleDirect(context, clickedPlayback, clicked)
            return true
        }
        val startMs = runCatching { ComposeDependencies.playbackHistoryStore.find("_netdisk", clicked.path)?.positionMs ?: 0L }.getOrDefault(0L)
        val name = clicked.name.ifBlank { "网盘视频" }
        PlaybackSession.setQueue(
            key = "_netdisk", id = clicked.path, vodTitle = name, vodPoster = null, flag = "netdisk",
            episodes = listOf(PlaybackEpisode(name, clickedPlayback.url)), index = 0,
        )
        PlaybackSession.play(context, clickedPlayback.url, startMs = startMs, headers = clickedPlayback.headers)
        attachListener()
        return true
    }

    fun playSingleDirect(context: Context, playback: com.onefilm.android.tv.compose.bridge.NetdiskPlayback, entry: com.onefilm.android.tv.compose.bridge.NetdiskEntry) {
        entries = listOf(entry)
        if (drive == null) drive = runCatching { ComposeDependencies.netdiskDataSource.listDrives().firstOrNull() }.getOrNull()
        currentIndex = 0
        val startMs = runCatching { ComposeDependencies.playbackHistoryStore.find("_netdisk", entry.path)?.positionMs ?: 0L }.getOrDefault(0L)
        val name = entry.name.ifBlank { "网盘视频" }
        PlaybackSession.setQueue(
            key = "_netdisk", id = entry.path, vodTitle = name, vodPoster = null, flag = "netdisk",
            episodes = listOf(PlaybackEpisode(name, playback.url)), index = 0,
        )
        PlaybackSession.play(context, playback.url, startMs = startMs, headers = playback.headers)
        attachListener()
    }

    fun playNext() {
        val d = drive ?: return
        if (currentIndex + 1 >= entries.size) return
        val ctx = com.onefilm.android.tv.App.get()
        scope.launch { playIndex(ctx, currentIndex + 1, resumeHistory = false) }
    }

    private suspend fun playIndex(
        context: Context,
        targetIndex: Int,
        resumeHistory: Boolean,
        resolvedPlayback: com.onefilm.android.tv.compose.bridge.NetdiskPlayback? = null,
    ): Boolean {
        val d = drive ?: return false
        val entry = entries.getOrNull(targetIndex) ?: return false
        // 网络解析必须跑 IO，不能阻塞调用方主线程导致 ANR
        val playback = resolvedPlayback ?: withContext(Dispatchers.IO) {
            runCatching { ComposeDependencies.netdiskDataSource.resolve(d, entry) }.getOrNull()
        }
        if (playback == null || playback.url.isBlank()) {
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "网盘文件解析失败，请检查网盘登录态或路径", Toast.LENGTH_SHORT).show()
            }
            return false
        }
        currentIndex = targetIndex
        val startMs = if (resumeHistory) {
            runCatching { ComposeDependencies.playbackHistoryStore.find("_netdisk", entry.path)?.positionMs ?: 0L }.getOrDefault(0L)
        } else {
            0L
        }
        val name = entry.name.ifBlank { "网盘视频" }
        // ExoPlayer/PlayerManager 只能在主线程（ApplicationThread）操作，必须从协程切回 Main 再 setQueue/play
        withContext(Dispatchers.Main) {
            PlaybackSession.setQueue(
                key = "_netdisk",
                id = entry.path,
                vodTitle = name,
                vodPoster = null,
                flag = "netdisk",
                episodes = listOf(PlaybackEpisode(name, playback.url)),
                index = 0,
            )
            PlaybackSession.play(context, playback.url, startMs = startMs, headers = playback.headers)
            attachListener()
        }
        return true
    }

    /** 从历史点击 _netdisk 卡片：遍历网盘驱动按路径重新解析真实地址并恢复历史进度。 */
    suspend fun playFromHistoryPath(context: Context, path: String): Boolean = withContext(Dispatchers.IO) {
        if (path.isBlank()) return@withContext false
        val drives = runCatching { ComposeDependencies.netdiskDataSource.listDrives() }.getOrDefault(emptyList())
        val entry = NetdiskEntry(name = path.substringAfterLast('/'), path = path, isDirectory = false, fileUrl = null)
        var matchedDrive: NetdiskDrive? = null
        var matchedPlayback: com.onefilm.android.tv.compose.bridge.NetdiskPlayback? = null
        for (d in drives) {
            val p = runCatching { ComposeDependencies.netdiskDataSource.resolve(d, entry) }.getOrNull()
            if (p != null && p.url.isNotBlank()) {
                matchedDrive = d
                matchedPlayback = p
                break
            }
        }
        if (matchedDrive != null && matchedPlayback != null) {
            drive = matchedDrive
            entries = listOf(entry)
            currentIndex = 0
            // playIndex 内部对播放器操作再切回 Main；此处复用已解析结果避免二次网络请求
            playIndex(context, 0, resumeHistory = true, resolvedPlayback = matchedPlayback)
        } else {
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "网盘文件解析失败，请前往网盘页检查目录与账号状态", Toast.LENGTH_SHORT).show()
            }
            false
        }
    }
}
