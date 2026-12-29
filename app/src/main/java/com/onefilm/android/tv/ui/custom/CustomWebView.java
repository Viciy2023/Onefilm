package com.onefilm.android.tv.ui.custom;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.DialogInterface;
import android.net.Uri;
import android.net.http.SslError;
import android.text.TextUtils;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.SslErrorHandler;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.annotation.NonNull;

import com.onefilm.android.tv.App;
import com.onefilm.android.tv.Constant;
import com.onefilm.android.tv.api.config.RuleConfig;
import com.onefilm.android.tv.api.config.VodConfig;
import com.onefilm.android.tv.impl.ParseCallback;
import com.onefilm.android.tv.setting.Setting;
import com.onefilm.android.tv.ui.dialog.WebDialog;
import com.onefilm.android.tv.utils.Sniffer;
import com.github.catvod.crawler.Spider;
import com.github.catvod.crawler.SpiderDebug;
import com.github.catvod.utils.Util;
import com.google.common.net.HttpHeaders;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;

public class CustomWebView extends WebView implements DialogInterface.OnDismissListener {

    private static final String TAG = CustomWebView.class.getSimpleName();

    private static final Pattern PLAYER = Pattern.compile("player.*https?://");
    private static final String BLANK = "about:blank";
    private static final int MAX_URLS = 5;
    /** 单个 WebView 生命周期内最多派生的子嗅探实例数，防单个页面递归刷 player 链接无限派生。 */
    private static final int MAX_SPAWN_PER_WEBVIEW = 8;

    /** 子 WebView 派生追踪回调：返回 false 表示外层任务已结束或超出并发上限，子实例须立即回收。 */
    public interface SpawnListener {
        boolean onSpawn(CustomWebView child);
    }

    private final AtomicReference<ParseCallback> callbackRef = new AtomicReference<>();
    private LinkedHashSet<String> urls;
    private WebResourceResponse empty;
    private WebDialog dialog;
    private Runnable timer;
    private boolean stopped;
    private volatile boolean destroyed;
    private int spawnedCount;
    private SpawnListener spawnListener;
    private boolean detect;
    private String click;
    private String from;
    private String key;
    private String url;

    public static CustomWebView create(@NonNull Context context) {
        return new CustomWebView(context);
    }

    private CustomWebView(@NonNull Context context) {
        super(context);
        initSettings();
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void initSettings() {
        timer = () -> stop(true);
        urls = new LinkedHashSet<>();
        empty = new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream("".getBytes()));
        WebSettings setting = getSettings();
        setting.setSupportZoom(true);
        setting.setUseWideViewPort(true);
        setting.setDatabaseEnabled(true);
        setting.setDomStorageEnabled(true);
        setting.setJavaScriptEnabled(true);
        setting.setBuiltInZoomControls(true);
        setting.setDisplayZoomControls(false);
        setting.setLoadWithOverviewMode(true);
        setting.setUserAgentString(Setting.getUa());
        setting.setMediaPlaybackRequiresUserGesture(false);
        setting.setJavaScriptCanOpenWindowsAutomatically(false);
        setting.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        setWebViewClient(webViewClient());
    }

    public CustomWebView start(String key, String from, Map<String, String> headers, String url, String click, ParseCallback callback, boolean detect) {
        SpiderDebug.log(TAG, "key=%s, from=%s, click=%s, url=%s, headers=%s", key, from, click, url, headers);
        App.post(timer, Constant.TIMEOUT_PARSE_WEB);
        callbackRef.set(callback);
        this.detect = detect;
        this.click = click;
        this.from = from;
        this.key = key;
        this.url = url;
        start(headers);
        return this;
    }

