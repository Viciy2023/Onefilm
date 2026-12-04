package com.onefilm.android.tv.compose.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView

/**
 * 播放期间保持屏幕常亮。
 *
 * <p>Compose 播放页没有 XML 布局可写 `android:keepScreenOn`，必须显式给窗口加
 * `FLAG_KEEP_SCREEN_ON`，否则用户不碰遥控器/屏幕时系统会按超时息屏（手机实测 15 秒即进入 Dozing）。
 *
 * <p>`View.setKeepScreenOn` 会把标志透传到所在窗口，未 attach 时也会在 attach 后生效；
 * 离开页面时在 `onDispose` 里清掉，避免把常亮带到别的页面。
 */
@Composable
fun KeepScreenOn(enabled: Boolean = true) {
    val view = LocalView.current
    DisposableEffect(view, enabled) {
        view.keepScreenOn = enabled
        onDispose { view.keepScreenOn = false }
    }
}
