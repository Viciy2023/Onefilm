package com.onefilm.android.tv.compose.feature.live

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onefilm.android.tv.compose.feature.player.PlayerControls
import com.onefilm.android.tv.compose.feature.player.PlayerUiSession
import com.onefilm.android.tv.compose.feature.player.VideoSurface

/**
 * 新版直播播放页。
 *
 * <p>目标：直播与点播共用同一套 Compose 播放器壳（[PlayerControls]），
 * AI 字幕、引擎、解码、缩放、轨道等能力自动继承。
 *
 * <p>三列导航（[LiveBrowsePanel]）当前常显在左侧；选中即切台、长按收藏、EPG 回看。
 * D-pad 焦点链在 M2.5 补齐，手机手势在 M3 补齐。
 */
@Composable
fun LivePlayerRoute(
    session: PlayerUiSession,
    loading: Boolean,
    error: String?,
    groups: List<LiveGroupItem>,
    channels: List<LiveChannelItem>,
    groupIndex: Int,
    channelIndex: Int,
    epg: List<LiveEpgItem>,
    onSelectGroup: (Int) -> Unit,
    onSelectChannel: (Int) -> Unit,
    onSelectEpg: (Int) -> Unit,
    onLongPressChannel: (Int) -> Unit,
    onBack: () -> Unit,
    onPreviousChannel: () -> Unit,
    onNextChannel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.background(Color.Black)) {
        VideoSurface(session = session, modifier = Modifier.fillMaxSize())
        PlayerControls(
            inline = false,
            onToggleFullscreen = {},
            onBack = onBack,
            onPrevious = onPreviousChannel,
            onNext = onNextChannel,
            session = session,
            modifier = Modifier.fillMaxSize(),
        )
        if (groups.isNotEmpty()) {
            LiveBrowsePanel(
                groups = groups,
                channels = channels,
                groupIndex = groupIndex,
                channelIndex = channelIndex,
                epg = epg,
                onSelectGroup = onSelectGroup,
                onSelectChannel = onSelectChannel,
                onSelectEpg = onSelectEpg,
                onLongPressChannel = onLongPressChannel,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight(0.76f)
                    .padding(top = 8.dp),
            )
        }
        if (loading) {
            CircularProgressIndicator(
                color = Color.White,
                modifier = Modifier.align(Alignment.Center),
            )
        }
        if (!error.isNullOrBlank()) {
            Text(
                text = error,
                color = Color.White,
                fontSize = 16.sp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}
