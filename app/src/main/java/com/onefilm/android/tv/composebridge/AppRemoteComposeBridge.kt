package com.onefilm.android.tv.composebridge

import android.net.Uri
import com.onefilm.android.tv.compose.bridge.ExternalPlaybackRequest
import com.onefilm.android.tv.compose.feature.player.PlaybackSession
import com.onefilm.android.tv.server.bridge.RemoteComposeBridge
import java.io.File

/**
 * 9978 本地服务与 Compose 播放器之间的桥实现（Android TV / Mobile / LITE 共用）。
 * 由服务端在 Android 主线程回调，这里只做同步状态判断与即时投递，不跨线程阻塞等待。
 */
object AppRemoteComposeBridge {

    @JvmStatic
    fun register() {
        val syncGson = com.google.gson.Gson()
        com.onefilm.android.tv.compose.bridge.ComposeDependencies.lanSyncLocalSnapshotJsonProvider = {
            syncGson.toJson(com.onefilm.android.tv.sync.AndroidLanSyncStore.localSnapshot())
        }
        com.onefilm.android.tv.compose.bridge.ComposeDependencies.lanSyncReceiveSnapshotJson = { jsonStr ->
            runCatching {
                val snap = syncGson.fromJson(jsonStr, com.onefilm.android.tv.compose.bridge.SyncSnapshot::class.java)
                if (snap != null) com.onefilm.android.tv.sync.AndroidLanSyncStore.mergeRemoteSnapshot(snap)
            }
        }
        RemoteComposeBridge.register(object : RemoteComposeBridge.Handler {
            override fun playLocalFile(absoluteOrUriPath: String?): RemoteComposeBridge.BridgeResult {
                val raw = absoluteOrUriPath?.trim().orEmpty()
                if (raw.isEmpty()) return RemoteComposeBridge.BridgeResult.error(400, "empty path")
                val uri = if (raw.startsWith("content://") || raw.startsWith("http://") || raw.startsWith("https://")) {
                    raw
                } else if (raw.startsWith("file://")) {
                    raw
                } else {
                    Uri.fromFile(File(raw)).toString()
                }
                return try {
                    ExternalPlaybackRequest.pending = ExternalPlaybackRequest.Request(uri, direct = true, expand = false)
                    RemoteComposeBridge.BridgeResult.ok()
                } catch (t: Throwable) {
                    RemoteComposeBridge.BridgeResult.error(500, t.message ?: "play failed")
                }
            }

            override fun addLocalSubtitle(filePath: String?): RemoteComposeBridge.BridgeResult {
                val path = filePath?.trim().orEmpty()
                val file = File(path)
                if (path.isEmpty() || !file.isFile) {
                    return RemoteComposeBridge.BridgeResult.error(404, "字幕文件不存在")
                }
                val targetPlayer = runCatching { PlaybackSession.legacyPlayer?.player }.getOrNull()
                    ?: return RemoteComposeBridge.BridgeResult.error(409, "当前未在播放，无法挂载字幕")
                return try {
                    PlaybackSession.addSubtitle(file.name, Uri.fromFile(file).toString(), "")
                    RemoteComposeBridge.BridgeResult.ok()
                } catch (t: Throwable) {
                    RemoteComposeBridge.BridgeResult.error(500, t.message ?: "挂载字幕失败")
                }
            }

            override fun getPlaybackState(): RemoteComposeBridge.PlaybackState? {
                val p = PlaybackSession.player ?: return null
                return RemoteComposeBridge.PlaybackState(
                    true,
                    runCatching { p.isPlaying }.getOrDefault(false),
                    runCatching { PlaybackSession.positionMs() }.getOrDefault(0L),
                    runCatching { p.duration.coerceAtLeast(0L) }.getOrDefault(0L),
                    PlaybackSession.speed,
                    PlaybackSession.title,
                )
            }
        })
    }
}
