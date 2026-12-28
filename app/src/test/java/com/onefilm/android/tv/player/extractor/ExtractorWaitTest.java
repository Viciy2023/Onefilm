package com.onefilm.android.tv.player.extractor;

import org.junit.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** D21：线路提取器等待核心绑定超时保护（杜绝 bindService 失败后无限自旋卡死）。 */
public class ExtractorWaitTest {

    @Test
    public void neverReadyConditionTimesOutPromptlyInsteadOfInfiniteSpin() {
        long start = System.currentTimeMillis();
        boolean ok = ExtractorWait.await(() -> false, 150L, 20L);
        long cost = System.currentTimeMillis() - start;
        assertFalse(ok);
        assertTrue("超时必须在合理时间返回（实测 " + cost + "ms）", cost >= 100L && cost < 2000L);
    }

    @Test
    public void readyConditionReturnsTrueBeforeTimeout() {
        AtomicInteger polls = new AtomicInteger(0);
        boolean ok = ExtractorWait.await(() -> polls.incrementAndGet() >= 3, 2_000L, 5L);
        assertTrue(ok);
    }

    @Test
    public void interruptedThreadAbortsWaiting() {
        Thread.currentThread().interrupt();
        try {
            assertFalse(ExtractorWait.await(() -> false, 5_000L, 50L));
        } finally {
            Thread.interrupted(); // 清除测试线程中断标志，避免影响后续用例
        }
    }
}
