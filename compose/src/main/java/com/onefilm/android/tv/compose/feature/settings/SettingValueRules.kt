package com.onefilm.android.tv.compose.feature.settings

/** 设置选项数值与索引解析纯函数：不依赖本地化单位后缀。 */
object SettingValueRules {
    private val NUMBER_REGEX = Regex("\\d+")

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
