package com.onefilm.android.tv.ui.custom;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;

import com.onefilm.android.tv.core.ui.SplashLettersRenderer;

/**
 * 启动页字母 LOGO（ONEFILM）：视图尺寸按 16:9 舞台宽度的 29.11% 计算（1080p 上 559×205），
 * 具体的字体、颜色、排布与动画全部在 {@link SplashLettersRenderer} 里，与直播启动页共用同一实现。
 *
 * <p>动画用逐帧回调自己计时，不依赖系统「动画时长缩放」——部分电视把它设为 0，
 * 那时 ValueAnimator 会直接跳到终点，字母就变成一闪而现。
 */
public class SplashLetterLogoView extends View {

    private final SplashLettersRenderer renderer =
            new SplashLettersRenderer(SplashLettersRenderer.Variant.ONEFILM);

    private boolean started;
    private long startNanos;
    private long elapsedMs = -1L;

    private final Runnable frame = new Runnable() {
        @Override
        public void run() {
            if (startNanos == 0L) {
                startNanos = System.nanoTime();
            }
            elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
            invalidate();
            if (elapsedMs < SplashLettersRenderer.TOTAL_DURATION_MS) {
                postOnAnimation(this);
            }
        }
    };

    public SplashLetterLogoView(Context context) {
        super(context);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int availableWidth = MeasureSpec.getSize(widthMeasureSpec);
        int availableHeight = MeasureSpec.getSize(heightMeasureSpec);
        // 按 16:9 舞台计算实际可视宽度，竖屏窗口下也不会被拉宽
        float stageWidth = Math.min(availableWidth, availableHeight * 16f / 9f);
        int width = Math.round(stageWidth * SplashLettersRenderer.widthRatio());
        int height = Math.round(SplashLettersRenderer.boxHeight(width));
        setMeasuredDimension(
                resolveSize(width, widthMeasureSpec),
                resolveSize(height, heightMeasureSpec));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        renderer.layout(w);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        // 动画要等首帧真正画出时再启动：电视冷启动首帧要 700ms+，
        // 若在 attach 时启动，等画面出来动画已经走完
        removeCallbacks(frame);
        started = false;
        startNanos = 0L;
        elapsedMs = -1L;
        invalidate();
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(frame);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (getWidth() <= 0) {
            return;
        }
        if (!started) {
            started = true;
            postOnAnimation(frame);
            return;
        }
        if (elapsedMs < 0L) {
            return;
        }
        renderer.draw(canvas, elapsedMs);
    }
}
