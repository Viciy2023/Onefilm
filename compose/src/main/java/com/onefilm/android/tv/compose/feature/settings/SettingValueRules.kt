package com.onefilm.android.tv.compose.feature.settings

/** 设置选项数值与索引解析纯函数：不依赖本地化单位后缀。 */
object SettingValueRules {
    private val NUMBER_REGEX = Regex("\\d+")
    private val TIMEOUT_TOKEN = Regex("^(\\d+(?:\\.\\d+)?)\\s*(ms|毫秒|s|秒|sec|secs|second|seconds)?$", RegexOption.IGNORE_CASE)

    /** 超时字符串解析：支持 "15s"/"30 秒"/"2000ms" 与纯数字（纯数字按秒），非法或越界回退 defaultMs。 */
    @JvmStatic
    fun parseTimeoutMs(raw: String?, defaultMs: Long = 15_000L): Long {
        if (raw.isNullOrBlank()) return defaultMs
        val m = TIMEOUT_TOKEN.find(raw.trim()) ?: return defaultMs
        val value = m.groupValues[1].toDoubleOrNull() ?: return defaultMs
        if (value <= 0.0 || value > 86_400.0) return defaultMs
        val unit = m.groupValues[2].lowercase()
        val ms = if (unit == "ms" || unit == "毫秒") value.toLong() else (value * 1000.0).toLong()
        return if (ms in 1L..86_400_000L) ms else defaultMs
    }

    @JvmStatic
    fun playTimeoutAtIndex(optionIndex: Int, currentSeconds: Int): Int {
        val base = listOf(5, 10, 15, 30, 60)
        val values = if (currentSeconds in base) base else (base + currentSeconds).sorted()
        if (optionIndex < 0 || optionIndex >= values.size) return currentSeconds.takeIf { it > 0 } ?: 15
        return values[optionIndex]
    }

    @JvmStatic
    fun resolveOptionIndex(value: String?, options: List<String>): Int {
        if (value.isNullOrBlank() || options.isEmpty()) return 0
        val exact = options.indexOf(value)
        if (exact >= 0) return exact
        val targetNum = NUMBER_REGEX.find(value)?.value?.toLongOrNull() ?: return 0
        val byNum = options.indexOfFirst { NUMBER_REGEX.find(it)?.value?.toLongOrNull() == targetNum }
        return if (byNum >= 0) byNum else 0
    }
}
