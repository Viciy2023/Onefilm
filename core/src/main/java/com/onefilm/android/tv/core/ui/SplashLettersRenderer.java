package com.onefilm.android.tv.core.ui;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.view.animation.PathInterpolator;

/**
 * 启动页字母 LOGO 的唯一绘制实现，App 启动页（{@code SplashLetterLogoView}，TV/LITE）
 * 与直播启动页（Compose 的 {@code SplashLetterLogo}）共用，保证两处完全一致。
 *
 * <p>设计画布 559x205：先把整组字母缩放到铺满 559 宽，再按字形墨迹垂直居中。
 * 动画 600ms：字母间隔按字母个数均分（7 个字母 55ms、5 个字母 82.5ms），
 * 单字母 270ms，最后一个字母正好在 600ms 落位。
 *
 * <p>只依赖 android.graphics，所以在 core 模块里，Compose 与原生 View 都能直接调用。
 */
public final class SplashLettersRenderer {

    /** 两套字标：应用启动 ONEFILM、直播启动 ONETV。 */
    public enum Variant { ONEFILM, ONETV }

    /** 整组字母完成组合的总时长，与启动页时长对齐。 */
    public static final long TOTAL_DURATION_MS = 600L;

    private static final float DESIGN_WIDTH = 559f;
    private static final float DESIGN_HEIGHT = 205f;

    /** 字母宽度占 16:9 舞台宽度的比例（559/1920）。 */
    private static final float WIDTH_RATIO = DESIGN_WIDTH / 1920f;

    /** 起跳时整体下移的距离（设计像素）。 */
    private static final float LIFT = 96f;

    private static final long STAGGER_MS = 55L;
    private static final long LETTER_MS = 270L;

    private static final float FLASH_TOP = 24f;
    private static final float FLASH_HEIGHT = 8f;
    private static final float LETTER_GAP = 16f;

    /** 字母间隔由字母个数推导：保证无论几个字母，整组都在 {@link #TOTAL_DURATION_MS} 内完成。 */
    private final float staggerMs;

    private static final String[] FILM_TEXTS = {"O", "N", "E", "F", "I", "L", "M"};
    private static final String[] FILM_FAMILIES = {
            "sans-serif-black", "serif", "monospace",
            "sans-serif-condensed", "sans-serif", "serif", "sans-serif"
    };
    private static final int[] FILM_STYLES = {
            Typeface.NORMAL, Typeface.BOLD_ITALIC, Typeface.BOLD,
            Typeface.BOLD, Typeface.BOLD_ITALIC, Typeface.BOLD_ITALIC, Typeface.BOLD
    };
    private static final float[] FILM_SIZES = {121f, 89f, 87f, 109f, 73f, 96f, 103f};
    private static final int[] FILM_COLORS = {
            0xFF1B6BFF, 0xFF00D2FF, 0xFF00D96B, 0xFFFFD400,
            0xFFFF6A00, 0xFFFF2D9B, 0xFF8B2BFF
    };

    private static final String[] TV_TEXTS = {"O", "N", "E", "T", "V"};
    private static final String[] TV_FAMILIES = {
            "sans-serif-black", "serif", "monospace", "sans-serif-condensed", "sans-serif"
    };
    private static final int[] TV_STYLES = {
            Typeface.NORMAL, Typeface.BOLD_ITALIC, Typeface.BOLD,
            Typeface.BOLD, Typeface.BOLD
    };
    private static final float[] TV_SIZES = {121f, 89f, 87f, 109f, 103f};
    private static final int[] TV_COLORS = {0xFF1B6BFF, 0xFFFFCC00, 0xFF34FF6B, 0xFF00E5FF, 0xFFB44DFF};

    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect textBounds = new Rect();
    private final PathInterpolator ease = new PathInterpolator(0.2f, 1.35f, 0.32f, 1f);

    private final String[] texts;
    private final String[] families;
    private final int[] styles;
    private final float[] sizes;
    private final int[] colors;
    private final Typeface[] typefaces;
    private final float[] fontSizePx;
    private final float[] letterWidths;
    private final float[] letterXs;
    private float baseline;
    private float viewScale = 1f;

    public SplashLettersRenderer(Variant variant) {
        boolean film = variant != Variant.ONETV;
        texts = film ? FILM_TEXTS : TV_TEXTS;
        families = film ? FILM_FAMILIES : TV_FAMILIES;
        styles = film ? FILM_STYLES : TV_STYLES;
        sizes = film ? FILM_SIZES : TV_SIZES;
        colors = film ? FILM_COLORS : TV_COLORS;
        typefaces = new Typeface[texts.length];
        fontSizePx = new float[texts.length];
        letterWidths = new float[texts.length];
        letterXs = new float[texts.length];
        staggerMs = texts.length > 1
                ? (TOTAL_DURATION_MS - LETTER_MS) / (float) (texts.length - 1)
                : 0f;
        for (int i = 0; i < texts.length; i++) {
            typefaces[i] = Typeface.create(families[i], styles[i]);
        }
    }

