package com.onefilm.android.tv.server.process;

import android.net.Uri;

import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;

import com.onefilm.android.tv.App;
import com.onefilm.android.tv.player.PlayerManager;
import com.onefilm.android.tv.server.Nano;
import com.onefilm.android.tv.server.Server;
import com.onefilm.android.tv.server.impl.Process;
import com.onefilm.android.tv.service.PlaybackService;
import com.google.gson.JsonObject;

import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import fi.iki.elonen.NanoHTTPD.IHTTPSession;
import fi.iki.elonen.NanoHTTPD.Response;

public class Media implements Process {

    @Override
    public boolean isRequest(IHTTPSession session, String url) {
        return url.startsWith("/media");
    }

    @Override
    public Response doResponse(IHTTPSession session, String url, Map<String, String> files) {
        PlaybackService service = Server.get().getService();
        if (service == null) return Nano.ok("{}");
        // 使用 API 1 的 CountDownLatch 替代 CompletableFuture（API 24，L8 不改写），避免 LITE 在 Android 5/6 上 NoClassDefFoundError。
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<String> result = new AtomicReference<>("{\"code\":-1}");
        App.post(() -> {
            try {
                result.set(build(service.player()).toString());
            } catch (Throwable ignored) {
            } finally {
                latch.countDown();
            }
        });
        try {
            return latch.await(3, TimeUnit.SECONDS) ? Nano.ok(result.get()) : Nano.ok("{}");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Nano.ok("{}");
        }
    }

    private JsonObject build(PlayerManager player) {
        if (player.isReleased()) return new JsonObject();
        MediaItem item = player.getCurrentMediaItem();
        MediaMetadata meta = item != null ? item.mediaMetadata : MediaMetadata.EMPTY;
        JsonObject result = new JsonObject();
        result.addProperty("state", getState(player));
        result.addProperty("speed", player.getSpeed());
        result.addProperty("duration", player.getDuration());
        result.addProperty("position", player.getPosition());
        result.addProperty("url", getString(player.getUrl()));
        result.addProperty("title", getString(meta.title));
        result.addProperty("artist", getString(meta.artist));
        result.addProperty("artwork", getString(meta.artworkUri));
        return result;
    }

    private int getState(PlayerManager player) {
        if (player.isPlaying()) return 3;
        int state = player.getPlaybackState();
        if (state == Player.STATE_BUFFERING) return 6;
        if (state == Player.STATE_READY) return 2;
        return 1;
    }

    private String getString(CharSequence text) {
        return text != null ? text.toString() : "";
    }

    private String getString(Uri uri) {
        return uri != null ? uri.toString() : "";
    }
}