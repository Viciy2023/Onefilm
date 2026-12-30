package com.onefilm.android.tv.player.parse;

import android.text.TextUtils;

import com.onefilm.android.tv.App;
import com.onefilm.android.tv.Constant;
import com.onefilm.android.tv.api.config.VodConfig;
import com.onefilm.android.tv.api.loader.BaseLoader;
import com.onefilm.android.tv.bean.Parse;
import com.onefilm.android.tv.bean.Result;
import com.onefilm.android.tv.impl.ParseCallback;
import com.onefilm.android.tv.server.Server;
import com.onefilm.android.tv.ui.custom.CustomWebView;
import com.onefilm.android.tv.utils.Task;
import com.onefilm.android.tv.utils.UrlUtil;
import com.onefilm.android.tv.utils.WebViewUtil;
import com.github.catvod.net.OkHttp;
import com.github.catvod.utils.Json;
import com.github.catvod.utils.Util;
import com.google.common.net.HttpHeaders;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import okhttp3.Response;

public class ParseJob implements ParseCallback {

    /** 同一解析任务同时存活的嗅探 WebView 上限（含根实例），防老盒子多实例并发 OOM。 */
    private static final int MAX_SNIFF_WEBVIEWS = 6;

    private final AtomicBoolean done = new AtomicBoolean();
    private final List<CustomWebView> webViews = java.util.Collections.synchronizedList(new ArrayList<>());
    private ExecutorService executor;
    private ExecutorService infinite;
    private ParseCallback callback;
    private Parse parse;

    private final CustomWebView.SpawnListener spawnListener = child -> {
        if (done.get() || child == null) return false;
        synchronized (webViews) {
            int alive = 0;
            for (CustomWebView item : webViews) if (item != null && !item.isDestroyed()) alive++;
            if (alive >= MAX_SNIFF_WEBVIEWS) return false;
            webViews.add(child);
            return true;
        }
    };

    private ParseJob(ParseCallback callback) {
        this.executor = Executors.newSingleThreadExecutor();
        this.infinite = Executors.newCachedThreadPool();
        this.callback = callback;
    }

    public static ParseJob create(ParseCallback callback) {
        return new ParseJob(callback);
    }

    public ParseJob start(Result result, boolean useParse) {
        setParse(result, useParse);
        execute(result);
        return this;
    }

    private void setParse(Result result, boolean useParse) {
        if (useParse) parse = VodConfig.get().getParse();
        if (result.getPlayUrl().startsWith("json:")) parse = Parse.get(1, result.getPlayUrl().substring(5));
        if (result.getPlayUrl().startsWith("parse:")) parse = VodConfig.get().getParse(result.getPlayUrl().substring(6));
        if (parse == null || parse.isEmpty()) parse = Parse.get(0, result.getPlayUrl());
        parse.setHeader(result.getHeader());
        parse.setClick(getClick(result));
    }

    private String getClick(Result result) {
        String click = VodConfig.get().getSite(result.getKey()).getClick();
        if (!TextUtils.isEmpty(click)) return click;
        return result.getClick();
    }

    private void execute(Result result) {
        Future<?> task = executor.submit(getTask(result));
        Task.schedule(() -> {
            if (task.cancel(true)) onParseError();
        }, Constant.TIMEOUT_PARSE_DEF, TimeUnit.MILLISECONDS);
    }

    private Runnable getTask(Result result) {
        return () -> {
            try {
                String webUrl = result.getUrl().v();
                if (tryMgtvDirect(result, webUrl)) return;
                doInBackground(result.getKey(), webUrl, result.getFlag());
            } catch (Throwable e) {
                onParseError();
            }
        };
    }

    /**
     * 芒果 TV 网页地址优先走官方签名接口直连（约 1.3s 出官方 CDN 流），避免第三方 jx 池轮询十几秒；
     * VIP 专享无免费流或失败时返回 false，继续走原配置的解析流程兜底。
     */
    private boolean tryMgtvDirect(Result result, String webUrl) {
        try {
            String candidate = MgtvDirectParser.isMgtvPageUrl(webUrl) ? webUrl : result.getPlayUrl();
            if (!MgtvDirectParser.isMgtvPageUrl(candidate)) return false;
            long t0 = System.currentTimeMillis();
            MgtvDirectParser.Outcome direct = MgtvDirectParser.tryParse(candidate, 5000L);
            if (direct != null && !TextUtils.isEmpty(direct.url) && !done.get()) {
                android.util.Log.i("ParseJob", "mgtv direct ok in " + (System.currentTimeMillis() - t0) + "ms");
                onParseSuccess(direct.headers, direct.url, "芒果直连");
                return true;
            }
            android.util.Log.i("ParseJob", "mgtv direct fallback after " + (System.currentTimeMillis() - t0) + "ms");
        } catch (Throwable t) {
            android.util.Log.w("ParseJob", "mgtv direct error: " + t);
        }
        return false;
    }

    private void doInBackground(String key, String webUrl, String flag) throws Throwable {
        switch (parse.getType()) {
            case 0:
                startWeb(key, parse, webUrl);
                break;
            case 1:
                jsonParse(parse, webUrl, true);
                break;
            case 2:
                jsonExtend(webUrl);
                break;
            case 3:
                jsonMix(webUrl, flag);
                break;
            case 4:
                superParse(webUrl, flag);
                break;
        }
    }

