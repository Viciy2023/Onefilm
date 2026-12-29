package com.onefilm.android.tv.server.process;

import android.text.TextUtils;

import com.onefilm.android.tv.server.Nano;
import com.onefilm.android.tv.server.impl.Process;
import com.github.catvod.utils.Prefers;

import java.util.Map;

import fi.iki.elonen.NanoHTTPD.IHTTPSession;
import fi.iki.elonen.NanoHTTPD.Response;

public class Cache implements Process {

    @Override
    public boolean isRequest(IHTTPSession session, String url) {
        return "/cache".equals(url);
    }

    private String getKey(String rule, String key) {
        return "cache_" + (TextUtils.isEmpty(rule) ? "" : rule + "_") + key;
    }

    @Override
    public Response doResponse(IHTTPSession session, String url, Map<String, String> files) {
        Map<String, String> headers = session.getHeaders();
        String method = session.getMethod() != null ? session.getMethod().name() : "";
        Map<String, String> params = session.getParms();
        String action = params.get("do");
        String rule = params.get("rule");
        String key = params.get("key");
        if (action == null) return Nano.jsonError(Response.Status.BAD_REQUEST, "cache 缺少 do 参数");

        if ("get".equals(action)) {
            if (!"GET".equalsIgnoreCase(method) && !"HEAD".equalsIgnoreCase(method)) {
                return Nano.error(Response.Status.METHOD_NOT_ALLOWED, "GET required for cache get");
            }
            return Nano.ok(Prefers.getString(getKey(rule, key)));
        }
        if ("set".equals(action) || "del".equals(action)) {
            if (!SharedFilePolicy.isWriteAllowed(method, headers.get("origin"), headers.get("referer"), headers.get("host"))) {
                return Nano.jsonError(Response.Status.FORBIDDEN, "cache write requires POST and same origin");
            }
            if ("set".equals(action)) Prefers.put(getKey(rule, key), params.get("value") == null ? "" : params.get("value"));
            else Prefers.remove(getKey(rule, key));
            return Nano.ok();
        }
        return Nano.jsonError(Response.Status.BAD_REQUEST, "不支持的 cache do 操作: " + action);
    }
}
