package androidx.media3.mpvplayer;

import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.TextUtils;
import android.widget.Toast;
import android.util.Log;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.TextureView;

import androidx.annotation.Nullable;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.PlaybackParameters;
import androidx.media3.common.Player;
import androidx.media3.common.SimpleBasePlayer;
import androidx.media3.common.TrackGroup;
import androidx.media3.common.TrackSelectionOverride;
import androidx.media3.common.TrackSelectionParameters;
import androidx.media3.common.Tracks;
import androidx.media3.common.VideoSize;
import androidx.media3.mpvplayer.audio.MpvAudioFilter;
import androidx.media3.mpvplayer.video.MpvVideoEqualizer;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;

import is.xyz.mpv.MPVLib;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * OneFilm: 进程内直连内置 libmpv 的 Media3 {@link SimpleBasePlayer}。
 *
 * <p>替代原先通过 AIDL 绑定外部 MPV 插件的代理实现。所有底层 JNI 属性/命令均走 {@link MPVLib}，
 * mpv 原生事件经 {@link MpvCore} 统一收集后切回主线程驱动本类状态与监听器回调。
 */
public class MpvPlayer extends SimpleBasePlayer {

    private static final String TAG = "OneFilmMpvPlayer";

    public static final int VIDEO_EFFECTS_SUPPORTED = 0;
    public static final int VIDEO_EFFECTS_UNSUPPORTED = 1;
    public static final int VIDEO_EFFECTS_UNSUPPORTED_DIRECT_DOLBY_VISION_OUTPUT = 2;

    public static final int AUDIO_EFFECTS_SUPPORTED = 0;
    public static final int AUDIO_EFFECTS_UNSUPPORTED = 1;
    public static final int AUDIO_EFFECTS_UNSUPPORTED_PASSTHROUGH = 2;

    private static final long PROGRESS_TICK_MS = 400L;
    private static final int PCM_BUFFER_BYTES = 64 * 1024;
    private static final int PCM_FRAME_INFO_LEN = 8;

    public interface AudioOutputListener {
        void onAudioOutput();
    }

    /** MPV 解码音频 PCM 抽头回调（均为交错 16bit PCM，可转为 float 交给 AI 字幕引擎）。 */
    public interface PcmTapListener {
        void onPcm(byte[] data, int length, int sampleRate, int channelCount, long startUs, long endUs);

        default void onPcmReset() {
        }
    }

    private static final class MpvTrack {
        int id;
        String lang;
        String title;
        String codec;
        int channels;
        boolean defaultFlag;
        boolean forcedFlag;
    }

    private final Context appContext;
    private final Handler handler;
    private final MpvPlayerConfig config;
    private final MpvCore core = MpvCore.instance();

    private int decode;
    private boolean initFailed;
    private boolean released;
    private boolean prepared;
    private boolean fileLoaded;
    private int playbackState = Player.STATE_IDLE;
    private boolean playWhenReady;
    private volatile long positionMs;
    private volatile long positionAnchorElapsed;
    private long durationMs;
    private long pendingStartPositionMs = C.TIME_UNSET;
    private boolean hasPendingSeek;
    private boolean notifyFirstFrame;
    private boolean liveStream;
    private int resizeMode = 0;
    private boolean audioPassthrough;
    private PlaybackException playerError;
    private int repeatMode = Player.REPEAT_MODE_OFF;
    private PlaybackParameters playbackParameters = PlaybackParameters.DEFAULT;
    private TrackSelectionParameters trackSelectionParameters = TrackSelectionParameters.DEFAULT;
    private float volume = 1.0f;
    private VideoSize videoSize = VideoSize.UNKNOWN;
    private int videoWidth;
    private int videoHeight;
    private int loadCount;
    private int audioChannelCount = 2;
    private long audioOffsetMs;
    private long textOffsetMs;

    private final List<MediaItem> playlist = new ArrayList<>();
    private int currentIndex;

    private final List<MpvTrack> audioTracks = new ArrayList<>();
    private final List<MpvTrack> subTracks = new ArrayList<>();
    private final List<MpvTrack> videoTracks = new ArrayList<>();
    private int selectedAudioId = -1;
    private int selectedSubId = -1;
    private int selectedVideoId = -1;
    private int secondarySubId = -1;

    @Nullable
    private TrackSelectionOverride primaryOverride;
    @Nullable
    private TrackSelectionOverride secondaryOverride;
    private boolean secondarySubSuppressed;
    private boolean secondaryAutoEnabled;

    @Nullable
    private MpvAudioFilter currentAudioFilter = MpvAudioFilter.EMPTY;
    @Nullable
    private MpvSubtitleOptions currentSubtitleOptions;
    @Nullable
    private AudioOutputListener audioOutputListener;

    private final Object pcmLock = new Object();
    @Nullable
    private PcmTapListener pcmListener;
    @Nullable
    private Thread pcmThread;
    private boolean pcmRunning;

    private final Runnable progressTicker = new Runnable() {
        @Override
        public void run() {
            if (released) return;
            if (playbackState == Player.STATE_READY && isPlayingInternal()) {
                invalidateState();
            }
            if (!released && playbackState == Player.STATE_READY && playWhenReady) {
                handler.postDelayed(this, PROGRESS_TICK_MS);
            }
        }
    };

    private final Runnable trackRefreshRunnable = new Runnable() {
        @Override
        public void run() {
            if (released) return;
            refreshTracksFromMpv();
            invalidateState();
        }
    };

    private MpvPlayer(Context context, Looper looper, int decode, @Nullable MpvPlayerConfig config) {
        super(looper);
        this.appContext = context.getApplicationContext();
        this.handler = new Handler(looper);
        this.decode = decode;
        this.config = config;
        this.currentSubtitleOptions = config != null ? config.getSubtitleOptions() : null;
        this.audioPassthrough = config != null && config.getAndroidOptions() != null
                && config.getAndroidOptions().isAudioPassthroughEnabled();
        boolean ok = MpvCore.ensureInitialized(appContext, config, decode);
        this.initFailed = !ok;
        if (ok) {
            core.attachPlayer(this, decode, config);
            setPreferredAudioVideoOptions();
        } else {
            Log.e(TAG, "MPV 内核初始化失败，实例进入空转保护: " + MpvCore.getInitError());
        }
    }

    private void setPreferredAudioVideoOptions() {
        try {
            MPVLib.INSTANCE.setPropertyBoolean("save-position-on-quit", false);
        } catch (Throwable ignored) {
        }
        applyAudioDelay();
        applyTextDelay();
        applyRepeatMode();
    }

    public static boolean isAvailable() {
        return MpvCore.isLibraryLoadable();
    }

    // ---- State ----

