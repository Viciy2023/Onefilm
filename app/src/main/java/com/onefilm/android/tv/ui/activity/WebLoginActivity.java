package com.onefilm.android.tv.ui.activity;

import android.annotation.SuppressLint;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.JsResult;
import android.webkit.SslErrorHandler;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.onefilm.android.tv.R;
import com.onefilm.android.tv.bean.Web;
import com.onefilm.android.tv.composebridge.AppWebLogin;
import com.onefilm.android.tv.utils.CloudTokenStore;
import com.onefilm.android.tv.utils.Util;
import com.github.catvod.utils.CookieStore;

/**
 * 站点 / 网盘网页登录页（业务壳，两端共用）。
 *
 * <p>TV 与手机各自有独立子类（{@code TvWebLoginActivity} / {@code MobileWebLoginActivity}），
 * 只负责屏幕方向、焦点与提示文案；页面本身、cookie 轮询与保存逻辑都在这里。
 *
 * <p>移植自上游 FongMi TV 的 WebActivity，去掉了解析器相关能力，只保留登录链路。
 */
public class WebLoginActivity extends AppCompatActivity {

    public static final String EXTRA_WEB = "web";
    /** 打开页面后要自动展开的卡片名称（配置中心这类页面的 selectCard(name)）。 */
    public static final String EXTRA_SELECT = "select";
    /** true：只展示展开后的详情面板（配置中心这类页面），隐藏页面头部与卡片列表。 */
    public static final String EXTRA_COMPACT = "compact";
    /** 页面加载后要执行的 JS 动作，例如 startLogin('quark','夸克扫码登录')。 */
    public static final String EXTRA_ACTION = "action";

    private static final long CHECK_INTERVAL = 1000L;

    /** 抓 localStorage 里的网盘 token（目前用于阿里云盘）。 */
    private static final String TOKEN_SCRIPT =
            "(function(){try{var out={};var keys=['token','TOKEN','aliyundrive_token'];" +
                    "for(var i=0;i<keys.length;i++){var v=localStorage.getItem(keys[i]);if(v)out[keys[i]]=v;}" +
                    "return JSON.stringify(out);}catch(e){return '';}})()";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable loginCheck = this::checkLogin;

    /** 登录页统一用桌面 Chrome UA：移动/电视 UA 下部分登录页会退化成下载引导页。 */
    private static final String LOGIN_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0 Safari/537.36";

    private WebView webView;
    private TextView hintView;
    private Web options;
    private String selectCard;
    private String pageAction;
    private boolean compact;
    private boolean finished;

    @Override
    protected void attachBaseContext(android.content.Context newBase) {
        super.attachBaseContext(com.github.catvod.utils.LocaleManager.wrap(newBase));
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        options = Web.objectFrom(getIntent().getStringExtra(EXTRA_WEB));
        if (options == null) {
            finish();
            return;
        }
        selectCard = getIntent().getStringExtra(EXTRA_SELECT);
        pageAction = getIntent().getStringExtra(EXTRA_ACTION);
        compact = getIntent().getBooleanExtra(EXTRA_COMPACT, false);
        android.util.Log.d("WebLogin", "extras select=" + selectCard + " compact=" + compact + " action=" + pageAction);
        onConfigureWindow();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(createContentView());
        // 先记录登录前的 cookie 快照，之后靠「有值且发生变化」判定登录完成。
        options.snapshot(url -> CookieManager.getInstance().getCookie(url));
        webView.loadUrl(options.getUrl());
        startCheck();
    }

    /** 子类设置屏幕方向、系统栏等。 */
    protected void onConfigureWindow() {
    }

    /** 子类追加提示文案（例如电视端提示按返回键退出）。 */
    protected CharSequence hintText() {
        return getString(R.string.web_login_hint);
    }

    /** 电视端不让 WebView 抢焦点，保证遥控器能停留在关闭按钮上。 */
    protected boolean pageFocusable() {
        return true;
    }

