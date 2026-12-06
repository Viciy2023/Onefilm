package com.onefilm.android.tv.compose.design.tvos

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onefilm.android.tv.compose.bridge.ComposeDependencies
import com.onefilm.android.tv.compose.bridge.TvosWallpaperOption
import java.util.Locale

/**
 * 第三栏预览组件（S4.2a）。
 *
 * 规格来源：`docs/tvos/2026-12-05-settings-tvos.md` §2 / §13、`.shots/preview/settings-tv-tvos.html`
 * 的 `.pvframe`（16:9、圆角 16、1px 内描边）与 `pvSplash` / `pvTheme` / `pvPoster`。
 *
 * 预览全部只读：不写 Prefs、不触发下载；点击仍由调用方通过 onSelect 走真实 setter。
 */

/** 16:9 预览框：圆角 16 + 1px 内描边（白色 6% / 黑色 8%）。 */
@Composable
fun TvosPreviewFrame(
    modifier: Modifier = Modifier,
    background: Color = Color(0xFF0B0B0C),
    lightBorder: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 720.dp)
            .aspectRatio(16f / 9f)
            .clip(shape)
            .background(background, shape)
            .border(1.dp, if (lightBorder) Color(0x14000000) else Color(0x0FFFFFFF), shape),
        content = content,
    )
}

/** 预览下方说明文字（设计 `.pvhint`，17 → 15sp）。 */
@Composable
fun TvosPreviewHint(text: String, modifier: Modifier = Modifier) {
    val p = LocalTvosPalette.current
    Text(
        text = text,
        modifier = modifier.fillMaxWidth().padding(top = 10.dp),
        style = TvosType.hint.copy(fontSize = 15.sp),
        color = p.label2,
    )
}

/**
 * 启动页预览：点播 = 白底 OneFilm 字母，直播 = 深底 OneTV 字母。
 *
 * 字母用宿主注入的 `drawSplashLetters` 按真实字形绘制（与启动页同一个 `SplashLettersRenderer`），
 * 不是用系统字体拼字，所以和真机启动页一致。
 */
@Composable
fun TvosSplashPreview(live: Boolean, modifier: Modifier = Modifier) {
    val p = LocalTvosPalette.current
    val catalog = ComposeDependencies.tvosCatalog
    val variant = if (live) 1 else 0
    val fg = if (live) Color.White else Color(0xFF1C1C1E)
    TvosPreviewFrame(
        modifier = modifier,
        background = if (live) Color(0xFF1C1C1E) else Color.White,
        lightBorder = !live,
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                // 字母框按设计宽高比 559:205；预览里放大到框宽 55%，便于远距离看清字形。
                val lettersW = maxWidth * 0.55f
                val lettersH = lettersW * (205f / 559f)
                if (catalog != null) {
                    Canvas(Modifier.width(lettersW).height(lettersH)) {
                        runCatching {
                            catalog.drawSplashLetters(drawContext.canvas.nativeCanvas, size.width, variant)
                        }
                    }
                } else {
                    Text(
                        text = if (live) "ONETV" else "ONEFILM",
                        style = TvosType.heading.copy(fontSize = 30.sp, fontWeight = FontWeight.Black),
                        color = fg,
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            // 进度条：设计 `.splbar` 300×8，彩虹 38%。
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val barW = maxWidth * 0.42f
                Box(
                    modifier = Modifier
                        .width(barW)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (live) Color(0x24FFFFFF) else Color(0xFFECECF1)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.38f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color(0xFFFF3B30),
                                        Color(0xFFFF9500),
                                        Color(0xFFFFCC00),
                                        Color(0xFF34C759),
                                        Color(0xFF32ADE6),
                                        Color(0xFF5856D6),
                                    ),
                                ),
                            ),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = if (live) "正在连接直播…" else "正在加载…",
                style = TvosType.hint.copy(fontSize = 13.sp),
                color = if (live) Color(0x8CFFFFFF) else Color(0xFF8E8E93),
            )
        }
    }
    TvosPreviewHint(
        text = if (live) "直播启动页 → ONETV ｜ 深色舞台，500ms 字母动画" else "点播启动页 → ONEFILM ｜ 白色舞台，500ms 字母动画",
    )
}

