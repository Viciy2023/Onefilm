package androidx.media3.mpvplayer;

import android.content.Context;

import androidx.annotation.Nullable;

import androidx.media3.common.DolbyVisionOutputPolicy;

import java.io.File;

/**
 * OneFilm: MPV 配置容器（内置 libmpv 真正生效的选项集合）。
 */
public final class MpvPlayerConfig {

    @Nullable
    private final File configDirectory;
    @Nullable
    private final MpvAndroidOptions androidOptions;
    @Nullable
    private final String tlsCaFilePath;
    @Nullable
    private final MpvSubtitleOptions subtitleOptions;
    @Nullable
    private final File diskCacheDir;
    private final int diskCacheSeconds;

    private MpvPlayerConfig(Builder builder) {
        this.configDirectory = builder.configDirectory;
        this.androidOptions = builder.androidOptions;
        this.tlsCaFilePath = builder.tlsCaFilePath;
        this.subtitleOptions = builder.subtitleOptions;
        this.diskCacheDir = builder.diskCacheDir;
        this.diskCacheSeconds = builder.diskCacheSeconds;
    }

    @Nullable
    public File getConfigDirectory() {
        return configDirectory;
    }

    @Nullable
    public MpvAndroidOptions getAndroidOptions() {
        return androidOptions;
    }

    @Nullable
    public MpvSubtitleOptions getSubtitleOptions() {
        return subtitleOptions;
    }

    /** 必须在 MPVLib.create 之后、MPVLib.init 之前调用一次。 */
    public void applyPreInitOptions(int decode, boolean defaultVulkanSupported) {
        boolean vulkan = androidOptions != null && androidOptions.isVulkanEnabled() && defaultVulkanSupported;
        boolean gpuNext = (androidOptions != null && androidOptions.isGpuNextEnabled()) || vulkan;
        MpvCore.opt("vo", gpuNext ? "gpu-next" : "gpu");
        if (vulkan) {
            MpvCore.opt("gpu-api", "vulkan");
        } else {
            MpvCore.opt("gpu-api", "opengl");
            MpvCore.opt("opengl-es", "yes");
        }
        MpvCore.opt("gpu-context", vulkan ? "androidvk" : "android");
        if (androidOptions != null && androidOptions.getShaderCacheDirectory() != null) {
            File cacheDir = androidOptions.getShaderCacheDirectory();
            cacheDir.mkdirs();
            MpvCore.opt("gpu-shader-cache-dir", cacheDir.getAbsolutePath());
            MpvCore.opt("icc-cache-dir", cacheDir.getAbsolutePath());
        }

        MpvCore.opt("hwdec", decode == 0 ? "no" : "mediacodec-copy,mediacodec");
        MpvCore.opt("hwdec-codecs", "h264,hevc,mpeg4,mpeg2video,vp8,vp9,av1");
        MpvCore.opt("ao", "audiotrack,opensles");
        MpvCore.opt("audio-set-media-role", "yes");
        // 默认 audio-buffer 仅 0.2s，PCM 抽头几乎不领先喇叭（实测 ~0ms）导致整句 ASR 只能播完才出、字幕慢数秒；
        // 扩大到 6s 软队列（对齐 Exo LOOKAHEAD_MS=6000），让 ASR 在语音播出前提前识别并按句首排程上屏。
        MpvCore.opt("audio-buffer", "6");
        MpvCore.opt("audio-spdif", audioPassthroughEnabled() ? "ac3,eac3,dts,dts-hd,truehd" : "");

        MpvCore.opt("tls-verify", "yes");
        if (tlsCaFilePath != null) MpvCore.opt("tls-ca-file", tlsCaFilePath);
        MpvCore.opt("demuxer-max-bytes", "67108864");
        MpvCore.opt("demuxer-max-back-bytes", "67108864");
        if (diskCacheDir != null && diskCacheSeconds > 0) {
            diskCacheDir.mkdirs();
            MpvCore.opt("cache", "yes");
            MpvCore.opt("cache-on-disk", "yes");
            MpvCore.opt("demuxer-cache-dir", diskCacheDir.getAbsolutePath());
            MpvCore.opt("cache-secs", String.valueOf(diskCacheSeconds));
        }
        applyDolbyVisionOptions(false);
    }

