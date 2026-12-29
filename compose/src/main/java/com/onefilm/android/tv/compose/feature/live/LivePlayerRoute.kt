package com.onefilm.android.tv.compose.feature.live

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.res.stringResource
import com.onefilm.android.tv.compose.R
import com.onefilm.android.tv.compose.design.KeepScreenOn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.ScreenRotation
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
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
import com.onefilm.android.tv.compose.feature.player.FlatTile
import com.onefilm.android.tv.compose.design.tvos.TvosLiveBackDialog
import com.onefilm.android.tv.compose.design.tvos.TvosLiveErrorDialog
import com.onefilm.android.tv.compose.feature.player.PanelScrim
import com.onefilm.android.tv.compose.feature.player.panelWidth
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
    /** 焦点落到频道时预览该频道节目单。 */
    onChannelFocused: (Int) -> Unit = {},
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
    /** 播放器内部面板（AI 字幕/识别语言等）显隐回调：手机端面板打开时同样让出亮度/音量手势。 */
    onPlayerOverlayChange: (Boolean) -> Unit = {},
    /** 当前频道是否真的支持回放（已通过探测），只有为 true 时节目单才显示「回放」。 */
    canReplay: Boolean = false,
    /** 正在回放的节目名；非空时右上角显示「正在回放：xxx」。 */
    replayTitle: String? = null,
    /** 启动即直播（任务根）：返回弹窗多一个「退出应用」。 */
    startupLive: Boolean = false,
    /** 启动即直播失败原因；非空时显示提示，确认后回退点播。 */
    startupError: String? = null,
    /** 控制栏画布高度基准（默认 1080 保持 TV 像素不变；手机触控全屏传 640 与点播一致）。 */
    canvasHeightDp: Float = 1080f,
    /** 跨组真实台号选台回调（TV 宿主接入；返回 true 表示已命中并切台，否则回退当前组匹配）。 */
    onDigitChannelNumber: ((String) -> Boolean)? = null,
    onStartupErrorConfirm: () -> Unit = {},
    onStartupErrorDismiss: () -> Unit = {},
    onRetryLive: (() -> Unit)? = null,
    onExitApp: () -> Unit = {},
    onBackToVod: () -> Unit = {},
    /** 线路面板数据。 */
    lines: List<LiveLineItem> = emptyList(),
    lineIndex: Int = 0,
    onSelectLine: (Int) -> Unit = {},
    /** 长按已收藏频道时待确认移除的频道名；非空时弹出确认框。 */
    favoriteRemovalName: String? = null,
    onConfirmFavoriteRemoval: () -> Unit = {},
    onCancelFavoriteRemoval: () -> Unit = {},
    brightnessHint: Float? = null,
    volumeHint: Int? = null,
    modifier: Modifier = Modifier,
) {
    // 直播播放期间保持屏幕常亮
    KeepScreenOn(true)
    var browseVisible by remember { mutableStateOf(false) }
    var showBackDialog by remember { mutableStateOf(false) }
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
    // 底栏第二行：当前频道正在播的节目单；没有节目单时由 PlayerControls 显示北京时间
    var nowMs by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(30_000)
        }
    }
    val currentEpg = remember(epg, nowMs) {
        epg.firstOrNull { it.startMs > 0L && nowMs in it.startMs until it.endMs }
    }
    val currentProgram = currentEpg?.title.orEmpty()
    var linePanelVisible by remember { mutableStateOf(false) }
    val lineFirstFocus = remember { FocusRequester() }
    LaunchedEffect(linePanelVisible) {
        if (linePanelVisible) {
            delay(80)
            runCatching { lineFirstFocus.requestFocus() }
        }
    }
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

            override fun onMenuOpen(open: Boolean) {
                onPlayerOverlayChange(open)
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
    // 数字键选台缓冲（1.2 秒无继续输入后执行跳台）
    var digitBuffer by remember { mutableStateOf("") }
    var digitJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val digitScope = androidx.compose.runtime.rememberCoroutineScope()
    var dismissedLiveError by remember { mutableStateOf<String?>(null) }

    // 手机端返回统一交给下方 PlayerControls 的 BackHandler 分层处理（通过 onBeforeBack 先关线路/频道面板，
    // 再收控制条，最后调 onBack 弹退出确认），不再在此另挂 BackHandler 造成双处理器优先级竞争。

    // 参考 onetv-iptv：面板 15 秒无操作自动关闭
    LaunchedEffect(browseVisible, lastAction) {
        if (!browseVisible) return@LaunchedEffect
        delay(15_000L)
        browseVisible = false
    }

    // 直播播放器整体并入 1920 画布：加载页、亮度/音量 OSD、锁屏/旋转按钮、
    // 线路弹窗与底栏/中央按钮统一由 TvosTheme 管理（内层 PlayerControls 的画布会提前返回）。
    // 启动页要跟 App 启动页（EntryActivity，原生 dp/sp）逐像素一致，
    // 所以先把系统密度存一份，画布内的 LiveSplash 用这份密度渲染。
    val systemDensity = androidx.compose.ui.platform.LocalDensity.current
    val liveDark = when (com.onefilm.android.tv.compose.design.ThemeController.mode) {
        0 -> false
        1 -> true
        else -> androidx.compose.foundation.isSystemInDarkTheme()
    }
    com.onefilm.android.tv.compose.design.tvos.TvosTheme(darkTheme = liveDark, canvasHeightDp = canvasHeightDp) {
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
            // 任意按键都刷新频道面板 15s 计时与共享控制栏 10s 计时
            lastAction = SystemClock.uptimeMillis()
            com.onefilm.android.tv.compose.feature.player.TvPlayerKeyState.onUserInteraction?.invoke()
            val nativeCode = event.nativeKeyEvent.keyCode
            val isRepeatKey = event.nativeKeyEvent.repeatCount > 0

            fun submitDigitBuffer() {
                digitJob?.cancel()
                val buf = digitBuffer
                digitBuffer = ""
                if (buf.isBlank()) return
                if (onDigitChannelNumber?.invoke(buf) == true) return
                val target = LiveKeyRules.resolveDigitIndex(buf, channels.map { it.number })
                if (target >= 0 && target < channels.size && target != channelIndex) {
                    onSelectChannel(target)
                }
            }

            if (nativeCode in android.view.KeyEvent.KEYCODE_0..android.view.KeyEvent.KEYCODE_9) {
                if (isRepeatKey) return@onPreviewKeyEvent true
                val ch = (nativeCode - android.view.KeyEvent.KEYCODE_0).toString()
                if (digitBuffer.length < 4) digitBuffer += ch
                digitJob?.cancel()
                digitJob = digitScope.launch {
                    kotlinx.coroutines.delay(1_200L)
                    submitDigitBuffer()
                }
                return@onPreviewKeyEvent true
            }
            if ((nativeCode == android.view.KeyEvent.KEYCODE_DPAD_CENTER || nativeCode == android.view.KeyEvent.KEYCODE_ENTER) &&
                digitBuffer.isNotEmpty() && !browseVisible
            ) {
                if (!isRepeatKey) submitDigitBuffer()
                swallowCenterUp = true
                return@onPreviewKeyEvent true
            }
            if (isRepeatKey &&
                (nativeCode == android.view.KeyEvent.KEYCODE_CHANNEL_UP || nativeCode == android.view.KeyEvent.KEYCODE_CHANNEL_DOWN ||
                    event.key == Key.DirectionUp || event.key == Key.DirectionDown || event.key == Key.DirectionCenter || event.key == Key.Enter)
            ) {
                return@onPreviewKeyEvent true
            }
            when {
                nativeCode == android.view.KeyEvent.KEYCODE_CHANNEL_UP && !browseVisible -> {
                    onNextChannel()
                    true
                }

                nativeCode == android.view.KeyEvent.KEYCODE_CHANNEL_DOWN && !browseVisible -> {
                    onPreviousChannel()
                    true
                }

                event.key == Key.Back -> {
                    when {
                        digitBuffer.isNotEmpty() -> {
                            digitJob?.cancel()
                            digitBuffer = ""
                            true
                        }
                        browseVisible -> {
                            browseVisible = false
                            true
                        }
                        else -> false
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
            onBack = {
                // 手机非启动即直播内嵌全屏：返回直接退回竖屏直播详情（不再弹「返回到点播」误导确认框）
                if (isMobile && !startupLive) onBack() else showBackDialog = true
            },
            onBeforeBack = {
                if (!isMobile) {
                    false
                } else {
                    when {
                        linePanelVisible -> { linePanelVisible = false; true }
                        browseVisible -> { browseVisible = false; true }
                        else -> false
                    }
                }
            },
            onPrevious = onPreviousChannel,
            onNext = onNextChannel,
            session = session,
            canvasHeightDp = canvasHeightDp,
            onOpenLinePanel = { linePanelVisible = true },
            host = tvHost ?: if (isMobile) chromeHost else null,
            onDoubleTapOverride = {
                browseVisible = !browseVisible
                if (browseVisible) epgVisible = false
                lastAction = SystemClock.uptimeMillis()
            },
            initiallyShowControls = false,
            hideControls = browseVisible,
            extraOverlayOpen = linePanelVisible,
            liveProgram = currentProgram,
            liveChannelName = channels.getOrNull(channelIndex)?.name,
            liveProgramStartMs = currentEpg?.startMs ?: 0L,
            liveProgramEndMs = currentEpg?.endMs ?: 0L,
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
                    onChannelFocused = onChannelFocused,
                    onUserAction = { lastAction = SystemClock.uptimeMillis() },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxHeight(),
                )
            }
        }
        // 屏幕顶部居中数字缓冲 OSD（主题色板，Back 清空，1.2s 或按 OK 提交）
        if (digitBuffer.isNotEmpty()) {
            val p = com.onefilm.android.tv.compose.design.tvos.LocalTvosPalette.current
            val shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 48.dp)
                    .clip(shape)
                    .background(p.panel)
                    .border(1.dp, p.ring, shape)
                    .padding(horizontal = 28.dp, vertical = 12.dp),
            ) {
                androidx.compose.material3.Text(
                    text = digitBuffer,
                    color = p.label,
                    style = androidx.compose.material3.MaterialTheme.typography.headlineMedium,
                )
            }
        }
        // 手机直播锁屏：先铺一层全屏触摸拦截遮罩吞掉点画面/双击手势（不唤控制条、不弹频道面板），解锁按钮在其上层
        if (isMobile && isLocked) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                        onClick = { /* 锁屏态吞掉点击，只由上方解锁按钮解锁 */ },
                    ),
            )
        }
        // 锁屏后控制条会超时隐藏，但解锁按钮必须常驻（否则锁死后无法解锁）。
        // 规则与点播 MobilePlayerLockLayer 一致：锁屏时只留右侧半透明解锁键。
        if (isMobile && (controlsVisible || isLocked)) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(end = 32.dp),
                verticalArrangement = Arrangement.spacedBy(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                FuncButton(
                    icon = if (isLocked) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                    contentDescription = if (isLocked) "解锁" else "锁屏",
                    alpha = if (isLocked) 0.55f else 1f,
                ) { onToggleLock() }
                if (!isLocked) {
                    FuncButton(icon = Icons.Outlined.ScreenRotation, contentDescription = "旋转屏幕") { onRotate() }
                }
            }
        }
        brightnessHint?.let { HintOsd("亮度", "${(it * 100).toInt()}%") }
        volumeHint?.let { HintOsd("音量", "$it%") }
        if (loading && splashAlpha < 0.01f) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 7.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(84.dp),
            )
        }
        // 启动页在错误提示下面：换源失败时错误文案仍可见
        if (splashAlpha > 0.01f) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides systemDensity,
            ) {
                LiveSplash(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = splashAlpha },
                )
            }
        }
        if (!replayTitle.isNullOrBlank()) {
            Text(
                text = stringResource(R.string.live_replay_now, replayTitle),
                color = Color.White,
                fontSize = 28.sp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 32.dp, end = 32.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 24.dp, vertical = 12.dp),
            )
        }
        if (linePanelVisible) {
            // 直播播放器不在 1920 画布里：这里用原生 dp，避免面板被画布值撑满整屏。
            PanelScrim(
                onDismiss = { linePanelVisible = false },
                maxWidth = 1220.dp,
                width = panelWidth(3),
                corner = 26.dp,
                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 30.dp),
            ) {
                val lineListState = rememberLazyListState()
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 720.dp),
                    state = lineListState,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(lines) { index, line ->
                        LiveLineRow(
                            line = line,
                            current = index == lineIndex,
                            focusRequester = if (index == 0) lineFirstFocus else null,
                            onClick = {
                                onSelectLine(index)
                                linePanelVisible = false
                            },
                        )
                    }
                }
            }
        }
        if (showBackDialog) {
            TvosLiveBackDialog(
                startupLive = startupLive,
                onExitApp = {
                    showBackDialog = false
                    onExitApp()
                },
                onBackToVod = {
                    showBackDialog = false
                    onBackToVod()
                },
                onCancel = { showBackDialog = false },
            )
        }
        if (startupError != null) {
            TvosLiveErrorDialog(
                message = startupError,
                onBackToVod = onStartupErrorConfirm,
                onCancel = onStartupErrorDismiss,
                onRetry = onRetryLive,
            )
        }
        // 播放错误浮层：原先 error 参数未渲染导致黑屏无提示
        if (!error.isNullOrBlank() && startupError == null && dismissedLiveError != error) {
            TvosLiveErrorDialog(
                message = error,
                onBackToVod = onBackToVod,
                onCancel = { dismissedLiveError = error },
                onRetry = {
                    dismissedLiveError = null
                    onRetryLive?.invoke() ?: onSelectChannel(channelIndex)
                },
            )
        }
        // 用户收起错误弹窗后仍保留底部可点的重试入口，避免只剩无提示黑屏
        if (!error.isNullOrBlank() && dismissedLiveError == error) {
            Box(Modifier.fillMaxSize().padding(bottom = 120.dp), contentAlignment = Alignment.BottomCenter) {
                com.onefilm.android.tv.compose.design.tvos.TvosActionButton(
                    text = stringResource(R.string.config_line_retry) + " · " + error.take(20),
                    onClick = {
                        dismissedLiveError = null
                        onRetryLive?.invoke() ?: onSelectChannel(channelIndex)
                    },
                    style = com.onefilm.android.tv.compose.design.tvos.TvosButtonStyle.Primary,
                )
            }
        }
        if (favoriteRemovalName != null) {
            com.onefilm.android.tv.compose.design.tvos.TvosConfirmDialog(
                title = stringResource(R.string.live_favorite_remove_title),
                message = stringResource(R.string.live_favorite_remove_message, favoriteRemovalName),
                confirmLabel = stringResource(R.string.live_favorite_remove_confirm),
                onConfirm = onConfirmFavoriteRemoval,
                onDismiss = onCancelFavoriteRemoval,
            )
        }
    }
    }
}

