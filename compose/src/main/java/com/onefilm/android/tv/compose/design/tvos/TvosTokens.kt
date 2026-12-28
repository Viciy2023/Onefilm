package com.onefilm.android.tv.compose.design.tvos

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * tvOS 设计 token。
 *
 * 只服务 tvOS 页面，不改 [com.onefilm.android.tv.compose.design.OneFilmColors] 与 MaterialTheme，
 * 避免影响尚未迁移的页面。
 */
@Immutable
data class TvosPalette(
    val canvas: Color,
    val panel: Color,
    val sidebar: Color,
    val card: Color,
    val label: Color,
    val label2: Color,
    val label3: Color,
    val sep: Color,
    val sel: Color,
    val focus: Color,
    val focusFg: Color,
    val green: Color,
    val red: Color,
    val track: Color,
    val ring: Color,
    val segOn: Color,
    val icoBg: Color,
    val icoFg: Color,
)

/** 暗黑（默认）：纯黑画布 + #1C1C1E 面板 + 白色焦点。 */
val TvosDarkPalette = TvosPalette(
    canvas = Color(0xFF0E0E10),
    panel = Color(0xFF1C1C1E),
    sidebar = Color(0x0BFFFFFF),
    card = Color(0xFF1C1C1E),
    label = Color(0xFFF5F5F7),
    label2 = Color(0xFF9A9AA0),
    label3 = Color(0xFF8E8E93),
    sep = Color(0x1AFFFFFF),
    sel = Color(0x1AFFFFFF),
    focus = Color(0xFFFFFFFF),
    focusFg = Color(0xFF000000),
    green = Color(0xFF30D158),
    red = Color(0xFFFF6961),
    track = Color(0x1FFFFFFF),
    ring = Color(0x1AFFFFFF),
    segOn = Color(0xFF5A5A5E),
    icoBg = Color(0x1AFFFFFF),
    icoFg = Color(0xFFD1D1D6),
)

/** 简约：浅色画布 + 白色面板 + 深色焦点。 */
val TvosLightPalette = TvosPalette(
    canvas = Color(0xFFF2F2F7),
    panel = Color(0xFFFFFFFF),
    sidebar = Color(0x12787880),
    card = Color(0xFFFFFFFF),
    label = Color(0xFF1C1C1E),
    label2 = Color(0xFF636366),
    label3 = Color(0xFF8E8E93),
    sep = Color(0x243C3C43),
    sel = Color(0x141C1C1E),
    focus = Color(0xFF1C1C1E),
    focusFg = Color(0xFFFFFFFF),
    green = Color(0xFF34C759),
    red = Color(0xFFD70015),
    track = Color(0x29787880),
    ring = Color(0x1A3C3C43),
    segOn = Color(0xFFFFFFFF),
    icoBg = Color(0x141C1C1E),
    icoFg = Color(0xFF3A3A3C),
)

val LocalTvosPalette = staticCompositionLocalOf { TvosDarkPalette }

/** 当前是否为深色外观；弹层是独立窗口，需要用它重新提供主题。 */
val LocalTvosIsDark = staticCompositionLocalOf { true }

val LocalTvosCanvas = staticCompositionLocalOf { false }
val LocalTvosAppliedDensity = staticCompositionLocalOf<androidx.compose.ui.unit.Density?> { null }

