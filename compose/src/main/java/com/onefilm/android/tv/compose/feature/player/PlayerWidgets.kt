package com.onefilm.android.tv.compose.feature.player


import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.SystemClock
import android.util.Rational
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.Canvas
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.media3.ui.danmaku.DanmakuView
import com.onefilm.android.tv.compose.bridge.ComposeDependencies
import com.onefilm.android.tv.compose.bridge.DlnaDevice
import com.onefilm.android.tv.compose.design.component.AppLogoLoading
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import com.onefilm.android.tv.compose.R
import androidx.compose.ui.res.stringResource

/**
 * 播放器渲染组件（进度条、菜单行、按钮、弹窗）。
 * P1-4：从 PlayerControls 拆出，仅移动代码，行为不变。
 */

/* ---------------- 播放器 TVOS UI 令牌（固定深色玻璃） ----------------
 * 媒体沉浸场景固定深色，不跟随应用明暗主题；尺寸取画布设计值的一半
 * （电视原生 1dp = 2px，画布 1dp = 1px）。
 */
internal val PlayerPanel = Color(0xF01C1C1E)
internal val PlayerChip = Color(0x16FFFFFF)
internal val PlayerChipOff = Color(0x0AFFFFFF)
internal val PlayerLine = Color(0x24FFFFFF)
internal val PlayerInk = Color(0xFFF5F5F7)
internal val PlayerInk2 = Color(0xFF9A9AA0)
internal val PlayerDimText = Color(0x61FFFFFF)
internal val PlayerOnLight = Color(0xFF000000)
internal val PlayerChipRadius = RoundedCornerShape(8.dp)
internal val PlayerPanelRadius = RoundedCornerShape(13.dp)

internal val Ink = Color(0xFFF5F5F7)
internal val InkDim = Color(0x8AF5F5F7)
internal val InkFaint = Color(0x4DF5F5F7)
internal val Panel = Color(0xF21C1C1E)
internal val Press = Color(0xFFFFFFFF)

@Composable
internal fun SeekBar(
    position: Long,
    duration: Long,
    onPreview: (Long) -> Unit,
    onCommit: (Long) -> Unit,
) {
    val safeDuration = duration.coerceAtLeast(1L)
    var width by remember { mutableLongStateOf(1L) }
    var preview by remember { mutableLongStateOf(position) }
    var dragging by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    fun valueAt(x: Float): Long =
        ((x / width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f) * safeDuration).toLong()
    fun seekBy(deltaMs: Long) {
        val next = ((if (dragging) preview else position) + deltaMs)
            .coerceIn(0L, safeDuration)
        preview = next
        onPreview(next)
        onCommit(next)
    }

    Canvas(
        Modifier
            .fillMaxWidth()
            // 6dp：只给轨道 2dp 留上下各 2dp，让时间/菜单能真正贴住轨道。
            // 焦点态圆点（直径 14dp）会上下各溢出 4dp，Compose 默认不裁剪，仍完整可见。
            .height(if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 600) 28.dp else 12.dp)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> {
                        seekBy(-5_000L)
                        true
                    }
                    Key.DirectionRight -> {
                        seekBy(5_000L)
                        true
                    }
                    else -> false
                }
            }
            .onSizeChanged { width = it.width.toLong().coerceAtLeast(1L) }
            .pointerInput(safeDuration) {
                detectTapGestures { offset ->
                    val value = valueAt(offset.x)
                    preview = value
                    onPreview(value)
                    onCommit(value)
                }
            }
            .pointerInput(safeDuration) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        preview = valueAt(offset.x)
                        onPreview(preview)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        preview = valueAt(change.position.x)
                        onPreview(preview)
                    },
                    onDragEnd = {
                        dragging = false
                        onCommit(preview)
                    },
                    onDragCancel = { dragging = false },
                )
            },
    ) {
        val centerY = size.height / 2f
        // 扁平焦点态：不加边框/底色，只把轨道加粗、调亮，圆点放大。
        val trackH = (if (focused) 8.dp else 4.dp).toPx()
        val trackAlpha = if (focused) 0.5f else 0.22f
        val fraction = (if (dragging) preview else position).toFloat()
            .coerceIn(0f, safeDuration.toFloat()) / safeDuration.toFloat()
        drawRoundRect(
            color = Ink.copy(alpha = trackAlpha),
            topLeft = Offset(0f, centerY - trackH / 2f),
            size = Size(size.width, trackH),
            cornerRadius = CornerRadius(trackH / 2f),
        )
        drawRoundRect(
            color = Ink,
            topLeft = Offset(0f, centerY - trackH / 2f),
            size = Size(size.width * fraction, trackH),
            cornerRadius = CornerRadius(trackH / 2f),
        )
        drawCircle(
            color = Ink,
            radius = if (dragging || focused) 14.dp.toPx() else 10.dp.toPx(),
            center = Offset(size.width * fraction, centerY),
        )
    }
}