/** 手机侧边功能按钮（锁屏 / 旋转）：图标样式，与底栏一致。 */
@Composable
private fun FuncButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    alpha: Float = 1f,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(96.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.5f * alpha))
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White.copy(alpha = alpha),
            modifier = Modifier.size(46.dp),
        )
    }
}

/** 手势 OSD：居中偏上，显示亮度/音量百分比，1.5 秒后由 Activity 清除。 */
@Composable
private fun HintOsd(label: String, value: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 320.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(24.dp))
                .background(Color.Black.copy(alpha = 0.65f))
                .padding(horizontal = 48.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = label, color = Color.White.copy(alpha = 0.8f), fontSize = 26.sp)
            Text(text = value, color = Color.White, fontSize = 48.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * 直播线路行：与「请选择首页数据源」站点卡片同一套视觉——
 * 有底色、无描边、圆角 10dp；当前线路用略深的底色 + 「当前」标签，聚焦时整行反色。
 */
@Composable
private fun LiveLineRow(
    line: LiveLineItem,
    current: Boolean,
    focusRequester: FocusRequester?,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val bringIntoView = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    val shape = RoundedCornerShape(13.dp)
    val scheme = MaterialTheme.colorScheme
    val background = when {
        focused -> scheme.primary
        current -> scheme.surfaceVariant.copy(alpha = 0.95f)
        else -> scheme.surfaceVariant.copy(alpha = 0.55f)
    }
    val contentColor = if (focused) scheme.onPrimary else scheme.onSurface
    val metaColor = if (focused) scheme.onPrimary.copy(alpha = 0.8f) else scheme.onSurfaceVariant
    // 「支持回放」按规范用绿色：浅色主题用深绿保证对比度，聚焦反色/暗色主题用亮绿。
    val isLight = scheme.background.luminance() > 0.5f
    val replayColor = if (focused || !isLight) Color(0xFF30D158) else Color(0xFF1E9E4A)
    Row(
        Modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(shape)
            .background(background)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .bringIntoViewRequester(bringIntoView)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) scope.launch { bringIntoView.bringIntoView() }
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "第${line.number}条线路",
            fontSize = 25.sp,
            fontWeight = if (current) FontWeight.SemiBold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (current) {
            Text(
                text = stringResource(R.string.home_pick_site_current),
                fontSize = 19.sp,
                color = metaColor,
                maxLines = 1,
                modifier = Modifier.padding(start = 16.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        Text(
            text = if (line.replay) "支持回放" else "不支持回放",
            fontSize = 21.sp,
            color = if (line.replay) replayColor else metaColor,
        )
        Text(
            text = if (line.ipv6) "IPV6" else "IPV4",
            fontSize = 21.sp,
            color = metaColor,
            modifier = Modifier.padding(start = 16.dp),
        )
        Text(
            text = line.delayMs?.let { "${it}ms" } ?: "—",
            fontSize = 21.sp,
            color = metaColor,
            modifier = Modifier.padding(start = 16.dp).width(96.dp),
        )
    }
}