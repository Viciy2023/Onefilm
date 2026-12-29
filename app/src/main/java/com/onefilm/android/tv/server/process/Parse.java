package com.onefilm.android.tv.server.process;

import static fi.iki.elonen.NanoHTTPD.MIME_HTML;
import static fi.iki.elonen.NanoHTTPD.newFixedLengthResponse;

import com.onefilm.android.tv.server.Nano;
import com.onefilm.android.tv.server.impl.Process;
import com.github.catvod.utils.Asset;

import java.util.Map;

import fi.iki.elonen.NanoHTTPD.IHTTPSession;
import fi.iki.elonen.NanoHTTPD.Response;
import fi.iki.elonen.NanoHTTPD.Response.Status;

public class Parse implements Process {

    @Override
    public boolean isRequest(IHTTPSession session, String url) {
        return url.startsWith("/parse");
    }

    @Override
    public Response doResponse(IHTTPSession session, String url, Map<String, String> files) {
        try {
            Map<String, String> params = session.getParms();
            // parse.html 由 String.format 填充两个 %s（模板内其它 % 已规避），此处转义 JS 字符串字面量防引号/脚本注入破坏语法
            String jxs = escapeJsLiteral(params.get("jxs"));
            String urlParam = escapeJsLiteral(params.get("url"));
            String html = String.format(java.util.Locale.ROOT, Asset.read("parse.html"), jxs, urlParam);
            return newFixedLengthResponse(Status.OK, MIME_HTML, html);
        } catch (Exception e) {
            return Nano.error(e.getMessage());
        }
    }

    private static String escapeJsLiteral(String raw) {
        if (raw == null) return "";
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            switch (c) {
                case '\\': sb.append("\\\\"); break;
                case '"': sb.append("\\\""); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '<': sb.append("\\u003c"); break;
                default: sb.append(c);
            }
        }
        return sb.toString();
    }
}
