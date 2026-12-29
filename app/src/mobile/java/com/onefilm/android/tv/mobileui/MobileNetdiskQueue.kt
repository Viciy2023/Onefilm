package com.onefilm.android.tv.mobileui

import android.content.Context
import com.onefilm.android.tv.compose.bridge.NetdiskDrive
import com.onefilm.android.tv.compose.bridge.NetdiskEntry
import com.onefilm.android.tv.compose.bridge.NetdiskPlayback
import com.onefilm.android.tv.compose.bridge.NetdiskPlaybackSupport
import kotlinx.coroutines.launch

/**
 * 手机网盘播放队列与历史恢复（移动端专属）：
 * 队列统一存原始 entry.path 并走原生 PlaybackSession.playEpisode（选集/上下集/通知栏/预载全部生效），
 * 不再手工挂 STATE_ENDED 监听器切集；由 NetdiskPlaybackSupport 实时重解析新鲜直链。
 */
object MobileNetdiskQueue {

    suspend fun playInFolder(
        context: Context,
        clickedPlayback: NetdiskPlayback,
        clicked: NetdiskEntry,
        allEntries: List<NetdiskEntry>,
        drive: NetdiskDrive? = null,
    ): Boolean {
        // 点击时已拿到的直链若刚 resolve 成功可直接使用，但仍把目录视频建成完整队列
        return NetdiskPlaybackSupport.playEntryInFolder(
            context = context,
            clickedPlayback = clickedPlayback,
            clicked = clicked,
            currentDrive = drive,
            allEntries = allEntries,
        )
    }

    fun playSingleDirect(context: Context, playback: NetdiskPlayback, entry: NetdiskEntry) {
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
            NetdiskPlaybackSupport.playEntryInFolder(context, playback, entry, null, listOf(entry))
        }
    }

    /** 历史点击 _netdisk 卡片：遍历网盘驱动按路径重新解析真实地址并恢复历史进度与目录队列。 */
    suspend fun playFromHistoryPath(context: Context, path: String): Boolean =
        NetdiskPlaybackSupport.resumeFromHistory(context, path)
}
