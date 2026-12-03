package com.onefilm.android.tv.ui.activity;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.UiModeManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.onefilm.android.tv.R;
import com.onefilm.android.tv.compose.host.ComposeMainActivity;
import com.onefilm.android.tv.ui.custom.SplashProgressView;

/**
 * OneFilm 启动页：LOGO + 七个多色字母琴键弹起 + 吉他音效 + 彩虹进度条。
 * 动画播完后保持轻微摆动，Compose 首帧绘制后由主界面接管。
 */
public class EntryActivity extends Activity {

    private static final long SPLASH_DURATION_MS = 600L;

    private static final String[] LETTERS = {"O", "N", "E", "F", "I", "L", "M"};
    private static final int[] LETTER_COLORS = {
            0xFF0070D0, 0xFF00C0E0, 0xFF2FA36B, 0xFFF0C010, 0xFFF05A28, 0xFFA02090, 0xFF1030A0,
    };
    private static final float[] LETTER_SIZES_SP = {30f, 22f, 21f, 27f, 18f, 24f, 25f};
    private static final String[] LETTER_FAMILIES = {
            "sans-serif-black", "serif", "monospace", "sans-serif-condensed", "sans-serif", "serif", "sans-serif-medium",
    };
    private static final int[] LETTER_STYLES = {
            Typeface.BOLD,
            Typeface.BOLD | Typeface.ITALIC,
            Typeface.BOLD,
            Typeface.BOLD,
            Typeface.BOLD | Typeface.ITALIC,
            Typeface.BOLD | Typeface.ITALIC,
            Typeface.BOLD,
    };

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable routeRunnable = this::routeToHome;
    private boolean routed;
    private MediaPlayer startupSound;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        disableAutoSizeOnPhone();
        super.onCreate(savedInstanceState);
        Window window = getWindow();
        window.setStatusBarColor(Color.WHITE);
        window.setNavigationBarColor(Color.WHITE);
        window.getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                        | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        setContentView(createSplashView());
        playStartupSound();
        handler.postDelayed(routeRunnable, SPLASH_DURATION_MS);
    }

    private FrameLayout createSplashView() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.WHITE);

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER_HORIZONTAL);
        root.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 让整体视觉中心略高于几何中心（与 Compose 首帧的构图一致）
        column.setPadding(0, dp(48), 0, 0);

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.splash_logo);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        column.addView(logo, new LinearLayout.LayoutParams(dp(150), dp(150)));

        LinearLayout word = new LinearLayout(this);
        word.setOrientation(LinearLayout.HORIZONTAL);
        word.setGravity(Gravity.BOTTOM);
        LinearLayout.LayoutParams wordParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wordParams.topMargin = dp(27);
        column.addView(word, wordParams);

        for (int i = 0; i < LETTERS.length; i++) {
            addLetter(word, i);
        }

        SplashProgressView progress = new SplashProgressView(this);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(dp(260), dp(6));
        progressParams.topMargin = dp(20);
        column.addView(progress, progressParams);

        TextView hint = new TextView(this);
        hint.setText(getString(R.string.entry_loading));
        hint.setTextColor(0xFF737373);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintParams.topMargin = dp(11);
        column.addView(hint, hintParams);
        return root;
    }

    /** 单个字母：琴键弹起 + 下方光条闪一下 + 落位后轻微左右摆动。 */
    private void addLetter(LinearLayout parent, int index) {
        FrameLayout wrapper = new FrameLayout(this);
        LinearLayout.LayoutParams wrapperParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wrapperParams.setMarginStart(dp(2));
        wrapperParams.setMarginEnd(dp(2));
        parent.addView(wrapper, wrapperParams);

        TextView letter = new TextView(this);
        letter.setText(LETTERS[index]);
        letter.setTextColor(LETTER_COLORS[index]);
        letter.setTextSize(TypedValue.COMPLEX_UNIT_SP, LETTER_SIZES_SP[index]);
        letter.setIncludeFontPadding(false);
        letter.setTypeface(Typeface.create(LETTER_FAMILIES[index], LETTER_STYLES[index]));
        letter.setSingleLine(true);
        wrapper.addView(letter, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View underline = new View(this);
        underline.setBackgroundColor(LETTER_COLORS[index]);
        FrameLayout.LayoutParams underlineParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(2.5f), Gravity.BOTTOM);
        underlineParams.bottomMargin = -dp(6);
        underline.setAlpha(0.14f);
        wrapper.addView(underline, underlineParams);

        long delay = index * 120L;

        // 入场：从下方 46dp 处压缩着弹起
        letter.setTranslationY(dp(46));
        letter.setScaleY(0.5f);
        letter.setAlpha(0f);
        letter.animate()
                .translationY(0f)
                .scaleY(1f)
                .alpha(1f)
                .setStartDelay(delay)
                .setDuration(820L)
                .setInterpolator(new OvershootInterpolator(1.3f))
                .start();

        // 光条：落位时亮一下
        underline.setScaleX(0.6f);
        underline.animate()
                .alpha(1f)
                .scaleX(1f)
                .setStartDelay(delay + 560L)
                .setDuration(260L)
                .withEndAction(() -> underline.animate()
                        .alpha(0.14f)
                        .setDuration(700L)
                        .start())
                .start();

        // 落位后左右轻摆（奇偶方向相反）
        float from = index % 2 == 0 ? -1.4f : 1.2f;
        float to = index % 2 == 0 ? 1.1f : -1.3f;
        ObjectAnimator sway = ObjectAnimator.ofFloat(letter, "rotation", from, to);
        sway.setDuration(3400L + index * 120L);
        sway.setStartDelay(1200L + index * 150L);
        sway.setRepeatCount(ValueAnimator.INFINITE);
        sway.setRepeatMode(ValueAnimator.REVERSE);
        sway.start();
    }

    private void playStartupSound() {
        try {
            startupSound = MediaPlayer.create(this, R.raw.startup_guitar);
            if (startupSound != null) {
                startupSound.setVolume(1f, 1f);
                // 启动页 600ms 后会 finish，但音频要完整播完：交给播放器自己释放
                startupSound.setOnCompletionListener(mp -> {
                    try {
                        mp.release();
                    } catch (Throwable ignored) {
                    }
                    if (startupSound == mp) startupSound = null;
                });
                startupSound.start();
            }
        } catch (Throwable ignored) {
            startupSound = null;
        }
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
        startActivity(new Intent(this, ComposeMainActivity.class));
        finish();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(routeRunnable);
        // 启动页 finish 时音频可能还在播：不要截断，等播放结束由 OnCompletionListener 释放
        if (startupSound != null) {
            try {
                if (!startupSound.isPlaying()) {
                    startupSound.release();
                    startupSound = null;
                }
            } catch (Throwable ignored) {
            }
        }
        super.onDestroy();
    }
}
