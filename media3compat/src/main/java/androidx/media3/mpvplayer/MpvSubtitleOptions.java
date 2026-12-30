package androidx.media3.mpvplayer;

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
        try {
            MPVLib.INSTANCE.setPropertyDouble("sub-pos", position);
            MPVLib.INSTANCE.setPropertyDouble("secondary-sub-pos", secondarySubtitlePosition);
            float safeScale = scale > 0f ? scale : 1f;
            MPVLib.INSTANCE.setPropertyDouble("sub-scale", safeScale);
            MPVLib.INSTANCE.setPropertyDouble("sub-scale-signs", safeScale);

            if (fontFamily != null && !fontFamily.isEmpty()) {
                MPVLib.INSTANCE.setPropertyString("sub-font", fontFamily);
            }
            if (fontsDirectory != null && !fontsDirectory.isEmpty()) {
                MPVLib.INSTANCE.setPropertyString("sub-fonts-dir", fontsDirectory);
            }

            if (hasCustomStyle) {
                // CaptionStyleCompat edgeType: 0 无 / 1 描边 / 2 投影 / 3 凸起 / 4 凹陷
                String borderStyle = edgeType == 2 ? "border" : "outline-and-shadow";
                MPVLib.INSTANCE.setPropertyString("sub-border-style", borderStyle);
                MPVLib.INSTANCE.setPropertyString("sub-color", toMpvColor(textColor, 255));
                MPVLib.INSTANCE.setPropertyString("sub-outline-color", toMpvColor(edgeColor, 255));
                MPVLib.INSTANCE.setPropertyString("sub-back-color", toMpvColor(backgroundColor, edgeType == 2 || backgroundColor != 0 ? 255 : 0));
                double outlineSize = edgeType == 1 || edgeType == 4 ? Math.max(0.5, edgeWidth * 2.0) : 0.0;
                MPVLib.INSTANCE.setPropertyDouble("sub-outline-size", outlineSize);
                MPVLib.INSTANCE.setPropertyDouble("sub-shadow-offset", edgeType == 2 || shadow > 0f ? Math.max(0.5, shadow * 2.0) : 0.0);
                MPVLib.INSTANCE.setPropertyString("sub-ass-override", "force");
            } else {
                MPVLib.INSTANCE.setPropertyString("sub-ass-override", "scale");
            }
            MPVLib.INSTANCE.setPropertyString("secondary-sub-ass-override", secondaryAssStyleOverride ? "yes" : "no");
        } catch (Throwable ignored) {
            // 属性暂不可用（如播放器尚未初始化完成）时静默跳过，不影响播放主链路
        }
    }

    private static String toMpvColor(int color, int alphaOverride) {
        int alpha = alphaOverride >= 0 ? alphaOverride : (color >>> 24);
        // mpv 颜色格式为 #RRGGBBAA（alpha 在最后）
        return String.format(Locale.ROOT, "#%06X%02X", color & 0xFFFFFF, alpha & 0xFF);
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
