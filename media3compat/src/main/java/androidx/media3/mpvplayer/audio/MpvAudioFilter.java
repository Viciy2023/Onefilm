package androidx.media3.mpvplayer.audio;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * OneFilm: MPV 音效链（转为 FFmpeg lavfi 音频滤波链下发给 libmpv `af` 属性）。
 */
public final class MpvAudioFilter {

    public static final MpvAudioFilter EMPTY = new Builder().build();

    private final List<String> lavfiFilters;

    private MpvAudioFilter(Builder builder) {
        this.lavfiFilters = new ArrayList<>(builder.lavfiFilters);
    }

    public boolean isEmpty() {
        return lavfiFilters.isEmpty();
    }

    /** 返回 mpv `af` 属性字符串；空链返回空串用于清空滤波器。 */
    public String toMpvFilterChain() {
        if (lavfiFilters.isEmpty()) return "";
        StringBuilder sb = new StringBuilder("lavfi=[");
        for (int i = 0; i < lavfiFilters.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(lavfiFilters.get(i));
        }
        return sb.append(']').toString();
    }

    public static final class Builder {
        private final List<String> lavfiFilters = new ArrayList<>();

        public Builder addLoudnessNormalization(String id, double target, double range, double offset) {
            lavfiFilters.add(String.format(Locale.ROOT, "loudnorm=I=%.2f:LRA=%.2f:TP=%.2f", target, range, offset));
            return this;
        }

        public Builder addCompressor(String id, float threshold, float ratio, float makeup, float mix) {
            lavfiFilters.add(String.format(Locale.ROOT,
                    "acompressor=threshold=%.4f:ratio=%.2f:makeup=%.3f:mix=%.2f", threshold, ratio, makeup, mix));
            return this;
        }

        /** volume 参数为线性振幅增益（1.0 为中性不变；绝不产生 0 音量）。 */
        public Builder addVolume(String id, double volume) {
            // 非法 0 或负增益按中性处理，绝不注入近零音量；有效衰减最低不低于 0.01（-40dB）
            double clamped = volume <= 0.0 ? 1.0 : Math.max(0.01, Math.min(100.0, volume));
            if (Math.abs(clamped - 1.0) > 0.001) {
                lavfiFilters.add(String.format(Locale.ROOT, "volume=%.4f", clamped));
            }
            return this;
        }

        /** 均衡器频段：frequencyHz 为实际中心频率（Hz，例如 32..16000），gain 单位 dB。 */
        public Builder addEqualizer(String id, double frequencyHz, double gain) {
            if (Math.abs(gain) > 0.05) {
                double f = Math.max(10.0, Math.min(22000.0, frequencyHz));
                lavfiFilters.add(String.format(Locale.ROOT, "equalizer=f=%.0f:width_type=o:w=1.4:g=%.2f", f, gain));
            }
            return this;
        }

        public Builder addLimiter(String id, double level) {
            lavfiFilters.add(String.format(Locale.ROOT, "alimiter=limit=%.3f", Math.max(0.05, Math.min(1.0, level))));
            return this;
        }

        public Builder addRuntimeChannelMix(String id, float[][] mix) {
            String pan = buildPanExpression(mix);
            if (pan != null) lavfiFilters.add(pan);
            return this;
        }

        /** 将非恒等矩阵转为 FFmpeg `pan` 滤镜字符串；恒等矩阵返回 null。 */
        public static String buildPanExpression(float[][] mix) {
            if (mix == null || mix.length == 0 || mix[0].length == 0) return null;
            int rows = mix.length;
            int cols = mix[0].length;
            boolean identity = rows == cols;
            for (int r = 0; r < rows && identity; r++) {
                for (int c = 0; c < cols; c++) {
                    float expected = r == c ? 1.0f : 0.0f;
                    if (Math.abs(mix[r][c] - expected) > 0.01f) {
                        identity = false;
                        break;
                    }
                }
            }
            if (identity) return null;
            String layout = layoutForRows(rows);
            if (layout == null) return null;
            StringBuilder sb = new StringBuilder("pan=").append(layout);
            for (int r = 0; r < rows; r++) {
                sb.append('|').append("c").append(r).append('=');
                boolean first = true;
                for (int c = 0; c < cols; c++) {
                    float coef = mix[r][c];
                    if (Math.abs(coef) < 0.001f) continue;
                    if (!first) sb.append('+');
                    sb.append(String.format(Locale.ROOT, "%.3f*c%d", coef, c));
                    first = false;
                }
                if (first) sb.append("0.0*c0");
            }
            return sb.toString();
        }

        private static String layoutForRows(int rows) {
            switch (rows) {
                case 1: return "mono";
                case 2: return "stereo";
                case 3: return "2.1";
                case 4: return "quad";
                case 5: return "5.0";
                case 6: return "5.1";
                case 7: return "6.1";
                case 8: return "7.1";
                default: return null;
            }
        }

        public MpvAudioFilter build() {
            return new MpvAudioFilter(this);
        }
    }
}