    private void start(Map<String, String> headers) {
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true);
        checkHeader(url, headers);
        loadUrl(url, headers);
    }

    private void checkHeader(String url, Map<String, String> headers) {
        for (String key : headers.keySet()) {
            if (HttpHeaders.USER_AGENT.equalsIgnoreCase(key)) getSettings().setUserAgentString(headers.get(key));
            else if (HttpHeaders.COOKIE.equalsIgnoreCase(key)) CookieManager.getInstance().setCookie(url, headers.get(key));
        }
    }

    private WebViewClient webViewClient() {
        return new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                String host = request.getUrl().getHost();
                if (TextUtils.isEmpty(host) || isAd(host)) return empty;
                Map<String, String> headers = request.getRequestHeaders();
                if (url.contains("/cdn-cgi/challenge-platform/")) post(() -> showDialog());
                if (detect && PLAYER.matcher(url).find() && addUrl(url)) onParseAdd(headers, url);
                else if (isVideoFormat(url)) onParseSuccess(headers, url);
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                if (url.equals(BLANK)) return;
                evaluate(getScript(url), 0);
            }

            @Override
            public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                // 与 WebLoginActivity 安全策略一致：嗅探解析不放行不可信证书，防中间人劫持解析结果
                try {
                    handler.cancel();
                } catch (Throwable ignored) {
                }
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return false;
            }
        };
    }

    private boolean addUrl(String url) {
        if (urls.size() > MAX_URLS) urls.clear();
        return urls.add(url);
    }

    private void showDialog() {
        if (dialog != null || App.activity() == null) return;
        if (getParent() != null) ((ViewGroup) getParent()).removeView(this);
        dialog = WebDialog.create(this).show();
        App.removeCallbacks(timer);
    }

    private void hideDialog() {
        WebDialog current = dialog;
        dialog = null;
        if (current != null) {
            try {
                current.dismiss();
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    public void onDismiss(DialogInterface dialog) {
        // WebDialog.dismiss() 主动关闭时已先清掉监听器；走到这里说明是用户手动关闭弹窗
        this.dialog = null;
        stop(true);
    }

    private List<String> getScript(String url) {
        List<String> script = new ArrayList<>(Sniffer.getScript(Uri.parse(url)));
        if (TextUtils.isEmpty(click) || script.contains(click)) return script;
        script.add(0, click);
        return script;
    }

    private void evaluate(List<String> script, int index) {
        if (index >= script.size()) return;
        String js = script.get(index);
        if (TextUtils.isEmpty(js)) {
            evaluate(script, index + 1);
        } else {
            evaluateJavascript(js, value -> evaluate(script, index + 1));
        }
    }

    private boolean isAd(String host) {
        for (String ad : RuleConfig.get().getAds()) if (Util.containOrMatch(host, ad)) return true;
        return false;
    }

    private boolean isVideoFormat(String url) {
        try {
            if (!detect && url.equals(this.url)) return false;
            Spider spider = VodConfig.get().getSite(key).spider();
            if (spider.manualVideoCheck()) return spider.isVideoFormat(url);
            return Sniffer.isVideoFormat(url);
        } catch (Exception ignored) {
            return Sniffer.isVideoFormat(url);
        }
    }

    public void setSpawnListener(SpawnListener listener) {
        this.spawnListener = listener;
    }

    public boolean isDestroyed() {
        return destroyed;
    }

    private static Context resolveSniffContext() {
        return App.activity() != null ? App.activity() : App.get();
    }

    private void onParseAdd(Map<String, String> headers, String url) {
        if (callbackRef.get() == null || stopped || destroyed) return;
        if (spawnedCount >= MAX_SPAWN_PER_WEBVIEW) return;
        spawnedCount++;
        post(() -> {
            ParseCallback cb = callbackRef.get();
            if (cb == null || stopped || destroyed) return;
            SpawnListener listener = spawnListener;
            CustomWebView child = CustomWebView.create(resolveSniffContext());
            child.setSpawnListener(listener);
            if (listener != null && !listener.onSpawn(child)) {
                child.stop(false);
                return;
            }
            if (stopped || child.destroyed) {
                child.stop(false);
                return;
            }
            child.start(key, from, headers, url, click, cb, false);
        });
    }

    private void onParseSuccess(Map<String, String> headers, String url) {
        ParseCallback cb = callbackRef.getAndSet(null);
        if (cb != null) cb.onParseSuccess(headers, url, from);
        post(() -> stop(false));
    }

    /**
     * 幂等停止并销毁底层 WebView：先停加载、移除计时器与弹窗、从父容器摘除，再调用 super.destroy()。
     * 绝不只 loadUrl(about:blank) 留 native 实例在内存里堆积。
     */
    public void stop(boolean error) {
        if (stopped) return;
        stopped = true;
        App.removeCallbacks(timer);
        hideDialog();
        ParseCallback cb = error ? callbackRef.getAndSet(null) : null;
        callbackRef.set(null);
        try {
            stopLoading();
        } catch (Throwable ignored) {
        }
        destroyWebView();
        if (cb != null) {
            try {
                cb.onParseError();
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    @SuppressLint("MissingSuperCall")
    public void destroy() {
        // 外部直接调 destroy() 也统一走 removeView + 幂等销毁，保证 isDestroyed() 与资源释放状态一致
        destroyWebView();
    }

    private void destroyWebView() {
        if (destroyed) return;
        destroyed = true;
        try {
            android.view.ViewParent parent = getParent();
            if (parent instanceof ViewGroup) ((ViewGroup) parent).removeView(this);
        } catch (Throwable ignored) {
        }
        try {
            super.destroy();
        } catch (Throwable ignored) {
        }
    }
}
