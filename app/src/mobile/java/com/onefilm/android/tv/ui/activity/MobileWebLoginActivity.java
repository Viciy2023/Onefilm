package com.onefilm.android.tv.ui.activity;

import android.content.pm.ActivityInfo;

/**
 * 手机端网盘 / 站点登录页：竖屏，页面可触摸操作。
 */
public class MobileWebLoginActivity extends WebLoginActivity {

    @Override
    protected void onConfigureWindow() {
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
    }

    @Override
    protected float compactWidthCap() {
        // 手机竖屏 compact 网页动作卡片给足宽度，不套电视弹窗 0.68 上限
        return 0.95f;
    }

    @Override
    protected boolean showCompactBar() {
        // 手机端保留紧凑标题与关闭/完成按钮，便于触摸退出
        return true;
    }
}
