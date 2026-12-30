package androidx.media3.mpvplayer;

import android.content.Context;

import androidx.annotation.Nullable;

import androidx.media3.common.DolbyVisionOutputPolicy;

import is.xyz.mpv.MPVLib;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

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
    public MpvAndroidOptions getAndroidOptions() {
        return androidOptions;
    }

    /** 必须在 MPVLib.create 之后、MPVLib.init 之前调用一次。 */
    public void applyPreInitOptions(int decode, boolean defaultVulkanSupported) {
        MpvCore.opt("vo", androidOptions != null && androidOptions.isGpuNextEnabled() ? "gpu-next" : "gpu");
        if (androidOptions != null && androidOptions.isVulkanEnabled() && defaultVulkanSupported) {
            MpvCore.opt("gpu-api", "vulkan");
        } else {
            MpvCore.opt("gpu-api", "opengl");
            MpvCore.opt("opengl-es", "yes");
        }
        MpvCore.opt("gpu-context", "android");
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

        if (androidOptions != null) {
            int dvPolicy = androidOptions.getDolbyVisionOutputPolicy();
            // FongMi/mpv 自定义选项：android-dolby-vision-output = configured | direct
            MpvCore.opt("android-dolby-vision-output",
                    dvPolicy == DolbyVisionOutputPolicy.PREFER_TUNNELED ? "direct" : "configured");
        }
        // 杜比 P7 默认按自动策略处理（P7 FEL/MEL 保留 EL 供直出或转 HDR10）
        MpvCore.opt("demuxer-dovi-profile7", "auto");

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
    }

    /** 必须在 MPVLib.init 之后调用。 */
    public void applyPostInitOptions(int decode) {
        MpvCore.prop("hwdec", decode == 0 ? "no" : "mediacodec-copy,mediacodec");
        if (subtitleOptions != null) subtitleOptions.apply();
    }

    public void applySubtitleOptions() {
        if (subtitleOptions != null) subtitleOptions.apply();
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
                try (InputStream in = context.getAssets().open(assetName);
                     FileOutputStream out = new FileOutputStream(target)) {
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
