package com.onefilm.android.tv.compose.design.tvos

import com.onefilm.android.tv.compose.R

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onefilm.android.tv.compose.bridge.ComposeDependencies
import com.onefilm.android.tv.compose.bridge.ReleaseNoteKind
import com.onefilm.android.tv.compose.bridge.TvosWallpaperOption
import com.onefilm.android.tv.compose.bridge.parseReleaseNotes
import kotlinx.coroutines.launch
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
        style = TvosType.hint.copy(fontSize = 25.sp),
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
                style = TvosType.hint.copy(fontSize = 20.sp),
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
                Text("OneFilm", color = fg, fontSize = 20.sp * s, fontWeight = FontWeight.ExtraBold)
                listOf("首页", "电影", "剧集", "我的").forEach {
                    Text(it, color = fg.copy(alpha = 0.92f), fontSize = 20.sp * s)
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
                    Text("立即观看", color = focusFg, fontSize = 20.sp * s, fontWeight = FontWeight.Bold)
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
                Text("简约", style = TvosType.hint.copy(fontSize = 25.sp), color = p.label2, modifier = Modifier.padding(top = 6.dp).fillMaxWidth())
            }
            Column(Modifier.weight(1f)) {
                Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(12.dp))) {
                    TvosThemeMock(dark = true)
                }
                Text("暗黑", style = TvosType.hint.copy(fontSize = 25.sp), color = p.label2, modifier = Modifier.padding(top = 6.dp).fillMaxWidth())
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
                style = TvosType.hint.copy(fontSize = 20.sp),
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
    customWallpaperThumb: androidx.compose.ui.graphics.ImageBitmap? = null,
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
                            6 -> Brush.linearGradient(
                                listOf(Color(0xFF2B2D42), Color(0xFF5C5D8D), Color(0xFF8D99AE)),
                            )
                            0 -> SolidColor(p.sel)
                            else -> SolidColor(Color(option.colorArgb))
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(12.dp))
                                .background(cardBrush)
                                // 焦点必须可见：底板色被卡片自己的背景盖住，改用描边表示选中。
                                .border(
                                    width = if (focused) 3.dp else 0.dp,
                                    color = if (focused) p.focus else Color.Transparent,
                                    shape = RoundedCornerShape(12.dp),
                                ),
                        ) {
                            if (option.value == 6 && customWallpaperThumb != null) {
                                androidx.compose.foundation.Image(
                                    bitmap = customWallpaperThumb,
                                    contentDescription = null,
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color.Transparent, Color(0x99000000)),
                                            ),
                                        ),
                                )
                            }
                            Text(
                                text = if (option.value == 6) "自定义壁纸 · 点击选图/更换" else option.label,
                                style = TvosType.hint.copy(fontSize = 22.sp),
                                color = when {
                                    focused && !(option.value == 6 && customWallpaperThumb != null) -> Color.Black
                                    option.value in 1..4 -> Color(0xFF1C1C1E)
                                    else -> Color.White
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.align(Alignment.BottomStart).padding(start = 12.dp, end = 8.dp, bottom = 10.dp),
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
                                    Text("✓", color = if (focused) Color.White else p.focusFg, fontSize = 20.sp)
                                }
                            }
                        }
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    TvosPreviewHint("0 无壁纸 · 1–4 内置纯色 · 5 网络壁纸 · 自定义壁纸（点卡片选图/再次点击更换）")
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
            .clip(RoundedCornerShape(12.dp))
            .background(p.icoBg)
            .border(1.dp, p.ring, RoundedCornerShape(12.dp))
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Text(tvosText(title), style = TvosType.hint.copy(fontSize = 22.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = accent ?: p.label2)
        lines.forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("·", style = TvosType.value.copy(fontSize = 23.sp), color = p.label3)
                Text(tvosText(line), style = TvosType.value.copy(fontSize = 23.sp), color = p.label)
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
            .background(p.icoBg)
            .border(1.dp, p.ring, RoundedCornerShape(12.dp))
            .padding(horizontal = 22.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(phrase, style = TvosType.heading.copy(fontSize = 30.sp), color = p.label)
        Text(
            text = "界面语言 · $languageName" + if (tag.isBlank()) "（跟随系统）" else "",
            style = TvosType.hint.copy(fontSize = 25.sp),
            color = p.label2,
        )
        Text(
            text = "切换后立即重建界面生效",
            style = TvosType.hint.copy(fontSize = 25.sp),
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
        Text(text, style = TvosType.hint.copy(fontSize = 25.sp), color = p.label3)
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
    val size = 30.sp * style.sizeScale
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
        val centered = style.offsetDp == com.onefilm.android.tv.compose.bridge.AI_SUBTITLE_POSITION_CENTER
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
                style = TvosType.hint.copy(fontSize = 25.sp),
                color = Color(0x4DFFFFFF),
                modifier = Modifier.align(Alignment.TopStart).padding(16.dp),
            )
            Column(
                modifier = Modifier
                    .align(if (centered) Alignment.Center else Alignment.BottomCenter)
                    .then(
                        if (centered) Modifier
                        else Modifier.padding(bottom = 28.dp).offset(y = (-style.offsetDp).dp),
                    ),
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
        text = "位置 ${com.onefilm.android.tv.compose.bridge.aiSubtitlePositionLabel(style.offsetDp)} · " +
            "${if (mode == 0) "双语" else "仅译文"} · " +
            "${"%.1fx".format(style.sizeScale)} · ${listOf("阴影", "描边", "无").getOrElse(style.stroke) { "" }}" +
            (if (style.bold) " · 加粗" else ""),
    )
}

/**
 * 播放器字幕预览（设置 → 字幕）：位置 / 大小 / 颜色 / 描边 / 样式作用在同一句字幕上。
 *
 * 「原始 / 系统」按播放器自身样式显示，忽略自定义颜色与描边；「自定义」才应用下面的参数。
 * 位置为正数时字幕上移，与 `SubtitleSetting.getPosition()` 的语义一致。
 */
@Composable
fun TvosSubtitlePreview(
    position: Float,
    scale: Float,
    colorLabel: String,
    edgeWidth: Float,
    styleMode: Int,
    modifier: Modifier = Modifier,
) {
    val custom = styleMode == 2
    val fg = when {
        !custom -> Color.White
        colorLabel.startsWith("黄") -> Color(0xFFFFD060)
        colorLabel.startsWith("青") -> Color(0xFF8AE8FF)
        colorLabel.startsWith("绿") -> Color(0xFF6FCF97)
        colorLabel.startsWith("橙") -> Color(0xFFFF9800)
        else -> Color.White
    }
    // 原始 / 系统模式由内嵌字幕或系统字幕样式决定，播放器只强制加一圈黑色描边。
    val shadow = when {
        !custom -> androidx.compose.ui.graphics.Shadow(
            Color(0xCC000000),
            androidx.compose.ui.geometry.Offset(1f, 1f),
            2f,
        )
        edgeWidth <= 0f -> null
        edgeWidth <= 2f -> androidx.compose.ui.graphics.Shadow(
            Color(0xCC000000),
            androidx.compose.ui.geometry.Offset(1f, 1f),
            3f,
        )
        else -> androidx.compose.ui.graphics.Shadow(
            Color(0xFF000000),
            androidx.compose.ui.geometry.Offset(2f, 2f),
            8f,
        )
    }
    TvosPreviewFrame(modifier = modifier) {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(listOf(Color(0xFF15171C), Color(0xFF2C3340), Color(0xFF0E1013))),
                ),
        ) {
            Text(
                text = "播放画面",
                style = TvosType.hint.copy(fontSize = 25.sp),
                color = Color(0x4DFFFFFF),
                modifier = Modifier.align(Alignment.TopStart).padding(16.dp),
            )
            Text(
                text = "今天天气不错，我们出去走走吧。",
                style = androidx.compose.ui.text.TextStyle(
                    color = fg,
                    fontSize = (23f * scale).sp,
                    shadow = shadow,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                ),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp)
                    // 播放器：bottomPaddingFraction = 1 - position/100，正值把字幕压向底边。
                    .padding(bottom = 28.dp)
                    .offset(y = (position * 1.4f).dp),
            )
        }
    }
    TvosPreviewHint(
        text = "${listOf("原始", "系统", "自定义").getOrElse(styleMode) { "自定义" }} · " +
            "位置 ${if (position > 0) "+${position.toInt()}" else position.toInt()} · " +
            "${"%.1fx".format(scale)} · $colorLabel · 描边 ${edgeWidth.toInt()}" +
            (if (!custom) " · 原始/系统模式忽略颜色与描边" else ""),
    )
}