    @Override
    protected State getState() {
        MediaItem item = playlist.isEmpty() ? MediaItem.EMPTY : playlist.get(Math.min(currentIndex, playlist.size() - 1));
        long durationUs = liveStream ? C.TIME_UNSET : (durationMs > 0 ? durationMs * 1000L : C.TIME_UNSET);
        SimpleBasePlayer.PeriodData period = new SimpleBasePlayer.PeriodData.Builder(item)
                .setDurationUs(durationUs)
                .build();
        SimpleBasePlayer.MediaItemData data = new SimpleBasePlayer.MediaItemData.Builder("mpv-current")
                .setMediaItem(item)
                .setDurationUs(durationUs)
                .setIsSeekable(!liveStream && durationMs > 0)
                .setIsDynamic(liveStream || (durationMs <= 0 && fileLoaded))
                .setLiveConfiguration(liveStream ? new MediaItem.LiveConfiguration.Builder().build() : null)
                .setTracks(buildTracks())
                .setPeriods(Collections.singletonList(period))
                .build();

        Player.Commands commands = new Player.Commands.Builder().addAll(
                Player.COMMAND_PLAY_PAUSE,
                Player.COMMAND_PREPARE,
                Player.COMMAND_STOP,
                Player.COMMAND_SEEK_TO_DEFAULT_POSITION,
                Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_MEDIA_ITEM,
                Player.COMMAND_SEEK_BACK,
                Player.COMMAND_SEEK_FORWARD,
                Player.COMMAND_SET_SPEED_AND_PITCH,
                Player.COMMAND_SET_SHUFFLE_MODE,
                Player.COMMAND_SET_REPEAT_MODE,
                Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
                Player.COMMAND_GET_TIMELINE,
                Player.COMMAND_GET_METADATA,
                Player.COMMAND_SET_MEDIA_ITEM,
                Player.COMMAND_CHANGE_MEDIA_ITEMS,
                Player.COMMAND_GET_AUDIO_ATTRIBUTES,
                Player.COMMAND_GET_VOLUME,
                Player.COMMAND_SET_VOLUME,
                Player.COMMAND_SET_AUDIO_ATTRIBUTES,
                Player.COMMAND_SET_VIDEO_SURFACE,
                Player.COMMAND_GET_TEXT,
                Player.COMMAND_SET_TRACK_SELECTION_PARAMETERS,
                Player.COMMAND_GET_TRACKS,
                Player.COMMAND_RELEASE
        ).build();

        return new State.Builder()
                .setAvailableCommands(commands)
                .setPlaybackState(playbackState)
                .setPlayWhenReady(playWhenReady, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
                .setPlayerError(playerError)
                .setRepeatMode(repeatMode)
                .setShuffleModeEnabled(false)
                .setPlaybackParameters(playbackParameters)
                .setTrackSelectionParameters(trackSelectionParameters)
                .setVolume(volume)
                .setVideoSize(videoSize)
                .setNewlyRenderedFirstFrame(takeFirstFrameFlag())
                .setPlaylist(Collections.singletonList(data))
                .setCurrentMediaItemIndex(0)
                .setContentPositionMs(this::getContentPositionInternal)
                .build();
    }

    private long getContentPositionInternal() {
        long base = positionMs;
        if (playbackState == Player.STATE_READY && isPlayingInternal()) {
            long delta = (long) ((SystemClock.elapsedRealtime() - positionAnchorElapsed) * playbackParameters.speed);
            if (delta > 0) base += delta;
            if (durationMs > 0) base = Math.min(base, durationMs);
        }
        return Math.max(0L, base);
    }

    /**
     * 供 AI 字幕外部时钟在任意线程读取：返回与 PCM 帧 startUs/endUs 同基准的 mpv {@code time-pos}
     * 当前播放位置（毫秒，带外推平滑；纯内存读取不访问 Media3 播放线程状态）。
     */
    public long getAudioTimelinePositionMs() {
        return getContentPositionInternal();
    }

    public Context getAppContext() {
        return appContext;
    }

    private boolean isPlayingInternal() {
        return playWhenReady && playbackState == Player.STATE_READY;
    }

    private boolean isActiveOwner() {
        return !released && !initFailed && core.isActivePlayer(this);
    }

    private synchronized boolean takeFirstFrameFlag() {
        boolean v = notifyFirstFrame;
        notifyFirstFrame = false;
        return v;
    }

    private void markReadyWithFirstFrame() {
        if (!fileLoaded || playbackState == Player.STATE_ENDED || playbackState == Player.STATE_IDLE) return;
        boolean firstTimeReady = playbackState != Player.STATE_READY;
        playbackState = Player.STATE_READY;
        if (firstTimeReady) notifyFirstFrame = true;
        positionAnchorElapsed = SystemClock.elapsedRealtime();
        handler.removeCallbacks(progressTicker);
        if (playWhenReady) handler.postDelayed(progressTicker, PROGRESS_TICK_MS);
        invalidateState();
    }

    // ---- Player command handlers ----

    @Override
    protected ListenableFuture<?> handleSetPlayWhenReady(boolean playWhenReady) {
        if (released) return Futures.immediateVoidFuture();
        this.playWhenReady = playWhenReady;
        if (isActiveOwner()) {
            if (playWhenReady && playbackState == Player.STATE_ENDED && fileLoaded) {
                positionMs = 0;
                MPVLib.INSTANCE.command(new String[]{"seek", "0", "absolute"});
                playbackState = Player.STATE_READY;
            }
            MPVLib.INSTANCE.setPropertyBoolean("pause", !playWhenReady);
        }
        if (playbackState == Player.STATE_READY) {
            positionAnchorElapsed = SystemClock.elapsedRealtime();
            handler.removeCallbacks(progressTicker);
            if (playWhenReady) handler.post(progressTicker);
        }
        invalidateState();
        return Futures.immediateVoidFuture();
    }

    @Override
    protected ListenableFuture<?> handlePrepare() {
        if (released || initFailed) return Futures.immediateVoidFuture();
        prepared = true;
        playerError = null;
        fileLoaded = false;
        durationMs = 0;
        playbackState = Player.STATE_BUFFERING;
        loadCurrentMediaItem();
        invalidateState();
        return Futures.immediateVoidFuture();
    }

    @Override
    protected ListenableFuture<?> handleSetMediaItems(List<MediaItem> mediaItems, int startIndex, long startPositionMs) {
        if (released) return Futures.immediateVoidFuture();
        playlist.clear();
        if (mediaItems != null) playlist.addAll(mediaItems);
        currentIndex = playlist.isEmpty() ? 0 : (startIndex >= 0 && startIndex < playlist.size() ? startIndex : 0);
        pendingStartPositionMs = startPositionMs != C.TIME_UNSET && startPositionMs > 0 ? startPositionMs : 0L;
        hasPendingSeek = false;
        positionMs = Math.max(0L, startPositionMs == C.TIME_UNSET ? 0L : startPositionMs);
        positionAnchorElapsed = SystemClock.elapsedRealtime();
        durationMs = 0;
        fileLoaded = false;
        // 只在这里更新状态，不在此处 loadfile——加载统一由随后紧接的 handlePrepare 执行一次，杜绝双 loadfile
        playbackState = Player.STATE_IDLE;
        invalidateState();
        return Futures.immediateVoidFuture();
    }

    @Override
    protected ListenableFuture<?> handleAddMediaItems(int index, List<MediaItem> mediaItems) {
        if (released || mediaItems == null || mediaItems.isEmpty()) return Futures.immediateVoidFuture();
        int insertAt = Math.max(0, Math.min(index, playlist.size()));
        if (playlist.isEmpty()) {
            playlist.addAll(mediaItems);
            currentIndex = 0;
        } else {
            playlist.addAll(insertAt, mediaItems);
            if (insertAt <= currentIndex) currentIndex += mediaItems.size();
        }
        invalidateState();
        return Futures.immediateVoidFuture();
    }

    @Override
    protected ListenableFuture<?> handleRemoveMediaItems(int fromIndex, int toIndex) {
        if (released) return Futures.immediateVoidFuture();
        int from = Math.max(0, Math.min(fromIndex, playlist.size()));
        int to = Math.max(from, Math.min(toIndex, playlist.size()));
        boolean affectsCurrent = from <= currentIndex && to > currentIndex;
        if (from < to) playlist.subList(from, to).clear();
        if (playlist.isEmpty()) {
            clearLocalPlaybackState();
            stopNativeIfOwner();
        } else {
            if (currentIndex >= playlist.size()) currentIndex = playlist.size() - 1;
            if (affectsCurrent) {
                pendingStartPositionMs = 0L;
                hasPendingSeek = false;
                if (prepared) {
                    fileLoaded = false;
                    playbackState = Player.STATE_BUFFERING;
                    if (isActiveOwner()) loadCurrentMediaItem();
                } else {
                    playbackState = Player.STATE_IDLE;
                }
            }
        }
        invalidateState();
        return Futures.immediateVoidFuture();
    }

    @Override
    protected ListenableFuture<?> handleReplaceMediaItems(int fromIndex, int toIndex, List<MediaItem> mediaItems) {
        if (released || mediaItems == null) return Futures.immediateVoidFuture();
        int from = Math.max(0, Math.min(fromIndex, playlist.size()));
        int to = Math.max(from, Math.min(toIndex, playlist.size()));
        if (from < to) playlist.subList(from, to).clear();
        playlist.addAll(from, mediaItems);
        if (playlist.isEmpty()) {
            clearLocalPlaybackState();
            stopNativeIfOwner();
        } else {
            if (currentIndex < from) {
                // 当前项仍在后方，位置偏移不变
            } else if (currentIndex < to || currentIndex >= playlist.size()) {
                currentIndex = Math.min(from, playlist.size() - 1);
                pendingStartPositionMs = 0L;
                hasPendingSeek = false;
                if (prepared && isActiveOwner()) {
                    fileLoaded = false;
                    playbackState = Player.STATE_BUFFERING;
                    loadCurrentMediaItem();
                }
            }
        }
        invalidateState();
        return Futures.immediateVoidFuture();
    }

    private void clearLocalPlaybackState() {
        playlist.clear();
        currentIndex = 0;
        fileLoaded = false;
        playbackState = Player.STATE_IDLE;
        playWhenReady = false;
        positionMs = 0;
        durationMs = 0;
        videoSize = VideoSize.UNKNOWN;
        videoWidth = 0;
        videoHeight = 0;
        playerError = null;
        pendingStartPositionMs = C.TIME_UNSET;
        hasPendingSeek = false;
    }

    private void stopNativeIfOwner() {
        handler.removeCallbacks(progressTicker);
        if (isActiveOwner()) {
            try {
                MPVLib.INSTANCE.setAudioPcmCapture(false);
                MPVLib.INSTANCE.command(new String[]{"stop"});
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    protected ListenableFuture<?> handleSeek(int mediaItemIndex, long posMs, int seekCommand) {
        if (!isActiveOwner()) return Futures.immediateVoidFuture();
        // 纯直播流不允许绝对位置 seek，防止误触发回放跳转把直播跳飞
        if (liveStream) return Futures.immediateVoidFuture();
        long target = posMs == C.TIME_UNSET ? 0L : Math.max(0L, posMs);
        positionMs = target;
        positionAnchorElapsed = SystemClock.elapsedRealtime();
        if (playbackState == Player.STATE_ENDED) playbackState = Player.STATE_READY;
        if (!fileLoaded) {
            // 文件头尚未加载完时排队到 FILE_LOADED 再执行（投屏续播/用户起播即拖进度不丢失）
            pendingStartPositionMs = target;
            hasPendingSeek = true;
        } else {
            MPVLib.INSTANCE.command(new String[]{"seek", String.format(Locale.ROOT, "%.3f", target / 1000.0), "absolute+exact"});
            if (isPcmRunning()) {
                MPVLib.INSTANCE.setAudioPcmCapture(true);
                notifyPcmReset();
            }
        }
        invalidateState();
        return Futures.immediateVoidFuture();
    }

    @Override
    protected ListenableFuture<?> handleSetVideoOutput(Object videoOutput) {
        if (released || initFailed) return Futures.immediateVoidFuture();
        Surface surface = null;
        if (videoOutput instanceof SurfaceView) {
            SurfaceHolder holder = ((SurfaceView) videoOutput).getHolder();
            if (holder != null) surface = holder.getSurface();
        } else if (videoOutput instanceof SurfaceHolder) {
            surface = ((SurfaceHolder) videoOutput).getSurface();
        } else if (videoOutput instanceof TextureView) {
            TextureView textureView = (TextureView) videoOutput;
            if (textureView.getSurfaceTexture() != null) surface = new Surface(textureView.getSurfaceTexture());
        } else if (videoOutput instanceof Surface) {
            surface = (Surface) videoOutput;
        }
        core.setPlayerViewSurface(this, surface);
        return Futures.immediateVoidFuture();
    }

    @Override
    protected ListenableFuture<?> handleClearVideoOutput(@Nullable Object videoOutput) {
        if (released || initFailed) return Futures.immediateVoidFuture();
        core.setPlayerViewSurface(this, null);
        return Futures.immediateVoidFuture();
    }

    @Override
    protected ListenableFuture<?> handleStop() {
        handler.removeCallbacks(progressTicker);
        handler.removeCallbacks(trackRefreshRunnable);
        stopNativeIfOwner();
        fileLoaded = false;
        playbackState = Player.STATE_IDLE;
        playWhenReady = false;
        positionMs = 0;
        durationMs = 0;
        invalidateState();
        return Futures.immediateVoidFuture();
    }

    @Override
    protected ListenableFuture<?> handleRelease() {
        synchronized (pcmLock) {
            pcmRunning = false;
            pcmListener = null;
            if (pcmThread != null) pcmThread.interrupt();
            pcmThread = null;
        }
        released = true;
        handler.removeCallbacks(progressTicker);
        handler.removeCallbacks(trackRefreshRunnable);
        if (!initFailed) {
            try {
                MPVLib.INSTANCE.setAudioPcmCapture(false);
            } catch (Throwable ignored) {
            }
            core.detachPlayer(this);
        }
        return Futures.immediateVoidFuture();
    }

    @Override
    protected ListenableFuture<?> handleSetPlaybackParameters(PlaybackParameters parameters) {
        playbackParameters = parameters;
        if (isActiveOwner()) {
            MPVLib.INSTANCE.setPropertyDouble("speed", parameters.speed);
        }
        positionAnchorElapsed = SystemClock.elapsedRealtime();
        invalidateState();
        return Futures.immediateVoidFuture();
    }

    @Override
    protected ListenableFuture<?> handleSetRepeatMode(int repeatMode) {
        this.repeatMode = repeatMode;
        applyRepeatMode();
        invalidateState();
        return Futures.immediateVoidFuture();
    }

    @Override
    protected ListenableFuture<?> handleSetVolume(float volume) {
        this.volume = Math.max(0f, Math.min(1f, volume));
        if (isActiveOwner()) {
            MPVLib.INSTANCE.setPropertyDouble("volume", this.volume * 100.0);
        }
        invalidateState();
        return Futures.immediateVoidFuture();
    }

    private void applyRepeatMode() {
        if (!isActiveOwner()) return;
        MPVLib.INSTANCE.setPropertyString("loop-file", repeatMode == Player.REPEAT_MODE_ONE ? "inf" : "no");
    }

    @Override
    protected ListenableFuture<?> handleSetTrackSelectionParameters(TrackSelectionParameters parameters) {
        this.trackSelectionParameters = parameters;
        if (isActiveOwner()) {
            applyTrackSelectionToNative(parameters);
            // 同步刷新一次选中态，确保调用方紧接着读 tracks() 就能看到新标签
            refreshTracksFromMpv();
            handler.removeCallbacks(trackRefreshRunnable);
            handler.postDelayed(trackRefreshRunnable, 300);
        }
        invalidateState();
        return Futures.immediateVoidFuture();
    }

    private void applyTrackSelectionToNative(TrackSelectionParameters parameters) {
        boolean audioDisabled = parameters.disabledTrackTypes.contains(C.TRACK_TYPE_AUDIO);
        boolean textDisabled = parameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT);
        MPVLib.INSTANCE.setPropertyString("aid", audioDisabled ? "no" : "auto");
        MPVLib.INSTANCE.setPropertyString("sid", textDisabled ? "no" : "auto");
        if (!parameters.preferredTextLanguages.isEmpty()) {
            StringBuilder slang = new StringBuilder();
            for (int i = 0; i < parameters.preferredTextLanguages.size(); i++) {
                if (i > 0) slang.append(',');
                slang.append(parameters.preferredTextLanguages.get(i));
            }
            MPVLib.INSTANCE.setPropertyString("slang", slang.toString());
        }

        for (TrackSelectionOverride override : parameters.overrides.values()) {
            TrackGroup group = override.mediaTrackGroup;
            String groupId = group != null && group.id != null ? group.id : "";
            int trackId = extractTrackIdFromGroup(group, override, groupId);
            if (groupId.startsWith("mpv-a-")) {
                MPVLib.INSTANCE.setPropertyString("aid", trackId >= 0 ? String.valueOf(trackId) : "no");
                selectedAudioId = trackId;
            } else if (groupId.startsWith("mpv-s-")) {
                MPVLib.INSTANCE.setPropertyString("sid", trackId >= 0 ? String.valueOf(trackId) : "no");
                selectedSubId = trackId;
                primaryOverride = trackId >= 0 ? override : null;
            } else if (groupId.startsWith("mpv-v-") && trackId >= 0) {
                MPVLib.INSTANCE.setPropertyString("vid", String.valueOf(trackId));
                selectedVideoId = trackId;
            }
        }
    }

    private static int extractTrackIdFromGroup(TrackGroup group, TrackSelectionOverride override, String groupId) {
        if (override.trackIndices.isEmpty()) return -1;
        int prefixLen = groupId.startsWith("mpv-v-") ? 6 : 6;
        int index = override.trackIndices.get(0);
        String formatId = group != null && group.length > index ? group.getFormat(index).id : null;
        if (formatId != null && formatId.length() > prefixLen) {
            try {
                return Integer.parseInt(formatId.substring(prefixLen));
            } catch (NumberFormatException ignored) {
            }
        }
        return -1;
    }

    // ---- Loading & options ----

    private void loadCurrentMediaItem() {
        MediaItem item = playlist.isEmpty() ? null : playlist.get(Math.min(currentIndex, playlist.size() - 1));
        if (item == null || item.localConfiguration == null || item.localConfiguration.uri == null) {
            playbackState = Player.STATE_IDLE;
            return;
        }
        String url = item.localConfiguration.uri.toString();
        if (!isActiveOwner()) return;
        applyHttpHeaders(item);
        if (config != null) {
            config.applyPlaybackSessionOptions();
        }
        core.setDecodeProperty(decode);
        core.setAudioSpdif(audioPassthrough);
        applyResizeMode();
        applyRepeatMode();
        applyAudioDelay();
        applyTextDelay();
        positionAnchorElapsed = SystemClock.elapsedRealtime();
        MPVLib.INSTANCE.setPropertyBoolean("pause", !playWhenReady);
        loadCount++;
        MPVLib.INSTANCE.command(new String[]{"loadfile", url, "replace"});
    }

    /** 诊断计数：实际下发到 libmpv 的 loadfile 次数（用于验证单次起播只发一次加载）。 */
    public int getLoadCount() {
        return loadCount;
    }

    private void applyHttpHeaders(MediaItem item) {
        try {
            if (item.localConfiguration == null) return;
            Bundle extras = item.requestMetadata != null ? item.requestMetadata.extras : null;
            MPVLib.INSTANCE.setPropertyString("referrer", "");
            MPVLib.INSTANCE.command(new String[]{"change-list", "http-header-fields", "clear", ""});
            if (extras != null) {
                for (String key : extras.keySet()) {
                    Object val = extras.get(key);
                    if (val == null) continue;
                    String value = String.valueOf(val);
                    if (TextUtils.isEmpty(value)) continue;
                    if ("user-agent".equalsIgnoreCase(key) || "ua".equalsIgnoreCase(key)) {
                        MPVLib.INSTANCE.setPropertyString("user-agent", value);
                    } else if ("referer".equalsIgnoreCase(key) || "referrer".equalsIgnoreCase(key)) {
                        MPVLib.INSTANCE.setPropertyString("referrer", value);
                    } else {
                        // change-list 逐项追加，避免 Cookie 等值中含逗号时被 mpv 列表解析拆断
                        MPVLib.INSTANCE.command(new String[]{"change-list", "http-header-fields", "append", key + ": " + value});
                    }
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "设置请求头失败: " + t);
        }
    }

    private void onFileLoadedInternal() {
        if (!isActiveOwner()) return;
        fileLoaded = true;
        playerError = null;
        // 只代表容器头已打开，先维持 BUFFERING；等 PLAYBACK_RESTART 或首个 time-pos 才真正 READY 并取消超时
        playbackState = Player.STATE_BUFFERING;

        try {
            Double dur = MPVLib.INSTANCE.getPropertyDouble("duration");
            if (dur != null && dur > 0) durationMs = (long) (dur * 1000);
            Integer vw = MPVLib.INSTANCE.getPropertyInt("width");
            Integer vh = MPVLib.INSTANCE.getPropertyInt("height");
            if (vw != null && vh != null && vw > 0 && vh > 0) {
                videoWidth = vw;
                videoHeight = vh;
                videoSize = new VideoSize(vw, vh);
            }
        } catch (Throwable ignored) {
        }

        applyTrackSelectionToNative(trackSelectionParameters);
        refreshTracksFromMpv();
        applyAudioDelay();
        applyTextDelay();
        applyRepeatMode();
        applyResizeMode();
        if (currentSubtitleOptions != null) {
            currentSubtitleOptions.apply(appContext);
        }
        if (!audioPassthrough) applyAudioFilterInternal();
        applyExternalSubtitles();

        if ((pendingStartPositionMs != C.TIME_UNSET && pendingStartPositionMs > 0) || hasPendingSeek) {
            long startMs = Math.max(0L, pendingStartPositionMs == C.TIME_UNSET ? 0L : pendingStartPositionMs);
            positionMs = startMs;
            positionAnchorElapsed = SystemClock.elapsedRealtime();
            MPVLib.INSTANCE.command(new String[]{"seek", String.format(Locale.ROOT, "%.3f", startMs / 1000.0), "absolute+exact"});
        } else {
            positionMs = 0;
            positionAnchorElapsed = SystemClock.elapsedRealtime();
        }
        pendingStartPositionMs = C.TIME_UNSET;
        hasPendingSeek = false;

        if (isPcmRunning()) {
            MPVLib.INSTANCE.setAudioPcmCapture(true);
        }
        MPVLib.INSTANCE.setPropertyBoolean("pause", !playWhenReady);
        handler.removeCallbacks(progressTicker);
        if (playWhenReady) handler.postDelayed(progressTicker, PROGRESS_TICK_MS);
        invalidateState();
        audioOutputListenerSafe();
    }

    private void applyExternalSubtitles() {
        MediaItem item = playlist.isEmpty() ? null : playlist.get(Math.min(currentIndex, playlist.size() - 1));
        if (item == null || item.localConfiguration == null) return;
        List<MediaItem.SubtitleConfiguration> subs = item.localConfiguration.subtitleConfigurations;
        if (subs == null || subs.isEmpty()) return;
        boolean anySelected = false;
        for (int i = 0; i < subs.size(); i++) {
            MediaItem.SubtitleConfiguration sub = subs.get(i);
            if (sub == null || sub.uri == null) continue;
            boolean preferred = (sub.selectionFlags & C.SELECTION_FLAG_DEFAULT) != 0 || (subs.size() == 1 && !anySelected);
            String flag = preferred ? "select" : "auto";
            String label = sub.label != null ? sub.label : "External " + (i + 1);
            String lang = sub.language != null ? sub.language : "";
            int res = MPVLib.INSTANCE.command(new String[]{"sub-add", sub.uri.toString(), flag, label, lang});
            if (res >= 0 && preferred) anySelected = true;
        }
    }

    // ---- Track reading ----

    private void refreshTracksFromMpv() {
        if (released || initFailed) return;
        try {
            Integer countObj = MPVLib.INSTANCE.getPropertyInt("track-list/count");
            int count = countObj == null ? 0 : countObj;
            String aidStr = MPVLib.INSTANCE.getPropertyString("aid");
            String sidStr = MPVLib.INSTANCE.getPropertyString("sid");
            String secSidStr = MPVLib.INSTANCE.getPropertyString("secondary-sid");
            selectedAudioId = parseMpvTrackId(aidStr, -1);
            selectedSubId = parseMpvTrackId(sidStr, -1);
            secondarySubId = parseMpvTrackId(secSidStr, -1);

            audioTracks.clear();
            subTracks.clear();
            videoTracks.clear();
            for (int i = 0; i < count; i++) {
                String base = "track-list/" + i + "/";
                String type = MPVLib.INSTANCE.getPropertyString(base + "type");
                Integer idObj = MPVLib.INSTANCE.getPropertyInt(base + "id");
                if (type == null || idObj == null) continue;
                MpvTrack t = new MpvTrack();
                t.id = idObj;
                t.lang = MPVLib.INSTANCE.getPropertyString(base + "lang");
                t.title = MPVLib.INSTANCE.getPropertyString(base + "title");
                t.codec = MPVLib.INSTANCE.getPropertyString(base + "codec");
                Boolean def = MPVLib.INSTANCE.getPropertyBoolean(base + "default");
                Boolean forced = MPVLib.INSTANCE.getPropertyBoolean(base + "forced");
                t.defaultFlag = Boolean.TRUE.equals(def);
                t.forcedFlag = Boolean.TRUE.equals(forced);
                if ("audio".equals(type)) {
                    Integer ch = MPVLib.INSTANCE.getPropertyInt(base + "audio-channels");
                    t.channels = ch == null ? 0 : ch;
                    audioTracks.add(t);
                } else if ("sub".equals(type)) {
                    subTracks.add(t);
                } else if ("video".equals(type)) {
                    videoTracks.add(t);
                }
            }
            if (selectedAudioId > 0) {
                for (MpvTrack t : audioTracks) {
                    if (t.id == selectedAudioId && t.channels > 0) {
                        audioChannelCount = t.channels;
                        break;
                    }
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "读取轨道列表异常: " + t);
        }
    }

    private static int parseMpvTrackId(@Nullable String s, int fallback) {
        if (s == null || s.isEmpty() || "no".equals(s)) return -1;
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private Tracks buildTracks() {
        List<Tracks.Group> groups = new ArrayList<>();
        for (MpvTrack t : videoTracks) {
            androidx.media3.common.Format.Builder fb = new androidx.media3.common.Format.Builder()
                    .setId("mpv-v-" + t.id)
                    .setSampleMimeType(MimeTypes.VIDEO_H264);
            if (videoWidth > 0 && videoHeight > 0) fb.setWidth(videoWidth).setHeight(videoHeight);
            if (emptyToNull(t.title) != null) fb.setLabel(t.title);
            groups.add(toGroup("mpv-v-" + t.id, fb.build(), t.id == selectedVideoId));
        }
        if (videoTracks.isEmpty() && videoWidth > 0 && videoHeight > 0) {
            androidx.media3.common.Format vf = new androidx.media3.common.Format.Builder()
                    .setId("mpv-v-1").setSampleMimeType(MimeTypes.VIDEO_H264)
                    .setWidth(videoWidth).setHeight(videoHeight).build();
            groups.add(toGroup("mpv-v-1", vf, true));
        }
        for (MpvTrack t : audioTracks) {
            androidx.media3.common.Format.Builder fb = new androidx.media3.common.Format.Builder()
                    .setId("mpv-a-" + t.id)
                    .setLanguage(emptyToNull(t.lang))
                    .setLabel(emptyToNull(t.title))
                    .setSampleMimeType(MimeTypes.AUDIO_AAC);
            if (t.codec != null && !t.codec.isEmpty()) fb.setCodecs(t.codec);
            if (t.channels > 0) fb.setChannelCount(t.channels);
            groups.add(toGroup("mpv-a-" + t.id, fb.build(), t.id == selectedAudioId));
        }
        for (MpvTrack t : subTracks) {
            groups.add(toSubGroup(t));
        }
        return groups.isEmpty() ? Tracks.EMPTY : new Tracks(groups);
    }

    private Tracks.Group toSubGroup(MpvTrack t) {
        androidx.media3.common.Format.Builder fb = new androidx.media3.common.Format.Builder()
                .setId("mpv-s-" + t.id)
                .setLanguage(emptyToNull(t.lang))
                .setLabel(emptyToNull(t.title))
                .setSampleMimeType(MimeTypes.TEXT_SSA);
        return toGroup("mpv-s-" + t.id, fb.build(), t.id == selectedSubId);
    }

    private static Tracks.Group toGroup(String id, androidx.media3.common.Format format, boolean selected) {
        TrackGroup group = new TrackGroup(id, format);
        return new Tracks.Group(group, false, new int[]{C.FORMAT_HANDLED}, new boolean[]{selected});
    }

    private static String emptyToNull(String s) {
        return TextUtils.isEmpty(s) || "und".equals(s) ? null : s;
    }

    // ---- MPV event entry points (invoked by MpvCore; immediately switched to main looper) ----

    public void onMpvPropertyEvent(String property) {
        if (released) return;
        handler.post(() -> {
            if (released) return;
            if ("track-list".equals(property)) {
                handler.removeCallbacks(trackRefreshRunnable);
                handler.postDelayed(trackRefreshRunnable, 100);
            }
        });
    }

    public void onMpvPropertyEvent(String property, long value) {
        if (released) return;
        handler.post(() -> {
            if (released) return;
            if ("width".equals(property) || "height".equals(property)) {
                if ("width".equals(property) && value > 0) videoWidth = (int) value;
                if ("height".equals(property) && value > 0) videoHeight = (int) value;
                if (videoWidth > 0 && videoHeight > 0) videoSize = new VideoSize(videoWidth, videoHeight);
                invalidateState();
            }
        });
    }

    public void onMpvPropertyEvent(String property, boolean value) {
        if (released) return;
        handler.post(() -> {
            if (released) return;
            switch (property) {
                case "pause":
                    playWhenReady = !value;
                    positionAnchorElapsed = SystemClock.elapsedRealtime();
                    invalidateState();
                    break;
                case "paused-for-cache":
                    if (fileLoaded && playbackState != Player.STATE_IDLE && playbackState != Player.STATE_ENDED) {
                        if (value && playbackState != Player.STATE_BUFFERING) {
                            playbackState = Player.STATE_BUFFERING;
                            invalidateState();
                        } else if (!value && playbackState == Player.STATE_BUFFERING) {
                            markReadyWithFirstFrame();
                        }
                    }
                    break;
                default:
                    break;
            }
        });
    }

    public void onMpvPropertyEvent(String property, String value) {
        if (released) return;
        handler.post(() -> {
            if (released) return;
            switch (property) {
                case "aid":
                    selectedAudioId = parseMpvTrackId(value, -1);
                    handler.removeCallbacks(trackRefreshRunnable);
                    handler.postDelayed(trackRefreshRunnable, 80);
                    invalidateState();
                    audioOutputListenerSafe();
                    break;
                case "sid":
                    selectedSubId = parseMpvTrackId(value, -1);
                    handler.removeCallbacks(trackRefreshRunnable);
                    handler.postDelayed(trackRefreshRunnable, 80);
                    invalidateState();
                    break;
                case "secondary-sid":
                    secondarySubId = parseMpvTrackId(value, -1);
                    invalidateState();
                    break;
                default:
                    break;
            }
        });
    }

    public void onMpvPropertyEvent(String property, double value) {
        if (released) return;
        handler.post(() -> {
            if (released) return;
            switch (property) {
                case "time-pos":
                    positionMs = Math.max(0L, (long) (value * 1000.0));
                    positionAnchorElapsed = SystemClock.elapsedRealtime();
                    if (playbackState == Player.STATE_BUFFERING && fileLoaded) {
                        markReadyWithFirstFrame();
                    } else {
                        invalidateState();
                    }
                    break;
                case "duration":
                    if (value > 0) {
                        long nextDur = (long) (value * 1000.0);
                        if (nextDur != durationMs) {
                            durationMs = nextDur;
                            invalidateState();
                        }
                    }
                    break;
                case "volume":
                    float nextVol = Math.max(0f, Math.min(1f, (float) (value / 100.0)));
                    if (Math.abs(nextVol - volume) > 0.001f) {
                        volume = nextVol;
                        invalidateState();
                    }
                    break;
                case "speed":
                    float spd = (float) value;
                    if (spd > 0f && Math.abs(spd - playbackParameters.speed) > 0.001f) {
                        playbackParameters = playbackParameters.withSpeed(spd);
                        invalidateState();
                    }
                    break;
                default:
                    break;
            }
        });
    }

    public void onMpvEvent(int eventId) {
        if (released) return;
        if (eventId == MPVLib.MpvEvent.MPV_EVENT_AUDIO_RECONFIG || eventId == MPVLib.MpvEvent.MPV_EVENT_VIDEO_RECONFIG) {
            handler.post(() -> {
                if (released) return;
                if (eventId == MPVLib.MpvEvent.MPV_EVENT_AUDIO_RECONFIG) audioOutputListenerSafe();
                invalidateState();
            });
        } else if (eventId == MPVLib.MpvEvent.MPV_EVENT_FILE_LOADED) {
            handler.post(this::onFileLoadedInternal);
        } else if (eventId == MPVLib.MpvEvent.MPV_EVENT_PLAYBACK_RESTART) {
            handler.post(() -> {
                if (!isActiveOwner()) return;
                markReadyWithFirstFrame();
            });
        } else if (eventId == MPVLib.MpvEvent.MPV_EVENT_SEEK) {
            handler.post(this::notifyPcmReset);
        }
    }

    public void onMpvCommandReply(long requestId, int error, long result) {
        // 预留异步命令回执扩展点
    }

    public void onMpvEndFile(int reason, int error, @Nullable String errorString) {
        if (released) return;
        handler.post(() -> {
            if (!isActiveOwner()) return;
            handler.removeCallbacks(progressTicker);
            MPVLib.INSTANCE.setAudioPcmCapture(false);
            if (reason == MPVLib.MpvEndFileReason.MPV_END_FILE_REASON_EOF) {
                if (repeatMode == Player.REPEAT_MODE_ONE) {
                    MPVLib.INSTANCE.command(new String[]{"seek", "0", "absolute"});
                    MPVLib.INSTANCE.setPropertyBoolean("pause", false);
                    playbackState = Player.STATE_READY;
                } else {
                    playbackState = Player.STATE_ENDED;
                    playWhenReady = false;
                }
            } else if (reason == MPVLib.MpvEndFileReason.MPV_END_FILE_REASON_ERROR || error < 0) {
                fileLoaded = false;
                playbackState = Player.STATE_IDLE;
                playWhenReady = false;
                String msg = TextUtils.isEmpty(errorString) ? ("MPV error " + error) : errorString;
                boolean ioErr = msg != null && (msg.contains("http") || msg.contains("network") || msg.contains("open") || msg.contains("stream") || msg.contains("protocol"));
                int code = ioErr || error == MPVLib.MpvError.MPV_ERROR_LOADING_FAILED
                        ? PlaybackException.ERROR_CODE_IO_UNSPECIFIED
                        : PlaybackException.ERROR_CODE_DECODING_FAILED;
                playerError = new PlaybackException(msg, null, code);
            }
            invalidateState();
        });
    }

    void onDetachedFromCore() {
        synchronized (pcmLock) {
            pcmRunning = false;
            pcmListener = null;
            if (pcmThread != null) pcmThread.interrupt();
            pcmThread = null;
        }
        handler.post(() -> {
            if (released) return;
            playbackState = Player.STATE_IDLE;
            fileLoaded = false;
            playWhenReady = false;
            audioOffsetMs = 0;
            textOffsetMs = 0;
            invalidateState();
        });
    }

    private void audioOutputListenerSafe() {
        AudioOutputListener l = audioOutputListener;
        if (l != null) l.onAudioOutput();
    }

    // ---- Custom OneFilm extensions used by MpvPlayerEngine / PlayerManager / MpvPlayerEffect ----

    public void setAudioOutputListener(@Nullable AudioOutputListener listener) {
        this.audioOutputListener = listener;
    }

    public int getAudioChannelCount() {
        if (!initFailed && !released) {
            try {
                Integer ch = MPVLib.INSTANCE.getPropertyInt("audio-params/channel-count");
                if (ch != null && ch > 0) audioChannelCount = ch;
            } catch (Throwable ignored) {
            }
        }
        return audioChannelCount > 0 ? audioChannelCount : 2;
    }

    public boolean addSubtitle(MediaItem.SubtitleConfiguration configuration) {
        if (!isActiveOwner() || configuration == null || configuration.uri == null || !fileLoaded) return false;
        try {
            String label = configuration.label != null ? configuration.label : "External";
            String lang = configuration.language != null ? configuration.language : "";
            int res = MPVLib.INSTANCE.command(new String[]{"sub-add", configuration.uri.toString(), "select", label, lang});
            handler.postDelayed(trackRefreshRunnable, 200);
            return res >= 0;
        } catch (Throwable t) {
            Log.w(TAG, "addSubtitle 失败: " + t);
            return false;
        }
    }

    public void attachSurface(@Nullable Surface surface) {
        if (released || initFailed) return;
        core.setExternalSurface(this, surface);
    }

    public void setLiveStream(boolean live) {
        if (this.liveStream == live) return;
        this.liveStream = live;
        invalidateState();
    }

    public boolean isLiveStream() {
        return liveStream;
    }

    /** 与 Media3 PlayerView / AspectRatioFrameLayout 的 RESIZE_MODE_* 一致（0 FIT/原始，1 16:9，2 4:3，3 拉伸铺满，4 裁剪铺满）。 */
    public void setResizeMode(int mode) {
        this.resizeMode = mode;
        if (isActiveOwner()) applyResizeMode();
    }

    public int getResizeMode() {
        return resizeMode;
    }

    private void applyResizeMode() {
        if (!isActiveOwner()) return;
        switch (resizeMode) {
            case 3: // FILL 拉伸铺满
                MPVLib.INSTANCE.setPropertyString("video-aspect-override", "no");
                MPVLib.INSTANCE.setPropertyBoolean("keepaspect", false);
                MPVLib.INSTANCE.setPropertyDouble("panscan", 0.0);
                break;
            case 4: // ZOOM 保持比例裁剪铺满
                MPVLib.INSTANCE.setPropertyString("video-aspect-override", "no");
                MPVLib.INSTANCE.setPropertyBoolean("keepaspect", true);
                MPVLib.INSTANCE.setPropertyDouble("panscan", 1.0);
                break;
            case 1: // 16:9
                MPVLib.INSTANCE.setPropertyBoolean("keepaspect", true);
                MPVLib.INSTANCE.setPropertyDouble("panscan", 0.0);
                MPVLib.INSTANCE.setPropertyDouble("video-aspect-override", 16.0 / 9.0);
                break;
            case 2: // 4:3
                MPVLib.INSTANCE.setPropertyBoolean("keepaspect", true);
                MPVLib.INSTANCE.setPropertyDouble("panscan", 0.0);
                MPVLib.INSTANCE.setPropertyDouble("video-aspect-override", 4.0 / 3.0);
                break;
            default: // 0 FIT 原始比例自适应
                MPVLib.INSTANCE.setPropertyString("video-aspect-override", "no");
                MPVLib.INSTANCE.setPropertyBoolean("keepaspect", true);
                MPVLib.INSTANCE.setPropertyDouble("panscan", 0.0);
                break;
        }
    }

    public void setAudioPassthrough(boolean enabled) {
        this.audioPassthrough = enabled;
        if (isActiveOwner()) {
            core.setAudioSpdif(enabled);
            if (enabled) {
                MPVLib.INSTANCE.setPropertyString("af", "");
            }
        }
    }

    /** 立即把当前杜比等播放策略下发给正在运行的 libmpv（供菜单直接切换时即时生效）。 */
    public void refreshPlaybackOptions() {
        if (!isActiveOwner() || config == null) return;
        config.applyPlaybackSessionOptions();
        config.applyAudioSpdifOption();
    }

    void recoverVideoAfterVoFailure() {
        handler.post(() -> {
            if (!isActiveOwner()) return;
            Toast.makeText(appContext, "MPV 渲染器初始化失败，已自动回退 OpenGL 显示", Toast.LENGTH_SHORT).show();
            // mpv 在 VO 失败时会 deselect 视频轨（Video: no video），恢复 VO 后按当前位置重新加载以恢复视频轨
            long pos = getContentPositionInternal();
            pendingStartPositionMs = pos;
            hasPendingSeek = pos > 0;
            fileLoaded = false;
            playbackState = Player.STATE_BUFFERING;
            MPVLib.INSTANCE.setPropertyString("vid", "auto");
            loadCurrentMediaItem();
            invalidateState();
        });
    }

    public void setAudioOffsetMs(long delayMs) {
        audioOffsetMs = delayMs;
        applyAudioDelay();
    }

    public void setTextOffsetMs(long delayMs) {
        textOffsetMs = delayMs;
        applyTextDelay();
    }

    private void applyAudioDelay() {
        if (isActiveOwner()) {
            MPVLib.INSTANCE.setPropertyDouble("audio-delay", audioOffsetMs / 1000.0);
        }
    }

    private void applyTextDelay() {
        if (isActiveOwner()) {
            MPVLib.INSTANCE.setPropertyDouble("sub-delay", textOffsetMs / 1000.0);
            MPVLib.INSTANCE.setPropertyDouble("secondary-sub-delay", textOffsetMs / 1000.0);
        }
    }

    public void setDecode(int decode) {
        this.decode = decode;
        if (isActiveOwner()) {
            core.setDecodeProperty(decode);
            // mpv 部分构建在运行中改 hwdec 不会立刻重开解码器；有文件在播且非直播缓存稳定时重载一次当前位置确保真正切换
            if (fileLoaded && playbackState == Player.STATE_READY) {
                long resumeMs = getContentPositionInternal();
                pendingStartPositionMs = resumeMs;
                hasPendingSeek = resumeMs > 0;
                fileLoaded = false;
                playbackState = Player.STATE_BUFFERING;
                MPVLib.INSTANCE.setPropertyString("hwdec", decode == 0 ? "no" : "mediacodec-copy,mediacodec");
                loadCurrentMediaItem();
            }
        }
    }

    @Nullable
    public TrackSelectionOverride getPrimaryTextTrackSelectionOverride() {
        return primaryOverride;
    }

    @Nullable
    public TrackSelectionOverride getSecondaryTextTrackSelectionOverride() {
        return secondaryOverride;
    }

    public List<TrackSelectionOverride> getSecondaryTextTrackSelectionOverrides() {
        // 返回全部可选字幕轨作为第二字幕候选（SubtitleSettingPanel 用此列表构建可选轨）
        List<TrackSelectionOverride> list = new ArrayList<>();
        for (MpvTrack t : subTracks) {
            TrackGroup group = toSubGroup(t).getMediaTrackGroup();
            list.add(new TrackSelectionOverride(group, Collections.singletonList(0)));
        }
        return list;
    }

    public boolean isSecondaryTextTrackSuppressed() {
        return secondarySubSuppressed;
    }

    public void setSecondaryTextTrackSelectionOverride(@Nullable TrackSelectionOverride override) {
        this.secondaryOverride = override;
        if (released || initFailed) return;
        int id = -1;
        if (override != null && !override.trackIndices.isEmpty()) {
            String groupId = override.mediaTrackGroup != null ? override.mediaTrackGroup.id : "";
            if (groupId != null) id = extractTrackIdFromGroup(override.mediaTrackGroup, override, groupId);
        }
        if (id >= 0) {
            MPVLib.INSTANCE.setPropertyString("secondary-sid", String.valueOf(id));
            secondarySubSuppressed = false;
            secondaryAutoEnabled = false;
        } else {
            MPVLib.INSTANCE.setPropertyString("secondary-sid", "no");
        }
        invalidateState();
    }

    public void resetSecondaryTextTrackSelection() {
        secondaryOverride = null;
        secondarySubSuppressed = false;
        secondaryAutoEnabled = false;
        if (!released && !initFailed) MPVLib.INSTANCE.setPropertyString("secondary-sid", "no");
    }

    public void setSecondaryTextTrackAutoSelectionEnabled(boolean enabled) {
        secondaryAutoEnabled = enabled;
        secondarySubSuppressed = false;
        if (!released && !initFailed) {
            MPVLib.INSTANCE.setPropertyString("secondary-sid", enabled ? "auto" : "no");
        }
    }

    public int getVideoEffectsSupport() {
        return VIDEO_EFFECTS_SUPPORTED;
    }

    public boolean isVideoSharpnessSupported() {
        return false;
    }

    public int getAudioEffectsSupport() {
        return audioPassthrough ? AUDIO_EFFECTS_UNSUPPORTED_PASSTHROUGH : AUDIO_EFFECTS_SUPPORTED;
    }

    public boolean setAudioFilter(MpvAudioFilter filter) {
        this.currentAudioFilter = filter;
        return applyAudioFilterInternal();
    }

    private boolean applyAudioFilterInternal() {
        if (audioPassthrough) return false;
        if (!isActiveOwner() || playbackState == Player.STATE_IDLE) return true;
        try {
            String chain = currentAudioFilter == null ? "" : currentAudioFilter.toMpvFilterChain();
            return MPVLib.INSTANCE.setPropertyString("af", chain) >= 0;
        } catch (Throwable t) {
            return false;
        }
    }

    public void setVideoEqualizer(MpvVideoEqualizer equalizer) {
        if (!isActiveOwner() || equalizer == null) return;
        try {
            MPVLib.INSTANCE.setPropertyDouble("brightness", equalizer.brightness);
            MPVLib.INSTANCE.setPropertyDouble("contrast", equalizer.contrast);
            MPVLib.INSTANCE.setPropertyDouble("saturation", equalizer.saturation);
            MPVLib.INSTANCE.setPropertyDouble("gamma", equalizer.gamma);
            MPVLib.INSTANCE.setPropertyDouble("hue", equalizer.hue);
        } catch (Throwable ignored) {
        }
    }

    public void setSubtitleOptions(MpvSubtitleOptions options) {
        this.currentSubtitleOptions = options;
        if (isActiveOwner() && options != null) options.apply(appContext);
    }

    public boolean isPcmTapSupported() {
        return !initFailed && MpvCore.isPcmCaptureSupported();
    }

    public void setPcmTapListener(@Nullable PcmTapListener listener) {
        synchronized (pcmLock) {
            if (listener == pcmListener && pcmListener != null) return;
            stopPcmThreadLocked();
            pcmListener = listener;
            if (listener == null || !isActiveOwner()) {
                try {
                    if (isActiveOwner()) MPVLib.INSTANCE.setAudioPcmCapture(false);
                } catch (Throwable ignored) {
                }
                return;
            }
            pcmRunning = true;
            if (MPVLib.INSTANCE.setAudioPcmCapture(true) < 0) {
                pcmRunning = false;
                pcmListener = null;
                return;
            }
            pcmThread = new Thread(this::pcmLoop, "OneFilmMpvPcmTap");
            pcmThread.setDaemon(true);
            pcmThread.start();
        }
        notifyPcmReset();
    }

    private boolean isPcmRunning() {
        synchronized (pcmLock) {
            return pcmRunning && pcmListener != null;
        }
    }

    private void stopPcmThreadLocked() {
        pcmRunning = false;
        if (pcmThread != null) {
            pcmThread.interrupt();
            pcmThread = null;
        }
    }

    private void notifyPcmReset() {
        PcmTapListener l;
        synchronized (pcmLock) {
            l = pcmListener;
        }
        if (l != null) l.onPcmReset();
    }

    private long lastPcmEndUs = Long.MIN_VALUE;

    private void pcmLoop() {
        lastPcmEndUs = Long.MIN_VALUE;
        ByteBuffer direct = ByteBuffer.allocateDirect(PCM_BUFFER_BYTES);
        long[] info = new long[PCM_FRAME_INFO_LEN];
        byte[] outBuf = new byte[PCM_BUFFER_BYTES * 2];
        while (true) {
            PcmTapListener listener;
            synchronized (pcmLock) {
                if (!pcmRunning || released) return;
                listener = pcmListener;
            }
            if (listener == null) return;
            try {
                direct.clear();
                direct.order(ByteOrder.LITTLE_ENDIAN);
                int n = MPVLib.INSTANCE.readAudioPcm(direct, info);
                if (n <= 0) {
                    Thread.sleep(8);
                    continue;
                }
                int sampleRate = (int) info[2];
                int channels = (int) info[3];
                int format = (int) info[4]; // 1=U8,2=S16,3=S32,4=S64,5=F32,6=F64
                int planeCount = (int) info[5];
                int frames = (int) info[6];
                long startUs = info[0];
                long endUs = info[1];
                if (sampleRate <= 0 || channels <= 0 || frames <= 0) continue;

                int needed = frames * channels * 2;
                if (outBuf.length < needed) outBuf = new byte[needed * 2];
                int outPos = convertToInterleavedS16(direct, n, channels, frames, format, planeCount, outBuf);
                if (outPos > 0) {
                    // 原生层收到 frame=NULL 只清 C++ 队列不回调 Java；C++ 队列仅 32 槽，溢出会环形丢帧导致 PCM 流跳段
                    // （中间少几秒音频会使字幕串成超前/滞后对白）。阈值收紧到 50ms：凡不连续立即 reset 引擎并重锚
                    if (lastPcmEndUs != Long.MIN_VALUE && Math.abs(startUs - lastPcmEndUs) > 50_000L) {
                        notifyPcmReset();
                    }
                    lastPcmEndUs = endUs;
                    listener.onPcm(outBuf, outPos, sampleRate, channels, startUs, endUs);
                }
            } catch (InterruptedException e) {
                return;
            } catch (Throwable t) {
                try {
                    Thread.sleep(20);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }
    }

    private static int convertToInterleavedS16(ByteBuffer buf, int byteLen, int channels, int frames,
                                               int format, int planeCount, byte[] out) {
        int outPos = 0;
        try {
            if (planeCount == 1) {
                // 交错格式：每帧 channels 个采样
                int step = bytesPerSample(format) * channels;
                for (int f = 0; f < frames; f++) {
                    int base = f * step;
                    if (base + step > byteLen) break;
                    for (int c = 0; c < channels; c++) {
                        short s = readSampleAsS16(buf, base + c * bytesPerSample(format), format);
                        out[outPos++] = (byte) (s & 0xFF);
                        out[outPos++] = (byte) ((s >>> 8) & 0xFF);
                    }
                }
            } else if (planeCount == channels) {
                // 平面格式：plane p 的偏移 = p * frames * bps
                int bps = bytesPerSample(format);
                int planeBytes = frames * bps;
                for (int f = 0; f < frames; f++) {
                    for (int c = 0; c < channels; c++) {
                        int pos = c * planeBytes + f * bps;
                        if (pos + bps > byteLen) break;
                        short s = readSampleAsS16(buf, pos, format);
                        out[outPos++] = (byte) (s & 0xFF);
                        out[outPos++] = (byte) ((s >>> 8) & 0xFF);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return outPos;
    }

    private static int bytesPerSample(int format) {
        switch (format) {
            case 1: return 1; // U8
            case 2: return 2; // S16
            case 3:
            case 5: return 4; // S32 / F32
            case 4:
            case 6: return 8; // S64 / F64
            default: return 2;
        }
    }

    private static short readSampleAsS16(ByteBuffer buf, int pos, int format) {
        switch (format) {
            case 1: {
                int u = (buf.get(pos) & 0xFF) - 128;
                return (short) (u << 8);
            }
            case 2:
                return buf.getShort(pos);
            case 3: {
                int v = buf.getInt(pos) >>> 16;
                return (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, v));
            }
            case 4: {
                long v = buf.getLong(pos) >>> 48;
                return (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, (int) v));
            }
            case 5: {
                float f = buf.getFloat(pos);
                return (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(f * 32767f)));
            }
            case 6: {
                double d = buf.getDouble(pos);
                return (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(d * 32767.0)));
            }
            default:
                return 0;
        }
    }

    public static final class Builder {
        private final Context context;
        private int decode = 1;
        @Nullable
        private MpvPlayerConfig config;

        public Builder(Context context) {
            this.context = context;
        }

        public Builder setDecode(int decode) {
            this.decode = decode;
            return this;
        }

        public Builder setConfig(MpvPlayerConfig config) {
            this.config = config;
            return this;
        }

        public MpvPlayer build() {
            return new MpvPlayer(context, Looper.getMainLooper(), decode, config);
        }
    }

}
