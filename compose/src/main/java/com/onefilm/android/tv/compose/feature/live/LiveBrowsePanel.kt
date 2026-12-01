package com.onefilm.android.tv.compose.feature.live

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

/** 直播三列导航的轻量模型：compose 模块不能依赖 app 的 bean。 */
data class LiveGroupItem(val name: String)

data class LiveChannelItem(val number: String, val name: String, val logo: String = "")

data class LiveEpgItem(val time: String, val title: String)

/**
 * 直播频道面板：尺寸与信息层级照抄 onetv-iptv 的经典面板。
 *
 * <ul>
 *   <li>频道组列：宽 140dp，项内 8dp 留白，选中亮底；</li>
 *   <li>频道列：宽 280dp，每项左侧 60dp 台标区 + 频道名/节目名两行；</li>
 *   <li>节目单列：宽 268dp；</li>
 *   <li>整块面板：外层 24dp 留白 + 12dp 圆角（由调用方设置）。</li>
 * </ul>
 */
@Composable
fun LiveBrowsePanel(
    groups: List<LiveGroupItem>,
    channels: List<LiveChannelItem>,
    groupIndex: Int,
    channelIndex: Int,
    epg: List<LiveEpgItem>,
    onSelectGroup: (Int) -> Unit,
    onSelectChannel: (Int) -> Unit,
    onSelectEpg: (Int) -> Unit,
    onLongPressChannel: (Int) -> Unit,
    onUserAction: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xF0141416)),
        horizontalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        // 频道组列
        val groupState = rememberLazyListState()
        LaunchedEffect(groupState) {
            snapshotFlow { groupState.isScrollInProgress }.collect { if (it) onUserAction() }
        }
        LazyColumn(
            modifier = Modifier
                .width(140.dp)
                .fillMaxHeight()
                .background(Color(0xF01A1A1C)),
            state = groupState,
            contentPadding = PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(groups) { index, group ->
                GroupItem(
                    name = group.name,
                    selected = index == groupIndex,
                    onClick = { onSelectGroup(index) },
                )
            }
        }

        // 频道列（左侧 60dp 台标）
        val channelState = rememberLazyListState()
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
                .background(Color(0xF0202022)),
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
                )
            }
        }

        // 节目单列
        val epgState = rememberLazyListState()
        LaunchedEffect(epgState) {
            snapshotFlow { epgState.isScrollInProgress }.collect { if (it) onUserAction() }
        }
        LazyColumn(
            modifier = Modifier
                .width(268.dp)
                .fillMaxHeight()
                .background(Color(0xF01A1A1C)),
            state = epgState,
            contentPadding = PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            itemsIndexed(epg) { index, data ->
                EpgItem(
                    item = data,
                    onClick = { onSelectEpg(index) },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GroupItem(name: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) Color.White else Color.White.copy(alpha = 0.06f))
            .combinedClickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name,
            color = if (selected) Color.Black else Color.White,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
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
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) Color.White else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 台标：与 onetv-iptv 一致，60dp 宽、行高内居中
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
                    modifier = Modifier.fillMaxSize().padding(vertical = 6.dp),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = channel.name,
                color = if (selected) Color.Black else Color.White,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = channel.number,
                color = if (selected) Color.Black.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.6f),
                fontSize = 11.sp,
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EpgItem(item: LiveEpgItem, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .combinedClickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = item.time,
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 11.sp,
            modifier = Modifier.width(56.dp),
        )
        Text(
            text = item.title,
            color = Color.White,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
