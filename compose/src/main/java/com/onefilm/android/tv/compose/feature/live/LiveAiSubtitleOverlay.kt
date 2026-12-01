package com.onefilm.android.tv.compose.feature.live

import android.content.Context
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import com.onefilm.android.tv.compose.bridge.ComposeDependencies
import com.onefilm.android.tv.compose.feature.player.AiSubtitleOverlay
import com.onefilm.android.tv.compose.feature.player.rememberAiSubtitleCue

/**
 * 把 AI 字幕叠加层挂到旧 View 体系的播放页（目前用于直播）。
 *
 * <p>复用 Compose 播放器同一套订阅与排程（[rememberAiSubtitleCue]），
 * 因此样式、翻译、延迟显示、整句上屏行为与点播完全一致。
 *
 * <p>触摸/按键穿透：字幕层不参与任何交互。只设置 `isEnabled=false` 不够，
 * ComposeView 仍会消费触摸，导致直播页双击唤不出控制条；这里直接重写
 * `dispatchTouchEvent` / `dispatchKeyEvent` 返回 false，事件继续下发给播放页。
 *
 * <p>LITE：`ComposeDependencies.aiSubtitle` 为空或 `available=false` 时直接跳过，
 * 不创建 ComposeView，保持 LITE 零影响。
 *
 * <p>放在 `:compose` 模块而不是 `app/src/main`：LITE 的 `appcore-lite` 只直接依赖
 * Compose runtime，没有 ui/foundation；而 `:compose` 与 `:compose-lite` 都带完整 Compose。
 */
object LiveAiSubtitleOverlay {

    /** 完全透传的容器：字幕层不允许拦截播放页的触摸与按键（ComposeView 是 final，只能包一层）。 */
    private class PassthroughFrame(context: Context) : FrameLayout(context) {
        override fun dispatchTouchEvent(ev: MotionEvent): Boolean = false
        override fun dispatchKeyEvent(event: KeyEvent): Boolean = false
    }

    /** 返回 true 表示已挂载。 */
    @JvmStatic
    @JvmOverloads
    fun attach(container: ViewGroup, bottomDp: Int = 48): Boolean {
        val bridge = ComposeDependencies.aiSubtitle ?: return false
        if (!runCatching { bridge.available }.getOrDefault(false)) return false

        val compose = ComposeView(container.context).apply {
            isClickable = false
            isFocusable = false
            isEnabled = false
            descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                AiSubtitleOverlay(
                    cue = rememberAiSubtitleCue(),
                    modifier = Modifier.fillMaxSize(),
                    compactBottomDp = bottomDp,
                )
            }
        }
        val view = PassthroughFrame(container.context).apply {
            addView(
                compose,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                ),
            )
        }
        // 放在播放画面之上、信息条/控制条之下：index 1（player 通常是 index 0）。
        val index = if (container.childCount > 1) 1 else container.childCount
        container.addView(view, index, ViewGroup.LayoutParams(-1, -1))
        return true
    }
}

