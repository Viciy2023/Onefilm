package androidx.media3.mpvplayer;

import android.content.Context;
import android.view.accessibility.CaptioningManager;

import androidx.annotation.Nullable;

import is.xyz.mpv.MPVLib;

import java.util.Locale;

/**
 * OneFilm: MPV 字幕样式与位置参数（直接写入 libmpv / libass 属性）。
 */
public final class MpvSubtitleOptions {

    private final double position;
    private final float scale;
    private final double secondarySubtitlePosition;
    private final boolean secondaryAssStyleOverride;
    @Nullable
    private final String fontFamily;
    @Nullable
    private final String fontsDirectory;

    private final boolean hasCustomStyle;
    private final int textColor;
    private final int backgroundColor;
    private final int edgeType;
    private final int edgeColor;
    private final float edgeWidth;
    private final float shadow;
    private final boolean systemCaptionStyle;

    private MpvSubtitleOptions(Builder builder) {
        this.position = builder.position;
        this.scale = builder.scale;
        this.secondarySubtitlePosition = builder.secondarySubtitlePosition;
        this.secondaryAssStyleOverride = builder.secondaryAssStyleOverride;
        this.fontFamily = builder.fontFamily;
        this.fontsDirectory = builder.fontsDirectory;
        this.hasCustomStyle = builder.hasCustomStyle;
        this.textColor = builder.textColor;
        this.backgroundColor = builder.backgroundColor;
        this.edgeType = builder.edgeType;
        this.edgeColor = builder.edgeColor;
        this.edgeWidth = builder.edgeWidth;
        this.shadow = builder.shadow;
        this.systemCaptionStyle = builder.systemCaptionStyle;
    }

    public void apply() {
        apply(null);
    }

    public void apply(@Nullable Context context) {
        try {
            MPVLib.INSTANCE.setPropertyDouble("sub-pos", position);
            MPVLib.INSTANCE.setPropertyDouble("secondary-sub-pos", secondarySubtitlePosition);
            float safeScale = scale > 0f ? scale : 1f;
            MPVLib.INSTANCE.setPropertyDouble("sub-scale", safeScale);
            MPVLib.INSTANCE.setPropertyDouble("secondary-sub-scale", safeScale);

            if (fontFamily != null && !fontFamily.isEmpty()) {
                MPVLib.INSTANCE.setPropertyString("sub-font", fontFamily);
            }
            if (fontsDirectory != null && !fontsDirectory.isEmpty()) {
                MPVLib.INSTANCE.setPropertyString("sub-fonts-dir", fontsDirectory);
            }

            boolean appliedSystem = false;
            if (systemCaptionStyle && context != null) {
                appliedSystem = applySystemStyle(context);
            }
            if (!appliedSystem) {
                if (hasCustomStyle || systemCaptionStyle) {
                    applyEdgeStyle(textColor, backgroundColor, edgeType, edgeColor, edgeWidth, shadow);
                } else if (backgroundColor != 0 && (backgroundColor >>> 24) > 0) {
                    MPVLib.INSTANCE.setPropertyString("sub-border-style", "background-box");
                    MPVLib.INSTANCE.setPropertyString("sub-back-color", toMpvColor(backgroundColor));
                    MPVLib.INSTANCE.setPropertyDouble("sub-outline-size", 0.0);
                    MPVLib.INSTANCE.setPropertyDouble("sub-shadow-offset", 0.0);
                }
            }

            // 用户显式指定字体/颜色覆盖时覆盖 ASS 内嵌样式（force），否则保持片源原始排版（scale）
            boolean force = hasCustomStyle || systemCaptionStyle || (fontFamily != null && !fontFamily.isEmpty());
            MPVLib.INSTANCE.setPropertyString("sub-ass-override", force ? "force" : "scale");
            MPVLib.INSTANCE.setPropertyString("secondary-sub-ass-override", secondaryAssStyleOverride ? "yes" : "no");
        } catch (Throwable ignored) {
            // 属性暂不可用时静默跳过，不影响播放主链路
        }
    }