@Composable
fun TvosTheme(
    darkTheme: Boolean = true,
    /**
     * 按高度对齐 1080 基准（播放器这类全屏媒体 UI 用）：
     * 超宽手机按宽度缩放会把 UI 整体放大，这里改成「1080 像素高度 = 1080 画布 dp」。
     */
    fitHeight: Boolean = false,
    /** 高度画布基准 dp（默认 1080 完全保持现状；手机触控端可传更小基准使按钮与字号等比放大）。 */
    canvasHeightDp: Float = 1080f,
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) TvosDarkPalette else TvosLightPalette
    val base = androidx.compose.ui.platform.LocalDensity.current
    val applied = LocalTvosAppliedDensity.current
    // 已有画布且密度相同就复用（正常页面嵌套用）。
    // 例外：fitHeight = true 的全屏媒体页面必须自己按「高度对齐 1080」重算，
    // 否则会沿用宿主按宽度算出的画布（TV 包在 20:9 手机上就是 1920dp 画布 → 项放大 25%）。
    if (applied != null && base.density == applied.density && !fitHeight) {
        androidx.compose.runtime.CompositionLocalProvider(
            LocalTvosPalette provides palette,
            LocalTvosIsDark provides darkTheme,
            content = content,
        )
        return
    }
    val canvasDensity = rememberTvosCanvasDensity(fitHeight, canvasHeightDp)
    // 首帧还拿不到窗口像素宽：先不组合内容，等宽度确定后一次性按 1920 画布布局。
    // 否则会先按另一套密度排一帧再纠正，详情页看起来就是「从顶部滑下来」。
    if (canvasDensity == null) {
        Box(Modifier.fillMaxSize())
        return
    }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalTvosPalette provides palette,
        LocalTvosIsDark provides darkTheme,
        LocalTvosCanvas provides true,
        LocalTvosAppliedDensity provides canvasDensity,
        androidx.compose.ui.platform.LocalDensity provides canvasDensity,
        content = content,
    )
}

/**
 * 计算 tvOS 画布密度：默认按宽度对齐 1920；[fitHeight] 为 true 时取宽/高两者的小值
 * （全屏媒体 UI 用，保证 1080p 内容的高度占比与电视一致）。
 *
 * 返回 null 表示窗口尺寸还没准备好（首帧），调用方应先不组合内容。
 * 手机端叠在播放器之外的专属控件（侧边功能键）也用它，尺寸才与控制层一致。
 */
