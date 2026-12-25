package com.fongmi.quickjs.utils;

import java.util.concurrent.CancellationException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * API 1 兼容的单次完成 Promise 容器，用于替代 API 24 的 {@code CompletableFuture}。
 *
 * <p>背景：desugar_jdk_libs_nio:2.1.5 不会改写 {@code java.util.concurrent.CompletableFuture}，
 * 导致 LITE 在 Android 5.x/6.0（API 21–23）上引用即抛 {@code NoClassDefFoundError}。
 * 本类仅依赖 {@link CountDownLatch} 等 JDK 早期类，L8 可直接处理。</p>
 */
public class PromiseFuture<T> implements Future<T> {

    private final CountDownLatch latch = new CountDownLatch(1);
    private final AtomicReference<T> value = new AtomicReference<>();
    private final AtomicReference<Throwable> error = new AtomicReference<>();
    private volatile boolean cancelled;
    private volatile Thread waitingThread;

    public boolean complete(T result) {
        if (isDone()) return false;
        value.set(result);
        latch.countDown();
        return true;
    }

    public boolean completeExceptionally(Throwable cause) {
        if (isDone()) return false;
        error.set(cause != null ? cause : new Exception("Promise failed"));
        latch.countDown();
        return true;
    }

    @Override
    public boolean cancel(boolean mayInterruptIfRunning) {
        if (isDone()) return false;
        cancelled = true;
        latch.countDown();
        Thread t = waitingThread;
        if (mayInterruptIfRunning && t != null) t.interrupt();
        return true;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public boolean isDone() {
        return cancelled || latch.getCount() == 0;
    }

    @Override
    public T get() throws ExecutionException, InterruptedException {
        waitingThread = Thread.currentThread();
        try {
            latch.await();
            return resolve();
        } finally {
            waitingThread = null;
        }
    }

    @Override
    public T get(long timeout, TimeUnit unit) throws InterruptedException, ExecutionException, java.util.concurrent.TimeoutException {
        waitingThread = Thread.currentThread();
        try {
            if (!latch.await(timeout, unit)) throw new java.util.concurrent.TimeoutException();
            return resolve();
        } finally {
            waitingThread = null;
        }
    }

    private T resolve() throws ExecutionException, InterruptedException {
        if (cancelled) throw new CancellationException();
        if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
        Throwable t = error.get();
        if (t != null) throw new ExecutionException(t);
        return value.get();
    }
}
