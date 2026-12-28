package com.onefilm.android.tv.player.extractor;

import android.net.Uri;

import com.onefilm.android.tv.App;
import com.onefilm.android.tv.R;
import com.onefilm.android.tv.api.config.LiveConfig;
import com.onefilm.android.tv.bean.Core;
import com.onefilm.android.tv.exception.ExtractException;
import com.onefilm.android.tv.setting.LiveSetting;
import com.onefilm.android.tv.utils.Download;
import com.onefilm.android.tv.utils.ResUtil;
import com.onefilm.android.tv.utils.UrlUtil;
import com.github.catvod.utils.Path;
import com.google.gson.JsonObject;
import com.orhanobut.logger.Logger;
import com.tvbus.engine.Listener;
import com.tvbus.engine.TVCore;

import java.io.File;
import java.util.concurrent.CountDownLatch;

public class TVBus implements Source.Extractor, Listener {

    private static final String TAG = TVBus.class.getSimpleName();
    private CountDownLatch latch;
    private TVCore tvcore;
    private String hls;
    private Core core;

    @Override
    public boolean match(Uri uri) {
        return "tvbus".equals(UrlUtil.scheme(uri));
    }

    private void init(Core core) {
        try {
            tvcore = null;
            App.get().setHook(core.getHook());
            tvcore = new TVCore(getPath(core.getSo())).listener(this).auth(core.getAuth()).name(core.getName()).pass(core.getPass()).domain(core.getDomain()).broker(core.getBroker());
            for (Core.Option option : core.getOption()) tvcore.option(option.getKey(), option.getValues());
            tvcore.serv(0).play(8902).mode(1).init();
        } catch (Throwable ignored) {
            tvcore = null;
        } finally {
            App.get().setHook(null);
        }
    }

    private String getPath(String url) {
        File so = new File(Path.so(), UrlUtil.path(url));
        if (!Path.exists(so)) Download.create(url, so).get();
        return so.getAbsolutePath();
    }

    @Override
    public String fetch(String url) throws Exception {
        Core c = LiveConfig.get().getHome().getCore();
        if (core != null && !core.equals(c)) change(c);
        if (tvcore == null) init(core = c);
        if (tvcore == null) throw new ExtractException(ResUtil.getString(R.string.error_play_url));
        latch = new CountDownLatch(1);
        hls = null;
        try {
            tvcore.start(url);
        } catch (Throwable t) {
            throw new ExtractException(ResUtil.getString(R.string.error_play_url));
        }
        boolean signaled = latch.await(15, java.util.concurrent.TimeUnit.SECONDS);
        if (!signaled) {
            runCatchingStop();
            throw new ExtractException(ResUtil.getString(R.string.error_play_url));
        }
        return check();
    }

    private void runCatchingStop() {
        try { if (tvcore != null) tvcore.stop(); } catch (Throwable ignored) {}
    }

    /** 切换核心不再 System.exit(0) 杀主进程，改为就地停止旧核心并用新配置重新初始化拉流。 */
    private void change(Core newCore) throws Exception {
        runCatchingStop();
        tvcore = null;
        core = newCore;
    }

    private String check() throws Exception {
        if (hls == null) return "";
        if (!hls.startsWith("-")) return hls;
        throw new ExtractException(ResUtil.getString(R.string.error_play_tvbus, hls));
    }

    @Override
    public void stop() {
        if (tvcore != null) tvcore.stop();
        hls = null;
    }

    @Override
    public void exit() {
        if (tvcore != null) tvcore.stop();
        hls = null;
    }

    @Override
    public void onPrepared(String result) {
        Logger.t(TAG).d(result);
        JsonObject json = App.gson().fromJson(result, JsonObject.class);
        if (json.get("hls") == null) return;
        hls = json.get("hls").getAsString();
        latch.countDown();
    }

    @Override
    public void onStop(String result) {
        Logger.t(TAG).d(result);
        JsonObject json = App.gson().fromJson(result, JsonObject.class);
        hls = json.get("errno").getAsString();
        if (hls.startsWith("-")) latch.countDown();
    }

    @Override
    public void onInited(String result) {
        Logger.t(TAG).d(result);
    }

    @Override
    public void onStart(String result) {
        Logger.t(TAG).d(result);
    }

    @Override
    public void onInfo(String result) {
    }

    @Override
    public void onQuit(String result) {
    }
}
