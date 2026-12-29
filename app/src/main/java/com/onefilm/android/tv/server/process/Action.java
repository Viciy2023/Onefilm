package com.onefilm.android.tv.server.process;

import android.net.Uri;
import android.text.TextUtils;

import androidx.media3.common.Player;

import com.onefilm.android.tv.App;
import com.onefilm.android.tv.Constant;
import com.onefilm.android.tv.api.config.VodConfig;
import com.onefilm.android.tv.bean.Config;
import com.onefilm.android.tv.bean.Device;
import com.onefilm.android.tv.bean.History;
import com.onefilm.android.tv.bean.Keep;
import com.onefilm.android.tv.bean.Vod;
import com.onefilm.android.tv.compose.bridge.ExternalPlaybackRequest;
import com.onefilm.android.tv.compose.bridge.ServerEventBridge;
import com.onefilm.android.tv.compose.feature.player.DanmakuController;
import com.onefilm.android.tv.event.CastEvent;
import com.onefilm.android.tv.event.RefreshEvent;
import com.onefilm.android.tv.event.ServerEvent;
import com.onefilm.android.tv.impl.Callback;
import com.onefilm.android.tv.player.PlayerManager;
import com.onefilm.android.tv.server.MainThreadExecutor;
import com.onefilm.android.tv.server.Nano;
import com.onefilm.android.tv.server.Server;
import com.onefilm.android.tv.server.bridge.RemoteComposeBridge;
import com.onefilm.android.tv.server.impl.Process;
import com.onefilm.android.tv.service.PlaybackService;
import com.onefilm.android.tv.utils.FileUtil;
import com.onefilm.android.tv.utils.Notify;
import com.github.catvod.net.OkHttp;
import com.github.catvod.utils.Path;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeoutException;

import fi.iki.elonen.NanoHTTPD.IHTTPSession;
import fi.iki.elonen.NanoHTTPD.Response;
import okhttp3.FormBody;

public class Action implements Process {

    @Override
    public boolean isRequest(IHTTPSession session, String url) {
        return "/action".equals(url);
    }

    @Override
    public Response doResponse(IHTTPSession session, String url, Map<String, String> files) {
        Map<String, String> headers = session.getHeaders();
        String method = session.getMethod() != null ? session.getMethod().name() : "";
        if (!ActionSecurityPolicy.isActionAllowed(method, headers.get("origin"), headers.get("referer"), headers.get("host"))) {
            return Nano.jsonError(Response.Status.FORBIDDEN, "action requires POST and same origin");
        }

        // NanoHTTPD getParms() 已合并 query 与 POST 表单参数
        Map<String, String> params = session.getParms();
        ActionRequestPolicy.CheckResult check = ActionRequestPolicy.validate(params, isLitePackage());
        if (!check.isOk()) {
            return Nano.jsonError(Nano.statusOf(check.getHttpStatus(), Response.Status.BAD_REQUEST), check.getMessage());
        }

        String action = params.get("do").trim();
        try {
            switch (action) {
                case "danmaku":
                    return onDanmakuResponse(params);
                case "file":
                    return onFileResponse(params);
                case "control":
                    return onControlResponse(params);
                case "push":
                    ServerEvent.push(params.get("url").trim());
                    return Nano.jsonOk();
                case "search":
                    ServerEvent.search(params.get("word").trim());
                    return Nano.jsonOk();
                case "setting":
                    onSetting(params);
                    return Nano.jsonOk();
                case "refresh":
                    onRefresh(params);
                    return Nano.jsonOk();
                case "cast":
                    onCast(params);
                    return Nano.jsonOk();
                case "sync":
                    onSync(params);
                    return Nano.jsonOk();
                default:
                    return Nano.jsonError(Response.Status.BAD_REQUEST, "不支持的 do 操作: " + action);
            }
        } catch (Exception e) {
            return Nano.jsonError(Response.Status.BAD_REQUEST, "执行 " + action + " 失败: " + safeMessage(e));
        }
    }

