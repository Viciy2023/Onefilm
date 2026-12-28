package com.onefilm.android.tv.utils;

import com.github.catvod.net.OkHttp;
import com.onefilm.android.tv.BuildConfig;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Reads the R2-hosted update manifest.
 *
 * Manifest format follows the existing OneTV/GitHub release contract:
 * {
 *   "versionCode": 2,
 *   "tag_name": "v0.1.1",
 *   "assets": [{ "name": "OneFilm-TV-v0.1.1-arm64-v8a.apk",
 *                "browser_download_url": "https://onefilmapk.../....apk" }],
 *   "body": "release notes"
 * }
 *
 * Both the manifest and the APKs live on Cloudflare R2 so in-app updates do not
 * depend on GitHub download speed; GitHub Releases stay the public download page.
 */
public final class UpdateManifest {

    private UpdateManifest() {
    }

    public static Info fetch() throws Exception {
        return parse(OkHttp.string(BuildConfig.UPDATE_STABLE_URL));
    }

    public static Info parse(String json) throws Exception {
        JSONObject object = new JSONObject(json);
        String version = object.optString("versionName", "").trim();
        if (version.isEmpty()) version = object.optString("tag_name", "").trim();
        if (version.startsWith("v") || version.startsWith("V")) version = version.substring(1);
        int code = object.optInt("versionCode", object.optInt("code", 0));
        String notes = object.optString("body", object.optString("desc", "")).trim();
        String url = pickDownloadUrl(object);
        if (url.isEmpty()) throw new IllegalStateException("更新清单缺少当前客户端对应 APK 下载地址");
        return new Info(version, code, notes, url);
    }

    private static String pickDownloadUrl(JSONObject object) {
        String abi = android.os.Process.is64Bit() ? "arm64" : "armeabi";
        // LITE 的 BuildConfig.FLAVOR 为 leanback，必须靠 APPLICATION_ID 识别本端标识
        boolean isLite = BuildConfig.APPLICATION_ID != null && BuildConfig.APPLICATION_ID.endsWith(".lite");
        String flavor = isLite ? "lite" : (BuildConfig.FLAVOR.equals("leanback") ? "tv" : BuildConfig.FLAVOR);
        JSONArray assets = object.optJSONArray("assets");
        if (assets != null) {
            java.util.List<String> names = new java.util.ArrayList<>();
            java.util.List<String> urls = new java.util.ArrayList<>();
            for (int i = 0; i < assets.length(); i++) {
                JSONObject asset = assets.optJSONObject(i);
                if (asset == null) continue;
                String url = asset.optString("browser_download_url", asset.optString("url", "")).trim();
                String name = asset.optString("name", "").toLowerCase(java.util.Locale.ROOT);
                names.add(name);
                urls.add(url);
            }
            // 严格限定本端 flavor，绝不跨端兜底（跨 flavor 包名不同会装成第二个 App 并循环提示更新）
            return pickBestUrl(names, urls, flavor, abi);
        }
        // 兼容无 assets 数组的老格式清单：直接 url 字段需校验非空 https（老格式由用户自定义单包接口使用）
        String direct = object.optString("url", object.optString("apkUrl", "")).trim();
        return isHttps(direct) ? direct : "";
    }

    /**
     * 纯函数挑包（便于 JVM 单测）：仅在同 flavor 资产中选择，优先精确 ABI，其次同 flavor 其它 ABI 向下兼容；
     * 同 flavor 找不到则返回空串。
     */
    public static String pickBestUrl(java.util.List<String> names, java.util.List<String> urls, String flavor, String abi) {
        if (names == null || urls == null || flavor == null || abi == null) return "";
        String sameFlavorFallback = "";
        int count = Math.min(names.size(), urls.size());
        for (int i = 0; i < count; i++) {
            String name = names.get(i);
            String url = urls.get(i);
            if (name == null || !isHttps(url)) continue;
            String lower = name.toLowerCase(java.util.Locale.ROOT);
            if (!matchesFlavor(lower, flavor)) continue;
            if (lower.contains(abi)) return url;
            if (sameFlavorFallback.isEmpty()) sameFlavorFallback = url;
        }
        return sameFlavorFallback;
    }

    private static boolean matchesFlavor(String name, String flavor) {
        if ("tv".equals(flavor)) {
            // TV 名形如 onefilm-tv-...；排除误含 tv 字样但明确为手机/LITE 的资产
            return name.contains("tv") && !name.contains("mobile") && !name.contains("lite");
        }
        return name.contains(flavor.toLowerCase(java.util.Locale.ROOT));
    }

    private static boolean isHttps(String url) {
        return url != null && url.startsWith("https://");
    }

    public static boolean isNewer(Info info) {
        if (info == null) return false;
        if (info.code > 0) return info.code > BuildConfig.VERSION_CODE;
        return compareVersion(info.version, BuildConfig.VERSION_NAME) > 0;
    }

    private static int compareVersion(String left, String right) {
        String[] a = left.split("[^0-9]+");
        String[] b = right.split("[^0-9]+");
        int count = Math.max(a.length, b.length);
        for (int i = 0; i < count; i++) {
            int x = i < a.length && !a[i].isEmpty() ? Integer.parseInt(a[i]) : 0;
            int y = i < b.length && !b[i].isEmpty() ? Integer.parseInt(b[i]) : 0;
            if (x != y) return Integer.compare(x, y);
        }
        return 0;
    }

    public static final class Info {
        public final String version;
        public final int code;
        public final String notes;
        public final String url;

        Info(String version, int code, String notes, String url) {
            this.version = version;
            this.code = code;
            this.notes = notes;
            this.url = url;
        }
    }
}
