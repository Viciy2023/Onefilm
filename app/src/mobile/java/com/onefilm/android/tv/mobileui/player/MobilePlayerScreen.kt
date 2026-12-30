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
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
    // 听剧/后台音频模式（R2D-093）：临时开启后台播放并盖主题色海报控制遮罩，退出/onDispose 恢复原后台设置
    var listenMode by remember { mutableStateOf(false) }
    val savedBgModeHolder = remember { intArrayOf(-1) }

    fun exitListenMode() {
        if (savedBgModeHolder[0] >= 0) {
            runCatching { ComposeDependencies.settingsDataSource.setBackground(savedBgModeHolder[0]) }
            savedBgModeHolder[0] = -1
        }
        listenMode = false
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }

    LaunchedEffect(listenMode) {
        if (listenMode) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }

    // 锁屏时收起控制条：解锁按钮常驻在遮罩里，不会因此锁死。
    LaunchedEffect(locked) {
        if (locked) chromeHost.hideControls()
    }

    // 播放/缓冲期间保持屏幕常亮，避免用户不操作时系统按超时息屏（听剧模式下允许熄屏节省电量）
    KeepScreenOn(!listenMode && (PlaybackSession.isPlaying || PlaybackSession.isBuffering))

    DisposableEffect(Unit) {
        MobilePlayerState.active = true
        onDispose {
            MobilePlayerState.active = false
            if (savedBgModeHolder[0] >= 0) {
                runCatching { ComposeDependencies.settingsDataSource.setBackground(savedBgModeHolder[0]) }
                savedBgModeHolder[0] = -1
            }
        }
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
            // 与 TV 端 PlayerControls 默认画布一致（1080f）：原先 640f 会让手机底栏整体放大约 1.69 倍
            canvasHeightDp = 1080f,
        )
        // 未锁屏且没有选集/倍速等面板打开时叠加手势层：面板打开时必须让出点击与滑动给面板本身
        if (!listenMode && !locked && !chromeHost.overlayOpen) {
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

        // 听剧入口胶囊：左边缘不遮挡中间画面手势与控制栏按钮，热区足够点击
        if (!listenMode && !locked) {
            val entryColors = com.onefilm.android.tv.mobileui.design.rememberMobileColors()
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 4.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(entryColors.card.copy(alpha = 0.94f))
                    .clickable {
                        if (savedBgModeHolder[0] < 0) {
                            savedBgModeHolder[0] = runCatching { ComposeDependencies.settingsDataSource.backgroundMode() }.getOrDefault(0)
                            runCatching { ComposeDependencies.settingsDataSource.setBackground(1) }
                        }
                        listenMode = true
                    }
                    .padding(horizontal = 10.dp, vertical = 12.dp),
            ) {
                Text("听剧", color = entryColors.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // 听剧模式全屏遮罩：所有颜色取 rememberMobileColors / MaterialTheme 跟随 App 主题，不硬编码暗色（红线 3）
        if (listenMode) {
            val colors = com.onefilm.android.tv.mobileui.design.rememberMobileColors()
            BackHandler(enabled = true) { exitListenMode() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.page)
                    .clickable(
                        indication = null,
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    ) {}
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(140.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.card),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!PlaybackSession.poster.isNullOrBlank()) {
                            coil.compose.AsyncImage(
                                model = PlaybackSession.poster,
                                contentDescription = PlaybackSession.title,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                            )
                        } else {
                            Text("♪", color = colors.text2, fontSize = 44.sp)
                        }
                    }
                    Text(
                        text = PlaybackSession.title.ifBlank { "正在听剧" },
                        color = colors.text,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "可熄屏或按 Home 后台继续收听",
                        color = colors.text2,
                        fontSize = 13.sp,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        com.onefilm.android.tv.mobileui.design.MobileButton(
                            text = "上一集",
                            modifier = Modifier.weight(1f),
                            height = 48.dp,
                            style = com.onefilm.android.tv.mobileui.design.MobileButtonStyle.Secondary,
                            onClick = { PlaybackSession.playPrevious(context, ComposeDependencies.playbackResolver) },
                        )
                        com.onefilm.android.tv.mobileui.design.MobileButton(
                            text = if (PlaybackSession.isPlaying) "暂停" else "播放",
                            modifier = Modifier.weight(1.2f),
                            height = 48.dp,
                            onClick = { PlaybackSession.toggle() },
                        )
                        com.onefilm.android.tv.mobileui.design.MobileButton(
                            text = "下一集",
                            modifier = Modifier.weight(1f),
                            height = 48.dp,
                            style = com.onefilm.android.tv.mobileui.design.MobileButtonStyle.Secondary,
                            onClick = { PlaybackSession.playNext(context, ComposeDependencies.playbackResolver) },
                        )
                    }
                    // 睡眠定时（15/30 分钟/关闭）直接复用 PlaybackSession 会话定时器
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        listOf(0 to "定时关", 15 to "15分", 30 to "30分").forEach { (mins, label) ->
                            val selected = when (mins) {
                                0 -> PlaybackSession.sleepTimerLabel.isBlank() && !PlaybackSession.sleepStopAfterEpisodeEnabled
                                else -> PlaybackSession.sleepTimerLabel.removeSuffix("m") == mins.toString()
                            }
                            com.onefilm.android.tv.mobileui.design.MobileButton(
                                text = label,
                                modifier = Modifier.weight(1f),
                                height = 44.dp,
                                style = if (selected) com.onefilm.android.tv.mobileui.design.MobileButtonStyle.Primary else com.onefilm.android.tv.mobileui.design.MobileButtonStyle.Secondary,
                                onClick = { PlaybackSession.setSleepTimerMinutes(mins) },
                            )
                        }
                    }
                    com.onefilm.android.tv.mobileui.design.MobileButton(
                        text = "退出听剧模式",
                        modifier = Modifier.fillMaxWidth(),
                        height = 48.dp,
                        style = com.onefilm.android.tv.mobileui.design.MobileButtonStyle.Secondary,
                        onClick = { exitListenMode() },
                    )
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
