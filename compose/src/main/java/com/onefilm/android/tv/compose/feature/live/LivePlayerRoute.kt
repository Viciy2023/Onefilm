package com.onefilm.android.tv.compose.feature.live

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
 * 新版直播播放页（M2 骨架）。
 *
 * <p>目标：直播与点播共用同一套 Compose 播放器壳（[PlayerControls]），
 * AI 字幕、引擎、解码、缩放、轨道等能力自动继承。
 *
 * <p>当前阶段只做「能播 + 控制条 + AI 字幕」：
 * 频道切换复用控制条的上一集/下一集，线路切换复用会话的 [PlayerUiSession.switchLine]；
 * 三列频道导航（频道组 / 频道列表 / EPG）在 M2.3 接入。
 */
@Composable
fun LivePlayerRoute(
    session: PlayerUiSession,
    loading: Boolean,
    error: String?,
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
