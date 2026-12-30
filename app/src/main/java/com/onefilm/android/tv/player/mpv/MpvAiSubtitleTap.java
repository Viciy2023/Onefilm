package com.onefilm.android.tv.player.mpv;

import androidx.media3.mpvplayer.MpvPlayer;

import com.onefilm.android.tv.aisubtitle.AiSubtitleEngine;
import com.onefilm.android.tv.player.exo.AiAudioClock;
import com.onefilm.android.tv.player.exo.AiAudioTrackBufferSizeProvider;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 内置 MPV 模式下的 AI 实时字幕 PCM 抽头桥。
 *
 * <p>直接读取 libmpv 音频 PCM 旁路（与画面音频同源同实例），转换后喂给 {@link AiSubtitleEngine}。
 *
 * <p>对齐与 seek 适配口径（参考 Exo 的 AudioSink.flush → onFlush → onConfigure 模型）：
 * <ul>
 *   <li>Exo seek 时 AudioTrack 硬件缓冲被同步清空且播放头归零，PCM 基准在 flush 后第一块新 PCM 到达时建立；
 *       MPV 同样在 seek/时间轴跳变时用 {@code flushSync} 同步清空引擎队列、recognizer 状态与样本计数。</li>
 *   <li>清理期间（syncing=true）到达的过渡期旧 PCM 全部丢弃但不阻塞 pcmLoop 读取，避免 C++ 队列溢出丢帧；
 *       连续多次 reset 触发合并为单线程串行任务，杜绝 4ms 内交错重锚。</li>
 *   <li>新鲜度双向过滤：既丢弃「帧尾早于当前播放头」（前拖残留/积压旧帧），也丢弃「帧头远超当前播放头 8 秒」
 *       （后拖残留旧帧），保证 seek 后进入引擎的第一块 PCM 一定属于新位置。</li>
 * </ul>
 */
public final class MpvAiSubtitleTap {

    private final MpvPlayer player;
    private final boolean active;
    private boolean pipelineNotified;
    private volatile boolean syncing;
    private volatile long lastResetDoneAtMs;
    private volatile long lastMeasuredLeadMs = -1L;
    private final AtomicBoolean resetScheduled = new AtomicBoolean(false);
    private final ExecutorService resetExecutor;
    private long droppedStaleMs;
    private long lastStaleLogAtMs;
    private final AiAudioClock.ExternalClock clock;

