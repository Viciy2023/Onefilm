package com.onefilm.android.tv.api.config;

import org.junit.Test;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.SocketTimeoutException;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** 配置加载异常分类：超时必须回传错误，不能被当成用户取消静默吞掉。 */
public class ConfigLoadFailureTest {

    @Test
    public void socketTimeoutIsTimeoutNotCancel() {
        SocketTimeoutException error = new SocketTimeoutException("timeout");
        assertTrue(ConfigLoadFailure.isTimeout(error));
        assertFalse(ConfigLoadFailure.isCanceled(error));
    }

    @Test
    public void wrappedSocketTimeoutIsTimeoutNotCancel() {
        Throwable error = new RuntimeException(new SocketTimeoutException("connect timed out"));
        assertTrue(ConfigLoadFailure.isTimeout(error));
        assertFalse(ConfigLoadFailure.isCanceled(error));
    }

    @Test
    public void interruptedIoWithoutTimeoutIsCancel() {
        InterruptedIOException error = new InterruptedIOException("Canceled");
        assertFalse(ConfigLoadFailure.isTimeout(error));
        assertTrue(ConfigLoadFailure.isCanceled(error));
    }

    @Test
    public void canceledMessageIsCancel() {
        IOException error = new IOException("Canceled");
        assertFalse(ConfigLoadFailure.isTimeout(error));
        assertTrue(ConfigLoadFailure.isCanceled(error));
    }

    @Test
    public void normalNetworkFailureIsNeitherTimeoutNorCancel() {
        IOException error = new IOException("connection refused");
        assertFalse(ConfigLoadFailure.isTimeout(error));
        assertFalse(ConfigLoadFailure.isCanceled(error));
    }
}