    private void jsonParse(Parse item, String webUrl, boolean fatal) throws Exception {
        try (Response res = OkHttp.newCall(item.getUrl() + webUrl, item.getHeader()).execute()) {
            JsonObject object = Json.parse(res.body().string()).getAsJsonObject();
            String url = Json.safeString(object, "url");
            JsonObject data = object.getAsJsonObject("data");
            if (url.isEmpty()) url = Json.safeString(data, "url");
            checkResult(getHeader(object), url, item.getName(), fatal);
        }
    }

    private void jsonExtend(String webUrl) throws Throwable {
        LinkedHashMap<String, String> jxs = new LinkedHashMap<>();
        for (Parse item : VodConfig.get().getParses()) if (item.getType() == 1) jxs.put(item.getName(), item.extUrl());
        checkResult(Result.fromObject(BaseLoader.get().jsonExt(parse.getUrl(), jxs, webUrl)));
    }

    private void jsonMix(String webUrl, String flag) throws Throwable {
        LinkedHashMap<String, HashMap<String, String>> jxs = new LinkedHashMap<>();
        for (Parse item : VodConfig.get().getParses()) jxs.put(item.getName(), item.mixMap());
        checkResult(Result.fromObject(BaseLoader.get().jsonExtMix(flag, parse.getUrl(), parse.getName(), jxs, webUrl)));
    }

    private void superParse(String webUrl, String flag) throws Exception {
        List<Parse> json = VodConfig.get().getParses(1, flag);
        List<Parse> webs = VodConfig.get().getParses(0, flag);
        int count = json.size() + (webs.isEmpty() ? 0 : 1);
        CountDownLatch latch = new CountDownLatch(count);
        for (Parse item : json) infinite.execute(() -> jsonParse(latch, item, webUrl));
        if (!webs.isEmpty()) startWeb(webs, webUrl);
        latch.await();
        onParseError();
    }

    private void jsonParse(CountDownLatch latch, Parse item, String webUrl) {
        try {
            jsonParse(item, webUrl, false);
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            latch.countDown();
        }
    }

    private void checkResult(Map<String, String> headers, String url, String from, boolean fatal) {
        if (url.length() > 40) onParseSuccess(headers, url, from);
        else if (fatal) onParseError();
    }

    private void checkResult(Result result) {
        result.setHeader(parse.getHeader());
        if (result.getUrl().isEmpty()) onParseError();
        else if (result.needParse()) startWeb(result.getHeader(), UrlUtil.convert(result.getUrl().v()));
        else onParseSuccess(result.getHeader(), result.getUrl().v(), result.getJxFrom());
    }

    private void startWeb(List<Parse> items, String webUrl) {
        StringBuilder sb = new StringBuilder();
        for (Parse item : items) sb.append(item.getUrl()).append(";");
        startWeb(new HashMap<>(), Server.get().getAddress("/parse?jxs=" + Util.substring(sb.toString()) + "&url=" + webUrl));
    }

    private void startWeb(String key, Parse item, String webUrl) {
        startWeb(key, item.getName(), item.getHeader(), item.getUrl() + webUrl, item.getClick());
    }

    private void startWeb(Map<String, String> headers, String url) {
        startWeb("", "", headers, url, "");
    }

    private void startWeb(String key, String from, Map<String, String> headers, String url, String click) {
        if (!WebViewUtil.support()) {
            onParseError();
        } else {
            App.post(() -> {
                if (done.get()) return;
                CustomWebView webView = CustomWebView.create(App.activity() != null ? App.activity() : App.get());
                webView.setSpawnListener(spawnListener);
                webViews.add(webView);
                webView.start(key, from, headers, url, click, this, !url.contains("player/?url="));
            });
        }
    }

    private Map<String, String> getHeader(JsonObject object) {
        Map<String, String> headers = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry : object.entrySet()) if (!entry.getValue().isJsonNull() && (entry.getKey().equalsIgnoreCase(HttpHeaders.USER_AGENT) || entry.getKey().equalsIgnoreCase(HttpHeaders.REFERER) || entry.getKey().equalsIgnoreCase(HttpHeaders.COOKIE) || entry.getKey().equalsIgnoreCase("ua"))) headers.put(UrlUtil.fixHeader(entry.getKey()), entry.getValue().getAsString());
        return headers.isEmpty() ? parse.getHeader() : headers;
    }

    @Override
    public void onParseSuccess(Map<String, String> headers, String url, String from) {
        if (!done.compareAndSet(false, true)) return;
        App.post(() -> {
            if (callback != null) callback.onParseSuccess(headers, url, from);
            stop();
        });
    }

    @Override
    public void onParseError() {
        if (!done.compareAndSet(false, true)) return;
        App.post(() -> {
            if (callback != null) callback.onParseError();
            stop();
        });
    }

    private void stopWeb() {
        // stop() 可能由协程取消在非主线程触发，WebView 销毁统一回到主线程执行
        App.post(() -> {
            List<CustomWebView> snapshot;
            synchronized (webViews) {
                snapshot = new ArrayList<>(webViews);
                webViews.clear();
            }
            for (CustomWebView webView : snapshot) {
                if (webView == null) continue;
                try {
                    webView.stop(false);
                    if (!webView.isDestroyed()) webView.destroy();
                } catch (Throwable ignored) {
                }
            }
        });
    }

    public void stop() {
        if (executor != null) executor.shutdownNow();
        if (infinite != null) infinite.shutdownNow();
        infinite = null;
        executor = null;
        callback = null;
        done.set(true);
        stopWeb();
    }
}
