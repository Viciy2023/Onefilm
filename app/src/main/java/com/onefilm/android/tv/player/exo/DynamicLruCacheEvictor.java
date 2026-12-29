package com.onefilm.android.tv.player.exo;

import androidx.annotation.NonNull;
import androidx.media3.datasource.cache.Cache;
import androidx.media3.datasource.cache.CacheEvictor;
import androidx.media3.datasource.cache.CacheSpan;

import java.util.Map;
import java.util.TreeMap;

/**
 * 动态 LRU 缓存淘汰器：容量上限每次实时读取（支持设置页运行时调大小立即生效，无需冷启动重建 SimpleCache 单例）。
 * 纯公开 Cache/CacheSpan API 实现，不依赖反射私有字段。
 */
public final class DynamicLruCacheEvictor implements CacheEvictor {

    public interface LimitProvider {
        long maxBytes();
    }

    private final LimitProvider limitProvider;
    private final TreeMap<Long, CacheSpan> oldestFirst = new TreeMap<>();
    private long counter = 0L;

    public DynamicLruCacheEvictor(LimitProvider limitProvider) {
        this.limitProvider = limitProvider;
    }

    public void trimNow(Cache cache) {
        if (cache == null) return;
        synchronized (this) {
            // 立即对当前已缓存 span 做一次超限清理
            for (String key : cache.getKeys().toArray(new String[0])) {
                for (CacheSpan span : cache.getCachedSpans(key)) {
                    long last = span.lastTouchTimestamp > 0 ? span.lastTouchTimestamp : (System.currentTimeMillis() - (++counter));
                    oldestFirst.put(last * 1000003L + Math.abs(span.position % 1000003L), span);
                }
            }
            trimOverLimit(cache);
        }
    }

    private void trimOverLimit(Cache cache) {
        long limit = limitProvider.maxBytes();
        while (!oldestFirst.isEmpty() && cache.getCacheSpace() > limit) {
            Map.Entry<Long, CacheSpan> oldest = oldestFirst.pollFirstEntry();
            if (oldest != null && oldest.getValue().file == null) continue;
            try {
                if (oldest != null) cache.removeSpan(oldest.getValue());
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public boolean requiresCacheSpanTouches() {
        return true;
    }

    @Override
    public void onCacheInitialized() {
        // spans 由后续回调逐个填充
    }

    @Override
    public void onStartFile(@NonNull Cache cache, @NonNull String key, long position, long length) {
    }

    @Override
    public synchronized void onSpanAdded(@NonNull Cache cache, @NonNull CacheSpan span) {
        long now = System.currentTimeMillis();
        oldestFirst.put(now * 1000003L + (counter++ % 1000003L), span);
        trimOverLimit(cache);
    }

    @Override
    public synchronized void onSpanRemoved(@NonNull Cache cache, @NonNull CacheSpan span) {
        oldestFirst.entrySet().removeIf(e -> e.getValue().equals(span));
    }

    @Override
    public synchronized void onSpanTouched(@NonNull Cache cache, @NonNull CacheSpan oldSpan, @NonNull CacheSpan newSpan) {
        oldestFirst.entrySet().removeIf(e -> e.getValue().equals(oldSpan));
        oldestFirst.put(System.currentTimeMillis() * 1000003L + (counter++ % 1000003L), newSpan);
        trimOverLimit(cache);
    }
}
