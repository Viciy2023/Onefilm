package com.onefilm.android.tv.compose.design.tvos

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 2–6 段等宽分段；5–6 段自动缩字号（segmented-controls.md 宽界面 5–7 段）。 */
@Composable
fun TvosSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    firstFocus: FocusRequester? = null,
) {
    val p = LocalTvosPalette.current
    val fontSize = when {
        options.size >= 6 -> 28.sp
        options.size >= 5 -> 28.sp
        else -> 30.sp
    }
    // 进入右栏时焦点落在「已选项」而不是第一项，避免焦点看似另一个值。
    val focusIndex = if (options.isEmpty()) 0 else selectedIndex.coerceIn(0, options.lastIndex)
    val shape = RoundedCornerShape(TvosDimens.segmentRadius)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(p.track)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            TvosFocusable(
                modifier = Modifier.weight(1f).then(
                    if (index == focusIndex && firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier,
                ),
                enabled = enabled,
                selected = selected,
                shape = RoundedCornerShape(8.dp),
                focusScale = 1f,
                selectedColor = p.segOn,
                contentDescription = label,
                onClick = { onSelect(index) },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(TvosDimens.segmentHeight),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tvosText(label),
                        style = TvosType.body.copy(fontSize = fontSize),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = LocalContentColor.current,
                    )
                }
            }
        }
    }
}

/** 识别语言用：与分段控件同一套视觉，按 5 + 4 两行排（用户 2026-12-05 指定）。 */
@Composable
fun TvosSegmentedWrap(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = 5,
    enabled: Boolean = true,
    firstFocus: FocusRequester? = null,
) {
    val p = LocalTvosPalette.current
    val shape = RoundedCornerShape(TvosDimens.segmentRadius)
    val focusIndex = if (options.isEmpty()) 0 else selectedIndex.coerceIn(0, options.lastIndex)
    var index = 0
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(p.track)
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                row.forEach { label ->
                    val current = index++
                    TvosFocusable(
                        modifier = Modifier.weight(1f).then(
                            if (current == focusIndex && firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier,
                        ),
                        enabled = enabled,
                        selected = current == selectedIndex,
                        shape = RoundedCornerShape(8.dp),
                        focusScale = 1f,
                        selectedColor = p.segOn,
                        contentDescription = label,
                        onClick = { onSelect(current) },
                    ) {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(TvosDimens.segmentHeight),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = tvosText(label),
                                style = TvosType.body.copy(fontSize = 28.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = LocalContentColor.current,
                            )
                        }
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** 2–3 列选项网格：>6 项或标签太长时替代分段。 */
@Composable
fun TvosOptionGrid(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = 2,
    enabled: Boolean = true,
    firstFocus: FocusRequester? = null,
) {
    val p = LocalTvosPalette.current
    val focusIndex = if (options.isEmpty()) 0 else selectedIndex.coerceIn(0, options.lastIndex)
    var index = 0
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { label ->
                    val current = index++
                    val selected = current == selectedIndex
                    TvosFocusable(
                        modifier = Modifier.weight(1f).then(
                            if (current == focusIndex && firstFocus != null) Modifier.focusRequester(firstFocus) else Modifier,
                        ),
                        enabled = enabled,
                        selected = selected,
                        shape = RoundedCornerShape(11.dp),
                        focusScale = 1.01f,
                        selectedColor = p.card,
                        contentDescription = label,
                        onClick = { onSelect(current) },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = tvosText(label),
                                style = TvosType.body,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = LocalContentColor.current,
                            )
                            if (selected) {
                                Text(
                                    text = "✓",
                                    style = TvosType.small,
                                    color = LocalContentColor.current.copy(alpha = 0.75f),
                                )
                            }
                        }
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

enum class TvosButtonStyle { Primary, Secondary, Danger }

/** tvOS 按钮：60 高；Secondary 白底细描边；Primary 实底；Danger 红底；焦点 3dp 反色环。 */
@Composable
fun TvosActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: TvosButtonStyle = TvosButtonStyle.Secondary,
    enabled: Boolean = true,
    minWidth: Dp = 190.dp,
    height: Dp = TvosDimens.buttonHeight,
    upTarget: androidx.compose.ui.focus.FocusRequester? = null,
    downTarget: androidx.compose.ui.focus.FocusRequester? = null,
    leftTarget: androidx.compose.ui.focus.FocusRequester? = null,
    rightTarget: androidx.compose.ui.focus.FocusRequester? = null,
) {
    val p = LocalTvosPalette.current
    val shape = RoundedCornerShape(12.dp)
    val base = when (style) {
        TvosButtonStyle.Primary -> p.focus
        TvosButtonStyle.Secondary -> p.sel
        TvosButtonStyle.Danger -> p.sel
    }
    val foreground = when (style) {
        TvosButtonStyle.Primary -> p.focusFg
        TvosButtonStyle.Secondary -> p.label
        TvosButtonStyle.Danger -> p.red
    }
    TvosFocusable(
        modifier = modifier
            .widthIn(min = minWidth)
            .then(
                Modifier.focusProperties {
                    if (upTarget != null) up = upTarget
                    if (downTarget != null) down = downTarget
                    if (leftTarget != null) left = leftTarget
                    if (rightTarget != null) right = rightTarget
                },
            ),
        enabled = enabled,
        shape = shape,
        focusStyle = TvosFocusStyle.Ring,
        focusScale = 1.04f,
        baseColor = base,
        baseForeground = foreground,
        focusForeground = foreground,
        showOutline = style != TvosButtonStyle.Primary,
        focusRingColor = if (style == TvosButtonStyle.Danger) p.red else null,
        contentAlignment = Alignment.Center,
        onClick = onClick,
    ) {
        Box(
            modifier = Modifier
                .height(height)
                .padding(horizontal = 26.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = tvosText(text),
                style = TvosType.body.copy(fontSize = 30.sp, fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                color = LocalContentColor.current,
            )
        }
    }
}

/** 一整块设置面板：圆角 16 + 1dp 描边。 */
@Composable
fun TvosPanel(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val p = LocalTvosPalette.current
    val shape = RoundedCornerShape(TvosDimens.panelRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(p.panel)
            .border(1.dp, p.ring, shape),
        content = content,
    )
}

/** 16:9 预览框：主题/海报/字幕/弹幕/启动页共用。 */
@Composable
fun TvosPreviewFrame(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(shape)
            .background(Color(0xFF0B0B0C))
            .border(1.dp, Color(0x14FFFFFF), shape),
        content = content,
    )
}
