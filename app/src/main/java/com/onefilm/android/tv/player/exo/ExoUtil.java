package com.onefilm.android.tv.player.exo;

import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.audio.AudioProcessor;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.DefaultRenderersFactory;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.LoadControl;
import androidx.media3.exoplayer.Renderer;
import androidx.media3.exoplayer.RenderersFactory;
import androidx.media3.exoplayer.analytics.PlayerId;
import androidx.media3.exoplayer.audio.AudioSink;
import androidx.media3.exoplayer.audio.DefaultAudioSink;
import androidx.media3.exoplayer.libass.LibassPlaybackSession;
import androidx.media3.exoplayer.source.preload.DefaultPreloadManager;
import androidx.media3.exoplayer.text.TextOutput;
import androidx.media3.exoplayer.text.TextRenderer;
import androidx.media3.exoplayer.trackselection.DecodeTrackSelector;
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector;
import androidx.media3.exoplayer.util.EventLogger;
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer;

import com.onefilm.android.tv.App;
import com.onefilm.android.tv.BuildConfig;
import com.onefilm.android.tv.player.engine.PlayerEngine;
import com.onefilm.android.tv.player.track.LangUtil;
import com.onefilm.android.tv.setting.DecodeSetting;
import com.onefilm.android.tv.setting.PlayerSetting;
import com.onefilm.android.tv.setting.SpeedSetting;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

public final class ExoUtil {

    public static ExoPlayer buildPlayer(Player.Listener listener, DefaultPreloadManager.Builder preloadManagerBuilder) {
        MediaCodecVideoRenderer.setDolbyVisionOutputPolicy(DecodeSetting.getDolbyVisionOutputPolicy());
        ExoPlayer.Builder playerBuilder = new ExoPlayer.Builder(App.get()).setSkipSilenceEnabled(SpeedSetting.isSkipSilence());
        ExoPlayer player = preloadManagerBuilder.buildExoPlayer(playerBuilder);
        if (BuildConfig.DEBUG) player.addAnalyticsListener(new EventLogger());
        player.setAudioAttributes(AudioAttributes.DEFAULT, true);
        player.setHandleAudioBecomingNoisy(true);
        player.setPlayWhenReady(true);
        player.addListener(listener);
        return player;
    }

    @Nullable
    public static String getMimeType(int errorCode) {
        return switch (errorCode) {
            case PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED, PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED, PlaybackException.ERROR_CODE_IO_UNSPECIFIED -> MimeTypes.APPLICATION_M3U8;
            case PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED, PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED -> "application/octet-stream";
            default -> null;
        };
    }

    static LoadControl buildLoadControl(int maxPreloadBufferBytes) {
        int buffer = PlayerSetting.getBuffer();
        return new DefaultLoadControl.Builder().setBufferDurationsMs(DefaultLoadControl.DEFAULT_MIN_BUFFER_MS * buffer, DefaultLoadControl.DEFAULT_MAX_BUFFER_MS * buffer, DefaultLoadControl.DEFAULT_BUFFER_FOR_PLAYBACK_MS, DefaultLoadControl.DEFAULT_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS).build();
    }

    public static Map<String, String> extractHeaders(MediaItem item) {
        Bundle extras = item.requestMetadata.extras;
        if (extras == null) return new HashMap<>();
        return extras.keySet().stream().filter(key -> extras.getString(key) != null).collect(Collectors.toMap(key -> key, extras::getString));
    }

    static DecodeTrackSelector buildTrackSelector(int decode) {
        DecodeTrackSelector trackSelector = new DecodeTrackSelector(App.get());
        DefaultTrackSelector.Parameters.Builder builder = trackSelector.buildUponParameters();
        if (DecodeSetting.isPreferAAC()) builder.setPreferredAudioMimeType(MimeTypes.AUDIO_AAC);
        builder.setPreferredTextLanguages(LangUtil.getPreferredTextLanguages());
        builder.setTunnelingEnabled(DecodeSetting.isTunnelingEnabled());
        builder.setForceHighestSupportedBitrate(true);
        trackSelector.setParameters(builder.build());
        setDecodePreferences(trackSelector, decode);
        return trackSelector;
    }