    /** 远程弹幕：在主线程执行并等待真实投递结果；弹幕未开启、未在播放或超时不报假成功。 */
    private Response onDanmakuResponse(Map<String, String> params) {
        final String text = params.get("text");
        RemoteComposeBridge.BridgeResult result;
        try {
            result = MainThreadExecutor.await(2500, () -> {
                RemoteComposeBridge.Handler handler = RemoteComposeBridge.getHandler();
                if (handler != null) {
                    RemoteComposeBridge.BridgeResult bridged = handler.sendDanmaku(text);
                    if (bridged != null) return bridged;
                }
                if (!DanmakuController.INSTANCE.getEnabled()) {
                    return RemoteComposeBridge.BridgeResult.error(409, "弹幕开关未开启，请先在播放器中开启弹幕后再发送");
                }
                boolean posted = DanmakuController.INSTANCE.addUserDanmaku(text);
                return posted
                        ? RemoteComposeBridge.BridgeResult.ok()
                        : RemoteComposeBridge.BridgeResult.error(409, "当前未在播放或弹幕视图未就绪，弹幕未投递");
            });
        } catch (TimeoutException e) {
            return Nano.jsonError(Response.Status.SERVICE_UNAVAILABLE, "弹幕投递超时，未确认送达");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Nano.jsonError(Response.Status.INTERNAL_ERROR, "弹幕投递被中断");
        } catch (Throwable e) {
            return Nano.jsonError(Response.Status.BAD_REQUEST, "弹幕投递失败: " + safeMessage(e));
        }
        return toBridgeResponse(result, Response.Status.BAD_REQUEST);
    }

    /**
     * do=file 分流：APK 安装、SRT/SSA/ASS 挂载字幕、视频/音频起播；其它后缀已在校验阶段拒绝。
     * 路径限制在 Path.root() 共享根内，绝不调用 ServerEvent.setting 污染接口草稿。
     */
    private Response onFileResponse(Map<String, String> params) {
        final File file;
        try {
            file = SharedFilePolicy.resolveInsideRoot(Path.root(), params.get("path"));
        } catch (SecurityException e) {
            return Nano.jsonError(Response.Status.FORBIDDEN, "文件路径超出共享存储目录");
        } catch (Exception e) {
            return Nano.jsonError(Response.Status.BAD_REQUEST, "文件路径无效: " + safeMessage(e));
        }
        if (!file.isFile()) {
            return Nano.jsonError(Response.Status.BAD_REQUEST, "文件不存在或不是普通文件");
        }

        ActionRequestPolicy.FileKind kind = ActionRequestPolicy.classifyFile(file.getName());
        try {
            if (kind == ActionRequestPolicy.FileKind.APK) {
                MainThreadExecutor.await(5000, () -> {
                    FileUtil.openFile(file);
                    return Boolean.TRUE;
                });
                return Nano.jsonOk();
            }
            if (kind == ActionRequestPolicy.FileKind.SUBTITLE) {
                RemoteComposeBridge.BridgeResult result = MainThreadExecutor.await(2500, () -> {
                    RemoteComposeBridge.Handler handler = RemoteComposeBridge.getHandler();
                    if (handler == null) {
                        return RemoteComposeBridge.BridgeResult.error(409, "字幕挂载服务未就绪，且当前无法挂载到播放会话");
                    }
                    RemoteComposeBridge.BridgeResult bridged = handler.addLocalSubtitle(file.getAbsolutePath());
                    return bridged != null ? bridged
                            : RemoteComposeBridge.BridgeResult.error(400, "字幕挂载未执行");
                });
                return toBridgeResponse(result, Response.Status.BAD_REQUEST);
            }
            if (kind == ActionRequestPolicy.FileKind.MEDIA) {
                final String fileUri = Uri.fromFile(file).toString();
                RemoteComposeBridge.BridgeResult result = MainThreadExecutor.await(3000, () -> {
                    RemoteComposeBridge.Handler handler = RemoteComposeBridge.getHandler();
                    if (handler != null) {
                        RemoteComposeBridge.BridgeResult bridged = handler.playLocalFile(fileUri);
                        if (bridged != null) return bridged;
                    }
                    // 宿主未实现 playLocalFile 时回退到现有外部起播请求（direct=true 直链本地文件）
                    ExternalPlaybackRequest.INSTANCE.setPending(new ExternalPlaybackRequest.Request(fileUri, true, false));
                    return RemoteComposeBridge.BridgeResult.ok();
                });
                return toBridgeResponse(result, Response.Status.BAD_REQUEST);
            }
        } catch (TimeoutException e) {
            return Nano.jsonError(Response.Status.SERVICE_UNAVAILABLE, "本地文件处理超时");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Nano.jsonError(Response.Status.INTERNAL_ERROR, "本地文件处理被中断");
        } catch (Exception e) {
            return Nano.jsonError(Response.Status.BAD_REQUEST, "处理本地文件失败: " + safeMessage(e));
        }
        return Nano.jsonError(Response.Status.BAD_REQUEST, "不支持的文件类型");
    }

