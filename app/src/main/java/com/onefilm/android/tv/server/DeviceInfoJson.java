package com.onefilm.android.tv.server;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.onefilm.android.tv.App;
import com.onefilm.android.tv.BuildConfig;
import com.onefilm.android.tv.bean.Device;

/**
 * /device 统一 JSON 契约：保留原 Device（uuid/id/ip/type/name 等）字段兼容 Device.objectFrom，
 * 并补充 name/ip/uuid/type/platform/version/capabilities。
 * buildJson / platformFor / capabilitiesFor 为纯 JVM 逻辑（仅依赖 Gson），可直接本地单测。
 */
public final class DeviceInfoJson {

    private DeviceInfoJson() {
    }

    public static String platformFor(String packageName, int deviceType) {
        String pkg = packageName == null ? "" : packageName;
        if (pkg.endsWith(".lite")) return "lite";
        if (pkg.contains(".mobile") || deviceType == 1) return "android-mobile";
        return "android-tv";
    }

    public static JsonObject capabilitiesFor(String packageName) {
        boolean lite = packageName != null && packageName.endsWith(".lite");
        JsonObject capabilities = new JsonObject();
        capabilities.addProperty("aiSubtitle", !lite);
        capabilities.addProperty("danmaku", true);
        capabilities.addProperty("filePlay", true);
        return capabilities;
    }

    public static String buildJson(String deviceJson, String packageName, String version, String httpAddress) {
        JsonObject obj = new JsonObject();
        if (deviceJson != null && deviceJson.trim().length() > 0) {
            try {
                JsonElement parsed = JsonParser.parseString(deviceJson);
                if (parsed != null && parsed.isJsonObject()) obj = parsed.getAsJsonObject();
            } catch (Throwable ignored) {
            }
        }

        String name = getString(obj, "name", "");
        String uuid = getString(obj, "uuid", "");
        String ip = httpAddress != null && httpAddress.length() > 0 ? httpAddress : getString(obj, "ip", "");
        int type = getInt(obj, "type", packageName != null && packageName.contains(".mobile") ? 1 : 0);

        obj.addProperty("name", name);
        obj.addProperty("ip", ip);
        obj.addProperty("uuid", uuid);
        obj.addProperty("type", type);
        obj.addProperty("platform", platformFor(packageName, type));
        obj.addProperty("version", version == null ? "" : version);
        obj.add("capabilities", capabilitiesFor(packageName));
        return obj.toString();
    }

    private static String getString(JsonObject obj, String key, String fallback) {
        try {
            JsonElement el = obj.get(key);
            return el != null && !el.isJsonNull() && el.isJsonPrimitive() ? el.getAsString() : fallback;
        } catch (Throwable e) {
            return fallback;
        }
    }

    private static int getInt(JsonObject obj, String key, int fallback) {
        try {
            JsonElement el = obj.get(key);
            return el != null && !el.isJsonNull() && el.isJsonPrimitive() ? el.getAsInt() : fallback;
        } catch (Throwable e) {
            return fallback;
        }
    }

    /** Android 运行期入口（不要在纯 JVM 单测中调用，内部读取 Device/App）。 */
    public static String current() {
        Device device = Device.get();
        String pkg = "";
        try {
            if (App.get() != null && App.get().getPackageName() != null) pkg = App.get().getPackageName();
        } catch (Throwable ignored) {
        }
        String version = "";
        try {
            version = BuildConfig.VERSION_NAME;
        } catch (Throwable ignored) {
        }
        return buildJson(device.toString(), pkg, version, device.getIp());
    }
}
