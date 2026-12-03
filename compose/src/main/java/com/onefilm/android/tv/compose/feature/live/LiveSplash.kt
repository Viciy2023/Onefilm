package com.onefilm.android.tv.compose.feature.live

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onefilm.android.tv.compose.R

/**
 * 直播启动页：浅灰底 + LOGO + 循环彩虹进度条 +「正在启动直播，请稍候」。
 * 只在首次进入直播、还没有出现画面时显示，首帧到达后由上层淡出。
 */
@Composable
fun LiveSplash(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFD9D9DE)),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.live_splash_logo),
            contentDescription = null,
            modifier = Modifier.size(160.dp),
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 56.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SplashProgressBar(width = 260.dp, height = 6.dp)
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.live_splash_loading),
                color = Color(0xFF4A4A4F),
                fontSize = 14.sp,
            )
        }
    }
}

/**
 * 与 App 启动页同款的循环彩条。
 *
 * 用 withFrameNanos 自走帧循环，不依赖系统动画时长设置（部分电视/手机会把动画缩放设为 0，
 * 那样 Compose 的 infiniteTransition 会停在终点，看起来就是一条不动或全空的条）。
 */
@Composable
private fun SplashProgressBar(width: Dp, height: Dp) {
    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                val seconds = (now - last) / 1_000_000_000f
                last = now
                phase = (phase + seconds / 1.2f) % 1f
            }
        }
    }

    val colors = listOf(
        Color(0xFFFF5252),
        Color(0xFFFFB300),
        Color(0xFFFFEB3B),
        Color(0xFF4CAF50),
        Color(0xFF29B6F6),
        Color(0xFF7C4DFF),
    )

    Canvas(modifier = Modifier.size(width, height)) {
        val radius = size.height / 2f
        val track = Path().apply {
            addRoundRect(
                RoundRect(
                    left = 0f,
                    top = 0f,
                    right = size.width,
                    bottom = size.height,
                    cornerRadius = CornerRadius(radius, radius),
                ),
            )
        }
        drawPath(track, color = Color.White.copy(alpha = 0.62f))

        val bandWidth = size.width * 0.45f
        val travel = size.width + bandWidth
        val left = phase * travel - bandWidth
        val brush = Brush.horizontalGradient(
            colors = colors,
            startX = left,
            endX = left + bandWidth,
        )

        clipPath(track) {
            drawRect(
                brush = brush,
                topLeft = Offset(left, 0f),
                size = Size(bandWidth, size.height),
            )
        }
    }
}
