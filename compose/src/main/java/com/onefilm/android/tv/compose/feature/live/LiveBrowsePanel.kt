package com.onefilm.android.tv.compose.feature.live

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onefilm.android.tv.compose.R
import coil.compose.AsyncImage

/** 直播三列导航的轻量模型：compose 模块不能依赖 app 的 bean。 */
data class LiveGroupItem(val name: String)

data class LiveChannelItem(val number: String, val name: String, val logo: String = "", val catchup: Boolean = false)

data class LiveLineItem(
    val number: Int,
    val ipv6: Boolean,
    val replay: Boolean,
    val delayMs: Int? = null,
)
data class LiveEpgItem(val time: String, val title: String, val startMs: Long = 0L, val endMs: Long = 0L)

/**
 * 直播频道面板：尺寸与信息层级照抄 onetv-iptv 的经典面板。
 *
 * <ul>
 *   <li>频道组列：140dp，背景 90% 不透明；</li>
 *   <li>频道列：280dp，背景 80%，左侧 60dp 台标区；</li>
 *   <li>节目单列：268dp，背景 70%，默认收起为 40dp 竖排提示条，点击展开。</li>
 * </ul>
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
    onUserAction: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp)),
        horizontalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        // 频道组列（90%）
        val groupState = rememberLazyListState()
        LaunchedEffect(groupState) {
            snapshotFlow { groupState.isScrollInProgress }.collect { if (it) onUserAction() }
        }
        LazyColumn(
            modifier = Modifier
                .width(140.dp)
                .fillMaxHeight()
                .background(Color(0xE6141416)),
            state = groupState,
            contentPadding = PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(groups) { index, group ->
                GroupItem(
                    name = group.name,
                    selected = index == groupIndex,
                    onClick = { onSelectGroup(index) },
                    onFocused = { onGroupFocused(index) },
                )
            }
        }

        // 频道列（80%，左侧 60dp 台标）
        val channelState = rememberLazyListState()
        val initialFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            // 面板打开时焦点回到当前正在播放的频道
            runCatching { initialFocus.requestFocus() }
        }
        LaunchedEffect(channelState) {
            snapshotFlow { channelState.isScrollInProgress }.collect { if (it) onUserAction() }
        }
        LaunchedEffect(channelIndex) {
            if (channelIndex in channels.indices) {
                channelState.animateScrollToItem(channelIndex)
            }
        }
        LazyColumn(
            modifier = Modifier
                .width(280.dp)
                .fillMaxHeight()
                .background(Color(0xCC202022)),
            state = channelState,
            contentPadding = PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(channels) { index, channel ->
                ChannelItem(
                    channel = channel,
                    selected = index == channelIndex,
                    onClick = { onSelectChannel(index) },
                    onLongClick = { onLongPressChannel(index) },
                    modifier = if (index == channelIndex) Modifier.focusRequester(initialFocus) else Modifier,
                )
            }
        }

        // 节目单列（70%）：有节目时自动展开并滚到当前正在播的节目
        if (epgVisible) {
            val epgState = rememberLazyListState()
            LaunchedEffect(epgState) {
                snapshotFlow { epgState.isScrollInProgress }.collect { if (it) onUserAction() }
            }
            val nowMs = remember { mutableStateOf(System.currentTimeMillis()) }
            LaunchedEffect(Unit) {
                while (true) {
                    delay(15_000L)
                    nowMs.value = System.currentTimeMillis()
                }
            }
            val currentIndex = epg.indexOfFirst { it.startMs in 1..nowMs.value && nowMs.value < it.endMs }
            val canReplayFlag = canReplay
            LaunchedEffect(epg, currentIndex) {
                if (currentIndex >= 0) runCatching { epgState.animateScrollToItem(currentIndex) }
            }
            if (epg.isEmpty()) {
                Box(
                    modifier = Modifier
                        .width(268.dp)
                        .fillMaxHeight()
                        .background(Color(0xB31A1A1C)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.live_epg_empty),
                        color = Color(0xFF9E9EA3),
                        fontSize = 13.sp,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .width(268.dp)
                        .fillMaxHeight()
                        .background(Color(0xB31A1A1C)),
                    state = epgState,
                    contentPadding = PaddingValues(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    itemsIndexed(epg) { index, data ->
                        EpgItem(
                            item = data,
                            current = index == currentIndex,
                            now = nowMs.value,
                            canReplay = canReplayFlag,
                            onClick = { onSelectEpg(index) },
                        )
                    }
                }
            }
        } else {
            EpgCollapsedTip(onToggleEpg)
        }
    }
}

/** 收起态的竖排提示条：点击展开节目单（对齐 onetv-iptv 的“向右查看节目单”）。 */
@Composable
private fun EpgCollapsedTip(onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(40.dp)
            .fillMaxHeight()
            .background(Color(0xB31A1A1C))
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onClick() })
            },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        "节目单".forEach { char ->
            Text(
                text = char.toString(),
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GroupItem(
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
    onFocused: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    focused -> Color.White
                    selected -> Color.White.copy(alpha = 0.18f)
                    else -> Color.White.copy(alpha = 0.06f)
                },
            )
            .onFocusChanged {
                focused = it.isFocused || it.hasFocus
                if (focused) onFocused()
            }
            .combinedClickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name,
            color = if (focused) Color.Black else Color.White,
            fontSize = 14.sp,
            fontWeight = if (focused || selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChannelItem(
    channel: LiveChannelItem,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    focused -> Color.White
                    selected -> Color.White.copy(alpha = 0.18f)
                    else -> Color.Transparent
                },
            )
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 顺序：序号 → LOGO → 频道名
        Text(
            text = channel.number,
            color = if (focused) Color.Black.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.6f),
            fontSize = 12.sp,
            maxLines = 1,
            modifier = Modifier.width(34.dp),
        )
        Box(
            modifier = Modifier
                .width(60.dp)
                .fillMaxHeight(),
            contentAlignment = Alignment.Center,
        ) {
            if (channel.logo.isNotBlank()) {
                AsyncImage(
                    model = channel.logo,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    placeholder = painterResource(R.drawable.live_splash_logo),
                    error = painterResource(R.drawable.live_splash_logo),
                    modifier = Modifier.fillMaxSize().padding(vertical = 5.dp),
                )
            } else {
                Image(
                    painter = painterResource(R.drawable.live_splash_logo),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(vertical = 5.dp),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = channel.name,
            color = if (focused) Color.Black else Color.White,
            fontSize = 14.sp,
            fontWeight = if (focused || selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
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
    var focused by remember { mutableStateOf(false) }
    val duration = item.endMs - item.startMs
    val fraction = if (duration > 0L) ((now - item.startMs).toFloat() / duration).coerceIn(0f, 1f) else 0f
    val past = item.endMs in 1..now
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(
                when {
                    focused -> Color.White
                    current -> Color.White.copy(alpha = 0.22f)
                    else -> Color.Transparent
                },
            )
            .onFocusChanged { focused = it.isFocused || it.hasFocus }
            .combinedClickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = item.time,
            color = if (focused) Color.Black.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.6f),
            fontSize = 11.sp,
            modifier = Modifier.width(56.dp),
        )
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.title,
                    color = if (focused) Color.Black else Color.White,
                    fontSize = 13.sp,
                    fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (canReplay && past && !current) {
                    Text(
                        text = stringResource(R.string.live_epg_replay),
                        color = if (focused) Color.Black.copy(alpha = 0.6f) else Color(0xFFA8C8FF),
                        fontSize = 10.sp,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
            if (current) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.25f)),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(fraction)
                            .fillMaxHeight()
                            .background(Color.White),
                    )
                }
            }
        }
    }
}

