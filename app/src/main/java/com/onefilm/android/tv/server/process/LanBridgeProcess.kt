package com.onefilm.android.tv.server.process

import com.google.gson.Gson
import com.onefilm.android.tv.server.Nano
import com.onefilm.android.tv.server.impl.Process
import com.onefilm.android.tv.sync.AndroidLanSyncStore
import fi.iki.elonen.NanoHTTPD
import fi.iki.elonen.NanoHTTPD.IHTTPSession
import fi.iki.elonen.NanoHTTPD.Response

/**
 * 跨端协同新增独立精确路由（与现有 /action 参数白名单完全解耦，Android/LITE/PC 协议互通）：
 * - POST /sync/v1 与 GET /sync/v1/snapshot?token=...：进度/收藏/历史跨端同步（配对 Token + 稳定 bizKey + 墓碑合并）
 * - GET /config-bundle.json：导出非敏感配置迁移包（不含 Cookie/密码/Token）
 * - POST /diag/export 与 GET /diag/download?t=...：受保护一次性下载脱敏诊断包
 */
class LanBridgeProcess : Process {

    private val gson = Gson()

    private val routes = setOf(
        "/sync/v1",
        "/sync/v1/snapshot",
        "/config-bundle.json",
        "/diag/export",
        "/diag/download",
    )

    override fun isRequest(session: IHTTPSession, url: String): Boolean = routes.contains(url)

    override fun doResponse(session: IHTTPSession, url: String, files: Map<String, String>): Response {
        val method = session.method.name.uppercase(java.util.Locale.US)
        val headers = session.headers
        return try {
            when (url) {
                "/sync/v1" -> {
                    if (method != "POST") return Nano.jsonError(Response.Status.METHOD_NOT_ALLOWED, "POST only")
                    val rawBody = extractBody(session, files)
                    val (ok, body) = AndroidLanSyncStore.handleSyncRequest(rawBody)
                    if (ok) Nano.json(Response.Status.OK, body)
                    else {
                        val msg = if (body.contains("token")) "sync token mismatch" else "invalid sync payload"
                        Nano.json(Response.Status.FORBIDDEN, "{\"code\":403,\"msg\":${gson.toJson(msg)}}")
                    }
                }
                "/sync/v1/snapshot" -> {
                    if (method != "GET") return Nano.jsonError(Response.Status.METHOD_NOT_ALLOWED, "GET only")
                    val snap = AndroidLanSyncStore.localSnapshot()
                    Nano.json(Response.Status.OK, "{\"code\":0,\"snapshot\":${gson.toJson(snap)}}")
                }
                "/config-bundle.json" -> {
                    if (method != "GET") return Nano.jsonError(Response.Status.METHOD_NOT_ALLOWED, "GET only")
                    Nano.json(Response.Status.OK, AndroidLanSyncStore.buildConfigBundle())
                }
                "/diag/export" -> {
                    if (method != "POST") return Nano.jsonError(Response.Status.METHOD_NOT_ALLOWED, "POST only")
                    val allowed = SharedFilePolicy.isWriteAllowed(
                        method,
                        headers["origin"],
                        headers["referer"],
                        headers["host"],
                    )
                    if (!allowed) {
                        return Nano.json(Response.Status.FORBIDDEN, "{\"code\":403,\"msg\":\"origin not allowed\"}")
                    }
                    val ticket = AndroidLanSyncStore.createDiagTicket()
                    Nano.json(Response.Status.OK, "{\"code\":0,\"url\":\"/diag/download?t=$ticket\"}")
                }
                "/diag/download" -> {
                    if (method != "GET") return Nano.jsonError(Response.Status.METHOD_NOT_ALLOWED, "GET only")
                    val t = session.parms["t"].orEmpty()
                    val text = AndroidLanSyncStore.consumeDiagTicket(t)
                        ?: return Nano.json(Response.Status.NOT_FOUND, "{\"code\":404,\"msg\":\"ticket expired or used\"}")
                    val resp = NanoHTTPD.newFixedLengthResponse(Response.Status.OK, "text/plain; charset=utf-8", text)
                    resp.addHeader("Content-Disposition", "attachment; filename=\"onefilm-diag.txt\"")
                    resp
                }
                else -> Nano.jsonError(Response.Status.NOT_FOUND, "not found")
            }
        } catch (e: Exception) {
            Nano.jsonError(Response.Status.INTERNAL_ERROR, e.message ?: "bridge error")
        }
    }

    private fun extractBody(session: IHTTPSession, files: Map<String, String>): String {
        val postData = files["postData"]
        if (!postData.isNullOrBlank()) return postData
        // 兼容某些 NanoHTTPD 版本把 JSON body 按原始字节放进 files 的未知 key 情况（兜底读第一个非文件路径长字符串）
        val candidate = files.values.firstOrNull { it.length > 2 && (it.trimStart().startsWith("{") || it.trimStart().startsWith("[")) }
        if (candidate != null) return candidate
        // 若是 application/x-www-form-urlencoded 提交则重组
        if (session.parameters.isNotEmpty()) {
            val map = LinkedHashMap<String, String>()
            session.parameters.forEach { (k, v) -> map[k] = v?.firstOrNull().orEmpty() }
            return gson.toJson(map)
        }
        return "{}"
    }
}
