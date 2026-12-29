package com.onefilm.android.tv.player.extractor;

import android.net.Uri;

import com.onefilm.android.tv.App;
import com.onefilm.android.tv.bean.Episode;
import com.onefilm.android.tv.bean.Flag;
import com.onefilm.android.tv.bean.Result;
import com.onefilm.android.tv.bean.Vod;
import com.onefilm.android.tv.utils.Notify;
import com.onefilm.android.tv.utils.Task;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

public class Source {

    private final List<Extractor> extractors;

    public Source() {
        extractors = new ArrayList<>();
        extractors.add(new Force());
        extractors.add(new JianPian());
        extractors.add(new Push());
        extractors.add(new Strm());
        extractors.add(new Thunder());
        extractors.add(new TVBus());
        extractors.add(new Video());
        extractors.add(new YouTube());
    }

    public static Source get() {
        return Loader.INSTANCE;
    }

    private Extractor getExtractor(Uri uri) {
        return extractors.stream().filter(extractor -> extractor.match(uri)).findFirst().orElse(null);
    }

    private void addCallable(Iterator<Episode> iterator, List<Callable<List<Episode>>> items) {
        String url = iterator.next().getUrl();
        if (Thunder.Parser.match(url)) {
            items.add(Thunder.Parser.get(url));
            iterator.remove();
        } else if (YouTube.Parser.match(url)) {
            items.add(YouTube.Parser.get(url));
            iterator.remove();
        }
    }

    public void parse(Vod vod) throws Exception {
        try (ExecutorService executor = Executors.newCachedThreadPool()) {
            for (Flag flag : vod.getFlags()) {
                List<Callable<List<Episode>>> items = new ArrayList<>();
                Iterator<Episode> iterator = flag.getEpisodes().iterator();
                while (iterator.hasNext()) addCallable(iterator, items);
                for (Future<List<Episode>> future : executor.invokeAll(items, 30, TimeUnit.SECONDS)) {
                    try {
                        flag.getEpisodes().addAll(future.get());
                    } catch (CancellationException ignored) {
                    }
                }
            }
        }
    }

    private static volatile long lastLiteProtocolNoticeAt;

    static boolean isLiteUnsupportedProtocol(String url) {
        if (url == null) return false;
        String lower = url.toLowerCase(java.util.Locale.ROOT).trim();
        return lower.startsWith("magnet:") || lower.startsWith("ed2k:") || lower.startsWith("thunder:")
                || lower.startsWith("tvbus:") || lower.startsWith("smb:");
    }

    public String fetch(Result result) throws Exception {
        Uri uri = result.getUrl().uri();
        String url = result.getUrl().v();
        // 仅 LITE（无迅雷/TVBus 内核）遇到磁力/ed2k/tvbus/smb 原始链接时给明确提示（节流 10s）并抛错，不再原样喂 Exo 空重试；TV/Mobile 不受影响。
        if (App.get().getPackageName().endsWith(".lite") && isLiteUnsupportedProtocol(url)) {
            long now = System.currentTimeMillis();
            if (now - lastLiteProtocolNoticeAt > 10_000L) {
                lastLiteProtocolNoticeAt = now;
                App.post(() -> Notify.show("LITE 精简版不支持迅雷/磁力/电驴/tvbus/smb 协议解析"));
            }
            throw new com.onefilm.android.tv.exception.ExtractException("LITE 精简版不支持该协议: " + uri.getScheme());
        }
        Extractor extractor = getExtractor(uri);
        if (extractor != null) result.setParse(0);
        if (extractor instanceof Video) result.setParse(1);
        return extractor == null ? url : extractor.fetch(result);
    }

    public void stop() {
        if (extractors == null) return;
        extractors.forEach(Extractor::stop);
    }

    public void exit() {
        if (extractors == null) return;
        Task.execute(() -> extractors.forEach(Extractor::exit));
    }

    public interface Extractor {

        default String fetch(Result result) throws Exception {
            return fetch(result.getUrl().v());
        }

        String fetch(String url) throws Exception;

        boolean match(Uri uri);

        void stop();

        void exit();
    }

    private static class Loader {
        static volatile Source INSTANCE = new Source();
    }
}
