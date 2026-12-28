package com.onefilm.android.tv.player.extractor;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.net.Uri;
import android.os.IBinder;
import android.os.SystemClock;

import com.onefilm.android.tv.App;
import com.onefilm.android.tv.utils.UrlUtil;
import com.forcetech.Util;
import com.github.catvod.net.OkHttp;
import com.google.common.net.HttpHeaders;

import java.util.HashSet;
import java.util.Map;
import java.util.regex.Pattern;

public class Force implements Source.Extractor, ServiceConnection {

    private static final Pattern PATTERN = Pattern.compile("(?i)(p[2-9]p|mitv)");
    private static final long BIND_TIMEOUT_MS = 10_000L;
    private final java.util.Set<String> set = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private volatile boolean bindFailed = false;

    @Override
    public boolean match(Uri uri) {
        return PATTERN.matcher(UrlUtil.scheme(uri)).find();
    }

    private void init(String scheme) throws com.onefilm.android.tv.exception.ExtractException {
        bindFailed = false;
        boolean bound = App.get().bindService(Util.intent(App.get(), scheme), this, Context.BIND_AUTO_CREATE);
        if (!bound) {
            bindFailed = true;
            throw new com.onefilm.android.tv.exception.ExtractException("直播核心服务绑定失败: " + scheme);
        }
    }

    @Override
    public String fetch(String url) throws Exception {
        String scheme = Util.scheme(url);
        if (!set.contains(scheme)) init(scheme);
        boolean ready = ExtractorWait.await(() -> set.contains(scheme) || bindFailed, BIND_TIMEOUT_MS, 20L);
        if (!ready || bindFailed || !set.contains(scheme)) {
            throw new com.onefilm.android.tv.exception.ExtractException("直播核心连接超时或不可用: " + scheme);
        }
        Uri uri = UrlUtil.uri(url);
        int port = Util.port(scheme);
        String id = uri.getLastPathSegment();
        String cmd = "http://127.0.0.1:" + port + "/cmd.xml?cmd=switch_chan&server=" + uri.getHost() + ":" + uri.getPort() + "&id=" + id;
        OkHttp.string(cmd, Map.of(HttpHeaders.USER_AGENT, "MTV"));
        return "http://127.0.0.1:" + port + "/" + id;
    }

    @Override
    public void stop() {
    }

    @Override
    public void exit() {
        try {
            if (!set.isEmpty()) App.get().unbindService(this);
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            set.clear();
        }
    }

    @Override
    public void onServiceConnected(ComponentName name, IBinder service) {
        set.add(Util.trans(name));
    }

    @Override
    public void onServiceDisconnected(ComponentName name) {
        set.remove(Util.trans(name));
    }

    @Override
    public void onBindingDied(ComponentName name) {
        set.remove(Util.trans(name));
    }
}
