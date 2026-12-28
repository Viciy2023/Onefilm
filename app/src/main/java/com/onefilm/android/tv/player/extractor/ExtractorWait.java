package com.onefilm.android.tv.player.extractor;

/** 带超时与中断响应的提取器等待循环（替代无界 while 自旋，协程/线程取消时可及时退出）。 */
public final class ExtractorWait {

    public interface Condition {
        boolean ready();
    }

    private ExtractorWait() {
    }

    public static boolean await(Condition condition, long timeoutMs, long intervalMs) {
        if (condition == null) return false;
        long deadline = System.currentTimeMillis() + Math.max(1L, timeoutMs);
        while (!Thread.currentThread().isInterrupted()) {
            if (condition.ready()) return true;
            long remaining = deadline - System.currentTimeMillis();
            if (remaining <= 0L) return false;
            try {
                Thread.sleep(Math.min(Math.max(1L, intervalMs), remaining));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return false;
    }
}
