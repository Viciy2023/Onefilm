package androidx.media3.exoplayer.trackselection;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

/**
 * OneFilm compatibility shim.
 *
 * <p>保存音频/视频软解偏好值（0=SOFT 1=HARD，见 PlayerEngine.SOFT/HARD），并提供按软解优先重排
 * Renderer 列表的稳定排序函数（ExoPlayer 按 RenderersFactory 输出顺序优先绑定解码器）。
 * 实际重排在 ExoRenderersFactory.buildAudioRenderers / buildVideoRenderers 中执行。
 */
public class DecodeTrackSelector extends DefaultTrackSelector {

    public static final int PREF_SOFT = 0;
    public static final int PREF_HARD = 1;

    private volatile int audioDecodePreference = PREF_HARD;
    private volatile int videoDecodePreference = PREF_HARD;

    public DecodeTrackSelector(Context context) {
        super(context);
    }

    public void setRendererDecodePreferences(int audioDecode, int videoDecode) {
        this.audioDecodePreference = audioDecode;
        this.videoDecodePreference = videoDecode;
    }

    public int getAudioDecodePreference() {
        return audioDecodePreference;
    }

    public int getVideoDecodePreference() {
        return videoDecodePreference;
    }

    /** 稳定重排：preferSoft=true 时软解项在前；false 时硬解项在前，其余保持相对顺序。 */
    public static <T> List<T> orderBySoftPreference(List<T> renderers, boolean[] softFlags, boolean preferSoft) {
        List<T> result = new ArrayList<>();
        if (renderers == null || renderers.isEmpty()) return result;
        if (softFlags == null || softFlags.length < renderers.size()) {
            result.addAll(renderers);
            return result;
        }
        for (int pass = 0; pass < 2; pass++) {
            boolean wantSoftInPass = preferSoft ? (pass == 0) : (pass == 1);
            for (int i = 0; i < renderers.size(); i++) {
                if (softFlags[i] == wantSoftInPass) result.add(renderers.get(i));
            }
        }
        return result;
    }
}