@Composable
internal fun MenuRow(
    entries: List<PlayerMenuEntry>,
    inline: Boolean,
    onMore: (List<PlayerMenuEntry>) -> Unit,
    onFullscreen: () -> Unit,
    fullscreenFocusRequester: FocusRequester? = null,
    firstItemFocusRequester: FocusRequester? = null,
    /** 每个菜单项独立的焦点请求器，用于关闭面板后回到原来那一项。 */
    itemFocusRequesters: List<FocusRequester>? = null,
    onItemFocused: ((Int) -> Unit)? = null,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val measurer = rememberTextMeasurer()
        val textStyle = TextStyle(fontSize = 25.sp, fontWeight = FontWeight.Medium)
        val spacing = 12.dp
        val fullscreenWidth = 64.dp
        val moreWidth = 96.dp
        val minWidth = 64.dp
        val widths = entries.map { entry ->
            val textWidth = with(density) {
                measurer.measure(entry.label, textStyle).size.width.toDp()
            }
            maxOf(textWidth + 40.dp, minWidth)
        }
        val available = (maxWidth - fullscreenWidth).coerceAtLeast(0.dp)
        var used = 0.dp
        var visible = 0
        for (width in widths) {
            if (used + width + spacing <= available) {
                used += width + spacing
                visible++
            } else {
                break
            }
        }
        var hasOverflow = visible < entries.size
        if (hasOverflow) {
            used = 0.dp
            visible = 0
            val limited = (available - moreWidth).coerceAtLeast(0.dp)
            for (width in widths) {
                if (used + width + spacing <= limited) {
                    used += width + spacing
                    visible++
                } else {
                    break
                }
            }
            hasOverflow = visible < entries.size
        }
        Row(
            Modifier.fillMaxWidth().focusGroup(),
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val latestVisible = remember { androidx.compose.runtime.mutableStateOf(visible) }
            androidx.compose.runtime.SideEffect { latestVisible.value = visible }
            var menuRequesterAssigned = false
            val visibleEntries = entries.take(visible)
            val firstEnabledIndex = visibleEntries.indexOfFirst { it.enabled }
            val nextEpisodeIndex = visibleEntries.indexOfFirst { it.enabled && it.label.startsWith(stringResource(R.string.player_next_ep)) }
            val defaultIndex = if (nextEpisodeIndex >= 0) nextEpisodeIndex else firstEnabledIndex
            visibleEntries.forEachIndexed { index, entry ->
                val requester = if (!menuRequesterAssigned && index == defaultIndex) {
                    menuRequesterAssigned = true
                    firstItemFocusRequester
                } else {
                    null
                }
                MenuText(
                    entry = entry,
                    width = widths[index],
                    focusRequester = requester,
                    extraFocusRequester = itemFocusRequesters?.getOrNull(index),
                    onFocused = { onItemFocused?.invoke(index) },
                )
            }
            if (hasOverflow) {
                MenuText(
                    PlayerMenuEntry(stringResource(R.string.common_more)) {
                        onMore(entries.drop(latestVisible.value.coerceIn(0, entries.size)))
                    },
                    moreWidth,
                    focusRequester = itemFocusRequesters?.getOrNull(entries.size),
                    onFocused = { onItemFocused?.invoke(entries.size) },
                )
            }
            Spacer(Modifier.weight(1f))
            IconAction(
                glyph = if (inline) PlayerGlyph.Fullscreen else PlayerGlyph.ExitFullscreen,
                size = fullscreenWidth,
                modifier = if (fullscreenFocusRequester != null) {
                    Modifier.focusRequester(fullscreenFocusRequester)
                } else Modifier,
            ) { onFullscreen() }
        }
    }
}

