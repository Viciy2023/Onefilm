package com.onefilm.android.tv.compose.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Monitor
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.SyncAlt
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onefilm.android.tv.compose.R

/** 菜单图标：Material Icons 近似 Apple SF 造型，统一由这里映射。 */
private fun menuGlyphIcon(glyph: MenuGlyph): ImageVector = when (glyph) {
    MenuGlyph.Opening -> Icons.Outlined.Schedule
    MenuGlyph.Ending -> Icons.Outlined.Schedule
    MenuGlyph.Danmaku -> Icons.Outlined.ChatBubbleOutline
    MenuGlyph.Ai -> Icons.Outlined.AutoAwesome
    MenuGlyph.Speed -> Icons.Outlined.Speed
    MenuGlyph.Resize -> Icons.Outlined.AspectRatio
    MenuGlyph.Favorite -> Icons.Outlined.FavoriteBorder
    MenuGlyph.Engine -> Icons.Outlined.Memory
    MenuGlyph.Line -> Icons.Outlined.SwapHoriz
    MenuGlyph.Refresh -> Icons.Outlined.Refresh
    MenuGlyph.Episodes -> Icons.Outlined.GridView
    MenuGlyph.Replay -> Icons.Outlined.Replay
    MenuGlyph.Description -> Icons.Outlined.Info
    MenuGlyph.Parse -> Icons.Outlined.AutoFixHigh
    MenuGlyph.Loop -> Icons.Outlined.Repeat
    MenuGlyph.Edition -> Icons.Outlined.Layers
    MenuGlyph.Chapter -> Icons.Outlined.FormatListBulleted
    MenuGlyph.Tracks -> Icons.Outlined.ViewList
    MenuGlyph.Pip -> Icons.Outlined.PictureInPictureAlt
    MenuGlyph.Cast -> Icons.Outlined.Cast
    MenuGlyph.Quality -> Icons.Outlined.HighQuality
    MenuGlyph.Subtitle -> Icons.Outlined.Subtitles
    MenuGlyph.Decode -> Icons.Outlined.Code
    MenuGlyph.Render -> Icons.Outlined.Monitor
    MenuGlyph.Audio -> Icons.Outlined.VolumeUp
    MenuGlyph.Video -> Icons.Outlined.Movie
    MenuGlyph.Av -> Icons.Outlined.SyncAlt
    MenuGlyph.More -> Icons.Outlined.MoreHoriz
    MenuGlyph.Fullscreen -> Icons.Outlined.FullscreenExit
}

/**
 * 点播播放器底栏：左侧 transport（播放暂停 / 上一集 / 下一集），
 * 中间图标胶囊菜单，剧集名/时间两行，右侧工具与「更多」按宽度动态排列。
 */
