package com.onefilm.android.tv.compose.feature.live

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.onefilm.android.tv.compose.R
import com.onefilm.android.tv.compose.design.ThemeController
import com.onefilm.android.tv.compose.design.tvos.LocalTvosIsDark
import com.onefilm.android.tv.compose.design.tvos.LocalTvosPalette
import com.onefilm.android.tv.compose.design.tvos.TvosTheme
import kotlinx.coroutines.delay

/** 直播三列导航的轻量模型：compose 模块不能依赖 app 的 bean。 */
data class LiveGroupItem(val name: String, val count: Int = 0)

data class LiveChannelItem(val number: String, val name: String, val logo: String = "", val catchup: Boolean = false)

data class LiveLineItem(
    val number: Int,
    val ipv6: Boolean,
    val replay: Boolean,
    val delayMs: Int? = null,
)
data class LiveEpgItem(val time: String, val title: String, val startMs: Long = 0L, val endMs: Long = 0L)

/**
 * 直播频道面板（tvOS 重设计，2026-12-08）。
 *
 * 视觉：一整块面板上下贴齐屏幕、右侧上下圆角；三列（分组 / 频道 / 节目单）靠**三层透明度**
 * 分出前后层次，不再用硬编码深色和分隔线。
 *
 * 行为与旧版完全一致，一律不改：
 * - 焦点落到分组即切该组频道列表（[onGroupFocused] → 宿主 onSelectGroup）；
 * - 切组后同步预览该频道节目单（[onChannelFocused]）；
 * - 节目单加载成功后由宿主自动展开，本组件不提供开关；
 * - 频道列表 / 节目单自动滚到当前项；长按频道换线（[onLongPressChannel]）。
 */
@Composable
fun LiveBrowsePanel(
    groups: List<LiveGroupItem>,
    channels: List<LiveChannelItem>,
    groupIndex: Int,
    channelIndex: Int,
    epg: List<LiveEpgItem>,
    epgVisible: Boolean,
    canReplay: Boolean = false,
    /** 线路列表与当前线路索引（直播页线路面板）。 */
    lines: List<LiveLineItem> = emptyList(),
    lineIndex: Int = 0,
    onSelectLine: (Int) -> Unit = {},
    onToggleEpg: () -> Unit,
    onSelectGroup: (Int) -> Unit,
    onGroupFocused: (Int) -> Unit = {},
    onSelectChannel: (Int) -> Unit,
    onSelectEpg: (Int) -> Unit,
    onLongPressChannel: (Int) -> Unit,
    /** 焦点落到某个频道时回调（用于立即预览该频道节目单）。 */
    onChannelFocused: (Int) -> Unit = {},
    onUserAction: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val dark = when (ThemeController.mode) {
        0 -> false
        1 -> true
        else -> isSystemInDarkTheme()
    }
    // 与首页/分类/设置同源：按宽度对齐 1920 画布。
    // 不放 fitHeight：面板是侧栏，手机超宽屏按宽度对齐后仍占 79% 宽、字号不变小；电视上两者等价。
    TvosTheme(darkTheme = dark) {
        val p = LocalTvosPalette.current
    val dark = LocalTvosIsDark.current
        // 右侧上下圆角，左侧贴边。
        val panelShape = RoundedCornerShape(topEnd = 26.dp, bottomEnd = 26.dp)
        var hintVisible by remember { mutableStateOf(true) }
        val hintAlpha by animateFloatAsState(
            targetValue = if (hintVisible) 1f else 0f,
            animationSpec = tween(durationMillis = 420),
            label = "channel-hint",
        )
        LaunchedEffect(Unit) {
            delay(3000L)
            hintVisible = false
        }

        Column(
            modifier = modifier
                .fillMaxHeight()
                .width(1500.dp)
                .clip(panelShape),
        ) {
            Row(Modifier.fillMaxWidth().weight(1f)) {
                GroupColumn(
                    groups = groups,
                    groupIndex = groupIndex,
                    onSelectGroup = onSelectGroup,
                    onGroupFocused = onGroupFocused,
                    onUserAction = onUserAction,
                )
                ChannelColumn(
                    channels = channels,
                    channelIndex = channelIndex,
                    onSelectChannel = onSelectChannel,
                    onLongPressChannel = onLongPressChannel,
                    onChannelFocused = onChannelFocused,
                    onUserAction = onUserAction,
                )
                EpgColumn(
                    epg = epg,
                    epgVisible = epgVisible,
                    canReplay = canReplay,
                    onSelectEpg = onSelectEpg,
                    onToggleEpg = onToggleEpg,
                    onUserAction = onUserAction,
                )
            }
            // 底部遥控器提示：3 秒后淡出，位置固定不跳动。
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .background(p.panel.copy(alpha = 0.97f))
                    .alpha(hintAlpha),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KeyHint("↑ ↓", "选择")
                Spacer(Modifier.width(26.dp))
                KeyHint("← →", "分组 / 节目单")
                Spacer(Modifier.width(26.dp))
                KeyHint("OK", "换台")
                Spacer(Modifier.width(26.dp))
                KeyHint("返回", "关闭")
            }
        }
    }
}