/**
 * 遥控器长按：按住确认键 ≥500ms 触发 onLongClick，并吞掉这一次点击。
 * Compose 的 combinedClickable 只处理触摸长按，TV 按键长按需要自己判定。
 */
@Composable
internal fun longPressKey(enabled: Boolean, onLongClick: (() -> Unit)?): Modifier {
    var pressedAt by remember { mutableLongStateOf(0L) }
    var fired by remember { mutableStateOf(false) }
    if (onLongClick == null) return Modifier
    return Modifier.onPreviewKeyEvent { event ->
        val center = event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.Spacebar
        if (!enabled || !center) return@onPreviewKeyEvent false
        when (event.type) {
            KeyEventType.KeyDown -> {
                // 真机遥控器长按会带 FLAG_LONG_PRESS，直接判定，避免依赖按键持续时间
                val native = event.nativeKeyEvent
                if (native.flags and android.view.KeyEvent.FLAG_LONG_PRESS != 0) {
                    if (!fired) {
                        fired = true
                        onLongClick.invoke()
                    }
                    true
                } else {
                    if (pressedAt == 0L) pressedAt = SystemClock.uptimeMillis()
                    false
                }
            }

            KeyEventType.KeyUp -> {
                val held = SystemClock.uptimeMillis() - pressedAt
                val wasFired = fired
                pressedAt = 0L
                fired = false
                when {
                    wasFired -> true
                    held >= 500L -> {
                        onLongClick.invoke()
                        true
                    }

                    else -> false
                }
            }

            else -> false
        }
    }
}