    private Response onControlResponse(Map<String, String> params) {
        final String type = params.get("type").trim();
        final Long position = ActionRequestPolicy.parsePositionMs(params.get("position"));
        final Float speed = ActionRequestPolicy.parseSpeed(params.get("speed"));
        RemoteComposeBridge.BridgeResult result;
        try {
            result = MainThreadExecutor.await(2500, () -> {
                PlaybackService service = Server.get().getService();
                if (service == null) {
                    return RemoteComposeBridge.BridgeResult.error(409, "播放服务未绑定，当前无活跃播放");
                }
                PlayerManager player = service.player();
                if (player == null || player.isReleased()) {
                    return RemoteComposeBridge.BridgeResult.error(409, "播放器未就绪或已释放");
                }
                if (player.getCurrentMediaItem() == null && player.getPlaybackState() == Player.STATE_IDLE) {
                    return RemoteComposeBridge.BridgeResult.error(409, "当前没有可控制的播放内容");
                }
                switch (type) {
                    case "play":
                        player.play();
                        break;
                    case "pause":
                        player.pause();
                        break;
                    case "stop":
                        service.dispatchStop();
                        break;
                    case "prev":
                        service.dispatchPrev();
                        break;
                    case "next":
                        service.dispatchNext();
                        break;
                    case "repeat":
                        service.dispatchRepeat();
                        break;
                    case "replay":
                        service.dispatchReplay();
                        break;
                    case "seek":
                        if (position == null) return RemoteComposeBridge.BridgeResult.error(400, "seek 缺少有效 position 毫秒值");
                        long target = position;
                        long duration = player.getDuration();
                        if (duration > 0 && target > duration) target = duration;
                        player.seekTo(target);
                        break;
                    case "speed":
                        if (speed == null) return RemoteComposeBridge.BridgeResult.error(400, "speed 数值无效");
                        player.setSpeed(speed);
                        break;
                    default:
                        return RemoteComposeBridge.BridgeResult.error(400, "不支持的 control type: " + type);
                }
                return RemoteComposeBridge.BridgeResult.ok();
            });
        } catch (TimeoutException e) {
            return Nano.jsonError(Response.Status.SERVICE_UNAVAILABLE, "播放控制超时，未确认执行结果");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Nano.jsonError(Response.Status.INTERNAL_ERROR, "播放控制被中断");
        } catch (Throwable e) {
            return Nano.jsonError(Response.Status.INTERNAL_ERROR, "播放控制失败: " + safeMessage(e));
        }
        return toBridgeResponse(result, Response.Status.CONFLICT);
    }

    private Response toBridgeResponse(RemoteComposeBridge.BridgeResult result, Response.Status defaultError) {
        if (result == null) return Nano.jsonError(defaultError, "操作未返回结果");
        if (result.isOk()) return Nano.jsonOk();
        return Nano.jsonError(Nano.statusOf(result.getHttpStatus(), defaultError), result.getMessage());
    }

    private void onSetting(Map<String, String> params) {
        String text = params.get("text");
        String name = params.get("name");
        String target = params.get("target");
        // 直接投递到 Compose 设置桥并保留 name/target（原 EventBus 通道丢失 target 参数）
        ServerEventBridge.pushSetting(text, name == null ? "" : name, target == null ? "" : target);
    }

    private void onRefresh(Map<String, String> params) {
        String type = params.get("type");
        String path = params.get("path");
        String json = params.get("json");
        switch (type) {
            case "live" -> RefreshEvent.live();
            case "detail" -> RefreshEvent.detail();
            case "player" -> RefreshEvent.player();
            case "category" -> RefreshEvent.category();
            case "danmaku" -> RefreshEvent.danmaku(path);
            case "subtitle" -> RefreshEvent.subtitle(path);
            case "vod" -> RefreshEvent.vod(Vod.objectFrom(json));
            default -> throw new IllegalArgumentException("不支持的 refresh type: " + type);
        }
    }