@Composable
internal fun VodMenuRow(
    entries: List<PlayerMenuEntry>,
    title: String,
    time: String,
    /** 非空时在第二行下方显示节目进度（0..1），用于直播节目单。 */
    progress: Float? = null,
    isPlaying: Boolean,
    onPlayPause: () -> Unit,
    onPrevious: (() -> Unit)?,
    onNext: (() -> Unit)?,
    onMore: (List<PlayerMenuEntry>) -> Unit,
    onFullscreen: () -> Unit,
    playFocusRequester: FocusRequester? = null,
    fullscreenFocusRequester: FocusRequester? = null,
    firstItemFocusRequester: FocusRequester? = null,
    itemFocusRequesters: List<FocusRequester>? = null,
    onItemFocused: ((Int) -> Unit)? = null,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val measurer = rememberTextMeasurer()
        val labelStyle = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Medium)
        val spacing = 8.dp
        val transportWidth = 128.dp + 96.dp + 96.dp
        val titleWidth = 300.dp
        val minItemWidth = 104.dp
        val itemPadding = 24.dp
        val fullscreenWidth = minItemWidth
        val moreWidth = minItemWidth
        val widths = entries.map { entry ->
            val textWidth = with(density) {
                measurer.measure(entry.label, labelStyle).size.width.toDp()
            }
            maxOf(textWidth + itemPadding, minItemWidth)
        }
        // 剧名/时间固定在整行中心；菜单按左右两块剩余宽度分配，溢出进「更多」。
        val transportBlock = transportWidth + 1.dp
        val titleZoneStart = ((maxWidth - titleWidth) / 2).coerceAtLeast(transportBlock + spacing * 2)
        val leftLimit = (titleZoneStart - transportBlock - spacing * 4).coerceAtLeast(0.dp)
        val rightLimit = (
            maxWidth - (titleZoneStart + titleWidth) - fullscreenWidth - spacing * 2
            ).coerceAtLeast(0.dp)

        var leftUsed = 0.dp
        var leftCount = 0
        for (index in entries.indices) {
            if (leftUsed + widths[index] + spacing <= leftLimit) {
                leftUsed += widths[index] + spacing
                leftCount++
            } else break
        }

        var rightUsed = 0.dp
        var rightCount = 0
        var fitsRight = true
        for (index in leftCount until entries.size) {
            if (rightUsed + widths[index] + spacing <= rightLimit) {
                rightUsed += widths[index] + spacing
                rightCount++
            } else {
                fitsRight = false
                break
            }
        }
        if (!fitsRight) {
            rightUsed = 0.dp
            rightCount = 0
            val limited = (rightLimit - moreWidth - spacing).coerceAtLeast(0.dp)
            for (index in leftCount until entries.size) {
                if (rightUsed + widths[index] + spacing <= limited) {
                    rightUsed += widths[index] + spacing
                    rightCount++
                } else break
            }
        }
        val tailIndex = leftCount + rightCount
        val hasOverflow = tailIndex < entries.size
        val leftEntries = entries.subList(0, leftCount)
        val rightEntries = entries.subList(leftCount, tailIndex)
        // 让剧名块的左边缘精确落在中心：左侧内容不足时补空隙。
        val leftEdge = transportBlock + leftUsed + spacing * 3
        val titleLeading = (titleZoneStart - leftEdge - spacing * 2).coerceAtLeast(0.dp)

        Row(
            Modifier.fillMaxWidth().focusGroup(),
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TransportButton(
                glyph = if (isPlaying) PlayerGlyph.Pause else PlayerGlyph.Play,
                size = 128.dp,
                primary = true,
                focusRequester = playFocusRequester,
            ) { onPlayPause() }
            TransportButton(PlayerGlyph.Previous, 96.dp, enabled = onPrevious != null) { onPrevious?.invoke() }
            TransportButton(PlayerGlyph.Next, 96.dp, enabled = onNext != null) { onNext?.invoke() }
            Box(
                Modifier
                    .width(1.dp)
                    .height(64.dp)
                    .background(Ink.copy(alpha = 0.18f)),
            )

            var menuRequesterAssigned = false
            val firstEnabledIndex = entries.indexOfFirst { it.enabled }
            leftEntries.forEachIndexed { index, entry ->
                val requester = if (!menuRequesterAssigned && index == firstEnabledIndex) {
                    menuRequesterAssigned = true
                    firstItemFocusRequester
                } else null
                VodMenuItem(
                    entry = entry,
                    width = widths[index],
                    focusRequester = requester,
                    extraFocusRequester = itemFocusRequesters?.getOrNull(index),
                    onFocused = { onItemFocused?.invoke(index) },
                )
            }
            if (titleLeading > 0.dp) Spacer(Modifier.width(titleLeading))
            Column(
                Modifier.width(titleWidth),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = title,
                    color = Ink,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Text(
                    text = time,
                    color = InkDim,
                    fontSize = 24.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                if (progress != null) {
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier
                            .width(200.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Ink.copy(alpha = 0.24f)),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(progress.coerceIn(0f, 1f))
                                .height(4.dp)
                                .background(Ink),
                        )
                    }
                }
            }
            rightEntries.forEachIndexed { offset, entry ->
                val index = leftCount + offset
                val requester = if (!menuRequesterAssigned && index == firstEnabledIndex) {
                    menuRequesterAssigned = true
                    firstItemFocusRequester
                } else null
                VodMenuItem(
                    entry = entry,
                    width = widths[index],
                    focusRequester = requester,
                    extraFocusRequester = itemFocusRequesters?.getOrNull(index),
                    onFocused = { onItemFocused?.invoke(index) },
                )
            }
            if (hasOverflow) {
                VodMenuItem(
                    entry = PlayerMenuEntry(
                        label = stringResource(R.string.common_more),
                        glyph = MenuGlyph.More,
                    ),
                    width = moreWidth,
                ) { onMore(entries.drop(tailIndex)) }
            }
            Spacer(Modifier.weight(1f))
            VodMenuItem(
                entry = PlayerMenuEntry(
                    label = stringResource(R.string.player_fullscreen),
                    glyph = MenuGlyph.Fullscreen,
                ),
                width = fullscreenWidth,
                focusRequester = fullscreenFocusRequester,
                onClick = { onFullscreen() },
            )
        }
    }
}

