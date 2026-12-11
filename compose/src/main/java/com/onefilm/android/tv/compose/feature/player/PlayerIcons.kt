package com.onefilm.android.tv.compose.feature.player

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

enum class PlayerGlyph {
    Play, Pause, Previous, Next, Fullscreen, ExitFullscreen, More, Episodes, Back, Subtitle, Audio,
}

/** 纯 Canvas 图标，避免依赖图标字体在部分设备缺字。 */
@Composable
fun PlayerIcon(
    glyph: PlayerGlyph,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = size.minDimension * 0.09f)
        when (glyph) {
            PlayerGlyph.Play -> {
                drawPath(
                    roundedPolygon(
                        w, h,
                        listOf(0.3605f to 0.2345f, 0.7790f to 0.5f, 0.3605f to 0.7655f),
                    ),
                    tint,
                )
            }
            PlayerGlyph.Pause -> {
                val radius = androidx.compose.ui.geometry.CornerRadius(w * 0.0896f)
                drawRoundRect(
                    tint,
                    topLeft = Offset(w * 0.2625f, h * 0.225f),
                    size = Size(w * 0.1792f, h * 0.55f),
                    cornerRadius = radius,
                )
                drawRoundRect(
                    tint,
                    topLeft = Offset(w * 0.5583f, h * 0.225f),
                    size = Size(w * 0.1792f, h * 0.55f),
                    cornerRadius = radius,
                )
            }
            PlayerGlyph.Previous -> {
                drawRoundRect(
                    tint,
                    topLeft = Offset(w * 0.2167f, h * 0.25f),
                    size = Size(w * 0.0917f, h * 0.5f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.0458f),
                )
                drawPath(
                    roundedPolygon(
                        w, h,
                        listOf(0.7810f to 0.2390f, 0.3670f to 0.5f, 0.7810f to 0.7610f),
                    ),
                    tint,
                )
            }
            PlayerGlyph.Next -> {
                drawPath(
                    roundedPolygon(
                        w, h,
                        listOf(0.2190f to 0.2390f, 0.6330f to 0.5f, 0.2190f to 0.7610f),
                    ),
                    tint,
                )
                drawRoundRect(
                    tint,
                    topLeft = Offset(w * 0.6917f, h * 0.25f),
                    size = Size(w * 0.0917f, h * 0.5f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.0458f),
                )
            }
            PlayerGlyph.Fullscreen, PlayerGlyph.ExitFullscreen -> {
                // Apple tvOS / SF Symbols 造型：圆头线端 + 圆角连接。
                // 进入=四角在外、手臂朝内；退出=四角在内、手臂朝外。
                val enter = glyph == PlayerGlyph.Fullscreen
                val inset = if (enter) 0.2083f else 0.375f
                val len = 0.2083f
                val cap = androidx.compose.ui.graphics.StrokeCap.Round
                val l = w * inset
                val t = h * inset
                val r = w * (1f - inset)
                val b = h * (1f - inset)
                val sx = w * len
                val sy = h * len
                if (enter) {
                    drawLine(tint, Offset(l, t), Offset(l + sx, t), strokeWidth = stroke.width, cap = cap)
                    drawLine(tint, Offset(l, t), Offset(l, t + sy), strokeWidth = stroke.width, cap = cap)
                    drawLine(tint, Offset(r, t), Offset(r - sx, t), strokeWidth = stroke.width, cap = cap)
                    drawLine(tint, Offset(r, t), Offset(r, t + sy), strokeWidth = stroke.width, cap = cap)
                    drawLine(tint, Offset(l, b), Offset(l + sx, b), strokeWidth = stroke.width, cap = cap)
                    drawLine(tint, Offset(l, b), Offset(l, b - sy), strokeWidth = stroke.width, cap = cap)
                    drawLine(tint, Offset(r, b), Offset(r - sx, b), strokeWidth = stroke.width, cap = cap)
                    drawLine(tint, Offset(r, b), Offset(r, b - sy), strokeWidth = stroke.width, cap = cap)
                } else {
                    drawLine(tint, Offset(l, t), Offset(l - sx, t), strokeWidth = stroke.width, cap = cap)
                    drawLine(tint, Offset(l, t), Offset(l, t - sy), strokeWidth = stroke.width, cap = cap)
                    drawLine(tint, Offset(r, t), Offset(r + sx, t), strokeWidth = stroke.width, cap = cap)
                    drawLine(tint, Offset(r, t), Offset(r, t - sy), strokeWidth = stroke.width, cap = cap)
                    drawLine(tint, Offset(l, b), Offset(l - sx, b), strokeWidth = stroke.width, cap = cap)
                    drawLine(tint, Offset(l, b), Offset(l, b + sy), strokeWidth = stroke.width, cap = cap)
                    drawLine(tint, Offset(r, b), Offset(r + sx, b), strokeWidth = stroke.width, cap = cap)
                    drawLine(tint, Offset(r, b), Offset(r, b + sy), strokeWidth = stroke.width, cap = cap)
                }
            }
            PlayerGlyph.More -> {
                val radius = w * 0.10f
                drawCircle(tint, radius, Offset(w * 0.24f, h * 0.5f))
                drawCircle(tint, radius, Offset(w * 0.5f, h * 0.5f))
                drawCircle(tint, radius, Offset(w * 0.76f, h * 0.5f))
            }
            PlayerGlyph.Episodes -> {
                val cell = w * 0.28f
                val gap = w * 0.12f
                val start = w * 0.16f
                for (row in 0..1) {
                    for (col in 0..1) {
                        drawRoundRect(
                            color = tint,
                            topLeft = Offset(start + col * (cell + gap), start + row * (cell + gap)),
                            size = Size(cell, cell),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.04f),
                        )
                    }
                }
            }
            PlayerGlyph.Back -> {
                drawLine(tint, Offset(w * 0.62f, h * 0.24f), Offset(w * 0.36f, h * 0.5f), stroke.width)
                drawLine(tint, Offset(w * 0.36f, h * 0.5f), Offset(w * 0.62f, h * 0.76f), stroke.width)
            }
            PlayerGlyph.Subtitle -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.16f, h * 0.26f),
                    size = Size(w * 0.68f, h * 0.48f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.08f),
                    style = stroke,
                )
                drawLine(tint, Offset(w * 0.28f, h * 0.52f), Offset(w * 0.46f, h * 0.52f), stroke.width * 0.8f)
                drawLine(tint, Offset(w * 0.54f, h * 0.52f), Offset(w * 0.72f, h * 0.52f), stroke.width * 0.8f)
                drawLine(tint, Offset(w * 0.28f, h * 0.64f), Offset(w * 0.62f, h * 0.64f), stroke.width * 0.8f)
            }
            PlayerGlyph.Audio -> {
                val path = Path().apply {
                    moveTo(w * 0.18f, h * 0.38f)
                    lineTo(w * 0.34f, h * 0.38f)
                    lineTo(w * 0.50f, h * 0.24f)
                    lineTo(w * 0.50f, h * 0.76f)
                    lineTo(w * 0.34f, h * 0.62f)
                    lineTo(w * 0.18f, h * 0.62f)
                    close()
                }
                drawPath(path, tint)
                drawArc(
                    color = tint,
                    startAngle = -55f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = Offset(w * 0.46f, h * 0.30f),
                    size = Size(w * 0.36f, h * 0.40f),
                    style = stroke,
                )
                drawArc(
                    color = tint.copy(alpha = 0.6f),
                    startAngle = -55f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = Offset(w * 0.54f, h * 0.20f),
                    size = Size(w * 0.32f, h * 0.60f),
                    style = stroke,
                )
            }
        }
    }
}