@Composable
fun rememberTvosCanvasDensity(fitHeight: Boolean = true, canvasHeightDp: Float = 1080f): androidx.compose.ui.unit.Density? {
    val base = androidx.compose.ui.platform.LocalDensity.current
    // 取窗口像素尺寸：优先 Activity 的 window.decorView，其次 hostView.rootView，
    // 都拿不到再退回 Configuration。
    // 注意：WindowInfo.containerSize 是 Compose 1.7+ 的 API，LITE 用的 1.6.8 没有它。
    val hostView = androidx.compose.ui.platform.LocalView.current
    val config = androidx.compose.ui.platform.LocalConfiguration.current
    val context = androidx.compose.ui.platform.LocalContext.current
    // 窗口尺寸用可观察状态：手机从竖屏切到横屏时 Compose 不一定重组，
    // 只读 hostView.width 会沿用竖屏宽度（1080），画布被算成 0.22 倍，播放器 UI 整体变小。
    //
    // Dialog 场景必须优先取 Activity 的 DecorView：
    // Compose 1.6.8（LITE）不会把 usePlatformDefaultWidth=false 的 Dialog 窗口设成
    // MATCH_PARENT，窗口只有内容宽（2026-12-10 实测 635px），hostView.rootView 就是那个
    // 小窗口，回退到 Configuration 又是 Dialog 的竖屏 411dp，画布被钳到 0.22，弹层只剩 46%。
    // Activity 的 DecorView 始终是整屏尺寸；TV 上与原 rootView 尺寸相同，画布不变。
    val activityDecor = remember(context) {
        runCatching { context.findActivityOrNull()?.window?.decorView }.getOrNull()
    }
    val rootView = hostView.rootView
    // 两者取大：Activity DecorView 是全屏，rootView 可能是 Dialog 的小窗口。
    fun windowWidthPx(): Int = maxOf(activityDecor?.width ?: 0, rootView.width)
    fun windowHeightPx(): Int = maxOf(activityDecor?.height ?: 0, rootView.height)
    var hostWidth by remember(activityDecor, rootView) { mutableIntStateOf(windowWidthPx()) }
    var hostHeight by remember(activityDecor, rootView) { mutableIntStateOf(windowHeightPx()) }
    DisposableEffect(activityDecor, rootView) {
        val listener = android.view.View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            val w = windowWidthPx()
            val h = windowHeightPx()
            if (w != hostWidth) hostWidth = w
            if (h != hostHeight) hostHeight = h
        }
        rootView.addOnLayoutChangeListener(listener)
        if (activityDecor != null && activityDecor !== rootView) {
            activityDecor.addOnLayoutChangeListener(listener)
        }
        onDispose {
            rootView.removeOnLayoutChangeListener(listener)
            if (activityDecor != null && activityDecor !== rootView) {
                activityDecor.removeOnLayoutChangeListener(listener)
            }
        }
    }
    val widthPx = when {
        hostWidth > 0 -> hostWidth
        activityDecor != null && activityDecor.width > 0 -> activityDecor.width
        rootView.width > 0 -> rootView.width
        else -> (config.screenWidthDp * base.density).toInt()
    }
    val heightPx = when {
        hostHeight > 0 -> hostHeight
        activityDecor != null && activityDecor.height > 0 -> activityDecor.height
        rootView.height > 0 -> rootView.height
        else -> (config.screenHeightDp * base.density).toInt()
    }
    if (widthPx <= 0) return null
    val widthDp = widthPx.toFloat() / base.density
    val heightDp = heightPx.toFloat() / base.density
    val byWidth = widthDp / 1920f
    // 全屏媒体（播放器）取「宽高两者的小值」：16:9 上与只看高度完全等价，
    // 4:3 / 16:10 / 21:9 上不会因为只看高度而左右溢出。
    val byHeight = if (heightDp > 0f) heightDp / canvasHeightDp else byWidth
    // 下限放到 0.22：覆盖 720p 电视却报 320dpi 的盒子（宽 640dp）这类窄画布；
    // 上限放到 2.0：覆盖 4K 电视（宽 1920dp）。
    val scale = (if (fitHeight) minOf(byWidth, byHeight) else byWidth).coerceIn(0.22f, 2.0f)
    return androidx.compose.ui.unit.Density(base.density * scale, base.fontScale)
}

/** 字号层级：按 1080p 电视 2.5–3 m 观看距离放大。 */
object TvosType {
    val page = TextStyle(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp)
    val heading = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp)
    val row = TextStyle(fontSize = 26.sp, lineHeight = 32.sp)
    val value = TextStyle(fontSize = 24.sp, lineHeight = 30.sp)
    val body = TextStyle(fontSize = 22.sp, lineHeight = 28.sp)
    val small = TextStyle(fontSize = 20.sp, lineHeight = 26.sp)
    val hint = TextStyle(fontSize = 18.sp, lineHeight = 24.sp)
    val tiny = TextStyle(fontSize = 16.sp, lineHeight = 22.sp)
}

/** 布局尺寸：与 docs/tvos 的规格一致。 */
object TvosDimens {
    val safeH = 80.dp
    val safeV = 60.dp

    val panelRadius = 16.dp
    val rowHeight = 92.dp
    val switchRowHeight = 96.dp
    val segmentHeight = 52.dp
    val segmentRadius = 11.dp
    val chipHeight = 50.dp
    val buttonHeight = 60.dp
    val fieldHeight = 80.dp
    val iconChip = 32.dp
    val panelIconChip = 54.dp

    val gap = 16.dp
    val gapS = 8.dp
    val gapM = 20.dp
    val gapL = 26.dp
    val padPanel = 36.dp
}

/**
 * 从 Compose Dialog/主题包装的 Context 逐层取出宿主 Activity。
 * 弹层是独立 Window，只有 Activity 的 DecorView 才是整屏尺寸。
 */
private tailrec fun android.content.Context.findActivityOrNull(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivityOrNull()
    else -> null
}