@Composable
internal fun MenuText(
    entry: PlayerMenuEntry,
    width: Dp,
    focusRequester: FocusRequester? = null,
    extraFocusRequester: FocusRequester? = null,
    onFocused: (() -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .then(if (extraFocusRequester != null) Modifier.focusRequester(extraFocusRequester) else Modifier)
            .onFocusChanged { if (it.isFocused) onFocused?.invoke() }
            .then(longPressKey(entry.enabled, entry.onLongClick))
            .width(width)
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                when {
                    focused -> scheme.primary
                    entry.enabled -> scheme.surfaceVariant.copy(alpha = 0.7f)
                    else -> scheme.surfaceVariant.copy(alpha = 0.35f)
                },
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Color.Transparent else scheme.outline.copy(alpha = 0.4f),
                shape = RoundedCornerShape(14.dp),
            )
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                enabled = entry.enabled,
                onClick = entry.onClick,
                onLongClick = entry.onLongClick,
            )
            .padding(horizontal = 20.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = entry.label,
            color = when {
                focused -> scheme.onPrimary
                entry.enabled -> scheme.onSurface
                else -> scheme.onSurface.copy(alpha = 0.38f)
            },
            fontSize = 25.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
internal fun DlnaPopup(
    devices: List<DlnaDevice>,
    loading: Boolean,
    onDismiss: () -> Unit,
    onPick: (DlnaDevice) -> Unit,
    onRefresh: (() -> Unit)? = null,
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(devices, loading) {
        if (!loading && devices.isNotEmpty()) {
            kotlinx.coroutines.delay(120)
            runCatching { firstFocus.requestFocus() }
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
            ) { onDismiss() }
            .padding(end = 14.dp, bottom = 64.dp),
        contentAlignment = Alignment.BottomEnd,
    ) {
        Column(
            Modifier
                .widthIn(max = 1220.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.97f))
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                ) { /* 消费卡片内部点击，不冒泡触发外部关闭 */ }
                .focusGroup()
                .padding(horizontal = 28.dp, vertical = 30.dp),
        ) {
            if (onRefresh != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Text(
                        text = stringResource(R.string.player_refresh),
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 13.sp,
                        modifier = Modifier.clickable { onRefresh() }.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
            when {
                loading -> Text(stringResource(R.string.cast_searching), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                devices.isEmpty() -> Text(stringResource(R.string.cast_none), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                else -> devices.forEachIndexed { index, device ->
                    FlatTile(
                        text = device.name.ifBlank { device.id },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 1.dp)
                            .then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier),
                    ) { onPick(device) }
                }
            }
        }
    }
}

@Composable
internal fun OverflowPopup(
    entries: List<PlayerMenuEntry>,
    inline: Boolean,
    firstFocus: FocusRequester,
    onDismiss: () -> Unit,
) {
    // 面板宽度按「更多」里的项目数自适应（最多 3 列），避免只剩一两项时留一大片空白
    val columns = entries.size.coerceIn(1, 3)
    Box(
        Modifier
            .fillMaxSize()
            .padding(end = 14.dp, bottom = if (inline) 58.dp else 64.dp),
        contentAlignment = Alignment.BottomEnd,
    ) {
        Column(
            Modifier
                .width(panelWidth(columns, 10.dp))
                .clip(RoundedCornerShape(26.dp))
                .background(
                    MaterialTheme.colorScheme.surface.copy(
                        alpha = com.onefilm.android.tv.compose.design.tvos.TvosOpacity.alpha,
                    ),
                )
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), RoundedCornerShape(26.dp))
                .focusGroup()
                .padding(horizontal = 28.dp, vertical = 30.dp),
        ) {
            PlayerPanelTitle(stringResource(R.string.common_more), dark = false)
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().heightIn(max = 720.dp).focusGroup(),
            ) {
                itemsIndexed(entries) { index, entry ->
                    VodMenuItem(
                        entry = entry,
                        iconSize = 32.dp,
                        labelSize = 30.sp,
                        onDark = false,
                        showBackground = true,
                        modifier = Modifier.fillMaxWidth().then(
                            if (index == 0) Modifier.focusRequester(firstFocus) else Modifier,
                        ),
                    )
                }
            }
        }
    }
}