    static void setDecodePreferences(DecodeTrackSelector trackSelector, int decode) {
        int audioDecode = isAudioSoftwareDecode(decode) ? PlayerEngine.SOFT : PlayerEngine.HARD;
        int videoDecode = isVideoSoftwareDecode(decode) ? PlayerEngine.SOFT : PlayerEngine.HARD;
        trackSelector.setRendererDecodePreferences(audioDecode, videoDecode);    }

    private static boolean isAudioSoftwareDecode(int decode) {
        // 菜单切到 SOFT 或设置开启「音频偏软解」任一满足即优先软解音频渲染器
        return com.onefilm.android.tv.compose.feature.player.PlaybackLogicRules.effectiveAudioSoft(
            decode == PlayerEngine.SOFT, DecodeSetting.isAudioPrefer());
    }

    private static boolean isVideoSoftwareDecode(int decode) {
        // 菜单切到 SOFT 或设置开启「视频偏软解」任一满足即优先软解视频渲染器
        return com.onefilm.android.tv.compose.feature.player.PlaybackLogicRules.effectiveVideoSoft(
            decode == PlayerEngine.SOFT, DecodeSetting.isVideoPrefer());
    }

    static RenderersFactory buildRenderersFactory() {
        return new ExoRenderersFactory(null, null, null, false, false, false);
    }

    static RenderersFactory buildRenderersFactory(int decode) {
        return new ExoRenderersFactory(null, null, null, false, isAudioSoftwareDecode(decode), isVideoSoftwareDecode(decode));
    }

    static RenderersFactory buildRenderersFactory(AudioProcessor audioProcessor, TextOutput secondaryTextOutput, LibassPlaybackSession libassPlaybackSession) {
        return buildRenderersFactory(com.onefilm.android.tv.player.engine.PlayerEngine.HARD, audioProcessor, secondaryTextOutput, libassPlaybackSession);
    }

    static RenderersFactory buildRenderersFactory(int decode, AudioProcessor audioProcessor, TextOutput secondaryTextOutput, LibassPlaybackSession libassPlaybackSession) {
        return new ExoRenderersFactory(audioProcessor, secondaryTextOutput, libassPlaybackSession, true, isAudioSoftwareDecode(decode), isVideoSoftwareDecode(decode));
    }

    private static AudioSink buildAudioSink(Context context, boolean enableFloatOutput, boolean enableAudioOutputPlaybackParams, @Nullable AudioProcessor audioProcessor) {
        DefaultAudioSink.Builder builder = new DefaultAudioSink.Builder(context).setEnableFloatOutput(enableFloatOutput).setEnableAudioTrackPlaybackParams(enableAudioOutputPlaybackParams);
        // Exo 音频直通：开启时启用设备支持的 SPDIF/环绕直通 AudioCapabilities；关闭时不配直通能力走普通 PCM 解码
        if (DecodeSetting.isAudioPassThrough()) {
            try {
                builder.setAudioCapabilities(androidx.media3.exoplayer.audio.AudioCapabilities.getCapabilities(context));
            } catch (Throwable ignored) {
            }
        } else {
            builder.setAudioCapabilities(androidx.media3.exoplayer.audio.AudioCapabilities.DEFAULT_AUDIO_CAPABILITIES);
        }
        // AI 字幕：模型就绪时（1）放大 AudioTrack 缓冲给识别器 6s 预读预算，
        // （2）挂 PCM 抽头。抽头常驻，开关切换由引擎内部响应，无需重建 AudioSink 或重播。
        // LITE 侧由 appcore-lite 的功能桩提供 AiSubtitleEngine，modelReady 恒为 false。
        boolean aiReady = false;
        try {
            aiReady = com.onefilm.android.tv.aisubtitle.AiSubtitleEngine.modelReady(context);
        } catch (Throwable ignored) {
        }
        if (aiReady) {
            builder.setAudioTrackBufferSizeProvider(new AiAudioTrackBufferSizeProvider());
        }
        java.util.List<AudioProcessor> processors = new java.util.ArrayList<>();
        if (audioProcessor != null) processors.add(audioProcessor);
        processors.add(new com.onefilm.android.tv.player.effect.audio.AudioDelayProcessor());
        if (aiReady) {
            processors.add(new com.onefilm.android.tv.aisubtitle.AiPcmTapProcessor());
        }
        builder.setAudioProcessors(processors.toArray(new AudioProcessor[0]));
        return builder.build();
    }

    private static final class ExoRenderersFactory extends DefaultRenderersFactory {

