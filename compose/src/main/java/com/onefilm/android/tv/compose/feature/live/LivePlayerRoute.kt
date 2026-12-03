package com.onefilm.android.tv.compose.feature.live

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.res.stringResource
import com.onefilm.android.tv.compose.R
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import com.onefilm.android.tv.compose.feature.player.PlayerChromeHost
import com.onefilm.android.tv.compose.feature.player.PlayerControls
import com.onefilm.android.tv.compose.feature.player.PlayerUiSession
import com.onefilm.android.tv.compose.feature.player.TvPlayerChromeHost
import com.onefilm.android.tv.compose.feature.player.TvPlayerKeyState
import com.onefilm.android.tv.compose.feature.player.VideoSurface

/**
 * 新版直播播放页。
 *
 * <p>交互参考 onetv-iptv：控制条与频道面板是两个独立层，不会同时出现。
 * <ul>
 *   <li><b>单击画面</b>：显示/隐藏底部控制条；</li>
 *   <li><b>双击画面</b>：打开/关闭三列频道面板（全屏遮罩，点击背景关闭）。</li>
 * </ul>
 */
@Composable
fun LivePlayerRoute(
    session: PlayerUiSession,
    loading: Boolean,
    /** 首次进入且还没出首帧时显示直播启动页；切台不重新显示。 */
    showSplash: Boolean = false,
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
    isMobile: Boolean = false,
    isLocked: Boolean = false,
    onToggleLock: () -> Unit = {},
    onRotate: () -> Unit = {},
    onCast: () -> Unit = {},
    /** 频道面板显隐回调：手机手势需要据此让出触摸，避免面板被亮度/音量手势拦截。 */
    onBrowseVisibleChange: (Boolean) -> Unit = {},
    /** 当前频道是否真的支持回放（已通过探测），只有为 true 时节目单才显示「回放」。 */
    canReplay: Boolean = false,
    /** 正在回放的节目名；非空时右上角显示「正在回放：xxx」。 */
    replayTitle: String? = null,
    /** 线路面板数据。 */
    lines: List<LiveLineItem> = emptyList(),
    lineIndex: Int = 0,
    onSelectLine: (Int) -> Unit = {},
    brightnessHint: Float? = null,
    volumeHint: Int? = null,
    modifier: Modifier = Modifier,
) {
    var browseVisible by remember { mutableStateOf(false) }
    // 启动页淡出：首帧到达后 220ms 内消隐，避免画面突然跳出来
    val splashAlpha by animateFloatAsState(
        targetValue = if (showSplash) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "liveSplashAlpha",
    )
    // OK 键按下打开面板后，同一次按键的抬起会落到刚获得焦点的频道项上，
    // 被当作一次点击，导致面板闪一下就消失并顺带切台。这里标记后吞掉那次抬起。
    var swallowCenterUp by remember { mutableStateOf(false) }
    LaunchedEffect(browseVisible) {
        onBrowseVisibleChange(browseVisible)
    }
    var epgVisible by remember { mutableStateOf(false) }
    var linePanelVisible by remember { mutableStateOf(false) }
    // 面板打开且当前频道有节目单时自动展开第三列（用户仍可手动收起）
    LaunchedEffect(browseVisible, epg) {
        if (browseVisible && epg.isNotEmpty()) epgVisible = true
    }
    var controlsVisible by remember { mutableStateOf(false) }
    val chromeHost = remember {
        object : PlayerChromeHost {
            override fun onControlsVisible(visible: Boolean) {
                controlsVisible = visible
            }
        }
    }
    val tvHost = remember { if (isMobile) null else TvPlayerChromeHost() }
    val rootFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (!isMobile) runCatching { rootFocus.requestFocus() }
    }
    DisposableEffect(tvHost) {
        if (tvHost != null) TvPlayerKeyState.fullscreenActive = true
        onDispose {
            tvHost?.clear()
            if (tvHost != null) TvPlayerKeyState.fullscreenActive = false
        }
    }
    var lastAction by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }

    // 参考 onetv-iptv：面板 15 秒无操作自动关闭
    LaunchedEffect(browseVisible, lastAction) {
        if (!browseVisible) return@LaunchedEffect
        delay(15_000L)
        browseVisible = false
    }

    Box(
        modifier = modifier
            .background(Color.Black)
            .focusRequester(rootFocus)
            .focusable()
            .onPreviewKeyEvent { event ->
            if (isMobile) return@onPreviewKeyEvent false
            if (linePanelVisible) {
                if (event.key == Key.Back && event.type == KeyEventType.KeyDown) {
                    linePanelVisible = false
                    return@onPreviewKeyEvent true
                }
                return@onPreviewKeyEvent false
            }
            if (swallowCenterUp &&
                event.type == KeyEventType.KeyUp &&
                (event.key == Key.DirectionCenter || event.key == Key.Enter)
            ) {
                swallowCenterUp = false
                return@onPreviewKeyEvent true
            }
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when {
                event.key == Key.Back -> {
                    if (browseVisible) {
                        browseVisible = false
                        true
                    } else {
                        false
                    }
                }

                event.key == Key.Menu -> {
                    TvPlayerKeyState.requestControls?.invoke()
                    true
                }

                event.key == Key.DirectionUp && !browseVisible &&
                    tvHost?.controlsVisible != true && tvHost?.overlayOpen != true -> {
                    onPreviousChannel()
                    true
                }

                event.key == Key.DirectionDown && !browseVisible &&
                    tvHost?.controlsVisible != true && tvHost?.overlayOpen != true -> {
                    onNextChannel()
                    true
                }

                (event.key == Key.DirectionCenter || event.key == Key.Enter) &&
                    !browseVisible && tvHost?.controlsVisible != true &&
                    tvHost?.overlayOpen != true -> {
                    swallowCenterUp = true
                    browseVisible = true
                    lastAction = SystemClock.uptimeMillis()
                    true
                }

                else -> false
            }
        },
    ) {
        VideoSurface(session = session, modifier = Modifier.fillMaxSize())
        PlayerControls(
            inline = false,
            onToggleFullscreen = {},
            onBack = onBack,
            onPrevious = onPreviousChannel,
            onNext = onNextChannel,
            session = session,
            onOpenLinePanel = { linePanelVisible = true },
            host = tvHost ?: if (isMobile) chromeHost else null,
            onDoubleTapOverride = {
                browseVisible = !browseVisible
                if (browseVisible) epgVisible = false
                lastAction = SystemClock.uptimeMillis()
            },
            initiallyShowControls = false,
            hideControls = browseVisible,
            modifier = Modifier.fillMaxSize(),
        )
        if (browseVisible) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .pointerInput(Unit) {
                        detectTapGestures { browseVisible = false }
                    },
            ) {
                LiveBrowsePanel(
                    groups = groups,
                    channels = channels,
                    groupIndex = groupIndex,
                    channelIndex = channelIndex,
                    epg = epg,
                    epgVisible = epgVisible,
                    canReplay = canReplay,
                    onToggleEpg = {
                        epgVisible = !epgVisible
                        lastAction = SystemClock.uptimeMillis()
                    },
                    onSelectGroup = onSelectGroup,
                    onGroupFocused = onSelectGroup,
                    onSelectChannel = {
                        browseVisible = false
                        onSelectChannel(it)
                    },
                    onSelectEpg = {
                        browseVisible = false
                        onSelectEpg(it)
                    },
                    onLongPressChannel = onLongPressChannel,
                    onUserAction = { lastAction = SystemClock.uptimeMillis() },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxHeight()
                        .padding(24.dp),
                )
            }
        }
        if (isMobile && controlsVisible) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(end = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                FuncButton(if (isLocked) "解锁" else "锁屏") { onToggleLock() }
                FuncButton("旋转") { onRotate() }
                FuncButton("投屏") { onCast() }
            }
        }
        brightnessHint?.let { HintOsd("亮度", "${(it * 100).toInt()}%") }
        volumeHint?.let { HintOsd("音量", "$it%") }
        if (loading && splashAlpha < 0.01f) {
            CircularProgressIndicator(
                color = Color.White,
                modifier = Modifier.align(Alignment.Center),
            )
        }
        // 启动页在错误提示下面：换源失败时错误文案仍可见
        if (splashAlpha > 0.01f) {
            LiveSplash(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = splashAlpha },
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
        if (!replayTitle.isNullOrBlank()) {
            Text(
                text = stringResource(R.string.live_replay_now, replayTitle),
                color = Color.White,
                fontSize = 14.sp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 16.dp, end = 16.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        if (linePanelVisible) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .pointerInput(Unit) { detectTapGestures { linePanelVisible = false } },
                contentAlignment = Alignment.Center,
            ) {
                LiveLinePanel(
                    lines = lines,
                    currentIndex = lineIndex,
                    onSelect = {
                        onSelectLine(it)
                        linePanelVisible = false
                    },
                )
            }
        }
    }
}

/** 手机侧边功能按钮（锁屏 / 旋转）。 */
@Composable
private fun FuncButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(text = label, color = Color.White, fontSize = 11.sp)
    }
}

/** 手势 OSD：居中偏上，显示亮度/音量百分比，1.5 秒后由 Activity 清除。 */
@Composable
private fun HintOsd(label: String, value: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 160.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.65f))
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = label, color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
            Text(text = value, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
    }
}