/** 「更多」面板里与菜单行同款的扁平标签（自适应宽度）。 */
@Composable
internal fun MenuChip(entry: PlayerMenuEntry, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier
            .then(longPressKey(entry.enabled, entry.onLongClick))
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                when {
                    focused -> scheme.primary
                    entry.enabled -> scheme.surfaceVariant.copy(alpha = 0.7f)
                    else -> scheme.surfaceVariant.copy(alpha = 0.35f)
                },
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Color.Transparent else scheme.outline.copy(alpha = 0.4f),
                shape = RoundedCornerShape(14.dp),
            )
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                enabled = entry.enabled,
                onClick = entry.onClick,
                onLongClick = entry.onLongClick,
            )
            .padding(horizontal = 20.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = entry.label,
            color = when {
                focused -> scheme.onPrimary
                entry.enabled -> scheme.onSurface
                else -> scheme.onSurface.copy(alpha = 0.38f)
            },
            fontSize = 25.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun PlayerPanelTitle(text: String, hint: String? = null, dark: Boolean = false) {
    Column(Modifier.padding(start = 4.dp, bottom = 12.dp)) {
        Text(
            text = text,
            color = if (dark) Ink else MaterialTheme.colorScheme.onSurface,
            fontSize = 32.sp,
            fontWeight = FontWeight.SemiBold,
        )
        if (hint != null) {
            Text(
                text = hint,
                color = if (dark) InkDim else MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 22.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/**
 * 面板遮罩 + 卡片。
 *
 * 默认尺寸是播放器 1920 画布下的值；直播播放器（[com.onefilm.android.tv.compose.feature.live.LivePlayerRoute]）
 * 不在画布里，会传入原生 dp，避免在手机上被放大到铺满全屏。
 *
 * [width] 为内容自适应宽度（由 [panelWidth] 按列数算出）；为空时按 [maxWidth] 撑满。
 */
@Composable
internal fun PanelScrim(
    onDismiss: () -> Unit,
    maxWidth: androidx.compose.ui.unit.Dp = 1220.dp,
    width: androidx.compose.ui.unit.Dp? = null,
    corner: androidx.compose.ui.unit.Dp = 26.dp,
    contentPadding: androidx.compose.foundation.layout.PaddingValues =
        androidx.compose.foundation.layout.PaddingValues(horizontal = 28.dp, vertical = 30.dp),
    content: @Composable () -> Unit,
) {
    Box(
        // 用 pointerInput 而不是 clickable：遮罩本身不能成为焦点目标，
        // 否则方向键会把焦点从面板移到遮罩上。
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.24f))
            .pointerInput(onDismiss) { detectTapGestures { onDismiss() } },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .then(if (width != null) Modifier.width(width) else Modifier.widthIn(max = maxWidth))
                .clip(RoundedCornerShape(corner))
                .background(
                    MaterialTheme.colorScheme.surface.copy(
                        alpha = com.onefilm.android.tv.compose.design.tvos.TvosOpacity.alpha,
                    ),
                )
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f), RoundedCornerShape(corner))
                .focusGroup()
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(contentPadding),
        ) {
            content()
        }
    }
}

/** 面板列宽上限：5 列时总宽 1212dp，仍在 1220dp 画布内。 */
internal val PanelColumnWidth = 220.dp

/** 面板列数：按内容项数决定，最少 2 列，最多 5 列。 */
internal fun panelColumns(count: Int): Int = count.coerceIn(2, 5)

/** 按列数算面板宽度：列宽 + 间距 + 左右内容内边距（28dp × 2）。 */
internal fun panelWidth(columns: Int, gap: androidx.compose.ui.unit.Dp = 14.dp): androidx.compose.ui.unit.Dp =
    PanelColumnWidth * columns + gap * (columns - 1).coerceAtLeast(0) + 56.dp

@Composable
internal fun IconAction(
    glyph: PlayerGlyph,
    size: androidx.compose.ui.unit.Dp,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Box(
        modifier
            .size(size)
            .scale(if (focused) 1.08f else 1f)
            .clip(CircleShape)
            .background(if (focused) Press else Color.Transparent)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        PlayerIcon(
            glyph = glyph,
            tint = if (focused) Color.Black else if (enabled) Ink else InkFaint,
            modifier = Modifier.size(size * 0.52f),
        )
    }
}

@Composable
internal fun TextAction(text: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Box(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (focused) Press else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Text(
            text,
            color = if (focused) Color.Black else Ink,
            fontSize = 25.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
internal fun FlatTile(
    text: String,
    emphasis: Boolean = false,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier
            .then(longPressKey(enabled, onLongClick))
            .clip(RoundedCornerShape(14.dp))
            .heightIn(min = 64.dp)
            .background(
                when {
                    emphasis -> scheme.primary.copy(alpha = 0.85f)
                    focused -> scheme.primary
                    enabled -> scheme.surfaceVariant.copy(alpha = 0.7f)
                    else -> scheme.surfaceVariant.copy(alpha = 0.35f)
                },
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused || emphasis) Color.Transparent else scheme.outline.copy(alpha = 0.4f),
                shape = RoundedCornerShape(14.dp),
            )
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 20.dp, vertical = 8.dp),        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = when {
                emphasis || focused -> scheme.onPrimary
                !enabled -> scheme.onSurface.copy(alpha = 0.38f)
                else -> scheme.onSurface
            },
            fontSize = 25.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