    /** 页面容器就绪后回调，子类可在这里叠加自己的控件（例如电视端鼠标指针）。 */
    protected void onPageContainerReady(FrameLayout container) {
    }

    protected WebView webView() {
        return webView;
    }

    protected void setHintText(CharSequence text) {
        if (hintView != null) hintView.setText(text);
    }

    /** 弹窗宽度占比，子类可覆盖（电视端留出更多边距）。 */
    protected float dialogWidthRatio() {
        return 0.96f;
    }

    /** 弹窗高度占比。 */
    protected float dialogHeightRatio() {
        return 0.92f;
    }

    /** compact 模式下弹窗宽度上限占比，子类可覆盖（默认 0.68f 保持 TV 行为）。 */
    protected float compactWidthCap() {
        return 0.68f;
    }

    /** compact 模式下是否显示顶部紧凑标题/关闭/完成栏，子类可覆盖（默认 false 保持 TV 行为）。 */
    protected boolean showCompactBar() {
        return false;
    }

    @SuppressLint("SetJavaScriptEnabled")
    private View createContentView() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0x99000000);
        root.setOnClickListener(view -> close(false));

        int surface = color(com.google.android.material.R.attr.colorSurface, Color.WHITE);
        int onSurface = color(com.google.android.material.R.attr.colorOnSurface, Color.BLACK);
        int onSurfaceVariant = color(com.google.android.material.R.attr.colorOnSurfaceVariant, 0xFF666666);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable cardBackground = new GradientDrawable();
        cardBackground.setColor(surface);
        cardBackground.setCornerRadius(dp(24));
        card.setBackground(cardBackground);
        card.setClipToOutline(true);
        card.setOnClickListener(view -> {
        });

        webView = new WebView(this);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setSupportZoom(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        // 关闭多窗口：登录页里 window.open 的跳转直接在当前页面打开，
        // 否则「点击登录没反应」（弹窗被拦），验证码随后过期。
        settings.setSupportMultipleWindows(false);
        settings.setUserAgentString(LOGIN_UA);
        webView.setVerticalScrollBarEnabled(false);
        webView.setHorizontalScrollBarEnabled(false);

        CookieManager manager = CookieManager.getInstance();
        manager.setAcceptCookie(true);
        manager.setAcceptThirdPartyCookies(webView, true);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            @SuppressLint("WebViewClientOnReceivedSslError")
            public void onReceivedSslError(final WebView view, final SslErrorHandler handler, final android.net.http.SslError error) {
                // 安全默认：不再静默 proceed。弹出明确风险提示，由用户决定 proceed 或 cancel，且保证只回调一次。
                final java.util.concurrent.atomic.AtomicBoolean decided = new java.util.concurrent.atomic.AtomicBoolean(false);
                runOnUiThread(() -> {
                    try {
                        if (isFinishing() || isDestroyed()) {
                            if (decided.compareAndSet(false, true)) handler.cancel();
                            return;
                        }
                        new AlertDialog.Builder(WebLoginActivity.this)
                                .setTitle(R.string.web_login_ssl_title)
                                .setMessage(getString(R.string.web_login_ssl_msg, error.getUrl()))
                                .setPositiveButton(R.string.web_login_ssl_continue, (d, which) -> {
                                    if (decided.compareAndSet(false, true)) {
                                        try { handler.proceed(); } catch (Throwable ignored) { }
                                    }
                                })
                                .setNegativeButton(R.string.web_login_ssl_cancel, (d, which) -> {
                                    if (decided.compareAndSet(false, true)) {
                                        try { handler.cancel(); } catch (Throwable ignored) { }
                                    }
                                })
                                .setOnCancelListener(d -> {
                                    if (decided.compareAndSet(false, true)) {
                                        try { handler.cancel(); } catch (Throwable ignored) { }
                                    }
                                })
                                .show();
                    } catch (Throwable t) {
                        if (decided.compareAndSet(false, true)) {
                            try { handler.cancel(); } catch (Throwable ignored) { }
                        }
                    }
                });
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                android.util.Log.d("WebLogin", "page finished: " + url);
                captureToken(url);
                injectSelectCard();
            }

            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
                android.util.Log.d("WebLogin", "page start: " + url);
                // 阿里云的风控/处罚页，出现说明本次网页登录被安全策略拦下，token 不会下发。
                if (url != null && (url.contains("punish") || url.contains("ivCheckLogin") || url.contains("normal_validate"))) {
                    setHintText(getString(R.string.web_login_risk));
                }
            }

            @Override
            public void onReceivedError(WebView view, android.webkit.WebResourceRequest request, android.webkit.WebResourceError error) {
                super.onReceivedError(view, request, error);
                android.util.Log.w("WebLogin", "resource error: " + request.getUrl() + " -> " + error.getDescription());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, android.webkit.WebResourceRequest request) {
                return handleSpiderUri(request.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleSpiderUri(TextUtils.isEmpty(url) ? null : android.net.Uri.parse(url));
            }
        });
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(android.webkit.ConsoleMessage message) {
                android.util.Log.d("WebLogin", "console: " + message.message() + " @" + message.sourceId() + ":" + message.lineNumber());
                return true;
            }

            @Override
            public boolean onJsAlert(WebView view, String url, String message, JsResult result) {
                new AlertDialog.Builder(WebLoginActivity.this)
                        .setMessage(message)
                        .setPositiveButton(android.R.string.ok, (dialog, which) -> result.confirm())
                        .setOnCancelListener(dialog -> result.cancel())
                        .show();
                return true;
            }
        });

        // 卡片头部：标题 + 提示 + 关闭
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(20), dp(12), dp(12), dp(8));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText(R.string.web_login_title);
        title.setTextColor(onSurface);
        title.setTextSize(16);
        texts.addView(title);
        hintView = new TextView(this);
        hintView.setText(hintText());
        hintView.setTextColor(onSurfaceVariant);
        hintView.setTextSize(12);
        texts.addView(hintView);
        bar.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button close = new Button(this);
        close.setText(R.string.web_login_close);
        close.setOnClickListener(view -> close(false));
        bar.addView(close, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 登录页成功后可能停留在 SSO 页面不跳转，这里给一个手动完成的出口。
        Button done = new Button(this);
        done.setText(R.string.web_login_done);
        done.setOnClickListener(view -> close(true));
        LinearLayout.LayoutParams doneParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        doneParams.setMarginEnd(dp(8));
        bar.addView(done, doneParams);
        if (compact) {
            // 配置中心这类页面：默认交给接口页面自己的样式并铺白；子类可通过 showCompactBar() 保留紧凑关闭栏（bar 内关闭/完成按钮一并显示）
            bar.setVisibility(showCompactBar() ? View.VISIBLE : View.GONE);
            cardBackground.setColor(Color.WHITE);
        }
        card.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout pageContainer = new FrameLayout(this);
        GradientDrawable pageBackground = new GradientDrawable();
        pageBackground.setColor(Color.WHITE);
        pageBackground.setCornerRadius(dp(16));
        pageContainer.setBackground(pageBackground);
        pageContainer.setClipToOutline(true);
        LinearLayout.LayoutParams pageParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        if (compact) pageParams.setMargins(0, 0, 0, 0);
        else pageParams.setMargins(dp(12), 0, dp(12), dp(12));
        card.addView(pageContainer, pageParams);
        pageContainer.addView(webView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        onPageContainerReady(pageContainer);

        DisplayMetrics metrics = getResources().getDisplayMetrics();
        int width = (int) (metrics.widthPixels * (compact ? Math.min(dialogWidthRatio(), compactWidthCap()) : dialogWidthRatio()));
        int height = (int) (metrics.heightPixels * dialogHeightRatio());
        FrameLayout.LayoutParams cardParams = new FrameLayout.LayoutParams(width, height, Gravity.CENTER);
        root.addView(card, cardParams);

        if (pageFocusable()) {
            webView.requestFocus();
        } else {
            webView.setFocusable(false);
            close.requestFocus();
        }
        return root;
    }

    private int color(int attr, int fallback) {
        try {
            return com.google.android.material.color.MaterialColors.getColor(
                    getWindow().getDecorView(), attr, fallback);
        } catch (Throwable e) {
            return fallback;
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    /** spider 页面用 tv-spider:// 指令与客户端通讯，例如 tv-spider://close 表示操作完成。 */
    private boolean handleSpiderUri(android.net.Uri uri) {
        if (uri == null) return false;
        String scheme = uri.getScheme();
        if (!"tv-spider".equalsIgnoreCase(scheme)) return false;
        String host = uri.getHost();
        String path = uri.getPath();
        if (WebLoginSecurity.isCloseCommand(host, path)) {
            close(true);
        }
        return true;
    }

    /** 返回键优先让 spider 页面自己处理（对齐上游 window.spiderBack()）。 */
    @Override
    public void onBackPressed() {
        WebView view = webView;
        if (view != null) {
            view.evaluateJavascript(
                    "(function() { if (typeof window.spiderBack !== 'function') return false; window.spiderBack(); return true; })()",
                    handled -> {
                        if (!"true".equals(handled)) close(false);
                    });
            return;
        }
        super.onBackPressed();
    }

    private void startCheck() {
        handler.removeCallbacks(loginCheck);
        if (options != null && options.hasCookies()) handler.postDelayed(loginCheck, CHECK_INTERVAL);
    }

    private void checkLogin() {
        if (finished || isFinishing() || webView == null || options == null) return;
        if (options.isComplete(webView.getUrl(), url -> CookieManager.getInstance().getCookie(url))
                || options.isCompleteLoose(url -> CookieManager.getInstance().getCookie(url))) {
            close(true);
            return;
        }
        handler.postDelayed(loginCheck, CHECK_INTERVAL);
    }

    /**
     * @param success true 表示检测到登录完成，调用方应重试播放；false 表示用户主动退出。
     */
    private void close(boolean success) {
        if (finished) return;
        finished = true;
        handler.removeCallbacks(loginCheck);
        saveCookies();
        try {
            CookieManager.getInstance().flush();
        } catch (Throwable ignored) {
        }
        AppWebLogin.INSTANCE.complete(success);
        finish();
    }

    /** 把登录页拿到的 cookie 落盘，供 spider（java.getCookie）与网盘请求复用。 */
    private void saveCookies() {
        if (options == null) return;
        CookieManager manager = CookieManager.getInstance();
        java.util.List<String> allowedUrls = options.cookieUrls();
        java.util.LinkedHashSet<String> urls = new java.util.LinkedHashSet<>(allowedUrls);
        // 登录过程中可能停在别的域名（SSO / 风控页）：仅当当前页仍属于目标网盘域名时才纳入保存，防脏 Cookie 写入
        if (webView != null && WebLoginSecurity.isUrlUnderAllowedDomains(webView.getUrl(), allowedUrls)) {
            urls.add(webView.getUrl());
        }
        for (String url : urls) {
            String cookie = manager.getCookie(url);
            if (TextUtils.isEmpty(cookie)) continue;
            CookieStore.put(url, cookie);
            // 同时写到父域，接口域名（drive-pc.quark.cn 等）也能命中
            CookieStore.putByHost(rootHost(CookieStore.hostOf(url)), cookie);
        }
    }

    private boolean injected;
    private String injectedUrl;

    /**
     * 页面加载完成后：
     * 1) compact 模式注入样式，只保留详情面板（对齐欧歌的单卡片弹窗）；
     * 2) 调用站点的 selectCard(name) 自动展开该卡片；
     * 3) 把详情面板滚动到可视区。
     */
    private void injectSelectCard() {
        String page = webView == null ? null : webView.getUrl();
        if (webView == null || page == null || page.startsWith("about:")) return;
        if (TextUtils.isEmpty(selectCard) && TextUtils.isEmpty(pageAction) && !compact) return;
        // 同一个页面只注入一次；重定向过程中的中间页不算（否则动作会打在空白页上）
        if (page.equals(injectedUrl)) return;
        injectedUrl = page;
        StringBuilder js = new StringBuilder("(function(){");
        if (compact) {
            js.append("var s=document.createElement('style');")
              .append("s.textContent='.hero,.tabs,.section-head,.cards{display:none!important}")
              .append(".wrap{max-width:none!important;padding:8px!important}")
              .append(".layout{display:block!important}")
              .append(".panel{background:transparent!important;border:0!important;box-shadow:none!important;padding:0!important}")
              .append(".detail{border:0!important;background:transparent!important;padding:0!important}';")
              .append("document.head.appendChild(s);");
        }
        if (!TextUtils.isEmpty(pageAction)) {
            js.append("setTimeout(function(){try{").append(pageAction).append("}catch(e){}},600);");
        } else if (!TextUtils.isEmpty(selectCard)) {
            String name = selectCard.replace("\\", "\\\\").replace("'", "\\'");
            js.append("var t=setInterval(function(){")
              .append("if(typeof selectCard==='function'){clearInterval(t);selectCard('").append(name).append("');}},300);")
              .append("setTimeout(function(){clearInterval(t);},6000);");
        }
        js.append("setTimeout(function(){var d=document.querySelector('.detail')||document.getElementById('detailTitle');")
          .append("if(d&&d.scrollIntoView)d.scrollIntoView({block:'start'});},1000);")
          .append("})()");
        android.util.Log.d("WebLogin", "inject selectCard=" + selectCard + " compact=" + compact);
        webView.evaluateJavascript(js.toString(), null);
    }

    /**
     * 阿里云盘的登录态在 localStorage 里（token + refresh_token），cookie 拿不到可用的 access_token。     * 页面每次加载完成后抓一次，存在 CloudTokenStore 里供云盘账号模块刷新 token。
     */
    private void captureToken(String page) {
        if (webView == null || TextUtils.isEmpty(page) || !page.startsWith("http")) return;
        webView.evaluateJavascript(TOKEN_SCRIPT, value -> {
            String json = unquote(value);
            if (TextUtils.isEmpty(json) || !json.contains("refresh_token")) return;
            String host = CookieStore.hostOf(page);
            CloudTokenStore.putByHost(host, json);
            CloudTokenStore.putByHost(rootHost(host), json);
        });
    }

    /** pan.quark.cn → quark.cn；passport.alipan.com → alipan.com。 */
    private static String rootHost(String host) {
        if (TextUtils.isEmpty(host)) return "";
        String[] parts = host.split("\\.");
        if (parts.length < 3) return host;
        return parts[parts.length - 2] + "." + parts[parts.length - 1];
    }

    private static String unquote(String value) {
        if (TextUtils.isEmpty(value) || "null".equals(value)) return "";
        String text = value;
        if (text.length() >= 2 && text.startsWith("\"") && text.endsWith("\"")) {
            text = text.substring(1, text.length() - 1);
        }
        return text.replace("\\\"", "\"").replace("\\/", "/").replace("\\\\", "\\")
                .replace("\\n", "\n").replace("\\r", "").replace("\\t", "");
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) webView.onResume();
        startCheck();
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(loginCheck);
        if (webView != null) webView.onPause();
        super.onPause();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) Util.hideSystemUI(this);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(loginCheck);
        if (!finished) {
            finished = true;
            saveCookies();
            AppWebLogin.INSTANCE.complete(false);
        }
        if (webView != null) {
            ViewGroup parent = (ViewGroup) webView.getParent();
            if (parent != null) parent.removeView(webView);
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
