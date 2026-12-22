package com.onefilm.android.tv.compose.bridge

/** 更新说明（更新清单 body）解析后的内容块类型。 */
enum class ReleaseNoteKind { HEADING, PARAGRAPH, BULLET }

/** 更新说明内容块：小标题 / 段落 / 列表项。 */
data class ReleaseNoteBlock(val kind: ReleaseNoteKind, val text: String)

/**
 * 把更新清单的 body（简化 Markdown）解析成界面可直接渲染的内容块：
 * - 跳过 `## ` 版本总标题（版本号由界面自己展示）、表格、分隔线与代码围栏；
 * - `###` 及以上作为小标题；
 * - `- ` / `* ` / `· ` 作为列表项；
 * - 其余非空行作为段落，去掉行内粗体标记。
 */
fun parseReleaseNotes(notes: String): List<ReleaseNoteBlock> {
    val result = ArrayList<ReleaseNoteBlock>()
    var inFence = false
    for (raw in notes.lineSequence()) {
        val line = raw.trim()
        if (line.startsWith("```")) {
            inFence = !inFence
            continue
        }
        if (inFence || line.isEmpty()) continue
        if (line.startsWith("|")) continue
        if (line == "---" || line == "***") continue
        val clean = line.replace("**", "").replace("__", "").trim()
        when {
            clean.startsWith("### ") || clean.startsWith("#### ") -> {
                val text = clean.trimStart('#').trim()
                if (text.isNotEmpty()) result += ReleaseNoteBlock(ReleaseNoteKind.HEADING, text)
            }
            clean.startsWith("## ") || clean.startsWith("# ") -> Unit
            clean.startsWith("- ") || clean.startsWith("* ") || clean.startsWith("· ") -> {
                val text = clean.substring(2).trim()
                if (text.isNotEmpty()) result += ReleaseNoteBlock(ReleaseNoteKind.BULLET, text)
            }
            else -> result += ReleaseNoteBlock(ReleaseNoteKind.PARAGRAPH, clean)
        }
    }
    return result
}

/** 逐段比较版本号：latest 是否比 current 新（忽略 `-lite` / `-desktop` 等后缀）。 */
fun releaseVersionNewer(latest: String, current: String): Boolean {
    val a = latest.substringBefore("-").split(".").map { it.trim().toIntOrNull() ?: 0 }
    val b = current.substringBefore("-").split(".").map { it.trim().toIntOrNull() ?: 0 }
    for (i in 0 until maxOf(a.size, b.size)) {
        val x = a.getOrElse(i) { 0 }
        val y = b.getOrElse(i) { 0 }
        if (x != y) return x > y
    }
    return false
}
