package com.onefilm.android.tv.compose.design.component

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import com.onefilm.android.tv.core.ui.SplashLettersRenderer
import kotlin.math.min

/**
 * 跳动字母 LOGO，App 启动页与直播启动页共用同一套绘制实现
 * （{@link SplashLettersRenderer}，与原生 View 版本逐像素一致）。
 *
 * <p>字母框尺寸按 16:9 舞台宽度的 29.11% 计算并在容器内居中：
 * 1080p 下即 559x205 像素、屏幕正中。
 *
 * <p>用 withFrameNanos 自走帧循环计时，不依赖系统「动画时长缩放」——
 * 部分电视把它设为 0，Compose 的动画会直接跳到终点。
 */
@Composable
fun SplashLetterLogo(
    variant: SplashLettersRenderer.Variant,
    modifier: Modifier = Modifier,
) {
    val renderer = remember(variant) { SplashLettersRenderer(variant) }
    var elapsedMs by remember(variant) { mutableLongStateOf(0L) }
    var laidOutWidth by remember(variant) { mutableFloatStateOf(0f) }

    LaunchedEffect(variant) {
        var startNanos = 0L
        while (true) {
            var finished = false
            withFrameNanos { now ->
                if (startNanos == 0L) {
                    startNanos = now
                }
                val ms = (now - startNanos) / 1_000_000L
                elapsedMs = ms.coerceAtMost(SplashLettersRenderer.TOTAL_DURATION_MS)
                finished = ms >= SplashLettersRenderer.TOTAL_DURATION_MS
            }
            if (finished) break
        }
    }

    Canvas(modifier) {
        val stageWidth = min(size.width, size.height * 16f / 9f)
        val boxWidth = stageWidth * SplashLettersRenderer.widthRatio()
        if (boxWidth > 0f && boxWidth != laidOutWidth) {
            laidOutWidth = boxWidth
            renderer.layout(boxWidth)
        }
        val boxHeight = SplashLettersRenderer.boxHeight(boxWidth)
        translate(left = (size.width - boxWidth) / 2f, top = (size.height - boxHeight) / 2f) {
            drawIntoCanvas { canvas -> renderer.draw(canvas.nativeCanvas, elapsedMs) }
        }
    }
}
