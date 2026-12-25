package com.onefilm.android.tv.api.loader;

import com.onefilm.android.tv.App;
import com.fongmi.quickjs.crawler.Loader;
import com.fongmi.quickjs.utils.Module;
import com.github.catvod.crawler.Spider;
import com.github.catvod.crawler.SpiderNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public class JsLoader {

    /** 回收时保留最近这段时间内被使用过的引擎，避免掐断正在进行的详情/播放调用。 */
    private static final long RETAIN_GRACE_MS = 5_000L;

    /** 单站点释放的保护窗口：刚被取用过的引擎先不销毁（可能在跑详情/播放）。 */
    private static final long RELEASE_GRACE_MS = 150L;

    private final ConcurrentHashMap<String, Spider> spiders;
    private final ConcurrentHashMap<String, Long> lastAccess;
    private final Loader loader;
    /** 专用 JS 销毁线程池（固定 2 个 daemon 线程）：替代共享 Task 池与单线程 scheduler，杜绝卡死公共后台任务。 */
    private final ExecutorService destroyExecutor;
    private volatile String recent;

    public JsLoader() {
        spiders = new ConcurrentHashMap<>();
        lastAccess = new ConcurrentHashMap<>();
        loader = new Loader();
        AtomicInteger seq = new AtomicInteger();
        destroyExecutor = Executors.newFixedThreadPool(2, r -> {
            Thread t = new Thread(r, "quickjs-destroy-" + seq.incrementAndGet());
            t.setDaemon(true);
            return t;
        });
    }

    private void destroyAsync(Spider spider) {
        if (spider == null) return;
        destroyExecutor.execute(() -> {
            try {
                spider.destroy();
            } catch (Throwable e) {
                e.printStackTrace();
            }
        });
    }

    public void clear() {
        List<Spider> toDestroy = new ArrayList<>(spiders.values());
        spiders.clear();
        lastAccess.clear();
        recent = null;
        Module.get().clear();
        for (Spider s : toDestroy) destroyAsync(s);
    }

    public void setRecent(String recent) {
        this.recent = recent;
    }

    public Spider getSpider(String key, String api, String ext, String jar) {
        lastAccess.put(key, System.currentTimeMillis());
        return spiders.computeIfAbsent(key, k -> {
            Spider spider = null;
            try {
                spider = loader.spider(api, BaseLoader.get().dex(jar));
                spider.siteKey = key;
                spider.init(App.get(), ext);
                return spider;
            } catch (Throwable e) {
                // init 失败时引擎可能已经建好（QuickJS 上下文 + 定时器线程），
                // 必须销毁，否则每次失败都会泄漏约 7MB native 内存。
                android.util.Log.w("JsLoader", "init failed: " + key, e);
                if (spider != null) destroyAsync(spider);
                return new SpiderNull();
            }
        });
    }

    public Object[] proxy(Map<String, String> params) throws Exception {
        if (recent == null) return null;
        Spider spider = spiders.get(recent);
        return spider != null ? spider.proxy(params) : null;
    }

    /**
     * 回收不在保留集合内的 JS 引擎。
     *
     * <p>聚合搜索会为每个 JS 站点建立一个 QuickJS 运行时（单站点约 7MB），搜索结束后
     * 这些运行时不再使用却一直常驻，2GB 设备上可达 600MB+。这里只保留首页站点与最近
     * 使用的站点，其余销毁；用户点开某个站点的结果时 {@link #getSpider} 会按需重建该
     * 站点引擎（JS 源码命中 Module 缓存，不走网络）。
     *
     * @return 实际销毁的引擎数量
     */
    public int retain(Collection<String> keepKeys) {
        int released = 0;
        List<Spider> toDestroy = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (String key : new ArrayList<>(spiders.keySet())) {
            if (keepKeys != null && keepKeys.contains(key)) continue;
            if (recent != null && recent.equals(key)) continue;
            Long used = lastAccess.get(key);
            // 最近 20 秒内被取用过（可能在跑详情/播放/proxy），本轮先保留。
            if (used != null && now - used < RETAIN_GRACE_MS) continue;
            Spider spider = spiders.remove(key);
            lastAccess.remove(key);
            if (spider == null) continue;
            released++;
            toDestroy.add(spider);
        }
        for (Spider s : toDestroy) destroyAsync(s);
        android.util.Log.i("JsLoader", "retain released=" + released + " kept=" + spiders.size());
        return released;
    }

    /**
     * 释放单个站点的引擎（方案 B）。
     *
     * <p>聚合搜索里每个 JS 站点只会被调用一次，搜索返回后它的引擎就用不到了，
     * 立刻销毁可以把搜索期峰值从「站点总数 × 7MB」压到「并发数 × 7MB」。
     * 用户随后点开该站点结果时，{@link #getSpider} 会按需重建。
     *
     * @return 是否真的销毁了一个引擎
     */
    /** 强制释放：跳过保护窗口，用于超时站点的兜底回收。 */
    public boolean forceRelease(String key) {
        if (key == null || key.isEmpty()) return false;
        Spider spider = spiders.remove(key);
        lastAccess.remove(key);
        if (spider == null) return false;
        destroyAsync(spider);
        return true;
    }

    public boolean release(String key) {
        if (key == null || key.isEmpty()) return false;
        // 正在被界面使用的站点不回收（详情/播放刚点开）。
        if (key.equals(recent)) return false;
        Long used = lastAccess.get(key);
        // 刚被取用过（可能正在跑详情/播放），先留着，交给后续的批量回收。
        if (used != null && System.currentTimeMillis() - used < RELEASE_GRACE_MS) return false;
        Spider spider = spiders.remove(key);
        lastAccess.remove(key);
        if (spider == null) return false;
        destroyAsync(spider);
        return true;
    }
}
