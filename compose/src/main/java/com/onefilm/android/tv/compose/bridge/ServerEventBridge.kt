package com.onefilm.android.tv.compose.bridge

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.MutableSharedFlow

data class PushedSetting(
    val text: String,
    val name: String,
    /** 推送目标（如 PC 片源页的 vod / live）；空串表示按现有设置页当前接口处理。 */
    val target: String = "",
)

/** 旧版网页推送事件到 Compose 设置弹窗的桥接。 */
object ServerEventBridge {
    private val _settings = MutableSharedFlow<PushedSetting>(extraBufferCapacity = 4)
    val settings = _settings

    /**
     * 手机/网页「远程搜索」推送的关键词。
     * 使用 Compose 状态供 TV / Mobile 主壳常驻消费并跳转到搜索页：
     * 旧 MutableSharedFlow(replay=0) 仅在 SearchRoute 内订阅，不在搜索页或 Mobile 端时 100% 丢词。
     */
    var pendingSearchQuery by mutableStateOf<String?>(null)
        private set

    @JvmStatic
    fun pushSetting(text: String, name: String, target: String = "") {
        _settings.tryEmit(PushedSetting(text, name, target))
    }

    @JvmStatic
    fun pushSearch(keyword: String) {
        if (keyword.isNotBlank()) pendingSearchQuery = keyword.trim()
    }

    /** 主壳消费完成后清空，避免重复导航。 */
    fun consumePendingSearch(): String? {
        val q = pendingSearchQuery
        pendingSearchQuery = null
        return q
    }
}

/** 网页推送键名路由与远程弹幕格式解析纯逻辑（TV/Mobile/PC 设置页共用，防把密钥写进接口地址草稿）。 */
object RemotePushRules {
    enum class SettingKind {
        DANMAKU_API,
        EPG_URL,
        MTRAN_URL,
        MTRAN_KEY,
        LLM_URL,
        LLM_KEY,
        LLM_MODEL,
        ADDRESS_KEY,
        ADDRESS_MODEL,
        ADDRESS_DRAFT,
    }

    data class ParsedDanmaku(
        val timeMs: Long,
        val mode: Int,
        val size: Int,
        val color: Int,
        val body: String,
    )

    @JvmStatic
    fun mapSettingKind(name: String?): SettingKind = when (name.orEmpty()) {
        "danmaku", "弹幕" -> SettingKind.DANMAKU_API
        "epg", "epg_url" -> SettingKind.EPG_URL
        "mtran_url" -> SettingKind.MTRAN_URL
        "mtran_key" -> SettingKind.MTRAN_KEY
        "llm_url" -> SettingKind.LLM_URL
        "llm_key" -> SettingKind.LLM_KEY
        "llm_model" -> SettingKind.LLM_MODEL
        "#key" -> SettingKind.ADDRESS_KEY
        "#model" -> SettingKind.ADDRESS_MODEL
        else -> SettingKind.ADDRESS_DRAFT
    }

    /** 解析网页弹幕格式 [timeOffsetSec,mode,size,color]text，或纯文本弹幕；时间相对当前播放进度偏移。 */
    @JvmStatic
    fun parseDanmaku(raw: String?, currentPositionMs: Long): ParsedDanmaku? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        val m = Regex("^\\[([0-9.]+),(\\d+),(\\d+),(\\d+)\\](.*)$", RegexOption.DOT_MATCHES_ALL).find(text)
        val offsetSec = m?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
        val mode = m?.groupValues?.get(2)?.toIntOrNull() ?: 1
        val size = m?.groupValues?.get(3)?.toIntOrNull() ?: 25
        val color = m?.groupValues?.get(4)?.toIntOrNull() ?: 0xFFFFFF
        val body = (m?.groupValues?.get(5) ?: text).trim()
        if (body.isEmpty()) return null
        return ParsedDanmaku((currentPositionMs + (offsetSec * 1000).toLong()).coerceAtLeast(0L), mode, size, color, body)
    }
}
