package com.onefilm.android.tv.player;

/**
 * 软解扩展可用性检测：检测 FFmpeg / AV1 扩展 Renderer 类是否打包进当前安装包。
 *
 * <p>使用 {@link Class#forName(String, boolean, ClassLoader)}（initialize=false）只检查类存在性，
 * 不触发静态块或 native so 加载。LITE 未打包 ffmpeg/av1 软解扩展，因此返回 false 隐藏软解假入口。
 */
public final class SoftDecodeSupport {

    private static volatile Boolean cachedAudio;
    private static volatile Boolean cachedVideo;

    private SoftDecodeSupport() {
    }

    public static boolean hasAudioSoftDecoder() {
        Boolean cached = cachedAudio;
        if (cached != null) return cached;
        boolean ok = classExists("androidx.media3.decoder.ffmpeg.FfmpegAudioRenderer");
        cachedAudio = ok;
        return ok;
    }

    public static boolean hasVideoSoftDecoder() {
        Boolean cached = cachedVideo;
        if (cached != null) return cached;
        boolean ok = classExists("androidx.media3.decoder.av1.Libdav1dVideoRenderer")
                || classExists("androidx.media3.decoder.ffmpeg.ExperimentalFfmpegVideoRenderer");
        cachedVideo = ok;
        return ok;
    }

    public static boolean isSoftDecodeMenuAvailable() {
        return hasAudioSoftDecoder() || hasVideoSoftDecoder();
    }

    private static boolean classExists(String className) {
        try {
            Class.forName(className, false, SoftDecodeSupport.class.getClassLoader());
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