/** 首页外观 mock（设计 `tv(mode)`）：顶栏 + hero + 4 张海报。 */
@Composable
private fun TvosThemeMock(dark: Boolean, modifier: Modifier = Modifier) {
    val bg = if (dark) Color.Black else Color(0xFFF2F2F7)
    val fg = if (dark) Color.White else Color(0xFF1C1C1E)
    val card = if (dark) Color(0xFF1C1C1E) else Color.White
    val focus = if (dark) Color.White else Color(0xFF1C1C1E)
    val focusFg = if (dark) Color.Black else Color.White
    val edge = if (dark) Color(0x12FFFFFF) else Color(0x12000000)
    val posters = listOf(
        Color(0xFF3A4450),
        Color(0xFF553C45),
        Color(0xFF38514A),
        Color(0xFF4E4637),
    )
    BoxWithConstraints(
        modifier = modifier.fillMaxSize().background(bg),
    ) {
        val s = (maxWidth.value / 720f).coerceIn(0.5f, 1.6f)
        Column(Modifier.fillMaxSize().padding(16.dp * s, 14.dp * s), verticalArrangement = Arrangement.spacedBy(12.dp * s)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp * s)) {
                Text("OneFilm", color = fg, fontSize = 13.sp * s, fontWeight = FontWeight.ExtraBold)
                listOf("首页", "电影", "剧集", "我的").forEach {
                    Text(it, color = fg.copy(alpha = 0.92f), fontSize = 13.sp * s)
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp * s)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (dark) Brush.horizontalGradient(listOf(card, bg))
                        else Brush.horizontalGradient(listOf(Color.White, Color(0xFFE3E3E8))),
                    )
                    .border(1.dp, edge, RoundedCornerShape(10.dp))
                    .padding(10.dp * s),
                contentAlignment = Alignment.BottomStart,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(focus)
                        .padding(horizontal = 13.dp * s, vertical = 6.dp * s),
                ) {
                    Text("立即观看", color = focusFg, fontSize = 12.sp * s, fontWeight = FontWeight.Bold)
                }
            }
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(9.dp * s)) {
                posters.forEach { color ->
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(7.dp))
                            .background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.55f)))),
                    )
                }
            }
        }
    }
}

/** 外观主题预览：简约 / 暗黑 / 跟随系统（左右对比）。 */
@Composable
fun TvosThemePreview(mode: Int, modifier: Modifier = Modifier) {
    val p = LocalTvosPalette.current
    if (mode == 2) {
        Row(modifier = modifier.fillMaxWidth().widthIn(max = 720.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(12.dp))) {
                    TvosThemeMock(dark = false)
                }
                Text("简约", style = TvosType.hint.copy(fontSize = 15.sp), color = p.label2, modifier = Modifier.padding(top = 6.dp).fillMaxWidth())
            }
            Column(Modifier.weight(1f)) {
                Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(12.dp))) {
                    TvosThemeMock(dark = true)
                }
                Text("暗黑", style = TvosType.hint.copy(fontSize = 15.sp), color = p.label2, modifier = Modifier.padding(top = 6.dp).fillMaxWidth())
            }
        }
    } else {
        TvosPreviewFrame(modifier = modifier, background = Color.Transparent, lightBorder = mode != 1) {
            TvosThemeMock(dark = mode == 1)
        }
    }
    TvosPreviewHint(
        text = when (mode) {
            0 -> "简约外观 → 首页实际观感"
            1 -> "暗黑外观 → 首页实际观感"
            else -> "跟随系统 → 系统切换深浅色时自动切换"
        },
    )
}

