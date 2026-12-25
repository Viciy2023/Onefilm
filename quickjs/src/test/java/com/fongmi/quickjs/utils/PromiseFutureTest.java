package com.fongmi.quickjs.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 纯 JVM 单测：替代 CompletableFuture（API 24）的结果等待容器，确保 LITE API 21–23 可用。
 */
public class PromiseFutureTest {

    @Test
    public void completesWithValueAndWakesWaitingThread() throws Exception {
        PromiseFuture<Object> future = new PromiseFuture<>();
        Thread worker = new Thread(() -> {
            try {
                Thread.sleep(50);
                future.complete("ok-value");
            } catch (InterruptedException ignored) {
            }
        });
        worker.start();
        assertEquals("ok-value", future.get(2, TimeUnit.SECONDS));
        assertTrue(future.isDone());
        assertFalse(future.isCancelled());
    }

    @Test
    public void completesWithNullResultLikeCompletableFuture() throws Exception {
        PromiseFuture<Object> future = new PromiseFuture<>();
        future.complete(null);
        assertNull(future.get());
        assertTrue(future.isDone());
    }

    @Test
    public void exceptionalCompletionThrowsExecutionExceptionWithCause() {
        PromiseFuture<Object> future = new PromiseFuture<>();
        IllegalStateException boom = new IllegalStateException("js error");
        future.completeExceptionally(boom);
        ExecutionException ex = assertThrows(ExecutionException.class, future::get);
        assertEquals(boom, ex.getCause());
    }

    @Test
    public void timeoutBeforeCompletionThrowsTimeoutExceptionThenLaterSucceeds() throws Exception {
        PromiseFuture<Object> future = new PromiseFuture<>();
        assertThrows(TimeoutException.class, () -> future.get(30, TimeUnit.MILLISECONDS));
        assertFalse(future.isDone());
        future.complete(42);
        assertEquals(42, future.get());
    }

    @Test
    public void firstCompletionWinsAndDuplicateCompleteDoesNotOverwrite() {
        PromiseFuture<Object> future = new PromiseFuture<>();
        assertTrue(future.complete("first"));
        assertFalse(future.complete("second"));
        try {
            assertEquals("first", future.get());
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    @Test
    public void cancelWakesWaitingThreadAndMarksCancelled() throws Exception {
        PromiseFuture<Object> future = new PromiseFuture<>();
        AtomicBoolean interruptedOrCancelled = new AtomicBoolean(false);
        Thread t = new Thread(() -> {
            try {
                future.get(5, TimeUnit.SECONDS);
            } catch (Exception e) {
                interruptedOrCancelled.set(true);
            }
        });
        t.start();
        Thread.sleep(50);
        assertTrue(future.cancel(true));
        t.join(1000);
        assertFalse(t.isAlive());
        assertTrue(interruptedOrCancelled.get());
        assertTrue(future.isCancelled());
    }
}