@Composable
private fun KeyHint(key: String, label: String) {
    val p = LocalTvosPalette.current
    val dark = LocalTvosIsDark.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = key,
            color = p.label.copy(alpha = 0.85f),
            fontSize = 19.sp,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(p.icoBg)
                .padding(horizontal = 11.dp, vertical = 3.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(text = label, color = p.label2, fontSize = 21.sp)
    }
}

/** 分组列：最透的一层（layer .80）。 */
@Composable
private fun GroupColumn(
    groups: List<LiveGroupItem>,
    groupIndex: Int,
    onSelectGroup: (Int) -> Unit,
    onGroupFocused: (Int) -> Unit,
    onUserAction: () -> Unit,
) {
    val p = LocalTvosPalette.current
    val dark = LocalTvosIsDark.current
    val state = rememberLazyListState()
    LaunchedEffect(state) {
        snapshotFlow { state.isScrollInProgress }.collect { if (it) onUserAction() }
    }
    Column(
        Modifier
            .width(300.dp)
            .fillMaxHeight()
            .background(p.panel.copy(alpha = 0.80f)),
    ) {
        ColumnHeader(title = "分组", extra = "${groups.size} 组")
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = state,
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(groups) { index, group ->
                GroupItem(
                    name = group.name,
                    count = group.count,
                    selected = index == groupIndex,
                    onClick = { onSelectGroup(index) },
                    onFocused = { onGroupFocused(index) },
                )
            }
        }
    }
}

/** 频道列：中间一层（layer .90）。 */
@Composable
private fun ChannelColumn(
    channels: List<LiveChannelItem>,
    channelIndex: Int,
    onSelectChannel: (Int) -> Unit,
    onLongPressChannel: (Int) -> Unit,
    onChannelFocused: (Int) -> Unit,
    onUserAction: () -> Unit,
) {
    val p = LocalTvosPalette.current
    val dark = LocalTvosIsDark.current
    val state = rememberLazyListState()
    val initialFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        // 面板打开时焦点回到当前正在播放的频道：等首帧测量完成，否则焦点会留在遮罩上。
        repeat(6) {
            delay(80)
            if (runCatching { initialFocus.requestFocus() }.isSuccess) return@LaunchedEffect
        }
    }
    LaunchedEffect(state) {
        snapshotFlow { state.isScrollInProgress }.collect { if (it) onUserAction() }
    }
    LaunchedEffect(channels, channelIndex) {
        // 组切换后频道列表立即刷新：同步预览当前频道的节目单，不必先点一次频道。
        if (channelIndex in channels.indices) onChannelFocused(channelIndex)
    }
    LaunchedEffect(channelIndex) {
        if (channelIndex in channels.indices) {
            state.animateScrollToItem(channelIndex)
        }
    }
    Column(
        Modifier
            .width(640.dp)
            .fillMaxHeight()
            .background(p.panel.copy(alpha = 0.90f)),
    ) {
        ColumnHeader(title = "频道", extra = "本组 ${channels.size} 个")
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = state,
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(channels) { index, channel ->
                ChannelItem(
                    channel = channel,
                    selected = index == channelIndex,
                    onClick = { onSelectChannel(index) },
                    onLongClick = { onLongPressChannel(index) },
                    onFocus = { onChannelFocused(index) },
                    modifier = if (index == channelIndex) Modifier.focusRequester(initialFocus) else Modifier,
                )
            }
        }
    }
}