/** 海报样式预览：竖版 2:3（4 张一排）/ 横版 16:9（2×2 重排）。 */
@Composable
fun TvosPosterPreview(wide: Boolean, modifier: Modifier = Modifier) {
    val p = LocalTvosPalette.current
    val art = listOf(
        Color(0xFF4A5568),
        Color(0xFF6B4A55),
        Color(0xFF3F5C53),
        Color(0xFF5C5343),
    )
    TvosPreviewFrame(modifier = modifier) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(18.dp)) {
            val frameW = maxWidth
            Text(
                "首页海报墙",
                style = TvosType.hint.copy(fontSize = 12.sp),
                color = Color(0x8CFFFFFF),
                modifier = Modifier.align(Alignment.TopStart),
            )
            Column(
                modifier = Modifier.fillMaxSize().padding(top = 18.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp, Alignment.CenterVertically),
            ) {
                if (wide) {
                    art.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                            row.forEach { color ->
                                Box(
                                    Modifier
                                        .width(frameW * 0.42f)
                                        .aspectRatio(16f / 9f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.5f)))),
                                ) {
                                    Box(
                                        Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(start = 7.dp, bottom = 7.dp)
                                            .fillMaxWidth(0.4f)
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(Color(0x5CFFFFFF)),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                        art.forEach { color ->
                            Box(
                                Modifier
                                    .width(frameW * 0.208f)
                                    .aspectRatio(2f / 3f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.5f)))),
                            ) {
                                Box(
                                    Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(start = 7.dp, bottom = 7.dp)
                                        .fillMaxWidth(0.5f)
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(Color(0x5CFFFFFF)),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    TvosPreviewHint(text = if (wide) "横版 16:9 → 首页海报墙（一行 2 张）" else "竖版 2:3 → 首页海报墙（一行 4 张）")
}

/**
 * 壁纸卡片（设计：16:9 卡片直接选，选中打 ✓）。
 *
 * 0 = 无壁纸（空卡）；1–4 用真实纯色；5 = 网络壁纸（接口首帧，预览用渐变占位）。
 * 卡片本身可聚焦，进入右栏后 firstFocus 落在第一张。
 */
@Composable
fun TvosWallpaperCards(
    options: List<TvosWallpaperOption>,
    selectedValue: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    firstFocus: FocusRequester? = null,
) {
    val p = LocalTvosPalette.current
    Column(modifier = modifier.fillMaxWidth().widthIn(max = 720.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        options.chunked(3).forEachIndexed { rowIndex, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEachIndexed { columnIndex, option ->
                    val index = rowIndex * 3 + columnIndex
                    val selected = option.value == selectedValue
                    TvosFocusable(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(16f / 9f)
                            .then(
                                if (index == 0 && firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier,
                            ),
                        selected = selected,
                        shape = RoundedCornerShape(12.dp),
                        focusScale = 1.0f,
                        selectedColor = p.card,
                        onClick = { onSelect(index) },
                        contentDescription = option.label,
                    ) { focused ->
                        val cardBrush: Brush = when (option.value) {
                            5 -> Brush.linearGradient(
                                listOf(Color(0xFF2C3E50), Color(0xFF4B6584), Color(0xFF6D5B8E)),
                            )
                            0 -> SolidColor(p.sel)
                            else -> SolidColor(Color(option.colorArgb))
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(12.dp))
                                .background(cardBrush),
                        ) {
                            Text(
                                text = option.label,
                                style = TvosType.hint.copy(fontSize = 15.sp),
                                color = when {
                                    focused -> Color.Black
                                    option.value in 1..4 -> Color(0xFF1C1C1E)
                                    else -> Color.White
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = 10.dp),
                            )
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                        .size(24.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (focused) Color.Black else p.focus),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("✓", color = if (focused) Color.White else p.focusFg, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    TvosPreviewHint("0 无壁纸 · 1–4 内置纯色 · 5 网络壁纸（壁纸接口首帧），选中打 ✓")
}

/**
 * 说明卡：用于设计稿没给预览、但右栏会大面积留白的项（界面语言 / DoH / 隐身模式）。
 * 用户 2026-12-05 确认：这三项分别补「语言样本 / 当前 DoH / 影响说明」。
 */
@Composable
fun TvosInfoCard(
    title: String,
    lines: List<String>,
    modifier: Modifier = Modifier,
    accent: Color? = null,
) {
    val p = LocalTvosPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 720.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(p.sel)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = TvosType.hint.copy(fontSize = 17.sp), color = accent ?: p.label2)
        lines.forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("·", style = TvosType.value.copy(fontSize = 17.sp), color = p.label3)
                Text(line, style = TvosType.value.copy(fontSize = 17.sp), color = p.label)
            }
        }
    }
}

/** 界面语言样本：同一句文案按所选语言书写。tag 为空 = 跟随系统。 */
@Composable
fun TvosLanguageSample(tag: String, modifier: Modifier = Modifier) {
    val (phrase, languageName) = languageSample(tag)
    val p = LocalTvosPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 720.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(p.sel)
            .padding(horizontal = 22.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(phrase, style = TvosType.heading.copy(fontSize = 30.sp), color = p.label)
        Text(
            text = "界面语言 · $languageName" + if (tag.isBlank()) "（跟随系统）" else "",
            style = TvosType.hint.copy(fontSize = 15.sp),
            color = p.label2,
        )
        Text(
            text = "切换后立即重建界面生效",
            style = TvosType.hint.copy(fontSize = 15.sp),
            color = p.label3,
        )
    }
}

private fun languageSample(tag: String): Pair<String, String> {
    if (tag.isNotBlank()) {
        return when (tag) {
            "zh-CN" -> "今天看什么？" to "简体中文"
            "zh-TW" -> "今天看什麼？" to "繁體中文"
            "en" -> "What to watch today?" to "English"
            "vi" -> "Hôm nay xem gì?" to "Tiếng Việt"
            "th" -> "วันนี้ดูอะไรดี?" to "ไทย"
            else -> "What to watch today?" to tag
        }
    }
    // 跟随系统：按系统语言挑一句，至少不出现「空样本」。
    return when (Locale.getDefault().language) {
        "zh" -> if (Locale.getDefault().country == "TW") "今天看什麼？" to "繁體中文" else "今天看什么？" to "简体中文"
        "vi" -> "Hôm nay xem gì?" to "Tiếng Việt"
        "th" -> "วันนี้ดูอะไรดี?" to "ไทย"
        else -> "What to watch today?" to "English"
    }
}

/** 空状态占位（右栏暂无预览设计时用，避免整片空白）。 */
@Composable
fun TvosEmptyHint(text: String, modifier: Modifier = Modifier) {
    val p = LocalTvosPalette.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(p.sel.copy(alpha = 0.55f))
            .padding(20.dp),
    ) {
        Text(text, style = TvosType.hint.copy(fontSize = 16.sp), color = p.label3)
    }
}

/**
 * AI 字幕实时预览：位置 / 颜色 / 大小 / 描边 / 加粗 / 字体 / 双语模式全部作用在同一句字幕上。
 *
 * 背景是播放画面占位；字幕区按真实样式的 offsetDp 上移，正数向上。
 */
@Composable
fun TvosAiSubtitlePreview(
    style: com.onefilm.android.tv.compose.bridge.AiSubtitleStyle,
    mode: Int,
    modifier: Modifier = Modifier,
) {
    val p = LocalTvosPalette.current
    val fg = when (style.color) {
        1 -> Color(0xFFEB5757)
        2 -> Color(0xFF6FCF97)
        3 -> Color(0xFFFFD060)
        4 -> Color(0xFF8AE8FF)
        else -> Color.White
    }
    val size = 24.sp * style.sizeScale
    val family = when (style.font) {
        1 -> androidx.compose.ui.text.font.FontFamily.SansSerif
        2 -> androidx.compose.ui.text.font.FontFamily.Serif
        else -> androidx.compose.ui.text.font.FontFamily.Default
    }
    val shadow = when (style.stroke) {
        0 -> androidx.compose.ui.graphics.Shadow(Color(0xCC000000), androidx.compose.ui.geometry.Offset(0f, 2f), 6f)
        1 -> androidx.compose.ui.graphics.Shadow(Color(0xFF000000), androidx.compose.ui.geometry.Offset(1f, 1f), 2f)
        else -> null
    }
    val textStyle = androidx.compose.ui.text.TextStyle(
        color = fg,
        fontSize = size,
        fontWeight = if (style.bold) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Normal,
        fontFamily = family,
        shadow = shadow,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
    TvosPreviewFrame(modifier = modifier) {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF1A1D22), Color(0xFF2E3440), Color(0xFF111318)),
                    ),
                ),
        ) {
            Text(
                "播放画面",
                style = TvosType.hint.copy(fontSize = 14.sp),
                color = Color(0x4DFFFFFF),
                modifier = Modifier.align(Alignment.TopStart).padding(16.dp),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 28.dp)
                    .offset(y = (-style.offsetDp).dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (mode == 0) {
                    Text("It's a nice day — let's go out.", style = textStyle)
                }
                Text("今天天气不错，我们出去走走吧。", style = textStyle)
            }
        }
    }
    TvosPreviewHint(
        text = "位置 ${if (style.offsetDp > 0) "+${style.offsetDp}" else style.offsetDp} dp · " +
            "${if (mode == 0) "双语" else "仅译文"} · " +
            "${"%.1fx".format(style.sizeScale)} · ${listOf("阴影", "描边", "无").getOrElse(style.stroke) { "" }}" +
            (if (style.bold) " · 加粗" else ""),
    )
}