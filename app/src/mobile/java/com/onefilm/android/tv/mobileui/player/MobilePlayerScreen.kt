package com.onefilm.android.tv.mobileui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.onefilm.android.tv.compose.bridge.ComposeDependencies
import com.onefilm.android.tv.compose.design.KeepScreenOn
import com.onefilm.android.tv.compose.feature.player.PlaybackSession
import com.onefilm.android.tv.compose.feature.player.PlayerControls

/**
 * 手机全屏播放器是否在前台；供 PiP（后台播放设置）判断当前是否能进入画中画。
 */
object MobilePlayerState {
    @Volatile
    var active: Boolean = false
}

/**
 * 手机全屏播放器：只负责横屏/沉浸和渲染视频层；
 * 控制条、菜单、面板全部复用 TV 的 PlayerControls（host=null 时只走触摸）。
 */
@Composable
fun MobilePlayerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    // 播放/缓冲期间保持屏幕常亮，避免用户不操作时系统按超时息屏
    KeepScreenOn(PlaybackSession.isPlaying || PlaybackSession.isBuffering)

    DisposableEffect(Unit) {
        MobilePlayerState.active = true
        onDispose { MobilePlayerState.active = false }
    }

    DisposableEffect(activity) {
        val window = activity?.window
        val controller = window?.let { WindowInsetsControllerCompat(it, it.decorView) }
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        if (window != null) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            controller?.hide(WindowInsetsCompat.Type.systemBars())
            controller?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        onDispose {
            if (activity?.isChangingConfigurations != true) {
                controller?.show(WindowInsetsCompat.Type.systemBars())
                if (window != null) WindowCompat.setDecorFitsSystemWindows(window, true)
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        MobileVideoSurface(Modifier.fillMaxSize())
        PlayerControls(
            inline = false,
            onToggleFullscreen = onBack,
            onBack = onBack,
            onSelectEpisode = { index ->
                PlaybackSession.playEpisode(context, index, ComposeDependencies.playbackResolver)
            },
            onPrevious = {
                PlaybackSession.playPrevious(context, ComposeDependencies.playbackResolver)
            },
            onNext = {
                PlaybackSession.playNext(context, ComposeDependencies.playbackResolver)
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
