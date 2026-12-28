package com.onefilm.android.tv.ui.activity;

import java.net.URI;
import java.util.List;
import java.util.Locale;

/**
 * WebLoginActivity 的协议与 Cookie 域名校验纯逻辑。
 */
public final class WebLoginSecurity {

    private WebLoginSecurity() {
    }

    /** tv-spider://close 或 tv-spider:///close 精确匹配才算关闭指令，拒绝 contains("close") 模糊匹配。 */
    public static boolean isCloseCommand(String host, String path) {
        if ("close".equalsIgnoreCase(host)) return true;
        return path != null && ("/close".equalsIgnoreCase(path) || "close".equalsIgnoreCase(path));
    }

    /** 判断 url 的 host 是否属于目标网盘域名列表（自身或其真实子域名），防止把 SSO/第三方中间页 Cookie 写进存储。 */
    public static boolean isUrlUnderAllowedDomains(String url, List<String> cookieUrls) {
        String host = hostOf(url);
        if (host == null || cookieUrls == null) return false;
        String h = host.toLowerCase(Locale.ROOT);
        for (String allowedUrl : cookieUrls) {
            String allowedHost = hostOf(allowedUrl);
            if (allowedHost == null) continue;
            String a = allowedHost.toLowerCase(Locale.ROOT);
            if (h.equals(a) || h.endsWith("." + a)) return true;
        }
        return false;
    }

    private static String hostOf(String url) {
        if (url == null || url.isEmpty()) return null;
        try {
            String host = new URI(url).getHost();
            if (host != null && !host.isEmpty()) return host;
        } catch (Exception ignored) {
        }
        try {
            return new java.net.URL(url).getHost();
        } catch (Exception e) {
            return null;
        }
    }
}