    private boolean applySystemStyle(Context context) {
        try {
            CaptioningManager manager = (CaptioningManager) context.getSystemService(Context.CAPTIONING_SERVICE);
            if (manager == null) return false;
            CaptioningManager.CaptionStyle style = manager.getUserStyle();
            applyEdgeStyle(style.foregroundColor, style.backgroundColor, style.edgeType,
                    style.edgeColor, style.edgeType == 0 ? 0f : 1.2f, style.edgeType == 2 ? 0.8f : 0f);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private void applyEdgeStyle(int fg, int bg, int type, int edge, float width, float shadowVal) {
        // mpv 合法 border-style 仅 outline-and-shadow / opaque-box / background-box 三种
        if (type == 2) {
            // 投影：outline-and-shadow 模式下 back-color 兼作阴影颜色
            MPVLib.INSTANCE.setPropertyString("sub-border-style", "outline-and-shadow");
            MPVLib.INSTANCE.setPropertyString("sub-color", toMpvColor(fg));
            MPVLib.INSTANCE.setPropertyString("sub-outline-color", toMpvColor(edge));
            MPVLib.INSTANCE.setPropertyString("sub-back-color", toMpvColor(edge));
            double outline = Math.max(0.5, width * 1.5);
            MPVLib.INSTANCE.setPropertyDouble("sub-outline-size", outline);
            MPVLib.INSTANCE.setPropertyDouble("sub-shadow-offset", Math.max(1.0, Math.abs(shadowVal) * 2.0));
        } else if (type == 0 && (bg >>> 24) > 0) {
            // 纯色无描边但设了背景色：走背景盒样式以呈现背景
            MPVLib.INSTANCE.setPropertyString("sub-border-style", "background-box");
            MPVLib.INSTANCE.setPropertyString("sub-color", toMpvColor(fg));
            MPVLib.INSTANCE.setPropertyString("sub-back-color", toMpvColor(bg));
            MPVLib.INSTANCE.setPropertyDouble("sub-outline-size", 0.0);
            MPVLib.INSTANCE.setPropertyDouble("sub-shadow-offset", 0.0);
        } else {
            MPVLib.INSTANCE.setPropertyString("sub-border-style", "outline-and-shadow");
            MPVLib.INSTANCE.setPropertyString("sub-color", toMpvColor(fg));
            MPVLib.INSTANCE.setPropertyString("sub-outline-color", toMpvColor(edge));
            MPVLib.INSTANCE.setPropertyString("sub-back-color", toMpvColor(0x00000000));
            double outline = type == 0 ? 0.0 : Math.max(0.5, width * 2.0);
            MPVLib.INSTANCE.setPropertyDouble("sub-outline-size", outline);
            MPVLib.INSTANCE.setPropertyDouble("sub-shadow-offset", 0.0);
        }
    }

    private static String toMpvColor(int color) {
        // 保留颜色自带透明度；mpv OPT_COLOR 格式为 #RRGGBBAA（alpha 在最后）
        int alpha = (color >>> 24) & 0xFF;
        return String.format(Locale.ROOT, "#%06X%02X", color & 0xFFFFFF, alpha);
    }

    public static final class Builder {
        private double position = 100.0;
        private float scale = 1.0f;
        private double secondarySubtitlePosition = 100.0;
        private boolean secondaryAssStyleOverride;
        private String fontFamily;
        private String fontsDirectory;
        private boolean hasCustomStyle;
        private int textColor = 0xFFFFFFFF;
        private int backgroundColor = 0;
        private int edgeType;
        private int edgeColor = 0xFF000000;
        private float edgeWidth = 1f;
        private float shadow = 0f;
        private boolean systemCaptionStyle;

        public Builder setPosition(double position) {
            this.position = position;
            return this;
        }

        public Builder setScale(float scale) {
            this.scale = scale;
            return this;
        }

        public Builder setSecondarySubtitlePosition(double position) {
            this.secondarySubtitlePosition = position;
            return this;
        }

        public Builder setSecondaryAssStyleOverride(boolean enabled) {
            this.secondaryAssStyleOverride = enabled;
            return this;
        }

        public Builder setFontFamily(String family) {
            this.fontFamily = family;
            return this;
        }

        public Builder setFontsDirectory(String directory) {
            this.fontsDirectory = directory;
            return this;
        }

        public Builder setCustomStyle(int textColor, int backgroundColor, int edgeType, int edgeColor, float edgeWidth, float shadow) {
            this.hasCustomStyle = true;
            this.textColor = textColor;
            this.backgroundColor = backgroundColor;
            this.edgeType = edgeType;
            this.edgeColor = edgeColor;
            this.edgeWidth = edgeWidth;
            this.shadow = shadow;
            return this;
        }

        public Builder setSystemCaptionStyle() {
            this.systemCaptionStyle = true;
            return this;
        }

        public MpvSubtitleOptions build() {
            return new MpvSubtitleOptions(this);
        }
    }
}