    public MpvAiSubtitleTap(MpvPlayer player) {
        this.player = player;
        this.clock = () -> player.getAudioTimelinePositionMs();
        this.resetExecutor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "MpvAiSubtitleReset");
            t.setDaemon(true);
            return t;
        });
        boolean supported = player.isPcmTapSupported();
        this.active = supported;
        if (supported) {
            AiAudioClock.setExternalClock(clock);
            AiSubtitleEngine engine = AiSubtitleEngine.get();
            // MPV 的 audio-buffer 已扩至 6s 软队列，PCM 抽头领先 time-pos；用实测预读量做平滑排程
            engine.setLiveMode(true);
            engine.setConfiguredLookaheadMs(6000L);
            engine.setLookaheadProvider(() -> lastMeasuredLeadMs);
            player.setPcmTapListener(new MpvPlayer.PcmTapListener() {
                @Override
                public void onPcm(byte[] data, int length, int sampleRate, int channelCount, long startUs, long endUs) {
                    feed(data, length, sampleRate, channelCount, startUs, endUs);
                }

                @Override
                public void onPcmReset() {
                    scheduleReset();
                }
            });
        }
    }

    private void feed(byte[] data, int length, int sampleRate, int channelCount, long startUs, long endUs) {
        if (length <= 0 || sampleRate <= 0 || channelCount <= 0) return;
        // seek/reset 清理进行中：直接丢弃过渡期旧 PCM，不阻塞 pcmLoop 读取
        if (syncing) return;

        AiSubtitleEngine engine = AiSubtitleEngine.get();
        if (!AiAudioClock.ownsExternalClock(clock)) {
            AiAudioClock.setExternalClock(clock);
        }
        // 1. 用户开关关闭：宿主已 shutdown 引擎，只清基准标记不启动引擎
        if (!engine.isUserEnabled()) {
            synchronized (this) {
                pipelineNotified = false;
            }
            return;
        }
        // 2. 开关刚打开但引擎未准备：仅触发懒启动 prepare（不塞 PCM）
        if (!engine.isAvailable()) {
            synchronized (this) {
                pipelineNotified = false;
            }
            engine.prepare(player.getAppContext());
            return;
        }
        // 3. 识别器模型还在初始化：一块 PCM 都不进队列，避免初始化期积压数秒旧音频
        if (!engine.isRecognizerReady()) {
            synchronized (this) {
                pipelineNotified = false;
            }
            return;
        }
        long timePosMs = player.getAudioTimelinePositionMs();
        // 按「这块 PCM 媒体结束时间 − 当前喇叭播放位置」直接计算真实预读量（与累计样本字节数无关）
        long rawLeadMs = endUs / 1000L - timePosMs;
        if (timePosMs > 0L && rawLeadMs >= 0L && rawLeadMs <= 6500L) {
            lastMeasuredLeadMs = rawLeadMs;
        }
        // 刚完成 reset 后的极短稳定窗口（100ms）内旧流帧直接丢弃
        if (timePosMs > 0L && System.currentTimeMillis() - lastResetDoneAtMs < 100L) return;

        // 4. 双向新鲜度过滤：丢弃已播过的尾帧 或 比当前播放位置超前 8s 以上的后拖残留帧
        long startMs = startUs / 1000L;
        long endMs = endUs > startUs ? endUs / 1000L : 0L;
        if (endMs > 0L && timePosMs > 0L &&
                (endMs < timePosMs - 60L || startMs - timePosMs > 8000L)) {
            synchronized (this) {
                droppedStaleMs += (length / (channelCount * 2L)) * 1000L / sampleRate;
                long now = System.currentTimeMillis();
                if (now - lastStaleLogAtMs > 3000L) {
                    lastStaleLogAtMs = now;
                    android.util.Log.i("AiSubtitle", "mpv tap drop stale pcm totalMs=" + droppedStaleMs
                            + " frameEndMs=" + endMs + " timePosMs=" + timePosMs);
                }
            }
            return;
        }

        synchronized (this) {
            if (!pipelineNotified) {
                pipelineNotified = true;
                engine.onAudioPipelineConfigured();
                android.util.Log.i("AiSubtitle", "mpv tap aligned base at timePosMs=" + timePosMs
                        + " frameStartMs=" + startMs + " frameEndMs=" + endMs);
            }
        }
        engine.feedPcm(data, length, sampleRate, channelCount, false);
    }

    /** 串行合并多次 reset 信号，并在后台线程同步等待引擎清理完成后才放行新 PCM。 */
    private void scheduleReset() {
        if (!active) return;
        if (!resetScheduled.compareAndSet(false, true)) return;
        try {
            resetExecutor.execute(() -> {
                try {
                    syncing = true;
                    AiSubtitleEngine engine = AiSubtitleEngine.get();
                    if (engine.isAvailable() && engine.isUserEnabled()) {
                        engine.flushSync(600L);
                    } else {
                        engine.flush();
                    }
                    synchronized (MpvAiSubtitleTap.this) {
                        pipelineNotified = false;
                        droppedStaleMs = 0;
                    }
                    lastResetDoneAtMs = System.currentTimeMillis();
                } catch (Throwable t) {
                    android.util.Log.w("AiSubtitle", "mpv tap reset error: " + t);
                } finally {
                    syncing = false;
                    resetScheduled.set(false);
                }
            });
        } catch (Throwable t) {
            resetScheduled.set(false);
            android.util.Log.w("AiSubtitle", "mpv tap scheduleReset rejected: " + t);
        }
    }

    public void close() {
        if (!active) return;
        syncing = true;
        player.setPcmTapListener(null);
        AiAudioClock.clearExternalClock(clock);
        resetExecutor.shutdownNow();
        // 交还 Exo 的固定 6s 预读排程口径，保证切回 Exo 引擎后行为与原生一致
        AiSubtitleEngine engine = AiSubtitleEngine.get();
        engine.setLookaheadProvider(null);
        engine.setLiveMode(false);
        engine.setConfiguredLookaheadMs(AiAudioTrackBufferSizeProvider.LOOKAHEAD_MS);
    }
}
