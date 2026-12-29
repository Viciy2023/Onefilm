package com.onefilm.android.tv.server;

import com.onefilm.android.tv.api.config.LiveConfig;
import com.onefilm.android.tv.server.impl.Process;
import com.onefilm.android.tv.server.process.Action;
import com.onefilm.android.tv.server.process.Cache;
import com.onefilm.android.tv.server.process.Image;
import com.onefilm.android.tv.server.process.Local;
import com.onefilm.android.tv.server.process.Media;
import com.onefilm.android.tv.server.process.Parse;
import com.onefilm.android.tv.server.process.Proxy;
import com.github.catvod.utils.Asset;
import com.google.gson.Gson;
import com.google.gson.JsonObject;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import fi.iki.elonen.NanoHTTPD;

public class Nano extends NanoHTTPD {

    private static final String INDEX = "index.html";

    private List<Process> process;

    public Nano(int port) {
        super(port);
        // 默认的 DefaultAsyncRunner 每个连接新建线程，盒子线程耗尽时会抛
        // OutOfMemoryError 直接杀掉进程；换成有界线程池。
        setAsyncRunner(new BoundedAsyncRunner());
        addProcess();
    }

    private void addProcess() {
        process = new ArrayList<>();
        process.add(new Action());
        process.add(new Cache());
        process.add(new Image());
        process.add(new Local());
        process.add(new Media());
        process.add(new Parse());
        process.add(new Proxy());
        process.add(new com.onefilm.android.tv.server.process.LanBridgeProcess());
    }

    public static Response ok() {
        return ok("OK");
    }

    public static Response ok(String text) {
        return newFixedLengthResponse(Response.Status.OK, MIME_PLAINTEXT, text == null ? "" : text);
    }

    public static final String MIME_JSON = "application/json";
    private static final Gson JSON = new Gson();

    public static Response json(Response.Status status, String json) {
        return newFixedLengthResponse(status, MIME_JSON, json == null ? "{}" : json);
    }

    /** /action 统一成功回执：{"code":0,"msg":"ok"}，Content-Type 为 application/json。 */
    public static Response jsonOk() {
        return newFixedLengthResponse(Response.Status.OK, MIME_JSON, "{\"code\":0,\"msg\":\"ok\"}");
    }

    /** 统一 JSON 错误回执：code 取 HTTP 状态码（恒为非 0），msg 经 Gson 转义保证双引号合法 JSON。 */
    public static Response jsonError(Response.Status status, String msg) {
        Response.Status safeStatus = status == null ? Response.Status.INTERNAL_ERROR : status;
        JsonObject obj = new JsonObject();
        obj.addProperty("code", safeStatus.getRequestStatus());
        obj.addProperty("msg", msg == null ? "请求失败" : msg);
        return json(safeStatus, obj.toString());
    }

    public static Response.Status statusOf(int code, Response.Status fallback) {
        switch (code) {
            case 400: return Response.Status.BAD_REQUEST;
            case 403: return Response.Status.FORBIDDEN;
            case 404: return Response.Status.NOT_FOUND;
            case 405: return Response.Status.METHOD_NOT_ALLOWED;
            case 409: return Response.Status.CONFLICT;
            case 500: return Response.Status.INTERNAL_ERROR;
            case 503: return Response.Status.SERVICE_UNAVAILABLE;
            default: return fallback == null ? Response.Status.BAD_REQUEST : fallback;
        }
    }

    public static Response error(String text) {
        return error(Response.Status.INTERNAL_ERROR, text);
    }

    public static Response error(Response.Status status, String text) {
        return newFixedLengthResponse(status, MIME_PLAINTEXT, text);
    }

    @Override
    public Response serve(IHTTPSession session) {
        try {
            String url = session.getUri() == null ? "" : session.getUri().trim();
            Map<String, String> files = new HashMap<>();
            if (session.getMethod() == Method.POST) parse(session, files);
            if ("/tvbus".equals(url)) return ok(LiveConfig.getResp());
            if ("/device".equals(url)) {
                try {
                    return json(Response.Status.OK, DeviceInfoJson.current());
                } catch (Throwable e) {
                    return jsonError(Response.Status.INTERNAL_ERROR, "device info unavailable");
                }
            }
            for (Process process : process) if (process.isRequest(session, url)) return process.doResponse(session, url, files);
            return getAssets(url.substring(1));
        } catch (Throwable e) {
            // 单个请求失败只影响该连接，不能把异常抛到连接线程外。
            return error("server error");
        }
    }

    private void parse(IHTTPSession session, Map<String, String> files) {
        try {
            String ct = session.getHeaders().get("content-type");
            if (ct != null) session.getHeaders().put("content-type", ct.replace("multipart/form-data", "multipart/form-data; charset=utf-8"));
            session.parseBody(files);
        } catch (Exception ignored) {
        }
    }

    private Response getAssets(String path) {
        try {
            if (path.isEmpty()) path = INDEX;
            InputStream is = Asset.open(path);
            return newFixedLengthResponse(Response.Status.OK, getMimeTypeForFile(path), is, -1);
        } catch (Exception e) {
            return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_HTML, null, 0);
        }
    }
}
