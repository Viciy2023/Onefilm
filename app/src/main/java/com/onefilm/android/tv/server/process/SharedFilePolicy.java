package com.onefilm.android.tv.server.process;

import java.io.File;
import java.io.IOException;

/**
 * 9978 本地文件接口（/file、/upload、/del* 等）的安全策略纯函数。
 *
 * 规则：
 * - 读取（/file）仅允许 GET/HEAD；上传、新建、删除一律仅允许 POST，防止局域网 GET 诱导删文件；
 * - 所有解析后的文件必须落在共享存储根目录（Environment.getExternalStorageDirectory()）内，
 *   取消 127.0.0.1 回环来源特权，防止同机其它 App 借宿主读取 /data/data 私有文件。
 */
public final class SharedFilePolicy {

    public static final int MAX_ZIP_ENTRIES = 500;
    public static final long MAX_ZIP_BYTES = 2L * 1024 * 1024 * 1024L;

    private SharedFilePolicy() {
    }

    /** 文件写接口统一安全策略：必须 POST，且 Origin/Referer 同源（规则与 /action 完全一致）。 */
    public static boolean isWriteAllowed(String method, String origin, String referer, String host) {
        return ActionSecurityPolicy.isActionAllowed(method, origin, referer, host);
    }

    public static boolean isMethodAllowed(String url, String method) {
        if (url == null || method == null) return false;
        String m = method.toUpperCase(java.util.Locale.ROOT);
        if (url.equals("/file") || url.startsWith("/file/")) {
            return "GET".equals(m) || "HEAD".equals(m);
        }
        return "POST".equals(m);
    }

    public static File resolveInsideRoot(File root, String rawPath) throws IOException {
        if (root == null) throw new SecurityException("Storage root unavailable");
        String path = (rawPath == null ? "" : rawPath).trim();
        if (path.startsWith("file://")) path = path.substring(7);
        else if (path.startsWith("file:/")) path = path.substring(6);

        File rootCanonical = root.getCanonicalFile();
        // 优先按共享根目录相对路径解析；不存在时才按绝对路径尝试，但无论如何必须仍在 root 内
        File byRoot = new File(rootCanonical, stripLeadingSlash(path));
        File candidate = byRoot.exists() ? byRoot : new File(path);
        File target = candidate.getCanonicalFile();
        if (!target.toPath().startsWith(rootCanonical.toPath())) {
            throw new SecurityException("Path outside shared storage");
        }
        return target;
    }

    private static String stripLeadingSlash(String s) {
        String out = s;
        while (out.startsWith("/") || out.startsWith("\\")) out = out.substring(1);
        return out;
    }
}
