package com.onefilm.android.tv.compose.feature.live

/** 直播数字键选台解析规则：优先按频道台号匹配，回退频道列表 1-based 序号。 */
object LiveKeyRules {
    @JvmStatic
    fun resolveDigitIndex(digits: String?, channelNumbers: List<String>): Int {
        val d = digits?.trim().orEmpty()
        if (d.isEmpty() || !d.all { it.isDigit() }) return -1
        val targetNum = d.toIntOrNull() ?: return -1
        if (targetNum <= 0) return -1
        val byNumber = channelNumbers.indexOfFirst { it.trim().toIntOrNull() == targetNum }
        if (byNumber >= 0) return byNumber
        // 未匹配台号则回退列表序号（1..count -> index 0..count-1）
        return if (targetNum in 1..channelNumbers.size) targetNum - 1 else -1
    }
}
