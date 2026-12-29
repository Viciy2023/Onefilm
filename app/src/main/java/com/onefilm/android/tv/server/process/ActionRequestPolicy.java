package com.onefilm.android.tv.server.process;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * /action 参数与 do 分流的纯逻辑校验（不依赖 Android framework，可在本地 JVM 直接单测）。
 */
public final class ActionRequestPolicy {

    public static final String LITE_AI_UNSUPPORTED_MSG = "LITE 精简版不支持 AI 翻译配置";
    public static final float MIN_SPEED = 0.1f;
    public static final float MAX_SPEED = 5.0f;

    public enum FileKind {
        APK,
        SUBTITLE,
        MEDIA,
        UNSUPPORTED
    }

    public static final class CheckResult {
        private final boolean ok;
        private final int httpStatus;
        private final String message;

        private CheckResult(boolean ok, int httpStatus, String message) {
            this.ok = ok;
            this.httpStatus = httpStatus;
            this.message = message;
        }

        public static CheckResult ok() {
            return new CheckResult(true, 200, "ok");
        }

        public static CheckResult error(int httpStatus, String message) {
            return new CheckResult(false, httpStatus, message);
        }

        public boolean isOk() {
            return ok;
        }

        public int getHttpStatus() {
            return httpStatus;
        }

        public String getMessage() {
            return message;
        }
    }

    private static final Set<String> MEDIA_EXTENSIONS = new HashSet<>(Arrays.asList(
            "mp4", "mkv", "avi", "mov", "wmv", "flv", "webm", "m4v", "ts", "m2ts", "mts",
            "mpg", "mpeg", "3gp", "3g2", "rmvb", "rm", "vob", "m3u8", "mpd", "ogv",
            "mp3", "m4a", "flac", "wav", "ogg", "oga", "opus", "aac", "wma", "ape", "mka", "ac3", "dts", "amr", "mid"
    ));

    private static final Set<String> REFRESH_TYPES = new HashSet<>(Arrays.asList(
            "live", "detail", "player", "category", "danmaku", "subtitle", "vod"
    ));

    private static final Set<String> CONTROL_TYPES = new HashSet<>(Arrays.asList(
            "play", "pause", "stop", "prev", "next", "repeat", "replay", "seek", "speed"
    ));

    private static final Set<String> AI_SETTING_NAMES = new HashSet<>(Arrays.asList(
            "mtran_url", "mtran_key", "llm_url", "llm_key", "llm_model"
    ));

    private ActionRequestPolicy() {
    }

    public static CheckResult validate(Map<String, String> params) {
        return validate(params, false);
    }

    public static CheckResult validate(Map<String, String> params, boolean lite) {
        if (params == null) return CheckResult.error(400, "请求参数不能为空");
        String action = trim(params.get("do"));
        if (action.isEmpty()) return CheckResult.error(400, "缺少 do 参数");

        switch (action) {
            case "push":
                return isBlank(params.get("url")) ? CheckResult.error(400, "push 缺少非空 url 参数") : CheckResult.ok();
            case "search":
                return isBlank(params.get("word")) ? CheckResult.error(400, "search 缺少非空 word 参数") : CheckResult.ok();
            case "danmaku":
                return isBlank(params.get("text")) ? CheckResult.error(400, "danmaku 缺少非空 text 参数") : CheckResult.ok();
            case "file":
                if (isBlank(params.get("path"))) return CheckResult.error(400, "file 缺少非空 path 参数");
                if (classifyFile(params.get("path")) == FileKind.UNSUPPORTED) {
                    return CheckResult.error(400, "不支持的文件类型（仅支持视频/音频、.srt/.ssa/.ass 字幕或 .apk）");
                }
                return CheckResult.ok();
            case "setting":
                String name = params.get("name");
                if (lite && isAiSettingName(name)) {
                    return CheckResult.error(400, LITE_AI_UNSUPPORTED_MSG);
                }
                String text = params.get("text");
                if (text == null) return CheckResult.error(400, "setting 缺少 text 参数");
                boolean allowEmpty = "mtran_key".equals(name) || "llm_key".equals(name);
                if (!allowEmpty && text.trim().isEmpty()) {
                    return CheckResult.error(400, "setting 的 text 不能为空");
                }
                return CheckResult.ok();
            case "refresh":
                String refreshType = params.get("type");
                if (isBlank(refreshType) || !REFRESH_TYPES.contains(refreshType.trim())) {
                    return CheckResult.error(400, "refresh 的 type 不支持（支持 live/detail/player/category/danmaku/subtitle/vod）");
                }
                if (("subtitle".equals(refreshType) || "danmaku".equals(refreshType)) && isBlank(params.get("path"))) {
                    return CheckResult.error(400, "refresh " + refreshType + " 缺少非空 path 参数");
                }
                if ("vod".equals(refreshType) && isBlank(params.get("json"))) {
                    return CheckResult.error(400, "refresh vod 缺少非空 json 参数");
                }
                return CheckResult.ok();
            case "control":
                return validateControl(params);
            case "cast":
                if (isBlank(params.get("config")) || isBlank(params.get("device")) || isBlank(params.get("history"))) {
                    return CheckResult.error(400, "cast 需要非空 config、device、history 三个 JSON 字符串参数");
                }
                return CheckResult.ok();
            case "sync":
                return validateSync(params);
            default:
                return CheckResult.error(400, "不支持的 do 操作: " + action);
        }
    }

