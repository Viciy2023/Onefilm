package com.onefilm.android.tv.api.config;

import java.io.InterruptedIOException;
import java.net.SocketTimeoutException;
import java.util.Locale;

/**
 * 配置加载异常分类。
 *
 * <p>Android 的 {@link SocketTimeoutException} 是 {@link InterruptedIOException} 的子类，
 * 不能把所有 {@link InterruptedIOException} 都当成“用户取消”，否则连接/读取超时会被静默吞掉，
 * 界面一直停在加载中。
 */
public final class ConfigLoadFailure {

    private ConfigLoadFailure() {
    }

    public static boolean isTimeout(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof SocketTimeoutException) return true;
            if (t instanceof InterruptedIOException) {
                String message = t.getMessage();
                if (message != null) {
                    String lower = message.toLowerCase(Locale.US);
                    if (lower.contains("timeout") || lower.contains("timed out")) return true;
                }
            }
        }
        return false;
    }

    public static boolean isCanceled(Throwable error) {
        if (isTimeout(error)) return false;
        for (Throwable t = error; t != null; t = t.getCause()) {
            if ("Canceled".equalsIgnoreCase(t.getMessage())) return true;
            if (t instanceof InterruptedException) return true;
            if (t instanceof InterruptedIOException) return true;
        }
        return false;
    }
}
