package com.onefilm.android.tv.server;

import android.os.Looper;

import com.onefilm.android.tv.App;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 在 HTTP 后台线程投递任务到 Android 主线程执行并用 CountDownLatch 等待结果。
 * 仅使用 API 1 并发类（不用 CompletableFuture），LITE minSdk 21 安全。
 */
public final class MainThreadExecutor {

    public interface Task<T> {
        T run() throws Exception;
    }

    private MainThreadExecutor() {
    }

    public static <T> T await(long timeoutMs, Task<T> task) throws Exception {
        if (task == null) throw new IllegalArgumentException("task is null");
        if (Looper.myLooper() == Looper.getMainLooper()) {
            return task.run();
        }
        if (App.get() == null) throw new IllegalStateException("App is not initialized");

        final CountDownLatch latch = new CountDownLatch(1);
        final AtomicReference<T> value = new AtomicReference<>();
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        App.post(new Runnable() {
            @Override
            public void run() {
                try {
                    value.set(task.run());
                } catch (Throwable t) {
                    failure.set(t);
                } finally {
                    latch.countDown();
                }
            }
        });

        try {
            if (!latch.await(timeoutMs, TimeUnit.MILLISECONDS)) {
                throw new TimeoutException("main thread task timed out after " + timeoutMs + "ms");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw e;
        }
        Throwable error = failure.get();
        if (error != null) {
            if (error instanceof Exception) throw (Exception) error;
            throw new RuntimeException(error);
        }
        return value.get();
    }
}
