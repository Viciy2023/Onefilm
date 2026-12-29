package com.onefilm.android.tv.player.subtitle

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.View
import android.widget.FrameLayout
import androidx.media3.common.Player
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.ui.PlayerView
import com.onefilm.android.tv.compose.feature.player.PlaybackLogicRules
import com.onefilm.android.tv.setting.SubtitleSetting
import java.util.Collections
import java.util.WeakHashMap

/**
 * 可配置描边粗细的文本字幕视图：挂到 PlayerView 上层。
 * 文本 Cue 由本层按 [SubtitleSetting] 实时绘制（颜色、edgeWidth 像素级描边、字号倍率、位置偏移真实生效）；
 * 图像 Cue（PGS/DVB 位图）自动隐藏本层并显示原生字幕视图。
 */
class OutlineSubtitleView(context: Context) : View(context) {

    companion object {
        private const val TAG_KEY = "onefilm_outline_subtitle_view"
        private val activeViews: MutableSet<OutlineSubtitleView> = Collections.newSetFromMap(WeakHashMap<OutlineSubtitleView, Boolean>())

        /** 给 PlayerView 挂载（幂等）并绑定其当前 Player。 */
        @JvmStatic
        fun attachTo(playerView: PlayerView?) {
            if (playerView == null) return
            val found = playerView.findViewWithTag<OutlineSubtitleView>(TAG_KEY)
            val overlay = found ?: OutlineSubtitleView(playerView.context).apply {
                tag = TAG_KEY
                playerView.addView(this, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            }
            overlay.bindPlayerView(playerView)
            synchronized(activeViews) { activeViews.add(overlay) }
            overlay.applyStyle()
        }

        /** 设置保存后立即刷新所有在播字幕视图。 */
        @JvmStatic
        fun refreshAll() {
            val list: List<OutlineSubtitleView>
            synchronized(activeViews) { list = activeViews.toList() }
            list.forEach { runCatching { it.applyStyle() } }
        }
    }

    private var boundView: PlayerView? = null
    private var player: Player? = null
    private var cues: List<Cue> = emptyList()
    private var hasBitmap = false

    private val fillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        style = Paint.Style.FILL
    }
    private val strokePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.TRANSPARENT
        style = Paint.Style.FILL
    }

    private val playerListener = object : Player.Listener {
        override fun onCues(cueGroup: CueGroup) {
            updateCues(cueGroup.cues)
        }
    }

    init {
        tag = TAG_KEY
    }

    fun bindPlayerView(pv: PlayerView) {
        boundView = pv
        val targetPlayer = pv.player
        if (player !== targetPlayer) {
            player?.removeListener(playerListener)
            player = targetPlayer
            targetPlayer?.addListener(playerListener)
        }
        if (targetPlayer != null) {
            updateCues(targetPlayer.currentCues.cues)
        } else {
            cues = emptyList()
            hasBitmap = false
            syncNativeVisibility()
            invalidate()
        }
    }

    private fun updateCues(newCues: List<Cue>) {
        hasBitmap = newCues.any { it.bitmap != null }
        cues = newCues.filter { it.bitmap == null && !it.text.isNullOrBlank() }
        syncNativeVisibility()
        applyStyle()
    }

    private fun syncNativeVisibility() {
        val native = boundView?.subtitleView ?: return
        native.visibility = if (cues.isNotEmpty() && !hasBitmap) View.INVISIBLE else View.VISIBLE
    }

    fun applyStyle() {
        val mode = SubtitleSetting.getStyleMode()
        val density = resources.displayMetrics.density
        val scale = if (SubtitleSetting.isScaleApplied()) SubtitleSetting.getAppliedScale() else 1.0f
        val sizePx = (18f * resources.displayMetrics.scaledDensity * scale).coerceIn(12f, 140f)
        fillPaint.textSize = sizePx
        fillPaint.color = when (mode) {
            SubtitleSetting.STYLE_CUSTOM -> SubtitleSetting.getTextColor()
            else -> Color.WHITE
        }
        fillPaint.clearShadowLayer()

        strokePaint.textSize = sizePx
        strokePaint.color = SubtitleSetting.getEdgeColor()
        strokePaint.strokeWidth = when (mode) {
            SubtitleSetting.STYLE_CUSTOM -> PlaybackLogicRules.subtitleOutlinePx(SubtitleSetting.getEdgeWidth(), density)
            SubtitleSetting.STYLE_SYSTEM -> PlaybackLogicRules.subtitleOutlinePx(1.6f, density)
            else -> PlaybackLogicRules.subtitleOutlinePx(0.8f, density)
        }
        if (mode != SubtitleSetting.STYLE_CUSTOM || SubtitleSetting.getEdgeType() != 0) {
            // edgeType: 0=无描边(按edgeWidth是否>0决定), 2=投影
            if (mode == SubtitleSetting.STYLE_CUSTOM && SubtitleSetting.getEdgeType() == 2) {
                strokePaint.strokeWidth = 0f
                fillPaint.setShadowLayer(3f * density, 1f * density, 2f * density, SubtitleSetting.getEdgeColor())
            }
        }
        bgPaint.color = if (mode == SubtitleSetting.STYLE_CUSTOM) SubtitleSetting.getBackgroundColor() else Color.TRANSPARENT
        visibility = if (cues.isNotEmpty() && !hasBitmap) View.VISIBLE else View.GONE
        invalidate()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        player?.removeListener(playerListener)
        player = null
        synchronized(activeViews) { activeViews.remove(this) }
    }

    private fun buildLayout(text: String, paint: TextPaint, availW: Int): StaticLayout {
        return if (android.os.Build.VERSION.SDK_INT >= 23) {
            StaticLayout.Builder.obtain(text, 0, text.length, paint, availW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(0f, 1.12f)
                .build()
        } else {
            @Suppress("DEPRECATION")
            StaticLayout(text, paint, availW, Layout.Alignment.ALIGN_CENTER, 1.12f, 0f, false)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (cues.isEmpty() || hasBitmap) return
        val text = cues.joinToString("\n") { it.text.toString() }.trim()
        if (text.isEmpty()) return
        val availW = (width - paddingLeft - paddingRight).coerceAtLeast(1)
        val strokeLayout = buildLayout(text, strokePaint, availW)
        val fillLayout = buildLayout(text, fillPaint, availW)
        val bottomFraction = (1.0f - SubtitleSetting.getPosition() / 100.0f).coerceIn(0.08f, 1.0f)
        val bottomPadPx = (height * (1f - bottomFraction)).coerceIn(0f, height * 0.48f)
        val topY = (height - bottomPadPx - fillLayout.height).coerceAtLeast(0f)
        canvas.save()
        canvas.translate(paddingLeft.toFloat(), topY)
        if (bgPaint.color != Color.TRANSPARENT) {
            val pad = 6f * resources.displayMetrics.density
            canvas.drawRect(-pad, -pad * 0.6f, availW.toFloat() + pad, fillLayout.height.toFloat() + pad * 0.4f, bgPaint)
        }
        if (strokePaint.strokeWidth > 0f) strokeLayout.draw(canvas)
        fillLayout.draw(canvas)
        canvas.restore()
    }
}
