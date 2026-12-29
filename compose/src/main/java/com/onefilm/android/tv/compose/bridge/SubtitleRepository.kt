package com.onefilm.android.tv.compose.bridge

/** 在线字幕候选（来源 assrt）。url 为空时表示还需要取详情。 */
data class SubtitleCandidate(
    val id: Int,
    val name: String,
    val url: String = "",
    val lang: String = "",
)

/**
 * 在线字幕仓库：搜索 → 取文件列表 → 下载到本地，返回可挂载的本地路径。
 * 未配置 token 时 available=false，播放器隐藏「搜索字幕」。
 */
/** 下载/解压完成后的一个本地字幕文件候选。 */
data class DownloadedSubtitle(
    val name: String,
    val path: String,
    val lang: String = "",
)

interface SubtitleRepository {
    val available: Boolean

    suspend fun search(keyword: String): List<SubtitleCandidate>

    suspend fun files(id: Int): List<SubtitleCandidate>

    /** 下载/解压后返回本地字幕文件路径；失败返回 null。 */
    suspend fun download(item: SubtitleCandidate): String?

    /** 下载并返回包内全部解压字幕候选（默认回退单文件 download，保持 PC/旧实现兼容）。 */
    suspend fun downloadAll(item: SubtitleCandidate): List<DownloadedSubtitle> {
        val path = download(item)
        return if (path.isNullOrBlank()) emptyList() else listOf(DownloadedSubtitle(item.name, path, item.lang))
    }

    fun cancel()
}

/** 多语言/合集字幕包语言确定性优选（纯逻辑可单测）：按音轨语言与中文偏好打分，置顶推荐并保留全部候选供切换。 */
object SubtitleLanguagePicker {

    private val GROUP_KEYWORDS = mapOf(
        "zh" to listOf("简体", "简中", "chs", "zh-cn", "zh-hans", "普通话", "国语", "中字", "中文"),
        "cht" to listOf("繁体", "繁中", "cht", "zh-tw", "zh-hant"),
        "en" to listOf("英文", "英语", "eng", "english"),
        "ja" to listOf("日文", "日语", "jpn", "日语"),
        "ko" to listOf("韩文", "韩语", "kor"),
    )

    fun score(item: DownloadedSubtitle, preferredAudioLang: String?): Int {
        val text = "${item.lang} ${item.name}".lowercase()
        val audio = preferredAudioLang.orEmpty().lowercase()
        var score = 0
        val group = when {
            audio.startsWith("zh") || audio.startsWith("chi") || audio.startsWith("zho") ||
                audio.startsWith("cmn") || audio.startsWith("yue") ||
                audio.contains("国") || audio.contains("中") || audio.contains("普") || audio.contains("粤") -> "zh"
            audio.startsWith("en") || audio.startsWith("eng") || audio.contains("英") -> "en"
            audio.startsWith("ja") || audio.startsWith("jpn") || audio.contains("日") -> "ja"
            audio.startsWith("ko") || audio.startsWith("kor") || audio.contains("韩") -> "ko"
            else -> "zh"
        }
        GROUP_KEYWORDS[group]?.forEachIndexed { idx, kw ->
            if (text.contains(kw.lowercase())) score += 60 - idx
        }
        if (group != "zh") {
            GROUP_KEYWORDS["zh"]?.forEach { if (text.contains(it)) score += 20 }
        } else {
            GROUP_KEYWORDS["cht"]?.forEach { if (text.contains(it)) score += 5 }
        }
        if (text.contains("双语") || text.contains("chs&eng") || text.contains("zh-en")) score += 35
        if (item.lang.isNotBlank() && audio.length >= 2 && item.lang.lowercase().startsWith(audio.take(2))) score += 25
        return score
    }

    fun rank(items: List<DownloadedSubtitle>, preferredAudioLang: String?): List<DownloadedSubtitle> =
        items.mapIndexed { idx, it -> Triple(it, score(it, preferredAudioLang), idx) }
            .sortedWith(compareByDescending<Triple<DownloadedSubtitle, Int, Int>> { it.second }.thenBy { it.third })
            .map { it.first }
}
