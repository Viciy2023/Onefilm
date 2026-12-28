package com.onefilm.android.tv.server.process;

import java.net.URI;
import java.util.Locale;

/**
 * 9978 /action 安全策略（防网页 CSRF 或跨站伪造请求触发推送起播与配置写入）：
 * - 所有 /action 控制动作只允许 POST（挡掉 <img src="/action?do=push..."> GET CSRF）；
 * - 携带 Origin 时必须与请求 Host 同源；Origin 为空或 "null" 时若带 Referer 则校验 Referer 同源；
 * - 浏览器跨站表单/fetch POST 均携带攻击源 Origin，会被拒绝；无 Origin/Referer 的本机/脚本 POST 仍兼容。
 */
public final class ActionSecurityPolicy {
    private ActionSecurityPolicy() {
    }

    public static boolean isActionAllowed(String method, String origin, String referer, String host) {
        if (method == null || !"POST".equalsIgnoreCase(method)) return false;
        String o = origin == null ? "" : origin.trim();
        if (!o.isEmpty()) {
            if ("null".equalsIgnoreCase(o)) return false;
            return sameHostPort(o, host);
        }
        String r = referer == null ? "" : referer.trim();
        if (!r.isEmpty()) {
            return sameHostPort(r, host);
        }
        // 无 Origin/Referer 的非浏览器客户端（本机脚本、ADB 验证脚本）仍可用 POST 调用
        return true;
    }

    private static boolean sameHostPort(String raw, String hostHeader) {
        if (hostHeader == null || hostHeader.trim().isEmpty()) return false;
        try {
            URI uri = URI.create(raw);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.US);
            if (!"http".equals(scheme) && !"https".equals(scheme)) return false;
            String h = uri.getHost();
            if (h == null || h.isEmpty()) return false;
            // java.net.URI 对 IPv6 host 返回带 [] 的形式，与下方解析后的裸地址统一
            if (h.startsWith("[") && h.endsWith("]")) h = h.substring(1, h.length() - 1);
            int p = uri.getPort() > 0 ? uri.getPort() : ("https".equals(scheme) ? 443 : 80);

            String hh = hostHeader.trim();
            String expectedHost;
            int expectedPort = 80;
            if (hh.startsWith("[")) {
                int end = hh.indexOf(']');
                if (end < 0) return false;
                expectedHost = hh.substring(1, end);
                String rest = hh.substring(end + 1);
                if (rest.startsWith(":")) expectedPort = Integer.parseInt(rest.substring(1));
            } else {
                int colon = hh.lastIndexOf(':');
                if (colon > 0 && hh.indexOf(':') == colon) {
                    expectedHost = hh.substring(0, colon);
                    expectedPort = Integer.parseInt(hh.substring(colon + 1));
                } else {
                    expectedHost = hh;
                }
            }
            return h.equalsIgnoreCase(expectedHost) && p == expectedPort;
        } catch (Exception e) {
            return false;
        }
    }
}
