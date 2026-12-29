package com.onefilm.android.tv.mobileui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.media.AudioManager
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onefilm.android.tv.compose.feature.player.PlaybackSession
import kotlinx.coroutines.delay

/**
 * 手机专属中央触控手势层（仅覆盖屏幕中央区域，不遮挡底部控制栏按钮与侧边功能键）。
 * - 左半屏上下滑：亮度；右半屏上下滑：音量；
 * - 任意半屏左右滑：拖动预览进度，松手 seek；
 * - 双击：播放/暂停。
 */
@Composable
fun MobilePlayerGestureOverlay(modifier: Modifier = Modifier, onSingleTap: () -> Unit = {}) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    var hintText by remember { mutableStateOf<String?>(null) }
    var hintStamp by remember { mutableLongStateOf(0L) }

    LaunchedEffect(hintStamp) {
        if (hintStamp > 0L) {
            delay(1_300L)
            hintText = null
        }
    }

    fun showHint(text: String) {
        hintText = text
        hintStamp = System.currentTimeMillis()
    }

    fun adjustBrightness(deltaFraction: Float) {
        val win = activity?.window ?: return
        val lp = win.attributes
        val current = if (lp.screenBrightness >= 0f) lp.screenBrightness else 0.5f
        val next = (current + deltaFraction).coerceIn(0.05f, 1.0f)
        lp.screenBrightness = next
        win.attributes = lp
        showHint("亮度 ${(next * 100).toInt()}%")
    }

    Box(
        modifier
            .fillMaxSize()
            .padding(top = 64.dp, bottom = 140.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(Modifier.fillMaxSize()) {
            // 左半屏：亮度 + 水平 seek
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(Unit) {
                        var sum = 0f
                        detectVerticalDragGestures(
                            onDragStart = { sum = 0f },
                            onDragEnd = { sum = 0f },
                            onDragCancel = { sum = 0f },
                        ) { _, dragAmount ->
                            sum += dragAmount
                            if (sum < -36f) { adjustBrightness(0.04f); sum = 0f }
                            else if (sum > 36f) { adjustBrightness(-0.04f); sum = 0f }
                        }
                    }
                    .pointerInput(Unit) {
                        var dxSum = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { dxSum = 0f },
                            onDragEnd = {
                                val dur = PlaybackSession.player?.duration?.takeIf { it > 0 } ?: return@detectHorizontalDragGestures
                                val target = PlaybackSession.positionMs() + seekDeltaMs(dxSum)
                                PlaybackSession.player?.seekTo(target.coerceIn(0L, dur))
                                dxSum = 0f
                            },
                        ) { _, dragAmount ->
                            dxSum += dragAmount
                            val dur = PlaybackSession.player?.duration?.takeIf { it > 0 } ?: return@detectHorizontalDragGestures
                            val target = (PlaybackSession.positionMs() + seekDeltaMs(dxSum)).coerceIn(0L, dur)
                            showHint("跳至 ${formatTime(target)} / ${formatTime(dur)}")
                        }
                    }
                    .pointerInput(Unit) {
                        // 左半屏双击快退 10s；单击唤起/隐藏控制栏
                        detectTapGestures(
                            onTap = { onSingleTap() },
                            onDoubleTap = {
                                PlaybackSession.seekBy(-10_000L)
                                showHint("-10s")
                            },
                        )
                    }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val longPress = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                            val previousSpeed = runCatching { PlaybackSession.player?.playbackParameters?.speed }.getOrNull()
                                ?.takeIf { it > 0f } ?: PlaybackSession.speed
                            PlaybackSession.updateSpeed(2f)
                            showHint("2.0x")
                            try {
                                waitForUpOrCancellation()
                            } finally {
                                PlaybackSession.updateSpeed(previousSpeed)
                                showHint("恢复 ${PlaybackSession.speedText(previousSpeed)}")
                            }
                        }
                    },
            )
            // 右半屏：音量 + 水平 seek
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(Unit) {
                        var sum = 0f
                        detectVerticalDragGestures(
                            onDragStart = { sum = 0f },
                            onDragEnd = { sum = 0f },
                            onDragCancel = { sum = 0f },
                        ) { _, dragAmount ->
                            sum += dragAmount
                            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                            if (sum < -40f) {
                                audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0)
                                showHint("音量 ${audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)}/$maxVol")
                                sum = 0f
                            } else if (sum > 40f) {
                                audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0)
                                showHint("音量 ${audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)}/$maxVol")
                                sum = 0f
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        var dxSum = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { dxSum = 0f },
                            onDragEnd = {
                                val dur = PlaybackSession.player?.duration?.takeIf { it > 0 } ?: return@detectHorizontalDragGestures
                                val target = PlaybackSession.positionMs() + seekDeltaMs(dxSum)
                                PlaybackSession.player?.seekTo(target.coerceIn(0L, dur))
                                dxSum = 0f
                            },
                        ) { _, dragAmount ->
                            dxSum += dragAmount
                            val dur = PlaybackSession.player?.duration?.takeIf { it > 0 } ?: return@detectHorizontalDragGestures
                            val target = (PlaybackSession.positionMs() + seekDeltaMs(dxSum)).coerceIn(0L, dur)
                            showHint("跳至 ${formatTime(target)} / ${formatTime(dur)}")
                        }
                    }
                    .pointerInput(Unit) {
                        // 右半屏双击快进 10s；单击唤起/隐藏控制栏
                        detectTapGestures(
                            onTap = { onSingleTap() },
                            onDoubleTap = {
                                PlaybackSession.seekBy(10_000L)
                                showHint("+10s")
                            },
                        )
                    }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val longPress = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                            val previousSpeed = runCatching { PlaybackSession.player?.playbackParameters?.speed }.getOrNull()
                                ?.takeIf { it > 0f } ?: PlaybackSession.speed
                            PlaybackSession.updateSpeed(2f)
                            showHint("2.0x")
                            try {
                                waitForUpOrCancellation()
                            } finally {
                                PlaybackSession.updateSpeed(previousSpeed)
                                showHint("恢复 ${PlaybackSession.speedText(previousSpeed)}")
                            }
                        }
                    },
            )
        }

        hintText?.let { text ->
            Box(
                Modifier
                    .background(Color.Black.copy(alpha = 0.62f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Text(text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

private fun seekDeltaMs(dxPx: Float): Long = (dxPx * 120L).toLong() // 每滑 100px 约 12 秒

internal fun formatMobileGestureTime(ms: Long): String {
    val sec = (ms / 1000L).coerceAtLeast(0L)
    val h = sec / 3600L
    val m = (sec % 3600L) / 60L
    val s = sec % 60L
    return if (h > 0L) "%02d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

private fun formatTime(ms: Long): String = formatMobileGestureTime(ms)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