    /** 必须在 MPVLib.init 之后调用。 */
    public void applyPostInitOptions(int decode) {
        applyAudioSpdifOption();
        applyDolbyVisionOptions(true);
        if (subtitleOptions != null) subtitleOptions.apply(null);
    }

    public void applyAudioSpdifOption() {
        MpvCore.propIfChanged("audio-spdif", audioPassthroughEnabled() ? "ac3,eac3,dts,dts-hd,truehd" : "");
    }

    public void applyDolbyOptionsRuntime() {
        applyDolbyVisionOptions(true);
    }

    /** 每次 loadfile 之前调用，使运行期修改的杜比输出策略对下一次起播真正生效（不依赖单例重启）。 */
    public void applyPlaybackSessionOptions() {
        applyDolbyVisionOptions(true);
    }

    private boolean audioPassthroughEnabled() {
        return androidOptions != null && androidOptions.isAudioPassthroughEnabled();
    }

    private void applyDolbyVisionOptions(boolean runtime) {
        int policy = androidOptions != null
                ? androidOptions.getDolbyVisionOutputPolicy()
                : DolbyVisionOutputPolicy.AUTO;
        String dvOutput;
        String doviProfile7;
        if (policy == DolbyVisionOutputPolicy.ASSUME_UNSUPPORTED) {
            // 强制不支持：关闭直出并强制 P7 回退 HDR10 基础层
            dvOutput = "configured";
            doviProfile7 = "hdr10";
        } else if (policy == DolbyVisionOutputPolicy.ASSUME_SUPPORTED
                || policy == DolbyVisionOutputPolicy.PREFER_TUNNELED) {
            // 强制支持：启用 direct DV 输出管线，保留 DV 封装元数据
            dvOutput = "direct";
            doviProfile7 = "auto";
        } else {
            // 自动：按电视上报能力与配置协商
            dvOutput = "configured";
            doviProfile7 = "auto";
        }
        if (runtime) {
            MpvCore.propIfChanged("android-dolby-vision-output", dvOutput);
            MpvCore.propIfChanged("demuxer-dovi-profile7", doviProfile7);
        } else {
            MpvCore.opt("android-dolby-vision-output", dvOutput);
            MpvCore.opt("demuxer-dovi-profile7", doviProfile7);
        }
    }

    public static final class Builder {
        private File configDirectory;
        private MpvAndroidOptions androidOptions;
        private String tlsCaFilePath;
        private MpvSubtitleOptions subtitleOptions;
        private File diskCacheDir;
        private int diskCacheSeconds;

        public Builder addConfigDirectory(File directory) {
            this.configDirectory = directory;
            return this;
        }

        public Builder addAndroidDefaults(MpvAndroidOptions options) {
            this.androidOptions = options;
            return this;
        }

        public Builder addTlsCaFileFromAsset(Context context, String assetName, File target) {
            try {
                File parent = target.getParentFile();
                if (parent != null && !parent.exists()) parent.mkdirs();
                try (java.io.InputStream in = context.getAssets().open(assetName);
                     java.io.FileOutputStream out = new java.io.FileOutputStream(target)) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
                if (target.exists() && target.length() > 0) {
                    this.tlsCaFilePath = target.getAbsolutePath();
                }
            } catch (Exception ignored) {
                // 资产复制失败时 mpv 回退系统 CA 证书
            }
            return this;
        }

        public Builder addAndroidSubtitleOptions(Context context, MpvSubtitleOptions options) {
            this.subtitleOptions = options;
            return this;
        }

        public Builder addDiskCacheOptions(File directory, int seconds) {
            this.diskCacheDir = directory;
            this.diskCacheSeconds = seconds;
            return this;
        }

        public MpvPlayerConfig build() {
            return new MpvPlayerConfig(this);
        }
    }
}