/**
 * 弹幕预览（设置 → 弹幕）：字号 / 透明度 / 样式 / 颜色 / 加粗 / 顶部·底部行数 / 开关。
 * 速度与同屏上限没有静态视觉差异，写在下方说明行。
 */
@Composable
fun TvosDanmakuPreview(
    show: Boolean,
    scale: Float,
    transparency: Float,
    styleMode: Int,
    colorMode: Int,
    bold: Boolean,
    lines: Int,
    topLines: Int,
    bottomLines: Int,
    speedSeconds: Long,
    maxOnScreen: Int,
    offsetSeconds: Long = 0L,
    showHint: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val p = LocalTvosPalette.current
    val alpha = (1f - transparency).coerceIn(0.2f, 1f)
    val shadow = when (styleMode) {
        1 -> androidx.compose.ui.graphics.Shadow(
            Color.Black, androidx.compose.ui.geometry.Offset(1.5f, 1.5f), 2f,
        )
        2 -> androidx.compose.ui.graphics.Shadow(
            Color(0xCC000000), androidx.compose.ui.geometry.Offset(0f, 3f), 6f,
        )
        3 -> androidx.compose.ui.graphics.Shadow(
            Color(0xB3000000), androidx.compose.ui.geometry.Offset(0f, 6f), 10f,
        )
        else -> null
    }
    val rainbow = listOf(
        Color.White, Color(0xFFFFD060), Color(0xFF8AE8FF), Color(0xFF6FCF97), Color(0xFFFF9F9F),
    )
    fun colorOf(index: Int): Color = when (colorMode) {
        2 -> rainbow[index % rainbow.size]
        3 -> rainbow[(index + 2) % rainbow.size]
        4 -> rainbow[(index * 2) % rainbow.size]
        else -> Color.White
    }
    // 预览文案使用项目相关的内容，避免假弹幕；密度按字号动态调整，1.5x 时减少行数防止溢出。
    val samples = listOf(
        "ONEFILM 真是太棒了",
        "非常好的 APP",
        "膜拜作者",
        "可以自动翻译电视节目，太牛了",
        "还能自动翻译日文，实在太方便了",
        "ONETV 实在是太牛啦",
        "字幕翻译真的顶",
        "多语言字幕太香了",
        "追剧神器，界面也清爽",
        "直播不卡，画质真好",
        "这波更新太顶了",
        "作者太懂我们了",
        "一口气看完，停不下来",
        "粤语也能识别，绝了",
    )
    TvosPreviewFrame(modifier = modifier) {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(listOf(Color(0xFF15171C), Color(0xFF33404F), Color(0xFF0E1013))),
                ),
        ) {
            Text(
                text = "播放画面",
                style = TvosType.hint.copy(fontSize = 25.sp),
                color = Color(0x4DFFFFFF),
                modifier = Modifier.align(Alignment.TopStart).padding(16.dp),
            )
            if (!show) {
                Text(
                    text = "弹幕已关闭",
                    style = TvosType.heading.copy(fontSize = 30.sp),
                    color = p.label2,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                val topCount = (if (topLines == 0) 2 else topLines).coerceIn(1, 3)
                val bottomCount = (if (bottomLines == 0) 1 else bottomLines).coerceIn(1, 2)
                val scrollCount = (if (lines == 0) 5 else lines)
                    .coerceIn(2, if (scale >= 1.3f) 4 else 5)
                // 行与行均匀铺满，接近真实弹幕的密度，而不是上下两大块空白。
                Column(
                    Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.SpaceEvenly,
                ) {
                    repeat(topCount) { row ->
                        Text(
                            text = samples[row],
                            style = androidx.compose.ui.text.TextStyle(
                                color = colorOf(row).copy(alpha = alpha),
                                fontSize = (17f * scale).sp,
                                fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
                                shadow = shadow,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                    repeat(scrollCount) { row ->
                        val align = when (row % 3) {
                            0 -> androidx.compose.ui.text.style.TextAlign.Start
                            1 -> androidx.compose.ui.text.style.TextAlign.Center
                            else -> androidx.compose.ui.text.style.TextAlign.End
                        }
                        Text(
                            text = samples[topCount + row],
                            style = androidx.compose.ui.text.TextStyle(
                                color = colorOf(row + 1).copy(alpha = alpha),
                                fontSize = (17f * scale).sp,
                                fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
                                shadow = shadow,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = align,
                        )
                    }
                    repeat(bottomCount) { row ->
                        Text(
                            text = samples[topCount + scrollCount + row],
                            style = androidx.compose.ui.text.TextStyle(
                                color = colorOf(row + 3).copy(alpha = alpha),
                                fontSize = (17f * scale).sp,
                                fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
                                shadow = shadow,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
    if (showHint) {
        TvosPreviewHint(
            text = "字号 ${"%.1fx".format(scale)} · 透明度 ${(transparency * 100).toInt()}% · " +
                "样式 ${listOf("无", "描边", "阴影", "投影").getOrElse(styleMode) { "无" }} · " +
                "颜色 ${listOf("默认", "白色", "随机", "彩色", "渐变").getOrElse(colorMode) { "默认" }}" +
                (if (bold) " · 加粗" else "") + " · 行数 ${tvosRowsText(lines)}/" +
                "${tvosRowsText(topLines)}/${tvosRowsText(bottomLines)} · 偏移 ${if (offsetSeconds > 0) "+" else ""}${offsetSeconds}s · " +
                "${speedSeconds}s · 同屏 $maxOnScreen",
        )
    }
}

/** 存储容量条：缓存上限 + 已用量 + 历史保留天数。 */
@Composable
fun TvosStoragePreview(
    usedLabel: String,
    limitMb: Int,
    days: Int,
    modifier: Modifier = Modifier,
) {
    val p = LocalTvosPalette.current
    val usedMb = parseUsedMb(usedLabel)
    val fraction = (usedMb / limitMb.coerceAtLeast(1)).coerceIn(0f, 1f)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(p.icoBg)
            .border(1.dp, p.ring, RoundedCornerShape(12.dp))
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("缓存占用", style = TvosType.value.copy(fontSize = 23.sp), color = p.label2)
            Text(usedLabel, style = TvosType.heading.copy(fontSize = 26.sp), color = p.label)
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(p.track),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(5.dp))
                    .background(p.label),
            )
        }
        Text(
            text = "上限 $limitMb MB · 历史保留 $days 天 · 清理后回到 0 B",
            style = TvosType.hint.copy(fontSize = 20.sp),
            color = p.label3,
        )
    }
}

/** 关于卡：应用名 + 当前版本 + 是否有新版本。 */
@Composable
fun TvosAboutPreview(
    version: String,
    latest: String,
    modifier: Modifier = Modifier,
) {
    val currentNumber = version.substringBefore("-")
    val hasUpdate = latest.isNotBlank() && latest != "—" && tvosVersionNewer(latest, currentNumber)
    val p = LocalTvosPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(p.icoBg)
            .border(1.dp, p.ring, RoundedCornerShape(12.dp))
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("当前版本", style = TvosType.value.copy(fontSize = 23.sp), color = p.label2)
            Text(version, style = TvosType.value.copy(fontSize = 24.sp), color = p.label)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("最新版本", style = TvosType.value.copy(fontSize = 23.sp), color = p.label2)
            Text(latest.ifBlank { "—" }, style = TvosType.value.copy(fontSize = 24.sp), color = p.label)
        }
        Text(
            text = when {
                latest.isBlank() -> "最新版本获取中…"
                hasUpdate -> "发现新版本 $latest"
                else -> "已是最新版本"
            },
            style = TvosType.hint.copy(fontSize = 20.sp),
            color = if (hasUpdate) p.label else p.label3,
        )
    }
}

/** 关于-渠道卡：当前安装渠道（TV/LITE/Mobile · ABI，桌面为 Windows · 架构）。 */
@Composable
fun TvosChannelPreview(
    channel: String,
    version: String,
    latest: String,
    modifier: Modifier = Modifier,
) {
    val p = LocalTvosPalette.current
    val cleanChannel = channel.ifBlank { "—" }
    val prefix = cleanChannel.substringBefore(" · ").trim()
    val title = when (prefix) {
        "TV" -> "TV 版"
        "LITE" -> "LITE 版"
        "Mobile" -> "Mobile 版"
        else -> if (prefix.isBlank() || prefix == "—") "当前渠道" else "$prefix 版"
    }
    val iconText = when (prefix) {
        "LITE" -> "LITE"
        "Mobile" -> "MOB"
        "TV" -> "TV"
        else -> prefix.take(4).ifBlank { "?" }
    }
    val currentNumber = version.substringBefore("-")
    val hasUpdate = latest.isNotBlank() && latest != "—" && tvosVersionNewer(latest, currentNumber)
    val updateText = when {
        latest.isBlank() -> "最新版本获取中…"
        hasUpdate -> "发现新版本 $latest"
        else -> "已是最新版本"
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 720.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(p.sel)
            .padding(horizontal = 22.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(p.focus),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = iconText,
                style = TvosType.heading.copy(fontSize = if (iconText.length > 2) 20.sp else 30.sp),
                color = p.focusFg,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = TvosType.value.copy(fontSize = 30.sp), color = p.label)
            Text(
                "当前渠道　$cleanChannel",
                style = TvosType.hint.copy(fontSize = 25.sp),
                color = p.label2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "当前版本 $version · $updateText",
                style = TvosType.hint.copy(fontSize = 25.sp),
                color = if (hasUpdate) p.green else p.label3,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 关于-更新说明卡（TV / LITE）：检测到新版本时显示在「最新版本」右侧面板。
 * 内容过长时卡片内上下滚动；焦点在卡片上时遥控器上下键滚动，
 * 滚到边界或按左键回调 [onExit] 把焦点交回中栏。
 */
@Composable
fun TvosUpdateNotesCard(
    version: String,
    notes: String,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onExit: (() -> Unit)? = null,
    onFocusMoveDown: (() -> Boolean)? = null,
) {
    val p = LocalTvosPalette.current
    val blocks = remember(notes) { parseReleaseNotes(notes) }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 720.dp)
            .clip(shape)
            .background(p.sel)
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) p.focus else p.ring,
                shape = shape,
            )
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.DirectionUp -> {
                        if (scroll.value > 0) {
                            scope.launch { scroll.scrollBy(-90f) }
                            true
                        } else {
                            onExit?.invoke()
                            onExit != null
                        }
                    }
                    Key.DirectionDown -> {
                        if (scroll.value < scroll.maxValue) {
                            scope.launch { scroll.scrollBy(90f) }
                            true
                        } else if (onFocusMoveDown?.invoke() == true) {
                            // 滚到底部后优先把焦点移到下方「立即检查更新」按钮，而不是退回中栏形成死循环
                            true
                        } else {
                            onExit?.invoke()
                            onExit != null
                        }
                    }
                    Key.DirectionLeft -> {
                        onExit?.invoke()
                        onExit != null
                    }
                    else -> false
                }
            }
            .padding(horizontal = 22.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "更新说明 · v$version",
                style = TvosType.value.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold),
                color = p.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(p.green.copy(alpha = 0.16f))
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            ) {
                Text(text = "新版本", style = TvosType.hint.copy(fontSize = 20.sp), color = p.green)
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 290.dp)
                .verticalScroll(scroll),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (blocks.isEmpty()) {
                    Text(
                        text = "新版本 $version 已发布",
                        style = TvosType.body.copy(fontSize = 23.sp, lineHeight = 32.sp),
                        color = p.label2,
                    )
                } else {
                    blocks.forEach { block ->
                        when (block.kind) {
                            ReleaseNoteKind.HEADING -> Text(
                                text = block.text,
                                style = TvosType.value.copy(fontSize = 25.sp, fontWeight = FontWeight.Bold),
                                color = p.label,
                            )
                            ReleaseNoteKind.PARAGRAPH -> Text(
                                text = block.text,
                                style = TvosType.body.copy(fontSize = 23.sp, lineHeight = 32.sp),
                                color = p.label2,
                            )
                            ReleaseNoteKind.BULLET -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "·",
                                    style = TvosType.body.copy(fontSize = 23.sp, lineHeight = 32.sp),
                                    color = p.label3,
                                )
                                Text(
                                    text = block.text,
                                    style = TvosType.body.copy(fontSize = 23.sp, lineHeight = 32.sp),
                                    color = p.label2,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
        if (scroll.maxValue > 0) {
            Text(
                text = stringResource(R.string.update_scroll_hint),
                style = TvosType.tiny,
                color = p.label3,
            )
        }
    }
}

/** 二维码卡：官方网址 / 联系我们；bitmap 为空时显示占位文案。 */
@Composable
fun TvosQrPreview(
    bitmap: android.graphics.Bitmap?,
    label: String,
    modifier: Modifier = Modifier,
    size: Int = 426,
) {
    val p = LocalTvosPalette.current
    Column(
        modifier = modifier.widthIn(max = 720.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(size.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White)
                .padding(14.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                androidx.compose.foundation.Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = label,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = "二维码不可用",
                    style = TvosType.hint.copy(fontSize = 25.sp),
                    color = Color(0xFF636366),
                )
            }
        }
        if (label.isNotBlank()) {
            Text(label, style = TvosType.hint.copy(fontSize = 25.sp), color = p.label2)
        }
    }
}

@androidx.compose.runtime.Composable
private fun tvosRowsText(lines: Int): String = if (lines <= 0) "自动" else androidx.compose.ui.res.stringResource(R.string.tvos_s005, lines)


/** 逐段比较版本号：latest 是否比 current 新（0.1.57 对 0.1.58 返回 false）。 */
private fun tvosVersionNewer(latest: String, current: String): Boolean {
    val a = latest.substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 }
    val b = current.substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 }
    for (i in 0 until maxOf(a.size, b.size)) {
        val x = a.getOrElse(i) { 0 }
        val y = b.getOrElse(i) { 0 }
        if (x != y) return x > y
    }
    return false
}

/** 把「62.1 MB」「1.2 GB」「无」这类容量文案折算成 MB，用于容量条比例。 */
private fun parseUsedMb(label: String): Float {
    val text = label.trim()
    if (text.isEmpty() || text == "无" || text == "—") return 0f
    val match = Regex("([0-9]+(?:\\.[0-9]+)?)\\s*(TB|GB|MB|KB|B)", RegexOption.IGNORE_CASE)
        .find(text) ?: return 0f
    val value = match.groupValues[1].toFloatOrNull() ?: return 0f
    return when (match.groupValues[2].uppercase()) {
        "TB" -> value * 1024f * 1024f
        "GB" -> value * 1024f
        "MB" -> value
        "KB" -> value / 1024f
        else -> value / (1024f * 1024f)
    }
}