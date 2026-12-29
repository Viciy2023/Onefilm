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

    /** 弹幕主开关「显示弹幕」联动：开主→三开；关主→三关。返回 (show, load, auto)。 */
    @JvmStatic
    fun danmakuMasterTransition(next: Boolean): Triple<Boolean, Boolean, Boolean> =
        Triple(next, next, next)

    /** 弹幕子开关「弹幕加载 / 自动搜索」独立切换：保持主开关 S 不变，只更新对应子项。返回 (show, load, auto)。 */
    @JvmStatic
    fun danmakuSubTransition(show: Boolean, load: Boolean, auto: Boolean, isLoad: Boolean, next: Boolean): Triple<Boolean, Boolean, Boolean> =
        if (isLoad) Triple(show, next, auto) else Triple(show, load, next)

    /** 自动搜索与下载弹幕仅在 显示弹幕(S) && 弹幕加载(L) && 自动搜索(A) 且配置了弹幕接口时成立。 */
    @JvmStatic
    fun canAutoLoadDanmaku(show: Boolean, load: Boolean, auto: Boolean, apiConfigured: Boolean): Boolean =
        show && load && auto && apiConfigured

    /** 规则 1：冷启动会话弹幕默认关闭。 */
    @JvmStatic
    fun initialSessionDanmakuShow(): Boolean = false

    /** 规则 1 运行期保持：用户在本次运行内手动开启后，切集/换片/换台保持原会话状态不被自动复位。 */
    @JvmStatic
    fun shouldKeepSessionDanmakuOnSwitch(previousSessionShow: Boolean): Boolean = previousSessionShow

    /** 音频软解生效判定：播放器内菜单切软解 或 设置开启「音频偏软解」任一满足即优先软解。 */
    @JvmStatic
    fun effectiveAudioSoft(menuSoft: Boolean, preferAudioSoft: Boolean): Boolean = menuSoft || preferAudioSoft

    /** 视频软解生效判定：菜单切软解 或 设置开启「视频偏软解」任一满足即优先软解。 */
    @JvmStatic
    fun effectiveVideoSoft(menuSoft: Boolean, preferVideoSoft: Boolean): Boolean = menuSoft || preferVideoSoft

    /** 字幕描边宽度档位换算像素：0→0（无描边）；1→1.5dp、2→3dp、4→6dp（乘屏幕 density）。 */
    @JvmStatic
    fun subtitleOutlinePx(edgeWidth: Float, density: Float): Float =
        (edgeWidth.coerceIn(0f, 6f) * 1.5f * density.coerceAtLeast(1f))

    /** 字幕颜色选择联动：颜色生效需要自定义样式（常量 2 = SubtitleSetting.STYLE_CUSTOM）。 */
    @JvmStatic
    fun subtitleStyleAfterColorPick(currentStyle: Int): Int = 2

    /** 弹幕取色索引：colorMode=2 随机用实例随机种子；colorMode=3 彩色按序号循环调色板。 */
    @JvmStatic
    fun danmakuColorIndex(colorMode: Int, sequence: Int, randomSeed: Int, paletteSize: Int): Int {
        if (paletteSize <= 0) return 0
        return when (colorMode) {
            2 -> (randomSeed and Int.MAX_VALUE) % paletteSize
            3 -> ((sequence % paletteSize) + paletteSize) % paletteSize
            else -> 0
        }
    }

    /** 按屏蔽词过滤弹幕文本（当前集已加载内存列表即时重过滤）。 */
    @JvmStatic
    fun filterDanmakuTexts(texts: List<String>, words: List<String>): List<String> {
        if (words.isEmpty()) return texts
        return texts.filter { text -> words.none { w -> text.contains(w) } }
    }

    /** LRU 磁盘缓存裁剪计划：entries 为 (key, sizeBytes, lastAccessMs)，按最久未使用排序依次删除直到 <= limitBytes。 */
    @JvmStatic
    fun lruPrunePlan(entries: List<Triple<String, Long, Long>>, limitBytes: Long): List<String> {
        if (limitBytes <= 0L) return entries.map { it.first }
        val sorted = entries.sortedBy { it.third }
        var total = sorted.sumOf { it.second }
        val out = ArrayList<String>()
        for (e in sorted) {
            if (total <= limitBytes) break
            out.add(e.first)
            total -= e.second
        }
        return out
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