/** 节目单列：最实的一层（layer .97）。展开与否完全由宿主决定，这里只负责画。 */
@Composable
private fun EpgColumn(
    epg: List<LiveEpgItem>,
    epgVisible: Boolean,
    canReplay: Boolean,
    onSelectEpg: (Int) -> Unit,
    onToggleEpg: () -> Unit,
    onUserAction: () -> Unit,
) {
    val p = LocalTvosPalette.current
    val dark = LocalTvosIsDark.current
    if (!epgVisible) {
        // 收起态：窄条提示，点一下展开（不出现竖排逐字排版）。
        Box(
            Modifier
                .width(96.dp)
                .fillMaxHeight()
                .background(p.panel.copy(alpha = 0.97f))
                .combinedClickable(onClick = onToggleEpg),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "节目单",
                color = p.label2,
                fontSize = 24.sp,
                modifier = Modifier.rotate(-90f),
            )
        }
        return
    }
    val state = rememberLazyListState()
    LaunchedEffect(state) {
        snapshotFlow { state.isScrollInProgress }.collect { if (it) onUserAction() }
    }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000L)
            nowMs = System.currentTimeMillis()
        }
    }
    val currentIndex = epg.indexOfFirst { it.startMs in 1..nowMs && nowMs < it.endMs }
    LaunchedEffect(epg, currentIndex) {
        if (currentIndex >= 0) runCatching { state.animateScrollToItem(currentIndex) }
    }
    Column(
        Modifier
            .width(560.dp)
            .fillMaxHeight()
            .background(p.panel.copy(alpha = 0.97f)),
    ) {
        ColumnHeader(title = "节目单", extra = "今天")
        if (epg.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.live_epg_empty),
                    color = p.label2,
                    fontSize = 24.sp,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = state,
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(epg) { index, data ->
                    EpgItem(
                        item = data,
                        current = index == currentIndex,
                        now = nowMs,
                        canReplay = canReplay,
                        onClick = { onSelectEpg(index) },
                    )
                }
            }
        }
    }
}

