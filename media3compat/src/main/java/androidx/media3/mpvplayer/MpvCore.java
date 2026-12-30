package androidx.media3.mpvplayer;

import android.content.Context;
import android.os.Build;
import android.util.Log;
import android.view.Surface;

import androidx.annotation.Nullable;

import is.xyz.mpv.MPVLib;

import java.io.File;

/**
 * OneFilm: 进程级共享 libmpv 内核持有器。
 *
 * <p>FongMi 的 JNI 桥（libplayer.so）内部 mpv_handle* g_mpv 是全局单例，且 destroy() 为异步关机。
 * 为避免「释放后立刻重建抛 mpv shutdown is still in progress」的竞态，本类在进程内只 create/init 一次，
 * {@link MpvPlayer#release()} 只解绑当前播放器（停播、关 PCM 抽头、释放 Surface），不销毁底层上下文。
 *
 * <p>所有 native 属性读写前业务侧必须通过 {@link #isActivePlayer(MpvPlayer)} 确认自己是当前活跃实例，
 * 防止并存会话里旧 Java 播放器误控新会话的 libmpv。
 */
public final class MpvCore implements MPVLib.EventObserver {

    private static final String TAG = "OneFilmMpv";
    private static final MpvCore INSTANCE = new MpvCore();

    private final Object lock = new Object();
    private final android.os.Handler mainHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private boolean initialized;
    private boolean voFailureFallback;
    private long lastVoRecoverAt;
    private boolean loadAttempted;
    private boolean librariesLoadable;
    @Nullable
    private String initError;

    @Nullable
    private volatile MpvPlayer activePlayer;
    @Nullable
    private Surface attachedSurface;
    @Nullable
    private Surface externalSurface;
    @Nullable
    private Surface playerViewSurface;
    private String desiredVo = "gpu";

    private MpvCore() {
    }

    static MpvCore instance() {
        return INSTANCE;
    }

    /** 当前 player 是否为持有底层 libmpv 的活跃实例（线程安全可读）。 */
    boolean isActivePlayer(@Nullable MpvPlayer player) {
        MpvPlayer active = activePlayer;
        return active != null && active == player && initialized;
    }

    public static boolean isLibraryLoadable() {
        MpvCore core = INSTANCE;
        synchronized (core.lock) {
            if (core.loadAttempted) return core.librariesLoadable;
            core.loadAttempted = true;
            if (Build.VERSION.SDK_INT < 23) {
                Log.i(TAG, "libmpv 内置库最低要求 Android 6.0 (API 23)，当前 SDK=" + Build.VERSION.SDK_INT + "，回退 Exo");
                core.librariesLoadable = false;
                return false;
            }
            try {
                tryLoadOptional("c++_shared");
                tryLoadOptional("ffmpeg");
                System.loadLibrary("mpv");
                System.loadLibrary("player");
                core.librariesLoadable = true;
            } catch (Throwable t) {
                Log.e(TAG, "内置 libmpv 原生库加载失败", t);
                core.librariesLoadable = false;
            }
            return core.librariesLoadable;
        }
    }

    private static void tryLoadOptional(String name) {
        try {
            System.loadLibrary(name);
        } catch (Throwable ignored) {
            // 静态链接或未打包时忽略
        }
    }

