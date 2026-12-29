package com.onefilm.android.tv.server.process;

import android.net.Uri;

import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.Player;

import com.onefilm.android.tv.App;
import com.onefilm.android.tv.player.PlayerManager;
import com.onefilm.android.tv.server.MainThreadExecutor;
import com.onefilm.android.tv.server.Nano;
import com.onefilm.android.tv.server.Server;
import com.onefilm.android.tv.server.bridge.RemoteComposeBridge;
import com.onefilm.android.tv.server.impl.Process;
import com.onefilm.android.tv.service.PlaybackService;
import com.google.gson.JsonObject;

import java.util.Map;

import fi.iki.elonen.NanoHTTPD.IHTTPSession;
import fi.iki.elonen.NanoHTTPD.Response;

public class Media implements Process {

    @Override
    public boolean isRequest(IHTTPSession session, String url) {
        return "/media".equals(url);
    }

    @Override
    public Response doResponse(IHTTPSession session, String url, Map<String, String> files) {
        try {
            String result = MainThreadExecutor.await(2500, () -> {
                PlaybackService service = Server.get().getService();
                PlayerManager player = service != null ? service.player() : null;
                if (player != null && !player.isReleased()) return build(player).toString();
                // PlaybackService 未绑定时，补充查询宿主注册的 Compose 播放快照（可选实现）
                RemoteComposeBridge.PlaybackState snapshot = queryComposeState();
                return snapshot != null ? fromSnapshot(snapshot).toString() : inactiveJson().toString();
            });
            return Nano.json(Response.Status.OK, result);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Nano.json(Response.Status.OK, inactiveJson().toString());
        } catch (Throwable ignored) {
            return Nano.json(Response.Status.OK, inactiveJson().toString());
        }
    }

    private RemoteComposeBridge.PlaybackState queryComposeState() {
        RemoteComposeBridge.Handler handler = RemoteComposeBridge.getHandler();
        if (handler == null) return null;
        try {
            return handler.getPlaybackState();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private JsonObject build(PlayerManager player) {
        JsonObject result = baseJson();
        if (player.isReleased()) return result;
        MediaItem item = player.getCurrentMediaItem();
        MediaMetadata meta = item != null ? item.mediaMetadata : MediaMetadata.EMPTY;
        int state = getState(player);
        result.addProperty("active", item != null && player.getPlaybackState() != Player.STATE_IDLE);
        result.addProperty("state", state);
        result.addProperty("speed", player.getSpeed());
        result.addProperty("duration", safeNonNegative(player.getDuration()));
        result.addProperty("position", Math.max(0L, player.getPosition()));
        result.addProperty("url", getString(player.getUrl()));
        result.addProperty("title", meta != null && meta.title != null ? getString(meta.title) : getString(player.getMediaTitle()));
        result.addProperty("artist", meta != null ? getString(meta.artist) : "");
        result.addProperty("artwork", meta != null ? getString(meta.artworkUri) : "");
        return result;
    }

    private JsonObject fromSnapshot(RemoteComposeBridge.PlaybackState snapshot) {
        JsonObject result = baseJson();
        result.addProperty("active", snapshot.isActive());
        result.addProperty("state", snapshot.isActive() ? (snapshot.isPlaying() ? 3 : 2) : 1);
        result.addProperty("speed", snapshot.getSpeed());
        result.addProperty("duration", snapshot.getDurationMs());
        result.addProperty("position", snapshot.getPositionMs());
        result.addProperty("title", snapshot.getTitle());
        return result;
    }

    private JsonObject inactiveJson() {
        JsonObject result = baseJson();
        result.addProperty("active", false);
        return result;
    }

    private JsonObject baseJson() {
        JsonObject result = new JsonObject();
        result.addProperty("code", 0);
        result.addProperty("active", false);
        result.addProperty("state", 1);
        result.addProperty("speed", 1f);
        result.addProperty("duration", 0L);
        result.addProperty("position", 0L);
        result.addProperty("url", "");
        result.addProperty("title", "");
        result.addProperty("artist", "");
        result.addProperty("artwork", "");
        return result;
    }

    private long safeNonNegative(long duration) {
        // 未知时长可能是 C.TIME_UNSET（负值），网页端按 0 处理更稳定
        return duration > 0 ? duration : 0L;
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
