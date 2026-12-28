package com.onefilm.android.tv.player;

import androidx.media3.exoplayer.trackselection.DecodeTrackSelector;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;

/** D13：软解/硬解渲染器优先级重排（ExoPlayer 按 Renderer 数组顺序优先选择解码器）。 */
public class DecodeSoftOrderTest {

    @Test
    public void preferSoftMovesExtensionRenderersFirstStably() {
        List<String> input = Arrays.asList("hwAudioA", "softAudioFfmpeg", "hwAudioB");
        List<String> ordered = DecodeTrackSelector.orderBySoftPreference(input, new boolean[]{false, true, false}, true);
        assertEquals(Arrays.asList("softAudioFfmpeg", "hwAudioA", "hwAudioB"), ordered);
    }

    @Test
    public void preferHardMovesExtensionRenderersAfterMediaCodec() {
        // 输入顺序即使软解在前，硬解优先时也要把硬解 MediaCodec 排最前，让扩展仅做兜底
        List<String> input = Arrays.asList("softVideoDav1d", "hwVideoA", "hwVideoB");
        List<String> ordered = DecodeTrackSelector.orderBySoftPreference(input, new boolean[]{true, false, false}, false);
        assertEquals(Arrays.asList("hwVideoA", "hwVideoB", "softVideoDav1d"), ordered);
    }

    @Test
    public void emptyOrMismatchedFlagsHandledSafely() {
        assertEquals(Arrays.asList("a", "b"),
                DecodeTrackSelector.orderBySoftPreference(Arrays.asList("a", "b"), new boolean[0], true));
        assertEquals(0, DecodeTrackSelector.orderBySoftPreference(java.util.Collections.<String>emptyList(), new boolean[0], true).size());
    }
}
