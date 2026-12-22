package com.onefilm.android.tv.compose.bridge

/** 线路加载超时与错误文案的共享纯逻辑（TV / LITE / Mobile 共用）。 */
object ConfigLoadMessages {
    /** 线路切换/直播接口加载统一超时。 */
    const val TIMEOUT_MS = 15_000L

    fun isTimeout(message: String?): Boolean {
        val text = message.orEmpty().lowercase()
        return text.contains("timeout") || text.contains("timed out") || text.contains("超时")
    }

    fun shortError(message: String?): String =
        message.orEmpty().lineSequence().firstOrNull { it.isNotBlank() }.orEmpty().trim()
}
