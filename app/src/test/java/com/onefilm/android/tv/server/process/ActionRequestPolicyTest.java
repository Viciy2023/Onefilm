package com.onefilm.android.tv.server.process;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** R2D-052 / R2D-053 / R2D-058：/action 参数校验、文件类型分流与 LITE AI 拒绝的纯 JVM 单测。 */
public class ActionRequestPolicyTest {

    private static Map<String, String> params(String... kv) {
        Map<String, String> map = new HashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) map.put(kv[i], kv[i + 1]);
        return map;
    }

    @Test
    public void missingAndUnknownDoReturn400() {
        assertEquals(400, ActionRequestPolicy.validate(null).getHttpStatus());
        assertEquals(400, ActionRequestPolicy.validate(params()).getHttpStatus());
        assertEquals(400, ActionRequestPolicy.validate(params("do", "")).getHttpStatus());
        assertEquals(400, ActionRequestPolicy.validate(params("do", "unknown_cmd")).getHttpStatus());
        assertFalse(ActionRequestPolicy.validate(params("do", "reboot")).isOk());
    }

    @Test
    public void pushSearchDanmakuRequireNonEmptyValues() {
        assertEquals(400, ActionRequestPolicy.validate(params("do", "push")).getHttpStatus());
        assertEquals(400, ActionRequestPolicy.validate(params("do", "push", "url", "  ")).getHttpStatus());
        assertTrue(ActionRequestPolicy.validate(params("do", "push", "url", "https://example.com/a.m3u8")).isOk());

        assertEquals(400, ActionRequestPolicy.validate(params("do", "search")).getHttpStatus());
        assertEquals(400, ActionRequestPolicy.validate(params("do", "search", "word", " ")).getHttpStatus());
        assertTrue(ActionRequestPolicy.validate(params("do", "search", "word", "三体")).isOk());

        assertEquals(400, ActionRequestPolicy.validate(params("do", "danmaku")).getHttpStatus());
        assertEquals(400, ActionRequestPolicy.validate(params("do", "danmaku", "text", "")).getHttpStatus());
        assertTrue(ActionRequestPolicy.validate(params("do", "danmaku", "text", "[0.0,1,25,16777215]测试")).isOk());
    }

    @Test
    public void fileClassificationCoversApkSubtitleMediaAndRejectsOthers() {
        assertEquals(ActionRequestPolicy.FileKind.APK, ActionRequestPolicy.classifyFile("file:///TV/setup.APK"));
        assertEquals(ActionRequestPolicy.FileKind.SUBTITLE, ActionRequestPolicy.classifyFile("/TV/a.SRT"));
        assertEquals(ActionRequestPolicy.FileKind.SUBTITLE, ActionRequestPolicy.classifyFile("/TV/a.Ssa"));
        assertEquals(ActionRequestPolicy.FileKind.SUBTITLE, ActionRequestPolicy.classifyFile("/TV/a.ass"));
        assertEquals(ActionRequestPolicy.FileKind.MEDIA, ActionRequestPolicy.classifyFile("/TV/movie.MKV"));
        assertEquals(ActionRequestPolicy.FileKind.MEDIA, ActionRequestPolicy.classifyFile("/TV/song.flac"));
        assertEquals(ActionRequestPolicy.FileKind.UNSUPPORTED, ActionRequestPolicy.classifyFile("/TV/config.json"));
        assertEquals(ActionRequestPolicy.FileKind.UNSUPPORTED, ActionRequestPolicy.classifyFile("/TV/readme.txt"));
        assertEquals(ActionRequestPolicy.FileKind.UNSUPPORTED, ActionRequestPolicy.classifyFile("/TV/noext"));

        assertTrue(ActionRequestPolicy.validate(params("do", "file", "path", "/TV/movie.mp4")).isOk());
        assertEquals(400, ActionRequestPolicy.validate(params("do", "file", "path", "/TV/config.json")).getHttpStatus());
        assertEquals(400, ActionRequestPolicy.validate(params("do", "file")).getHttpStatus());
    }

    @Test
    public void liteRejectsAiSettingNamesWithExplicitMessage() {
        String[] aiNames = {"mtran_url", "mtran_key", "llm_url", "llm_key", "llm_model"};
        for (String name : aiNames) {
            Map<String, String> p = params("do", "setting", "name", name, "text", "http://x");
            ActionRequestPolicy.CheckResult lite = ActionRequestPolicy.validate(p, true);
            assertFalse(name, lite.isOk());
            assertEquals(400, lite.getHttpStatus());
            assertEquals(ActionRequestPolicy.LITE_AI_UNSUPPORTED_MSG, lite.getMessage());
            assertTrue(name, ActionRequestPolicy.validate(p, false).isOk());
        }
        // LITE 普通接口设置不受影响；清空非空限制的 Key 在非 LITE 允许空串
        assertTrue(ActionRequestPolicy.validate(params("do", "setting", "name", "vod", "text", "http://vod.json"), true).isOk());
        assertTrue(ActionRequestPolicy.validate(params("do", "setting", "name", "llm_key", "text", ""), false).isOk());
        assertEquals(400, ActionRequestPolicy.validate(params("do", "setting", "name", "vod", "text", "")).getHttpStatus());
        assertEquals(400, ActionRequestPolicy.validate(params("do", "setting", "name", "vod")).getHttpStatus());
    }

    @Test
    public void controlValidatesTypeSeekAndSpeedRanges() {
        assertEquals(400, ActionRequestPolicy.validate(params("do", "control")).getHttpStatus());
        assertEquals(400, ActionRequestPolicy.validate(params("do", "control", "type", "fast_forward")).getHttpStatus());

        for (String type : new String[]{"play", "pause", "stop", "prev", "next", "repeat", "replay"}) {
            assertTrue(type, ActionRequestPolicy.validate(params("do", "control", "type", type)).isOk());
        }

        assertEquals(400, ActionRequestPolicy.validate(params("do", "control", "type", "seek")).getHttpStatus());
        assertEquals(400, ActionRequestPolicy.validate(params("do", "control", "type", "seek", "position", "-1")).getHttpStatus());
        assertEquals(400, ActionRequestPolicy.validate(params("do", "control", "type", "seek", "position", "1.5")).getHttpStatus());
        assertEquals(400, ActionRequestPolicy.validate(params("do", "control", "type", "seek", "position", "abc")).getHttpStatus());
        assertTrue(ActionRequestPolicy.validate(params("do", "control", "type", "seek", "position", "0")).isOk());
        assertEquals(Long.valueOf(120000), ActionRequestPolicy.parsePositionMs("120000"));

        for (String bad : new String[]{null, "", "0", "0.05", "5.1", "NaN", "Infinity", "x"}) {
            assertEquals(String.valueOf(bad), 400, ActionRequestPolicy.validate(params("do", "control", "type", "speed", "speed", bad == null ? "" : bad)).getHttpStatus());
        }
        assertTrue(ActionRequestPolicy.validate(params("do", "control", "type", "speed", "speed", "0.75")).isOk());
        assertTrue(ActionRequestPolicy.validate(params("do", "control", "type", "speed", "speed", "2")).isOk());
        assertTrue(ActionRequestPolicy.validate(params("do", "control", "type", "speed", "speed", "5.0")).isOk());
    }

    @Test
    public void refreshCastSyncValidateRequiredFields() {
        assertEquals(400, ActionRequestPolicy.validate(params("do", "refresh")).getHttpStatus());
        assertEquals(400, ActionRequestPolicy.validate(params("do", "refresh", "type", "bogus")).getHttpStatus());
        assertTrue(ActionRequestPolicy.validate(params("do", "refresh", "type", "category")).isOk());
        assertEquals(400, ActionRequestPolicy.validate(params("do", "refresh", "type", "subtitle")).getHttpStatus());
        assertTrue(ActionRequestPolicy.validate(params("do", "refresh", "type", "subtitle", "path", "a.srt")).isOk());
        assertEquals(400, ActionRequestPolicy.validate(params("do", "refresh", "type", "vod")).getHttpStatus());

        assertEquals(400, ActionRequestPolicy.validate(params("do", "cast", "device", "{}")).getHttpStatus());
        assertTrue(ActionRequestPolicy.validate(params("do", "cast", "config", "{}", "device", "{}", "history", "{}")).isOk());

        assertEquals(400, ActionRequestPolicy.validate(params("do", "sync")).getHttpStatus());
        assertEquals(400, ActionRequestPolicy.validate(params("do", "sync", "type", "other")).getHttpStatus());
        assertEquals(400, ActionRequestPolicy.validate(params("do", "sync", "type", "keep", "mode", "1")).getHttpStatus());
        assertTrue(ActionRequestPolicy.validate(params("do", "sync", "type", "keep", "mode", "1", "targets", "[]", "configs", "[]")).isOk());
    }
}