/** 列头：eyebrow 22sp + 说明 20sp，三列统一。 */
@Composable
private fun ColumnHeader(title: String, extra: String) {
    val p = LocalTvosPalette.current
    val dark = LocalTvosIsDark.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 16.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            text = title,
            color = p.label.copy(alpha = 0.55f),
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.width(20.dp))
        Text(
            text = extra,
            color = p.label.copy(alpha = 0.4f),
            fontSize = 20.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GroupItem(
    name: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
    onFocused: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val p = LocalTvosPalette.current
    val dark = LocalTvosIsDark.current
    var focused by remember { mutableStateOf(false) }
    // 暗色主题下不要用纯白反色：很多频道 LOGO 是白色，翻白后完全看不见。
    // 改用深灰底 + 亮描边，白 LOGO 依然清晰，焦点也仍然一眼可辨。
    val focusBg = if (dark) Color(0xFF3A3A3C) else p.focus
    val focusFg = if (dark) Color(0xFFFFFFFF) else p.focusFg
    val fg = if (focused) focusFg else p.label
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(76.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                when {
                    focused -> focusBg
                    selected -> p.sel
                    else -> Color.Transparent
                },
            )
            .then(
                if (focused) {
                    Modifier.border(2.dp, focusFg.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                } else {
                    Modifier
                },
            )
            .onFocusChanged {
                focused = it.isFocused || it.hasFocus
                if (focused) onFocused()
            }
            .focusable()
            .combinedClickable(onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = name,
            color = fg,
            fontSize = 26.sp,
            fontWeight = if (focused || selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (count > 0) {
            Text(
                text = "$count",
                color = fg.copy(alpha = 0.45f),
                fontSize = 20.sp,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelItem(
    channel: LiveChannelItem,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onFocus: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val p = LocalTvosPalette.current
    val dark = LocalTvosIsDark.current
    var focused by remember { mutableStateOf(false) }
    // 暗色主题下不要用纯白反色：很多频道 LOGO 是白色，翻白后完全看不见。
    // 改用深灰底 + 亮描边，白 LOGO 依然清晰，焦点也仍然一眼可辨。
    val focusBg = if (dark) Color(0xFF3A3A3C) else p.focus
    val focusFg = if (dark) Color(0xFFFFFFFF) else p.focusFg
    val fg = if (focused) focusFg else p.label
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                when {
                    focused -> focusBg
                    selected -> p.sel
                    else -> Color.Transparent
                },
            )
            .then(
                if (focused) {
                    Modifier.border(2.dp, focusFg.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                } else {
                    Modifier
                },
            )
            .onFocusChanged {
                focused = it.isFocused || it.hasFocus
                if (it.isFocused) onFocus()
            }
            .focusable()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 当前频道：左侧 4dp 竖条（不靠颜色单独表达）
        if (selected) {
            Box(
                Modifier
                    .width(4.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(fg),
            )
        } else {
            Spacer(Modifier.width(4.dp))
        }
        Spacer(Modifier.width(14.dp))
        // 序号
        Text(
            text = channel.number,
            color = fg.copy(alpha = 0.5f),
            fontSize = 24.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.width(72.dp),
        )
        // 台标：直接按频道 LOGO 原始比例加载（不套固定卡片、不加底色）
        Box(
            modifier = Modifier
                .width(120.dp)
                .fillMaxHeight()
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (channel.logo.isNotBlank()) {
                AsyncImage(
                    model = channel.logo,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    placeholder = painterResource(R.drawable.live_splash_logo),
                    error = painterResource(R.drawable.live_splash_logo),
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Image(
                    painter = painterResource(R.drawable.live_splash_logo),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.width(20.dp))
        Text(
            text = channel.name,
            color = fg,
            fontSize = 28.sp,
            fontWeight = if (focused || selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                // 遥控器落在这条频道上时，超长的频道名自右往左流动显示；放不下才滚，短名不动。
                .then(
                    if (focused) {
                        // 只传两个版本都有的参数（repeatDelayMillis 是 1.7+ 才有的）
                        Modifier.basicMarquee(
                            iterations = Int.MAX_VALUE,
                            initialDelayMillis = 600,
                        )
                    } else {
                        Modifier
                    },
                ),
        )
        if (selected) {
            Spacer(Modifier.width(14.dp))
            Text(
                text = "正在播",
                color = if (focused) focusBg else p.panel,
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (focused) focusFg else p.label)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EpgItem(
    item: LiveEpgItem,
    current: Boolean,
    now: Long,
    canReplay: Boolean,
    onClick: () -> Unit,
) {
    val p = LocalTvosPalette.current
    val dark = LocalTvosIsDark.current
    var focused by remember { mutableStateOf(false) }
    val duration = item.endMs - item.startMs
    val fraction = if (duration > 0L) ((now - item.startMs).toFloat() / duration).coerceIn(0f, 1f) else 0f
    val past = item.endMs in 1..now
    // 暗色主题下不要用纯白反色：很多频道 LOGO 是白色，翻白后完全看不见。
    // 改用深灰底 + 亮描边，白 LOGO 依然清晰，焦点也仍然一眼可辨。
    val focusBg = if (dark) Color(0xFF3A3A3C) else p.focus
    val focusFg = if (dark) Color(0xFFFFFFFF) else p.focusFg
    val fg = if (focused) focusFg else p.label
    val statusGreen = if (dark) Color(0xFF30D158) else Color(0xFF1E9E4A)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(74.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                when {
                    focused -> focusBg
                    current -> p.sel
                    else -> Color.Transparent
                },
            )
            .then(
                if (focused) {
                    Modifier.border(2.dp, focusFg.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                } else {
                    Modifier
                },
            )
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .focusable()
            .combinedClickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = item.time,
            color = fg.copy(alpha = 0.55f),
            fontSize = 22.sp,
            maxLines = 1,
            modifier = Modifier.width(160.dp),
        )
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.title,
                    color = fg,
                    fontSize = 25.sp,
                    fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (canReplay && past && !current) {
                    Text(
                        text = stringResource(R.string.live_epg_replay),
                        color = if (focused) fg.copy(alpha = 0.75f) else statusGreen,
                        fontSize = 20.sp,
                        maxLines = 1,
                        modifier = Modifier.padding(start = 10.dp),
                    )
                }
                if (current) {
                    Text(
                        text = "正在播",
                        color = if (focused) focusBg else p.panel,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        modifier = Modifier
                            .padding(start = 10.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (focused) focusFg else p.label)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }
            if (current) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background((if (focused) focusFg else p.label).copy(alpha = 0.2f)),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(fraction)
                            .fillMaxHeight()
                            .background(if (focused) focusFg else p.label),
                    )
                }
            }
        }
    }
}
