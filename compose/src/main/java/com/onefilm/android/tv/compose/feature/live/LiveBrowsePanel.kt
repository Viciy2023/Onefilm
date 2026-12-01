package com.onefilm.android.tv.compose.feature.live

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 直播三列导航的轻量模型：compose 模块不能依赖 app 的 bean。 */
data class LiveGroupItem(val name: String)

data class LiveChannelItem(val number: String, val name: String)

data class LiveEpgItem(val time: String, val title: String)

/**
 * 直播三列导航（M2.3）：频道组 / 频道列表 / EPG。
 *
 * <p>与旧直播页的左侧三列信息架构一致；选中即切台，长按频道收藏（Keep），点击节目单回看。
 *
 * <p>先保证触摸可用；D-pad 焦点链在 M2.5 的 TvLiveChromeHost 中补齐。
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
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.78f), RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp))
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LiveColumn(
            title = "频道组",
            widthDp = 200,
            count = groups.size,
            selectedIndex = groupIndex,
            modifier = Modifier.fillMaxHeight(),
        ) { index ->
            val group = groups.getOrNull(index) ?: return@LiveColumn
            LiveItem(
                text = group.name,
                selected = index == groupIndex,
                onClick = { onSelectGroup(index) },
            )
        }

        LiveColumn(
            title = "频道",
            widthDp = 240,
            count = channels.size,
            selectedIndex = channelIndex,
            modifier = Modifier.fillMaxHeight(),
        ) { index ->
            val channel = channels.getOrNull(index) ?: return@LiveColumn
            LiveItem(
                text = channel.number + " " + channel.name,
                selected = index == channelIndex,
                onClick = { onSelectChannel(index) },
                onLongClick = { onLongPressChannel(index) },
            )
        }

        LiveColumn(
            title = "节目单",
            widthDp = 300,
            count = epg.size,
            selectedIndex = -1,
            modifier = Modifier.fillMaxHeight(),
        ) { index ->
            val data = epg.getOrNull(index) ?: return@LiveColumn
            LiveItem(
                text = data.time + "  " + data.title,
                selected = false,
                onClick = { onSelectEpg(index) },
            )
        }
    }
}

@Composable
private fun LiveColumn(
    title: String,
    widthDp: Int,
    count: Int,
    selectedIndex: Int,
    modifier: Modifier = Modifier,
    content: @Composable (Int) -> Unit,
) {
    val state = rememberLazyListState()
    LaunchedEffect(selectedIndex) {
        if (selectedIndex in 0 until count) {
            state.animateScrollToItem(selectedIndex)
        }
    }
    Column(modifier.width(widthDp.dp)) {
        Text(
            text = title,
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )
        LazyColumn(state = state, modifier = Modifier.fillMaxHeight()) {
            items(count) { index -> content(index) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LiveItem(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    Text(
        text = text,
        color = if (selected) Color.Black else Color.White,
        fontSize = 14.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .background(
                if (selected) Color.White else Color.Transparent,
                RoundedCornerShape(6.dp),
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
    )
}
