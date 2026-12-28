package com.onefilm.android.tv.mobileui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.onefilm.android.tv.compose.feature.player.PlayerChromeHost

/**
 * 手机播放器宿主桥：只跟踪控制条与菜单的可见性，触摸端不做焦点管理。
 *
 * 点播播放器复用 TV 的 PlayerControls，共享 UI 不会显示手机专属的侧边键；
 * 侧边键由 [MobilePlayerSideActions] 叠在播放器之上，靠这里的可见性决定显隐
 * （直播走 LivePlayerRoute 的 isMobile 分支，规则保持一致）。
 */
class MobilePlayerChromeHost : PlayerChromeHost {
    var controlsVisible by mutableStateOf(true)
        private set

    var overlayOpen by mutableStateOf(false)
        private set

    private var hideControlsAction: (() -> Unit)? = null
    private var revealAction: (() -> Unit)? = null
    private var closeTopAction: (() -> Boolean)? = null

    override fun onControlsVisible(visible: Boolean) {
        controlsVisible = visible
    }

    override fun onMenuOpen(open: Boolean) {
        overlayOpen = open
    }

    override fun bind(
        reveal: () -> Unit,
        revealToMenu: () -> Unit,
        hide: () -> Unit,
        closeTop: () -> Boolean,
        seekBy: (Long) -> Unit,
        userInteraction: () -> Unit,
    ) {
        hideControlsAction = hide
        revealAction = reveal
        closeTopAction = closeTop
    }

    /** 画面中央单击：优先关闭打开的选集/更多等面板，否则切换控制栏显隐。 */
    fun toggleControlsOrClosePanel() {
        if (closeTopAction?.invoke() == true) return
        if (controlsVisible) hideControlsAction?.invoke() else revealAction?.invoke()
    }

    /** 锁屏时收起控制条，避免按钮被遮罩后仍可见造成误以为可点。 */
    fun hideControls() {
        hideControlsAction?.invoke()
    }
}

/**
 * 手机点播播放器右侧功能键：锁屏 / 旋转。
 *
 * 尺寸与图标和直播侧边键完全一致（96dp 圆底、46dp 图标），
 * 只在控制条可见、且没有面板叠加、且未锁屏时显示。
 * 调用方需把它放进与播放器相同的画布密度里（见 `rememberTvosCanvasDensity`），
 * 否则会用系统 density，按钮比直播端大 2.6 倍。
 */
@Composable
fun MobilePlayerSideActions(
    host: MobilePlayerChromeHost,
    locked: Boolean,
    onToggleLock: () -> Unit,
    onRotate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!host.controlsVisible || host.overlayOpen || locked) return
    Column(
        modifier = modifier
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(end = 32.dp),
        verticalArrangement = Arrangement.spacedBy(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MobileSideButton(
            icon = if (locked) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
            contentDescription = if (locked) "解锁" else "锁屏",
        ) { onToggleLock() }
        MobileSideButton(icon = Icons.Outlined.ScreenRotation, contentDescription = "旋转屏幕") { onRotate() }
    }
}

/**
 * 锁屏遮罩：吞掉右侧 14% 之外的全部触摸，右侧留给「解锁」按钮。
 *
 * 与直播 Activity 的锁屏规则一致（`dispatchTouchEvent` 只放行右侧 15%），
 * 但点播播放器在 Compose 内，没有 Activity 层拦截点，因此用这层遮罩实现。
 * 解锁按钮常驻显示（不随控制条超时隐藏），避免锁屏后无法解锁。
 */
@Composable
fun MobilePlayerLockLayer(onUnlock: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val x = event.changes.firstOrNull()?.position?.x ?: 0f
                        // 右侧 14% 留给解锁按钮，其余触摸一律吞掉
                        if (x < size.width * 0.86f) event.changes.forEach { it.consume() }
                    }
                }
            },
    ) {
        MobileSideButton(
            icon = Icons.Outlined.LockOpen,
            contentDescription = "解锁",
            alpha = 0.55f,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(end = 32.dp),
        ) { onUnlock() }
    }
}

@Composable
private fun MobileSideButton(
    icon: ImageVector,
    contentDescription: String,
    alpha: Float = 1f,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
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
