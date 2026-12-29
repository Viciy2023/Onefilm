package com.onefilm.android.tv.mobileui.live

import androidx.media3.common.Player
import com.onefilm.android.tv.service.MobileLiveMediaService

/**
 * 手机竖屏直播活跃播放器注册表（仅 Mobile 使用，TV/LITE 不引用）：
 * 让 [com.onefilm.android.tv.ui.activity.MobileComposeActivity] 的 Home/后台/PiP 策略
 * 与前台媒体通知能作用到 forceStandalone 独立直播播放器，而不影响点播 PlaybackSession。
 */
object MobileLivePlaybackRegistry {

    interface Handle {
        val player: Player?
        val isPlaying: Boolean
        val channelTitle: String
        fun togglePlayPause()
        fun pause()
        fun previousChannel()
        fun nextChannel()
    }

    @Volatile
    private var activeHandle: Handle? = null

    @Volatile
    var pipSessionActive: Boolean = false

    val active: Handle?
        get() = activeHandle

    fun register(handle: Handle) {
        activeHandle = handle
        MobileLiveMediaService.startOrRefresh(handle)
    }

    fun unregister(handle: Handle) {
        if (activeHandle === handle) {
            activeHandle = null
            pipSessionActive = false
            MobileLiveMediaService.stop()
        }
    }

    fun pauseActive(): Boolean {
        val h = activeHandle ?: return false
        runCatching { h.pause() }
        return true
    }
}
