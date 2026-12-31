package com.onefilm.android.tv.ui.activity

import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import com.onefilm.android.tv.compose.bridge.ComposeDependencies
import com.onefilm.android.tv.compose.design.OneFilmTheme
import com.onefilm.android.tv.compose.design.PosterStyleController
import com.onefilm.android.tv.compose.design.ThemeController
import com.onefilm.android.tv.compose.feature.player.PlaybackSession
import com.onefilm.android.tv.mobileui.MobileApp
import com.onefilm.android.tv.mobileui.live.MobileLivePlaybackRegistry
import com.onefilm.android.tv.mobileui.player.MobilePlayerState

/** Mobile-only Compose host: portrait, touch-first, isolated from the TV Compose host. */
class MobileComposeActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(com.github.catvod.utils.LocaleManager.wrap(newBase))
    }

    /**
     * 后台播放设置：0=关（暂停），1=后台继续播放，2=画中画。
     * 与 TV 宿主 [com.onefilm.android.tv.compose.host.ComposeMainActivity] 使用同一套判断。
     */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        var mode = 2
        try {
            mode = ComposeDependencies.settingsDataSource.backgroundMode()
        } catch (ignored: Throwable) {
            // 设置读取失败时保持默认（画中画）。
        }
        val live = MobileLivePlaybackRegistry.active
        if (mode == 0) {
            PlaybackSession.pause()
            live?.pause()
            return
        }
        if (mode == 1) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        if (isInPictureInPictureMode) return
        val liveActive = live != null && (live.isPlaying || live.player != null)
        // 允许 PiP 的后台模式下，详情小窗/竖屏直播按 Home 也尝试进入画中画
        if (!MobilePlayerState.active && !PlaybackSession.isPlaying && !liveActive) return
        try {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            if (enterPictureInPictureMode(params) && liveActive) {
                MobileLivePlaybackRegistry.pipSessionActive = true
            }
        } catch (ignored: Throwable) {
            // 部分设备/系统版本不支持时忽略。
        }
    }

    override fun onStop() {
        super.onStop()
        // PiP 被用户点关闭叉掉后进入 onStop 且不再处于 PiP 模式时停止出声
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !isInPictureInPictureMode) {
            val inPipBefore = MobilePlayerState.inPipSession
            if (inPipBefore) {
                MobilePlayerState.inPipSession = false
                PlaybackSession.pause()
            }
            if (MobileLivePlaybackRegistry.pipSessionActive) {
                MobileLivePlaybackRegistry.pipSessionActive = false
                MobileLivePlaybackRegistry.pauseActive()
            }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode)
        MobilePlayerState.inPipSession = isInPictureInPictureMode
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.onefilm.android.tv.compose.bridge.LanguageBridge.current =
            { com.github.catvod.utils.LocaleManager.get() }
        com.onefilm.android.tv.compose.bridge.LanguageBridge.labelOf =
            { com.github.catvod.utils.LocaleManager.label(it) }
        com.onefilm.android.tv.compose.bridge.LanguageBridge.tags =
            { com.github.catvod.utils.LocaleManager.TAGS.toList() }
        com.onefilm.android.tv.compose.bridge.LanguageBridge.apply = { tag ->
            com.github.catvod.utils.LocaleManager.set(tag)
            com.onefilm.android.tv.compose.bridge.HomeFeedCache.feed = null
            recreate()
        }
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        // Android 13+ 请求通知权限（拒绝不影响播放，仅影响普通状态通知）
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            runCatching { requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1001) }
        }
        // Android 16/17（API 36+）本地网络权限：Mobile targetSdk=37 未授权时系统静默丢弃局域网 TCP 包，
        // 导致内网接口（http://192.168.x.x）OkHttp 卡满看门狗超时（TV 因 targetSdk=28 豁免不受影响）。
        // 用字符串字面量避免新 SDK 权限常量引用；拒绝时不影响公网源使用。
        if (Build.VERSION.SDK_INT >= 36 &&
            androidx.core.content.ContextCompat.checkSelfPermission(this, "android.permission.ACCESS_LOCAL_NETWORK") != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            runCatching { requestPermissions(arrayOf("android.permission.ACCESS_LOCAL_NETWORK"), 1003) }
        }
        // 播放历史写入依赖这个桥接：TV 宿主在 setContent 里设置，手机宿主此前漏了，导致历史页一直为空。
        PlaybackSession.historyStore = ComposeDependencies.playbackHistoryStore
        PosterStyleController.apply(ComposeDependencies.settingsDataSource.load().posterStyle)
        setContent {
            ThemeController.apply(ComposeDependencies.settingsDataSource.load().themeMode)
            val dark = when (ThemeController.mode) {
                0 -> false
                1 -> true
                else -> isSystemInDarkTheme()
            }
            OneFilmTheme(darkTheme = dark) {
                MobileApp()
            }
        }
    }
}