        @Nullable private final AudioProcessor audioProcessor;
        @Nullable private final TextOutput secondaryTextOutput;
        @Nullable private final LibassPlaybackSession libassPlaybackSession;

        private final boolean attachAudioClock;
        private final boolean audioSoft;
        private final boolean videoSoft;

        private ExoRenderersFactory(@Nullable AudioProcessor audioProcessor, @Nullable TextOutput secondaryTextOutput, @Nullable LibassPlaybackSession libassPlaybackSession, boolean attachAudioClock, boolean audioSoft, boolean videoSoft) {
            super(App.get());
            this.attachAudioClock = attachAudioClock;
            this.audioSoft = audioSoft;
            this.videoSoft = videoSoft;
            this.audioProcessor = audioProcessor;
            this.secondaryTextOutput = secondaryTextOutput;
            this.libassPlaybackSession = libassPlaybackSession;
            setEnableDecoderFallback(true);
            setExtensionRendererMode(EXTENSION_RENDERER_MODE_ON);
        }

        @Override
        protected void buildAudioRenderers(@NonNull Context context, int extensionRendererMode, @NonNull androidx.media3.exoplayer.mediacodec.MediaCodecSelector mediaCodecSelector, boolean enableDecoderFallback, @NonNull androidx.media3.exoplayer.audio.AudioSink audioSink, @NonNull Handler eventHandler, @NonNull androidx.media3.exoplayer.audio.AudioRendererEventListener eventListener, @NonNull java.util.ArrayList<androidx.media3.exoplayer.Renderer> out) {
            super.buildAudioRenderers(context, extensionRendererMode, mediaCodecSelector, enableDecoderFallback, audioSink, eventHandler, eventListener, out);
            reorderBySoftPreference(out, audioSoft);
        }

        @Override
        protected void buildVideoRenderers(@NonNull Context context, int extensionRendererMode, @NonNull androidx.media3.exoplayer.mediacodec.MediaCodecSelector mediaCodecSelector, boolean enableDecoderFallback, @NonNull Handler eventHandler, @NonNull androidx.media3.exoplayer.video.VideoRendererEventListener eventListener, long allowedVideoJoiningTimeMs, @NonNull java.util.ArrayList<androidx.media3.exoplayer.Renderer> out) {
            super.buildVideoRenderers(context, extensionRendererMode, mediaCodecSelector, enableDecoderFallback, eventHandler, eventListener, allowedVideoJoiningTimeMs, out);
            reorderBySoftPreference(out, videoSoft);
        }

        private static void reorderBySoftPreference(java.util.ArrayList<androidx.media3.exoplayer.Renderer> out, boolean preferSoft) {
            java.util.List<androidx.media3.exoplayer.Renderer> snapshot = new java.util.ArrayList<>(out);
            boolean[] softFlags = new boolean[snapshot.size()];
            for (int i = 0; i < snapshot.size(); i++) {
                softFlags[i] = !(snapshot.get(i) instanceof androidx.media3.exoplayer.mediacodec.MediaCodecRenderer);
            }
            out.clear();
            out.addAll(DecodeTrackSelector.orderBySoftPreference(snapshot, softFlags, preferSoft));
        }

        @Override
        protected AudioSink buildAudioSink(@NonNull Context context, boolean enableFloatOutput, boolean enableAudioOutputPlaybackParams) {
            AudioSink sink = ExoUtil.buildAudioSink(context, enableFloatOutput, enableAudioOutputPlaybackParams, audioProcessor);
            if (attachAudioClock) AiAudioClock.attach(sink);
            return sink;
        }

        @Override
        protected void buildMiscellaneousRenderers(@NonNull Context context, @NonNull Handler eventHandler, int extensionRendererMode, @NonNull ArrayList<Renderer> out) {
            super.buildMiscellaneousRenderers(context, eventHandler, extensionRendererMode, out);
            if (libassPlaybackSession != null && libassPlaybackSession.isAvailable()) out.add(libassPlaybackSession.createClockRenderer());
        }

        @Override
        protected void buildTextRenderers(@NonNull Context context, @NonNull TextOutput output, @NonNull Looper outputLooper, int extensionRendererMode, @NonNull ArrayList<Renderer> out) {
            super.buildTextRenderers(context, output, outputLooper, extensionRendererMode, out);
            if (secondaryTextOutput != null) out.add(new TextRenderer(secondaryTextOutput, outputLooper));
        }
    }
}