/** 线路选择面板：统一面板样式，每行显示回放支持、IP 属性与延迟。 */
@Composable
fun LiveLinePanel(
    lines: List<LiveLineItem>,
    currentIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .width(460.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xF21C1C1E))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "选择线路",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
        )
        lines.forEachIndexed { index, line ->
            var focused by remember { mutableStateOf(false) }
            val selected = index == currentIndex
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        when {
                            focused -> Color.White
                            selected -> Color.White.copy(alpha = 0.18f)
                            else -> Color.Transparent
                        },
                    )
                    .onFocusChanged { focused = it.isFocused || it.hasFocus }
                    .clickable { onSelect(index) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "第${line.number}条线路",
                    color = if (focused) Color.Black else Color.White,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (line.replay) "支持回放" else "不支持回放",
                    color = if (focused) Color.Black.copy(alpha = 0.65f) else Color(0xFFA8C8FF),
                    fontSize = 11.sp,
                )
                Text(
                    text = if (line.ipv6) "IPV6" else "IPV4",
                    color = if (focused) Color.Black.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.6f),
                    fontSize = 11.sp,
                    modifier = Modifier.padding(start = 8.dp),
                )
                Text(
                    text = line.delayMs?.let { "${it}ms" } ?: "—",
                    color = if (focused) Color.Black.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.6f),
                    fontSize = 11.sp,
                    modifier = Modifier.padding(start = 8.dp).width(52.dp),
                )
            }
        }
    }
}