/**
 * 圆角多边形：从每个顶点沿两边各退 [round] 比例，再用贝塞尔收角。
 * 播放 / 上一集 / 下一集的三角形用它绘制，避免 Canvas 里出现尖角。
 */
private fun roundedPolygon(
    w: Float,
    h: Float,
    points: List<Pair<Float, Float>>,
    round: Float = 0.30f,
): Path {
    val pts = points.map { Offset(it.first * w, it.second * h) }
    val path = Path()
    val n = pts.size
    for (i in 0 until n) {
        val prev = pts[(i - 1 + n) % n]
        val cur = pts[i]
        val next = pts[(i + 1) % n]
        val p1 = Offset(cur.x + (prev.x - cur.x) * round, cur.y + (prev.y - cur.y) * round)
        val p2 = Offset(cur.x + (next.x - cur.x) * round, cur.y + (next.y - cur.y) * round)
        if (i == 0) path.moveTo(p1.x, p1.y) else path.lineTo(p1.x, p1.y)
        // 二次贝塞尔转三次：控制点取 p1→cur、p2→cur 的 2/3 处
        val c1 = Offset(p1.x + (cur.x - p1.x) * 2f / 3f, p1.y + (cur.y - p1.y) * 2f / 3f)
        val c2 = Offset(p2.x + (cur.x - p2.x) * 2f / 3f, p2.y + (cur.y - p2.y) * 2f / 3f)
        path.cubicTo(c1.x, c1.y, c2.x, c2.y, p2.x, p2.y)
    }
    path.close()
    return path
}
