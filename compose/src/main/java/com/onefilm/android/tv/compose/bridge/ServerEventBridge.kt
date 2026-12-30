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

    enum class PushAction {
        ADDRESS_DRAFT,
        ADDRESS_KEY_DRAFT,
        ADDRESS_MODEL_DRAFT,
        SAVE_DANMAKU_API,
        SAVE_EPG_URL,
        SAVE_AI_SETTING,
    }

    /** 统一设置推送决策：非地址专用键绝不返回地址草稿，地址草稿携带推送声明的 target（vod/live/epg/wall 等）。 */
    data class SettingDecision(
        val action: PushAction,
        val target: String = "vod",
        val text: String = "",
        val name: String = "",
        val kind: SettingKind? = null,
    )

    @JvmStatic
    @JvmOverloads
    fun classifyPushedSetting(pushed: PushedSetting, currentTargetHint: String = "vod"): SettingDecision {
        val text = pushed.text.trim()
        // 修复回归：二维码带 target=epg/wall/danmaku 时必须原样透传，不能落进 else 被硬编码降级成 vod 触发跳页。
        val rawTarget = pushed.target.trim().lowercase()
        val target = when {
            rawTarget.isNotEmpty() -> rawTarget
            currentTargetHint.trim().isNotEmpty() -> currentTargetHint.trim().lowercase()
            else -> "vod"
        }
        return when (val kind = mapSettingKind(pushed.name)) {
            SettingKind.DANMAKU_API -> SettingDecision(PushAction.SAVE_DANMAKU_API, target, text, pushed.name, kind)
            SettingKind.EPG_URL -> SettingDecision(PushAction.SAVE_EPG_URL, target, text, pushed.name, kind)
            SettingKind.MTRAN_URL, SettingKind.MTRAN_KEY,
            SettingKind.LLM_URL, SettingKind.LLM_KEY, SettingKind.LLM_MODEL,
            -> SettingDecision(PushAction.SAVE_AI_SETTING, target, text, pushed.name, kind)
            SettingKind.ADDRESS_KEY -> SettingDecision(PushAction.ADDRESS_KEY_DRAFT, target, text, pushed.name, kind)
            SettingKind.ADDRESS_MODEL -> SettingDecision(PushAction.ADDRESS_MODEL_DRAFT, target, text, pushed.name, kind)
            SettingKind.ADDRESS_DRAFT -> SettingDecision(PushAction.ADDRESS_DRAFT, target, text, pushed.name, kind)
        }
    }

    /**
     * 计算地址草稿应接收的目标页 target：推送明确声明的 target 优先（支持 vod/live/wall/epg/danmaku/mtran/llm）；
     * 未声明时回退当前页 [currentTarget]。仅支持点播/直播双草稿的页面可传 [fallbackToVod]=true 将其它 target 归到点播。
     */
    @JvmStatic
    @JvmOverloads
    fun resolveReceivingTarget(pushedTarget: String, currentTarget: String = "vod", fallbackToVod: Boolean = false): String {
        val candidate = (if (pushedTarget.isBlank()) currentTarget else pushedTarget).trim().lowercase()
        if (candidate == "vod" || candidate == "live") return candidate
        return if (fallbackToVod) "vod" else candidate.ifBlank { "vod" }
    }

    /**
     * 推送 target → 对应接口行中文标题（与 CATALOG 网络接口分类的 label 一一对应）。
     * 仅认明确的 7 个 target（含兼容别名），未知 target 返回 null（调用方只提示、绝不兜底跳点播接口）。
     */
    @JvmStatic
    fun labelForPushTarget(target: String?): String? = when (target?.trim()?.lowercase()) {
        "vod" -> "点播接口"
        "live" -> "直播接口"
        "epg", "epg_url" -> "EPG 接口"
        "wall", "wallpaper" -> "壁纸接口"
        "danmaku" -> "弹幕 API"
        "mtran" -> "MTranServer字幕接口"
        "llm" -> "AI字幕模型接口"
        else -> null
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
