package com.onefilm.android.tv.compose.feature.player

/** D14–D18 播放逻辑纯函数规则（TV/Mobile/LITE 共用，便于 JVM 单测）。 */
object PlaybackLogicRules {
    const val NO_TRACKS = -2
    const val TURN_OFF = -1

    /** 字幕循环：轨道 i -> i+1 ... -> 最后一轨 -> 关(-1) -> 第 0 轨；无轨道返回 NO_TRACKS(-2)。 */
    @JvmStatic
    fun nextSubtitleTarget(currentIndex: Int, currentlyOff: Boolean, trackCount: Int): Int {
        if (trackCount <= 0) return NO_TRACKS
        if (currentlyOff || currentIndex < 0) return 0
        val next = currentIndex + 1
        return if (next >= trackCount) TURN_OFF else next
    }

    @JvmStatic
    fun nextColorIndex(currentColor: Int, palette: List<Int>): Int {
        if (palette.isEmpty()) return 0
        val idx = palette.indexOf(currentColor)
        return if (idx < 0) 0 else (idx + 1) % palette.size
    }

    /** 轨道唯一标识：同名不同轨 id 或不同语言的轨道不冲突。 */
    @JvmStatic
    fun trackIdentity(type: Int, id: String?, language: String?, name: String): String =
        "$type|${id.orEmpty()}|${language.orEmpty()}|$name"

    private val BLOCK_WORD_SPLIT = Regex("[,，;；\\s]+")

    @JvmStatic
    fun parseBlockWords(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(BLOCK_WORD_SPLIT).map { it.trim() }.filter { it.isNotEmpty() }
    }

    /** 片头仅在不超过全片 20% 的合理片头区间内自动跳过。 */
    @JvmStatic
    fun shouldSkipOpening(openingMs: Long, durationMs: Long): Boolean =
        durationMs > 0L && openingMs > 1_000L && openingMs.toDouble() <= durationMs * 0.2

    /** 片尾仅在全片最后 30% 合理区间（>=70% 且小于总时长）内且进度已到达时触发跳集。 */
    @JvmStatic
    fun shouldTriggerEnding(endingMs: Long, durationMs: Long, currentPositionMs: Long): Boolean =
        durationMs > 0L && endingMs > 1_000L && endingMs < durationMs &&
            endingMs.toDouble() >= durationMs * 0.7 && currentPositionMs >= endingMs
}