    /** 字母框宽度占 16:9 舞台宽度的比例。 */
    public static float widthRatio() {
        return WIDTH_RATIO;
    }

    /** 给定字母框宽度时的框高度。 */
    public static float boxHeight(float boxWidth) {
        return boxWidth * DESIGN_HEIGHT / DESIGN_WIDTH;
    }

    /** 按字母框宽度重算字号、横向位置与基线。 */
    public void layout(float boxWidth) {
        if (boxWidth <= 0f) {
            return;
        }
        viewScale = boxWidth / DESIGN_WIDTH;

        // 第一遍：用设计字号量出整组宽度，得到需要放大的倍数
        float measured = 0f;
        for (int i = 0; i < texts.length; i++) {
            applyFont(i, 1f);
            measured += textPaint.measureText(texts[i]);
        }
        measured += LETTER_GAP * (texts.length - 1);
        float fill = measured > 0f ? DESIGN_WIDTH / measured : 1f;

        // 第二遍：按实际像素字号重新量宽并排布
        float total = 0f;
        for (int i = 0; i < texts.length; i++) {
            fontSizePx[i] = sizes[i] * fill * viewScale;
            applyFont(i);
            letterWidths[i] = textPaint.measureText(texts[i]);
            total += letterWidths[i];
        }
        float gap = LETTER_GAP * fill * viewScale;
        total += gap * (texts.length - 1);

        float x = (boxWidth - total) / 2f;
        for (int i = 0; i < texts.length; i++) {
            letterXs[i] = x;
            x += letterWidths[i] + gap;
        }

        // 字形墨迹的上下边界，用来把整组垂直居中
        float inkTop = Float.MAX_VALUE;
        float inkBottom = -Float.MAX_VALUE;
        for (int i = 0; i < texts.length; i++) {
            applyFont(i);
            textPaint.getTextBounds(texts[i], 0, texts[i].length(), textBounds);
            inkTop = Math.min(inkTop, textBounds.top);
            inkBottom = Math.max(inkBottom, textBounds.bottom);
        }
        float boxHeight = boxHeight(boxWidth);
        baseline = (boxHeight - (inkBottom - inkTop)) / 2f - inkTop;
    }

    /** 在字母框坐标系（原点为框左上角）内绘制某一时刻的状态。 */
    public void draw(Canvas canvas, long elapsedMs) {
        for (int i = 0; i < texts.length; i++) {
            drawLetter(canvas, i, elapsedMs);
        }
    }

    private void drawLetter(Canvas canvas, int index, long elapsedMs) {
        final float startMs = index * staggerMs;
        float progress = (elapsedMs - startMs) / (float) LETTER_MS;
        progress = Math.max(0f, Math.min(1f, progress));
        if (progress <= 0f) {
            return;
        }
        float eased = ease.getInterpolation(progress);

        float offsetY = (1f - eased) * LIFT * viewScale;
        float scaleY = 0.55f + 0.45f * eased;
        float alpha = Math.min(1f, progress / 0.55f);

        applyFont(index);
        textPaint.setAlpha(Math.round(255 * alpha));

        canvas.save();
        canvas.translate(letterXs[index], baseline + offsetY);
        canvas.scale(1f, scaleY);
        canvas.drawText(texts[index], 0f, 0f, textPaint);
        canvas.restore();

        drawFlashBar(canvas, index, elapsedMs, alpha);
    }

    private void drawFlashBar(Canvas canvas, int index, long elapsedMs, float alpha) {
        float fromLanding = (elapsedMs - index * staggerMs - 65f) / 180f;
        fromLanding = Math.max(0f, Math.min(1f, fromLanding));
        float pulse = fromLanding <= 0f ? 0f
                : (fromLanding < 0.35f
                ? fromLanding / 0.35f
                : 1f - (fromLanding - 0.35f) / 0.65f);
        float strength = 0.14f + 0.86f * Math.max(0f, pulse);
        barPaint.setColor(colors[index]);
        barPaint.setAlpha(Math.round(255 * strength * alpha));

        float left = letterXs[index] - 3f * viewScale;
        float right = letterXs[index] + letterWidths[index] + 3f * viewScale;
        float top = baseline + FLASH_TOP * viewScale;
        float bottom = top + FLASH_HEIGHT * viewScale;
        float radius = FLASH_HEIGHT * viewScale / 2f;
        canvas.drawRoundRect(left, top, right, bottom, radius, radius, barPaint);
    }

    private void applyFont(int index, float scale) {
        textPaint.setTypeface(typefaces[index]);
        textPaint.setTextSize(sizes[index] * scale);
        textPaint.setColor(colors[index]);
    }

    private void applyFont(int index) {
        textPaint.setTypeface(typefaces[index]);
        textPaint.setTextSize(fontSizePx[index]);
        textPaint.setColor(colors[index]);
    }
}