    /** 确保 libmpv 已创建并初始化；失败返回 false（调用方回退 Exo，不抛给 UI）。 */
    public static boolean ensureInitialized(Context context, @Nullable MpvPlayerConfig config, int decode) {
        MpvCore core = INSTANCE;
        synchronized (core.lock) {
            if (core.initialized) {
                // 仅探测可用性时绝不重设正在运行的内核参数，避免反复触发 hwdec/vo 重配
                return true;
            }
            if (!isLibraryLoadable() || context == null) return false;
            try {
                MPVLib.INSTANCE.create(context.getApplicationContext());
                // 允许用户目录下的 mpv.conf 生效；setOptionString 设置的界面托管参数优先级高于 mpv.conf（与旧提示文案一致）
                File configDir = config != null ? config.getConfigDirectory() : null;
                if (configDir != null) {
                    configDir.mkdirs();
                    MPVLib.INSTANCE.setOptionString("config-dir", configDir.getAbsolutePath());
                    MPVLib.INSTANCE.setOptionString("config", "yes");
                } else {
                    MPVLib.INSTANCE.setOptionString("config", "no");
                }
                MPVLib.INSTANCE.setOptionString("idle", "yes");
                MPVLib.INSTANCE.setOptionString("keep-open", "yes");
                MPVLib.INSTANCE.setOptionString("force-window", "yes");
                MPVLib.INSTANCE.setOptionString("save-position-on-quit", "no");
                MPVLib.INSTANCE.setOptionString("osc", "no");
                MPVLib.INSTANCE.setOptionString("osd-bar", "no");
                MPVLib.INSTANCE.setOptionString("osd-level", "1");
                MPVLib.INSTANCE.setOptionString("input-default-bindings", "no");
                MPVLib.INSTANCE.setOptionString("input-vo-keyboard", "no");
                MPVLib.INSTANCE.setOptionString("ytdl", "no");
                MPVLib.INSTANCE.setOptionString("sub-auto", "fuzzy");
                MPVLib.INSTANCE.setOptionString("audio-fallback-to-null", "no");

                if (config != null) {
                    config.applyPreInitOptions(decode, isVulkanSupported(context));
                } else {
                    MPVLib.INSTANCE.setOptionString("vo", "gpu");
                    MPVLib.INSTANCE.setOptionString("gpu-api", "opengl");
                    MPVLib.INSTANCE.setOptionString("gpu-context", "android");
                    MPVLib.INSTANCE.setOptionString("opengl-es", "yes");
                    MPVLib.INSTANCE.setOptionString("hwdec", "mediacodec-copy,mediacodec");
                    MPVLib.INSTANCE.setOptionString("ao", "audiotrack,opensles");
                }

                MPVLib.INSTANCE.init();

                MPVLib.INSTANCE.addObserver(core);
                MPVLib.INSTANCE.addLogObserver(core.logObserver);
                core.observeProperties();
                core.initialized = true;
                core.initError = null;
                Log.i(TAG, "内置 libmpv 初始化成功");
                return true;
            } catch (Throwable t) {
                core.initError = String.valueOf(t);
                Log.e(TAG, "内置 libmpv 初始化失败", t);
                return false;
            }
        }
    }

