package com.onefilm.android.tv.composebridge

import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.onefilm.android.tv.R
import com.onefilm.android.tv.compose.design.tvos.TvosToast
import com.onefilm.android.tv.compose.bridge.ExternalIntentHandler
import com.onefilm.android.tv.compose.bridge.ExternalPlaybackRequest
import com.onefilm.android.tv.utils.Sniffer

/**
 * 外部 SEND/VIEW 交给 Compose 新播放器。
 *
 * - 本地 content/file URI：直链媒体直接给 Media3；.torrent 种子走种子解析展开；
 * - http(s)/rtmp/rtsp 地址：走播放会话解析；
 * - 磁力/电驴/迅雷/push/jianpian：走统一 push_agent / Source 解析通道，不再提示「不支持」。
 */
class AppExternalIntentHandler : ExternalIntentHandler {

    override fun handle(context: Context, intent: Intent) {
        val req = classify(context, intent)
        if (req != null) {
            ExternalPlaybackRequest.pending = req
        } else {
            notifyUnsupported(context)
        }
    }

    companion object {
        fun notifyUnsupported(context: Context) {
            TvosToast.show(context, context.getString(R.string.external_link_unsupported))
        }

        fun isSupportedIntent(context: Context, intent: Intent): Boolean = classify(context, intent) != null

        /**
         * LITE 精简版（无迅雷 / TVBus / 磁力内核）明确不支持的外部协议与种子类型。
         * 命中后 classify 返回 null，由 handle 统一走 [notifyUnsupported] 提示，且 isSupportedIntent 同步返回 false。
         */
        internal fun isLiteUnsupportedUrl(raw: String, mime: String = ""): Boolean {
            val lower = raw.trim().lowercase(java.util.Locale.ROOT)
            val pathPart = lower.substringBefore(';').substringBefore('?')
            return lower.startsWith("magnet:") ||
                lower.startsWith("ed2k:") ||
                lower.startsWith("thunder:") ||
                lower.startsWith("tvbus:") ||
                lower.startsWith("smb:") ||
                pathPart.endsWith(".torrent") ||
                mime.equals("application/x-bittorrent", ignoreCase = true)
        }

        fun classify(context: Context, intent: Intent): ExternalPlaybackRequest.Request? {
            val raw = when (intent.action) {
                Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)?.let { Sniffer.getUrl(it) ?: it.trim() }
                Intent.ACTION_VIEW -> intent.data?.toString()
                else -> null
            }?.trim()?.takeIf { it.isNotBlank() } ?: return null

            // push:// 包裹：解包内层真实链接后按内层类型走统一通道，不再私拉旧 VideoActivity
            if (raw.startsWith("push://", ignoreCase = true)) {
                val inner = raw.substring(7).let { s -> runCatching { android.net.Uri.decode(s) }.getOrDefault(s) }
                if (inner.startsWith("http://") || inner.startsWith("https://") || inner.startsWith("content://") || inner.startsWith("file://")) {
                    val fake = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(inner))
                    return classify(context, fake)
                }
            }

            val lower = raw.lowercase(java.util.Locale.ROOT)
            val mime = if (raw.startsWith("content://")) {
                runCatching { context.contentResolver.getType(android.net.Uri.parse(raw)).orEmpty() }.getOrDefault("")
            } else ""
            if (context.packageName.endsWith(".lite") && isLiteUnsupportedUrl(raw, mime)) return null
            val isTorrent = lower.substringBefore(';').endsWith(".torrent") || mime == "application/x-bittorrent"

            return when {
                isTorrent -> ExternalPlaybackRequest.Request(raw, direct = false, expand = true)
                raw.startsWith("magnet:", true) || raw.startsWith("ed2k:", true) || raw.startsWith("thunder:", true) ->
                    ExternalPlaybackRequest.Request(raw, direct = false, expand = true)

                raw.startsWith("content://") || raw.startsWith("file://") ->
                    ExternalPlaybackRequest.Request(raw, direct = true)

                raw.startsWith("http://") || raw.startsWith("https://") || raw.startsWith("rtmp://") || raw.startsWith("rtsp://") ->
                    ExternalPlaybackRequest.Request(raw)

                raw.startsWith("jianpian:", true) || raw.startsWith("tvbus:", true) || raw.startsWith("smb://", true) ->
                    ExternalPlaybackRequest.Request(raw, direct = false, expand = false)

                else -> null
            }
        }
    }
}
