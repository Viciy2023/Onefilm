package com.onefilm.android.tv.player.extractor;

import android.net.Uri;
import android.os.SystemClock;

import com.onefilm.android.tv.App;
import com.onefilm.android.tv.ui.activity.VideoActivity;
import com.onefilm.android.tv.utils.UrlUtil;

public class Push implements Source.Extractor {

    @Override
    public boolean match(Uri uri) {
        return "push".equals(UrlUtil.scheme(uri));
    }

    @Override
    public String fetch(String url) throws Exception {
        // 去掉 sleep 后私拉旧 VideoActivity 并返回空串的旧行为：直接返回解包后的真实目标地址交给当前播放会话
        String target = url.startsWith("push://") ? url.substring(7) : url;
        String decoded = Uri.decode(target);
        if (decoded.startsWith("http://") || decoded.startsWith("https://") || decoded.startsWith("content://") || decoded.startsWith("file://")) {
            return decoded;
        }
        return target;
    }

    @Override
    public void stop() {
    }

    @Override
    public void exit() {
    }
}