    private static boolean isVulkanSupported(Context context) {
        try {
            return context.getPackageManager().hasSystemFeature("android.hardware.vulkan.version");
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isPcmCaptureSupported() {
        synchronized (INSTANCE.lock) {
            if (!INSTANCE.initialized) return isLibraryLoadable();
            try {
                return MPVLib.INSTANCE.supportsAudioPcm();
            } catch (Throwable t) {
                return false;
            }
        }
    }

    public static String getInitError() {
        synchronized (INSTANCE.lock) {
            return INSTANCE.initError;
        }
    }

    void attachPlayer(MpvPlayer player, int decode, @Nullable MpvPlayerConfig config) {
        synchronized (lock) {
            if (activePlayer != null && activePlayer != player) {
                MpvPlayer previous = activePlayer;
                // 先摘除当前指向，再彻底停掉旧 native 流并释放旧画面，防止旧流继续出声/向新实例灌进度
                activePlayer = null;
                cleanupNativeLocked();
                previous.onDetachedFromCore();
            }
            voFailureFallback = false;
            activePlayer = player;
            resetSessionPropertiesLocked();
            if (initialized) {
                applyPlayerConfigLocked(config, decode);
            }
        }
    }

    private void cleanupNativeLocked() {
        try {
            MPVLib.INSTANCE.setAudioPcmCapture(false);
        } catch (Throwable ignored) {
        }
        try {
            MPVLib.INSTANCE.command(new String[]{"stop"});
        } catch (Throwable ignored) {
        }
        externalSurface = null;
        playerViewSurface = null;
        setSurfaceInternal(null);
    }

    /** 把进程单例上可能残留的跨场属性恢复默认，避免「上一场关字幕/改倍速影响下一场」。 */
    private void resetSessionPropertiesLocked() {
        if (!initialized) return;
        try {
            MPVLib.INSTANCE.setPropertyString("aid", "auto");
            MPVLib.INSTANCE.setPropertyString("sid", "auto");
            MPVLib.INSTANCE.setPropertyString("secondary-sid", "no");
            MPVLib.INSTANCE.setPropertyString("referrer", "");
            MPVLib.INSTANCE.command(new String[]{"change-list", "http-header-fields", "clear", ""});
            MPVLib.INSTANCE.setPropertyDouble("speed", 1.0);
            MPVLib.INSTANCE.setPropertyDouble("volume", 100.0);
            MPVLib.INSTANCE.setPropertyDouble("audio-delay", 0.0);
            MPVLib.INSTANCE.setPropertyDouble("sub-delay", 0.0);
            MPVLib.INSTANCE.setPropertyString("af", "");
            MPVLib.INSTANCE.setPropertyString("loop-file", "no");
        } catch (Throwable t) {
            Log.w(TAG, "resetSessionProperties 异常: " + t);
        }
    }

    private void applyPlayerConfigLocked(@Nullable MpvPlayerConfig config, int decode) {
        try {
            boolean vulkan = !voFailureFallback && config != null && config.getAndroidOptions() != null
                    && config.getAndroidOptions().isVulkanEnabled();
            boolean wantGpuNext = !voFailureFallback && (vulkan || (config != null
                    && config.getAndroidOptions() != null && config.getAndroidOptions().isGpuNextEnabled()));
            String nextVo = wantGpuNext ? "gpu-next" : "gpu";
            desiredVo = nextVo;
            if (initialized && config != null && !voFailureFallback) {
                // 起播前同步渲染器参数（仅在值变化时写入）；gpu-context Vulkan 对应 androidvk，OpenGL 对应 android
                propIfChanged("gpu-context", vulkan ? "androidvk" : "android");
                propIfChanged("gpu-api", vulkan ? "vulkan" : "opengl");
            }
            setDecodeProperty(decode);
            if (config != null) {
                config.applyAudioSpdifOption();
                config.applyDolbyOptionsRuntime();
            }
        } catch (Throwable t) {
            Log.w(TAG, "applyPlayerConfig 异常: " + t);
        }
    }

    void detachPlayer(MpvPlayer player) {
        synchronized (lock) {
            if (activePlayer != player) return;
            activePlayer = null;
            cleanupNativeLocked();
        }
    }

    void setDecodeProperty(int decode) {
        synchronized (lock) {
            if (!initialized) return;
            propIfChanged("hwdec", decode == 0 ? "no" : "mediacodec-copy,mediacodec");
        }
    }

    void setAudioSpdif(boolean enabled) {
        synchronized (lock) {
            if (!initialized) return;
            propIfChanged("audio-spdif", enabled ? "ac3,eac3,dts,dts-hd,truehd" : "");
        }
    }

    void setRendererOptions(boolean gpuNext, boolean vulkan) {
        synchronized (lock) {
            if (!initialized) return;
            // 用户显式切换渲染器时允许重试（清除此前的自动降级标记）
            voFailureFallback = false;
            String targetVo = (gpuNext || vulkan) ? "gpu-next" : "gpu";
            String targetApi = vulkan ? "vulkan" : "opengl";
            String targetCtx = vulkan ? "androidvk" : "android";
            desiredVo = targetVo;
            Surface target = attachedSurface;
            if (target != null && target.isValid()) {
                try {
                    // 运行时更换 gpu-api / gpu-context 必须先关闭当前 VO，否则 mpv 会报 error running command
                    String curVo = MPVLib.INSTANCE.getPropertyString("vo");
                    if (curVo != null && !"null".equals(curVo)) {
                        MPVLib.INSTANCE.setPropertyString("vo", "null");
                    }
                    MPVLib.INSTANCE.setPropertyString("gpu-context", targetCtx);
                    MPVLib.INSTANCE.setPropertyString("gpu-api", targetApi);
                    MPVLib.INSTANCE.setPropertyString("vo", targetVo);
                } catch (Throwable t) {
                    Log.w(TAG, "setRendererOptions 切换异常: " + t);
                }
            }
        }
    }

    /** 设置页切换 MPV 渲染器时即时应用到已初始化的内核。 */
    public static void applyRendererPreferences(boolean gpuNext, boolean vulkan) {
        INSTANCE.setRendererOptions(gpuNext, vulkan);
    }

    private static volatile Runnable voFallbackListener;

    public static void setVoFallbackListener(@Nullable Runnable listener) {
        voFallbackListener = listener;
    }

    /** UI 显式传入的 MPV 专用 Surface（如播放页 MPV 覆盖层 SurfaceView），优先级高于 PlayerView 内部 Surface。 */
    void setExternalSurface(MpvPlayer owner, @Nullable Surface surface) {
        synchronized (lock) {
            if (!initialized || !isActivePlayer(owner)) return;
            externalSurface = surface;
            applyEffectiveSurfaceLocked();
        }
    }

    /** Media3 PlayerView 传入的内部 Surface，仅在没有外部专用 Surface 时兜底使用。 */
    void setPlayerViewSurface(MpvPlayer owner, @Nullable Surface surface) {
        synchronized (lock) {
            if (!initialized || !isActivePlayer(owner)) return;
            playerViewSurface = surface;
            applyEffectiveSurfaceLocked();
        }
    }

    private void applyEffectiveSurfaceLocked() {
        Surface target = null;
        if (externalSurface != null && externalSurface.isValid()) target = externalSurface;
        else if (playerViewSurface != null && playerViewSurface.isValid()) target = playerViewSurface;
        if (target == attachedSurface) return;
        setSurfaceInternal(target);
    }

    private void setSurfaceInternal(@Nullable Surface surface) {
        try {
            if (surface != null && surface.isValid()) {
                // replaceSurface 是 JNI 同步等待 wid 属性写入完成后才返回（attachSurface 是异步 wid），
                // 必须先确保 wid 绑定再设置 vo，否则 vo 在无窗口时初始化 fatal 导致黑屏有声
                MPVLib.INSTANCE.replaceSurface(surface);
                attachedSurface = surface;
                propIfChanged("force-window", "yes");
                applyVoIfNeededLocked(false);
            } else if (attachedSurface != null) {
                propIfChanged("vo", "null");
                propIfChanged("force-window", "no");
                MPVLib.INSTANCE.detachSurface();
                attachedSurface = null;
            }
        } catch (Throwable t) {
            Log.w(TAG, "setSurface 异常: " + t);
        }
    }

    private void applyVoIfNeededLocked(boolean forceApplyIfSame) {
        if (attachedSurface == null || !attachedSurface.isValid()) return;
        String targetVo = voFailureFallback ? "gpu" : desiredVo;
        try {
            String currentVo = MPVLib.INSTANCE.getPropertyString("vo");
            if (!targetVo.equals(currentVo) || forceApplyIfSame) {
                MPVLib.INSTANCE.setPropertyString("vo", targetVo);
            }
        } catch (Throwable t) {
            Log.w(TAG, "applyVo 异常: " + t);
        }
    }

    /** 相同值跳过写入，避免触发 mpv UPDATE_VO / UPDATE_CODEC 重配风暴。 */
    static void propIfChanged(String name, String value) {
        try {
            String cur = MPVLib.INSTANCE.getPropertyString(name);
            if (cur == null || !value.equals(cur)) {
                MPVLib.INSTANCE.setPropertyString(name, value);
            }
        } catch (Throwable t) {
            prop(name, value);
        }
    }

    /** 捕获渲染器初始化 fatal 错误（VO 失败后 mpv 会静默只播声音），自动回退 OpenGL 并通知播放器恢复视频。 */
    private final MPVLib.LogObserver logObserver = new MPVLib.LogObserver() {
        @Override
        public void logMessage(String prefix, int level, String text) {
            if (level <= 30) {
                Log.w("MpvNative", "[" + prefix + "] " + text);
            }
            boolean voFatal = (level <= 20) && text != null && (
                    text.contains("Error opening/initializing") ||
                    (prefix != null && prefix.startsWith("vo/") && text.contains("Failed initializing")));
            if (voFatal) {
                mainHandler.post(() -> recoverVideoOutput());
            }
        }
    };

    private void recoverVideoOutput() {
        MpvPlayer target;
        synchronized (lock) {
            if (!initialized) return;
            long now = System.currentTimeMillis();
            if (now - lastVoRecoverAt < 4000L) return;
            lastVoRecoverAt = now;
            Log.w(TAG, "检测到 VO 渲染器初始化失败，自动回退 OpenGL (gpu) 恢复画面");
            voFailureFallback = true;
            desiredVo = "gpu";
            MPVLib.INSTANCE.setPropertyString("gpu-context", "android");
            MPVLib.INSTANCE.setPropertyString("gpu-api", "opengl");
            if (attachedSurface != null && attachedSurface.isValid()) {
                MPVLib.INSTANCE.setPropertyString("vo", "gpu");
            }
            target = activePlayer;
        }
        // 同步把持久化的 Vulkan/gpu-next 偏好复位，保证设置页与直播菜单标签跟真实渲染器一致
        try {
            Runnable cb = voFallbackListener;
            if (cb != null) cb.run();
        } catch (Throwable ignored) {
        }
        if (target != null) {
            target.recoverVideoAfterVoFailure();
        }
    }

    private void observeProperties() {
        try {
            observe(MPVLib.MpvFormat.MPV_FORMAT_DOUBLE, "time-pos");
            observe(MPVLib.MpvFormat.MPV_FORMAT_DOUBLE, "duration");
            observe(MPVLib.MpvFormat.MPV_FORMAT_FLAG, "pause");
            observe(MPVLib.MpvFormat.MPV_FORMAT_FLAG, "paused-for-cache");
            observe(MPVLib.MpvFormat.MPV_FORMAT_FLAG, "eof-reached");
            observe(MPVLib.MpvFormat.MPV_FORMAT_NONE, "track-list");
            observe(MPVLib.MpvFormat.MPV_FORMAT_INT64, "width");
            observe(MPVLib.MpvFormat.MPV_FORMAT_INT64, "height");
            observe(MPVLib.MpvFormat.MPV_FORMAT_STRING, "aid");
            observe(MPVLib.MpvFormat.MPV_FORMAT_STRING, "sid");
            observe(MPVLib.MpvFormat.MPV_FORMAT_STRING, "secondary-sid");
            observe(MPVLib.MpvFormat.MPV_FORMAT_DOUBLE, "volume");
            observe(MPVLib.MpvFormat.MPV_FORMAT_DOUBLE, "speed");
            observe(MPVLib.MpvFormat.MPV_FORMAT_STRING, "media-title");
        } catch (Throwable t) {
            Log.w(TAG, "observeProperties 部分失败: " + t);
        }
    }

    private static void observe(int format, String property) {
        MPVLib.INSTANCE.observeProperty(property, format);
    }

    static void opt(String name, String value) {
        try {
            MPVLib.INSTANCE.setOptionString(name, value);
        } catch (Throwable t) {
            Log.w(TAG, "setOption " + name + " 失败: " + t);
        }
    }

    static void prop(String name, String value) {
        try {
            MPVLib.INSTANCE.setPropertyString(name, value);
        } catch (Throwable t) {
            Log.w(TAG, "setProperty " + name + " 失败: " + t);
        }
    }

    // ---- MPVLib.EventObserver：运行在 native event_thread，只读 volatile activePlayer 投递给主线程 ----

    @Override
    public void eventProperty(String property) {
        MpvPlayer p = activePlayer;
        if (p != null) p.onMpvPropertyEvent(property);
    }

    @Override
    public void eventProperty(String property, long value) {
        MpvPlayer p = activePlayer;
        if (p != null) p.onMpvPropertyEvent(property, value);
    }

    @Override
    public void eventProperty(String property, boolean value) {
        MpvPlayer p = activePlayer;
        if (p != null) p.onMpvPropertyEvent(property, value);
    }

    @Override
    public void eventProperty(String property, String value) {
        MpvPlayer p = activePlayer;
        if (p != null) p.onMpvPropertyEvent(property, value);
    }

    @Override
    public void eventProperty(String property, double value) {
        MpvPlayer p = activePlayer;
        if (p != null) p.onMpvPropertyEvent(property, value);
    }

    @Override
    public void event(int eventId) {
        MpvPlayer p = activePlayer;
        if (p != null) p.onMpvEvent(eventId);
    }

    @Override
    public void eventCommandReply(long requestId, int error) {
        eventCommandReply(requestId, error, 0L);
    }

    @Override
    public void eventCommandReply(long requestId, int error, long result) {
        MpvPlayer p = activePlayer;
        if (p != null) p.onMpvCommandReply(requestId, error, result);
    }

    @Override
    public void eventEndFile(int reason, int error, @Nullable String errorString) {
        MpvPlayer p = activePlayer;
        if (p != null) p.onMpvEndFile(reason, error, errorString);
    }
}