    private static CheckResult validateControl(Map<String, String> params) {
        String type = params.get("type") == null ? "" : params.get("type").trim();
        if (type.isEmpty()) return CheckResult.error(400, "control 缺少非空 type 参数");
        if (!CONTROL_TYPES.contains(type)) {
            return CheckResult.error(400, "control 不支持 type: " + type);
        }
        if ("seek".equals(type)) {
            Long position = parsePositionMs(params.get("position"));
            if (position == null) return CheckResult.error(400, "seek 的 position 必须是非负整数毫秒");
        }
        if ("speed".equals(type)) {
            Float speed = parseSpeed(params.get("speed"));
            if (speed == null) return CheckResult.error(400, "speed 必须是 0.1–5.0 范围内的有效数值");
        }
        return CheckResult.ok();
    }

    private static CheckResult validateSync(Map<String, String> params) {
        String type = params.get("type");
        if (!"history".equals(type) && !"keep".equals(type)) {
            return CheckResult.error(400, "sync 的 type 必须为 history 或 keep");
        }
        String mode = params.get("mode") == null ? "0" : params.get("mode").trim();
        if (!"0".equals(mode) && !"1".equals(mode) && !"2".equals(mode)) {
            return CheckResult.error(400, "sync 的 mode 必须为 0、1 或 2");
        }
        boolean receive = "0".equals(mode) || "1".equals(mode);
        boolean send = "0".equals(mode) || "2".equals(mode);
        if (send && isBlank(params.get("device"))) {
            return CheckResult.error(400, "sync 向目标发送时缺少非空 device 参数");
        }
        if (receive && isBlank(params.get("targets"))) {
            return CheckResult.error(400, "sync 接收数据时缺少非空 targets 参数");
        }
        if ("history".equals(type) && receive && isBlank(params.get("config"))) {
            return CheckResult.error(400, "sync history 缺少非空 config 参数");
        }
        if ("keep".equals(type) && receive && isBlank(params.get("configs"))) {
            return CheckResult.error(400, "sync keep 接收数据时缺少非空 configs 参数");
        }
        return CheckResult.ok();
    }

    public static boolean isAiSettingName(String name) {
        return name != null && AI_SETTING_NAMES.contains(name);
    }

    public static FileKind classifyFile(String rawPath) {
        String path = rawPath == null ? "" : rawPath.trim();
        int query = path.indexOf('?');
        if (query >= 0) path = path.substring(0, query);
        int slash = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\'));
        String name = (slash >= 0 ? path.substring(slash + 1) : path).toLowerCase(Locale.ROOT);
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) return FileKind.UNSUPPORTED;
        String ext = name.substring(dot + 1);
        if ("apk".equals(ext)) return FileKind.APK;
        if ("srt".equals(ext) || "ssa".equals(ext) || "ass".equals(ext)) return FileKind.SUBTITLE;
        if (MEDIA_EXTENSIONS.contains(ext)) return FileKind.MEDIA;
        return FileKind.UNSUPPORTED;
    }

    public static Long parsePositionMs(String raw) {
        if (isBlank(raw)) return null;
        try {
            long value = Long.parseLong(raw.trim());
            return value >= 0 ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static Float parseSpeed(String raw) {
        if (isBlank(raw)) return null;
        try {
            float value = Float.parseFloat(raw.trim());
            if (Float.isNaN(value) || Float.isInfinite(value)) return null;
            return value >= MIN_SPEED && value <= MAX_SPEED ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