@Composable
private fun TransportButton(
    glyph: PlayerGlyph,
    size: Dp,
    primary: Boolean = false,
    enabled: Boolean = true,
    focusRequester: FocusRequester? = null,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    // 注意：这里不能再用 Modifier.focusable()——它会和 clickable 各建一个焦点节点，
    // 焦点落在外层节点上，内层 clickable 的 interaction 收不到 FocusInteraction，导致没有焦点态。
    var focused by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    // 焦点态用「反转色 + 轻微放大」：primary 在暗色主题里接近白色，直接用 primary 会让白色播放键看不出变化。
    val bg = when {
        focused -> if (primary) Color.Black else Color.White
        primary -> Color.White
        else -> scheme.surfaceVariant.copy(alpha = 0.8f)
    }
    Box(
        Modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .size(size)
            .scale(if (focused) 1.06f else 1f)
            .clip(CircleShape)
            .background(bg)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        PlayerIcon(
            glyph = glyph,
            tint = when {
                focused -> if (primary) Color.White else Color.Black
                primary -> Color.Black
                enabled -> scheme.onSurface
                else -> scheme.onSurface.copy(alpha = 0.38f)
            },
            modifier = Modifier.size(size * 0.5f),
        )
    }
}

/**
 * 点播底栏菜单项（方案 A）：图标在上、文字在下。
 * [onDark] = true 用于播放器画面上的底栏（白字，聚焦白底黑字）；
 * false 用于「更多」面板，颜色跟随 APP 主题。
 */
@Composable
internal fun VodMenuItem(
    entry: PlayerMenuEntry,
    width: Dp? = null,
    modifier: Modifier = Modifier,
    iconSize: Dp = 36.dp,
    labelSize: TextUnit = 30.sp,
    onDark: Boolean = true,
    showBackground: Boolean = false,
    focusRequester: FocusRequester? = null,
    extraFocusRequester: FocusRequester? = null,
    onFocused: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scheme = MaterialTheme.colorScheme
    val baseColor = if (onDark) Ink else scheme.onSurface
    val contentColor = when {
        focused -> if (onDark) Color(0xFF141416) else scheme.onPrimary
        entry.enabled -> baseColor
        else -> baseColor.copy(alpha = 0.38f)
    }
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .then(if (extraFocusRequester != null) Modifier.focusRequester(extraFocusRequester) else Modifier)
            .onFocusChanged { if (it.isFocused) onFocused?.invoke() }
            .then(longPressKey(entry.enabled, entry.onLongClick))
            .then(if (width != null) Modifier.width(width) else Modifier)
            .heightIn(min = 92.dp)
            .clip(shape)
            .background(
                when {
                    focused -> if (onDark) Ink else scheme.primary
                    showBackground -> scheme.surfaceVariant.copy(alpha = 0.55f)
                    else -> Color.Transparent
                },
            )
            .then(
                if (showBackground && !focused) {
                    Modifier.border(1.dp, scheme.outline.copy(alpha = 0.35f), shape)
                } else {
                    Modifier
                },
            )
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                enabled = entry.enabled,
                onClick = { onClick?.invoke() ?: entry.onClick() },
                onLongClick = entry.onLongClick,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        entry.glyph?.let { glyph ->
            Icon(
                imageVector = menuGlyphIcon(glyph),
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(iconSize),
            )
        }
        Text(
            text = entry.label,
            color = contentColor,
            fontSize = labelSize,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}
