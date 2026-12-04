package com.onefilm.android.tv.ui.activity;

import android.app.Activity;
import android.app.UiModeManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.onefilm.android.tv.R;
import com.onefilm.android.tv.compose.bridge.ComposeDependencies;
import com.onefilm.android.tv.compose.host.ComposeMainActivity;
import com.onefilm.android.tv.composebridge.StartupTarget;
import com.onefilm.android.tv.ui.custom.SplashLetterLogoView;
import com.onefilm.android.tv.ui.custom.SplashProgressView;

/**
 * OneFilm 启动页：字母 LOGO 居中（600ms 弹起组合，与启动页时长一致），进度条与提示位于屏幕下方；
 * 首帧画出后再计时 600ms 进入 Compose 主界面。
 */
public class EntryActivity extends Activity {

    private static final long SPLASH_DURATION_MS = 600L;

    /** 启动页与系统启动窗口统一使用的暗色底（与 Compose 暗色主题 Background 一致）。 */
    private static final int SPLASH_BACKGROUND = 0xFF1C1C1E;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable routeRunnable = this::routeToHome;
    private boolean routed;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        disableAutoSizeOnPhone();
        super.onCreate(savedInstanceState);
        Window window = getWindow();
        window.setStatusBarColor(SPLASH_BACKGROUND);
        window.setNavigationBarColor(SPLASH_BACKGROUND);
        // 暗色启动页：状态栏/导航栏用浅色图标，去掉 LIGHT_* 标志
        window.getDecorView().setSystemUiVisibility(0);
        FrameLayout root = createSplashView();
        setContentView(root);
        scheduleRouteAfterFirstFrame(root);
    }

    /**
     * 从启动页真正画出第一帧才开始计时。
     *
     * <p>冷启动时首帧可能比 onCreate 晚 300ms 以上（手机实测 +301ms），若仍按
     * onCreate + 600ms 计时，字母动画还没露脸就被切走。改为首帧起算 600ms，
     * 保证动画完整可见；首帧始终不来时用 3 秒兜底强制进入主页。
     */
    private void scheduleRouteAfterFirstFrame(View root) {
        root.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                root.getViewTreeObserver().removeOnPreDrawListener(this);
                handler.removeCallbacks(routeRunnable);
                handler.postDelayed(routeRunnable, SPLASH_DURATION_MS);
                return true;
            }
        });
        handler.postDelayed(routeRunnable, 3000L);
    }

    private FrameLayout createSplashView() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(SPLASH_BACKGROUND);

        // LOGO 屏幕正中：7 个字母依次弹起，460ms 完成组合
        SplashLetterLogoView logo = new SplashLetterLogoView(this);
        root.addView(logo, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));

        // 屏幕下 1/4：进度条 + 提示
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout.LayoutParams bottomParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        bottomParams.bottomMargin = dp(56);
        root.addView(bottom, bottomParams);

        SplashProgressView progress = new SplashProgressView(this);
        bottom.addView(progress, new LinearLayout.LayoutParams(dp(260), dp(6)));

        TextView hint = new TextView(this);
        hint.setText(getString(R.string.entry_loading));
        hint.setTextColor(0xFFAEAEB2);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintParams.topMargin = dp(14);
        bottom.addView(hint, hintParams);
        return root;
    }

    private int dp(float value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()));
    }

    private boolean isTvDevice() {
        UiModeManager uiModeManager = (UiModeManager) getSystemService(Context.UI_MODE_SERVICE);
        boolean tv = uiModeManager != null
                && uiModeManager.getCurrentModeType() == Configuration.UI_MODE_TYPE_TELEVISION;
        PackageManager pm = getPackageManager();
        tv = tv || pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK);
        tv = tv || !pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN);
        return tv;
    }

    /**
     * 手机上关闭 AutoSize 的自动适配。
     *
     * AutoSize 通过 ActivityLifecycleCallbacks 给每个 Activity 自动改 density：
     * 冷启动时窗口还是竖屏宽度（例如 1440px），就会算出 1440/960 = 1.5，
     * 远小于系统密度 3.5，导致导航、设置页等 dp/sp 元素整体缩小。
     * 电视端保持原有行为，不受影响。用反射调用是为了让 mobile flavor（没有
     * AutoSize 依赖）也能通过编译。
     */
    private void disableAutoSizeOnPhone() {
        if (isTvDevice()) return;
        try {
            Class<?> configClass = Class.forName("me.jessyan.autosize.AutoSizeConfig");
            Object config = configClass.getMethod("getInstance").invoke(null);
            Class<?> strategyClass = Class.forName("me.jessyan.autosize.AutoAdaptStrategy");
            Object noop = java.lang.reflect.Proxy.newProxyInstance(
                    strategyClass.getClassLoader(),
                    new Class<?>[]{strategyClass},
                    (proxy, method, args) -> {
                        Class<?> type = method.getReturnType();
                        if (type == boolean.class) return false;
                        if (type == int.class) return 0;
                        if (type == long.class) return 0L;
                        if (type == float.class) return 0f;
                        return null;
                    });
            configClass.getMethod("setAutoAdaptStrategy", strategyClass).invoke(config, noop);
        } catch (Throwable ignored) {
            // mobile flavor 没有 AutoSize 依赖，直接跳过
        }
    }

    private void routeToHome() {
        if (routed || isFinishing()) {
            return;
        }
        routed = true;
        int target = StartupTarget.VOD;
        try {
            target = ComposeDependencies.INSTANCE.getSettingsDataSource().load().getStartupTarget();
        } catch (Throwable ignored) {
        }
        if (StartupTarget.isLive(target)) {
            try {
                Intent live = new Intent(this, LivePlayerActivity.class);
                live.putExtra(LivePlayerActivity.EXTRA_FROM_STARTUP, true);
                startActivity(live);
                finish();
                return;
            } catch (Throwable ignored) {
                // 启动直播失败：回退点播
            }
        }
        startActivity(new Intent(this, ComposeMainActivity.class));
        finish();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(routeRunnable);
        super.onDestroy();
    }
}
