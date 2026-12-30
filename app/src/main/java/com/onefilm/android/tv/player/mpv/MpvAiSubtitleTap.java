package com.onefilm.android.tv.player.mpv;

import androidx.media3.mpvplayer.MpvPlayer;

import com.onefilm.android.tv.aisubtitle.AiSubtitleEngine;
import com.onefilm.android.tv.player.exo.AiAudioClock;

/**
 * 内置 MPV 模式下的 AI 实时字幕 PCM 抽头桥。
 *
 * <p>直接读取 libmpv 音频 PCM 旁路（与画面音频同源同实例），转换后喂给 {@link AiSubtitleEngine}；
 * 位置源使用 MPV 音频帧 PTS（与输出音频同步），关闭或释放时自动交还 Exo 的 AudioTrack 时钟。
 */
public final class MpvAiSubtitleTap {

    private final MpvPlayer player;
    private final boolean active;
    private long originPtsUs = Long.MIN_VALUE;
    private long lastPlayedMs = -1L;
    private boolean pipelineNotified;
    private final AiAudioClock.ExternalClock clock = () -> lastPlayedMs;

    public MpvAiSubtitleTap(MpvPlayer player) {
        this.player = player;
        boolean supported = player.isPcmTapSupported();
        this.active = supported;
        if (supported) {
            AiAudioClock.setExternalClock(clock);
            player.setPcmTapListener(new MpvPlayer.PcmTapListener() {
                @Override
                public void onPcm(byte[] data, int length, int sampleRate, int channelCount, long startUs, long endUs) {
                    feed(data, length, sampleRate, channelCount, startUs);
                }

                @Override
                public void onPcmReset() {
                    resetAnchor();
                }
            });
        }
    }

    private void feed(byte[] data, int length, int sampleRate, int channelCount, long startUs) {
        if (length <= 0 || sampleRate <= 0 || channelCount <= 0) return;
        synchronized (this) {
            if (originPtsUs == Long.MIN_VALUE) {
                originPtsUs = startUs;
                lastPlayedMs = 0L;
            } else {
                long relMs = (startUs - originPtsUs) / 1000L;
                if (relMs >= 0L) lastPlayedMs = relMs;
            }
            if (!pipelineNotified) {
                pipelineNotified = true;
                AiSubtitleEngine.get().onAudioPipelineConfigured();
            }
        }
        AiSubtitleEngine.get().feedPcm(data, length, sampleRate, channelCount, false);
    }

    private synchronized void resetAnchor() {
        originPtsUs = Long.MIN_VALUE;
        pipelineNotified = false;
        AiSubtitleEngine.get().flush();
        AiSubtitleEngine.get().onAudioPipelineConfigured();
    }

    public void close() {
        if (!active) return;
        player.setPcmTapListener(null);
        AiAudioClock.clearExternalClock(clock);
    }
}
