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

        public Builder addVolume(String id, double volume) {
            if (Math.abs(volume - 1.0) > 0.001) {
                lavfiFilters.add(String.format(Locale.ROOT, "volume=%.4f", Math.max(0.0, volume)));
            }
            return this;
        }

        public Builder addEqualizer(String id, double frequencyKhz, double gain) {
            if (Math.abs(gain) > 0.05) {
                lavfiFilters.add(String.format(Locale.ROOT, "equalizer=f=%.0f:width_type=o:w=1.4:g=%.2f", frequencyKhz * 1000.0, gain));
            }
            return this;
        }

        public Builder addLimiter(String id, double level) {
            lavfiFilters.add(String.format(Locale.ROOT, "alimiter=limit=%.3f", Math.max(0.05, Math.min(1.0, level))));
            return this;
        }

        public Builder addRuntimeChannelMix(String id, float[][] mix) {
            // 声道混合矩阵仅在与恒等矩阵不同时尝试转换（常见场景为立体声互换/单声道化）
            if (mix == null || mix.length == 0) return this;
            int rows = mix.length;
            int cols = mix[0].length;
            boolean identity = true;
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < mix[r].length; c++) {
                    float expected = r == c ? 1.0f : 0.0f;
                    if (Math.abs(mix[r][c] - expected) > 0.01f) {
                        identity = false;
                        break;
                    }
                }
                if (!identity) break;
            }
            if (identity) return this;
            if (rows == 2 && cols >= 2) {
                lavfiFilters.add(String.format(Locale.ROOT, "pan=stereo|c0=%.3f*c0+%.3f*c1|c1=%.3f*c0+%.3f*c1",
                        mix[0][0], cols > 1 ? mix[0][1] : 0f,
                        mix[1][0], cols > 1 ? mix[1][1] : 0f));
            } else if (rows == 1 && cols >= 1) {
                StringBuilder expr = new StringBuilder("pan=mono|");
                for (int c = 0; c < cols; c++) {
                    if (c > 0) expr.append('+');
                    expr.append(String.format(Locale.ROOT, "%.3f*c%d", mix[0][c], c));
                }
                lavfiFilters.add(expr.toString());
            }
            return this;
        }

        public MpvAudioFilter build() {
            return new MpvAudioFilter(this);
        }
    }
}