    private void onCast(Map<String, String> params) {
        Config config = Config.objectFrom(params.get("config"));
        Device device = Device.objectFrom(params.get("device"));
        History history = History.objectFrom(params.get("history"));
        if (device == null) throw new IllegalArgumentException("device 解析失败");
        CastEvent.post(Config.find(config), device, history);
    }

    private void onSync(Map<String, String> params) {
        String type = params.get("type");
        boolean force = Objects.equals(params.get("force"), "true");
        String mode = Objects.requireNonNullElse(params.get("mode"), "0").trim();
        if (params.get("device") != null && (mode.equals("0") || mode.equals("2"))) {
            Device device = Device.objectFrom(params.get("device"));
            if ("history".equals(type)) sendHistory(device, params);
            else if ("keep".equals(type)) sendKeep(device);
        }
        if (mode.equals("0") || mode.equals("1")) {
            if ("history".equals(type)) syncHistory(params, force);
            else if ("keep".equals(type)) syncKeep(params, force);
        }
    }

    private boolean isLitePackage() {
        String pkg = currentPackageName();
        return pkg.endsWith(".lite");
    }

    private static String currentPackageName() {
        try {
            if (App.get() != null && App.get().getPackageName() != null) return App.get().getPackageName();
        } catch (Throwable ignored) {
        }
        return "";
    }

    private static String safeMessage(Throwable t) {
        if (t == null) return "unknown error";
        String msg = t.getMessage();
        return TextUtils.isEmpty(msg) ? t.getClass().getSimpleName() : msg;
    }

    private void post(Device device, String type, FormBody.Builder body) {
        try {
            OkHttp.newCall(OkHttp.client(Constant.TIMEOUT_SYNC), device.getIp().concat("/action?do=sync&mode=0&type=" + type), body.build()).execute();
        } catch (Exception e) {
            App.post(() -> Notify.show(e.getMessage()));
        }
    }

    private void sendHistory(Device device, Map<String, String> params) {
        try {
            Config config = Config.find(Config.objectFrom(params.get("config")));
            if (config.getUrl() == null) config = Config.vod();
            FormBody.Builder body = new FormBody.Builder();
            body.add("config", config.toString());
            body.add("targets", App.gson().toJson(History.get(config.getId())));
            post(device, "history", body);
        } catch (Exception e) {
            App.post(() -> Notify.show(e.getMessage()));
        }
    }

    private void sendKeep(Device device) {
        try {
            FormBody.Builder body = new FormBody.Builder();
            body.add("targets", App.gson().toJson(Keep.getVod()));
            body.add("configs", App.gson().toJson(Config.findUrls()));
            post(device, "keep", body);
        } catch (Exception e) {
            App.post(() -> Notify.show(e.getMessage()));
        }
    }

    public void syncHistory(Map<String, String> params, boolean force) {
        Config config = Config.find(Config.objectFrom(params.get("config")));
        List<History> targets = History.arrayFrom(params.get("targets"));
        if (config.getUrl() == null) return;
        if (config.getUrl().equals(VodConfig.getUrl())) {
            if (force) History.delete(config.getId());
            History.sync(targets);
            RefreshEvent.history();
        } else {
            VodConfig.load(config, getCallback(targets, force, config.getId()));
        }
    }

    private Callback getCallback(List<History> targets, boolean force, int cid) {
        return new Callback() {
            @Override
            public void success() {
                if (force) History.delete(cid);
                History.sync(targets);
                RefreshEvent.history();
            }

            @Override
            public void error(String msg) {
                Notify.show(msg);
            }
        };
    }

    private void syncKeep(Map<String, String> params, boolean force) {
        List<Keep> targets = Keep.arrayFrom(params.get("targets"));
        List<Config> configs = Config.arrayFrom(params.get("configs"));
        if (TextUtils.isEmpty(VodConfig.getUrl()) && !configs.isEmpty()) {
            VodConfig.load(Config.find(configs.get(0)), getCallback(configs, targets, force));
        } else {
            if (force) Keep.deleteAll();
            Keep.sync(configs, targets);
            RefreshEvent.keep();
        }
    }

    private Callback getCallback(List<Config> configs, List<Keep> targets, boolean force) {
        return new Callback() {
            @Override
            public void success() {
                if (force) Keep.deleteAll();
                Keep.sync(configs, targets);
                RefreshEvent.keep();
            }

            @Override
            public void error(String msg) {
                Notify.show(msg);
            }
        };
    }
}
