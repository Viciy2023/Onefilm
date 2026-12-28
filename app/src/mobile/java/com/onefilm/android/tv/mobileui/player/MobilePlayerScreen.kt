package com.onefilm.android.tv.mobileui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.onefilm.android.tv.compose.bridge.ComposeDependencies
import com.onefilm.android.tv.compose.design.KeepScreenOn
import com.onefilm.android.tv.compose.design.tvos.rememberTvosCanvasDensity
import com.onefilm.android.tv.compose.feature.player.PlaybackSession
import com.onefilm.android.tv.compose.feature.player.PlayerControls

/**
 * 手机全屏播放器是否在前台；供 PiP（后台播放设置）判断当前是否能进入画中画。
 */
object MobilePlayerState {
    @Volatile
    var active: Boolean = false
    @Volatile
    var inPipSession: Boolean = false
}

/**
 * 手机全屏播放器：只负责横屏/沉浸和渲染视频层；
 * 控制条、菜单、面板全部复用 TV 的 PlayerControls（host=null 时只走触摸）。
 */
@Composable
fun MobilePlayerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val chromeHost = remember { MobilePlayerChromeHost() }
    var locked by remember { mutableStateOf(false) }

    // 锁屏时收起控制条：解锁按钮常驻在遮罩里，不会因此锁死。
    LaunchedEffect(locked) {
        if (locked) chromeHost.hideControls()
    }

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
            host = chromeHost,
            modifier = Modifier.fillMaxSize(),
            canvasHeightDp = 640f,
        )
        // 未锁屏时叠加手机专属触控手势层（中央区域亮度/音量/滑动进度/双击），侧键与解锁层在其上方
        if (!locked) {
            MobilePlayerGestureOverlay(onSingleTap = { chromeHost.toggleControlsOrClosePanel() })
        }
        // 手机专属：右侧锁屏 / 旋转，叠在共享控制层之上（TV 端不显示）。
        // 用与播放器相同的画布密度，按钮才与直播端同一尺寸（96dp = 96px）。
        val canvasDensity = rememberTvosCanvasDensity(fitHeight = true)
        if (canvasDensity != null) {
            val sideModifier = Modifier.align(Alignment.CenterEnd)
            CompositionLocalProvider(LocalDensity provides canvasDensity) {
                MobilePlayerSideActions(
                    host = chromeHost,
                    locked = locked,
                    onToggleLock = { locked = !locked },
                    onRotate = {
                        val current = activity?.requestedOrientation
                        activity?.requestedOrientation =
                            if (current == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE) {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            }
                    },
                    modifier = sideModifier,
                )
                if (locked) {
                    // 锁屏时拦截系统返回：只消费返回键保持锁屏，绝不退出播放页（防误触破锁）
                    androidx.activity.compose.BackHandler(enabled = true) { }
                    MobilePlayerLockLayer { locked = false }
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
