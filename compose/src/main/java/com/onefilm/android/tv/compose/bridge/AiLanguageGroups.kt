package com.onefilm.android.tv.compose.bridge

/** 一个大洲分组：只列出有语言的洲，顺序就是界面显示顺序。 */
data class AiLanguageGroup(val title: String, val codes: List<String>)

/** 设置面板识别语言选择框里的一组控件：标题 + 选项 + 每行列数。 */
data class AiLanguageDisplayGroup(
    val title: String,
    val options: List<AiLanguageOption>,
    val columns: Int,
)

/**
 * 识别语言的界面分组与人工排序（按中文用户常见度，精简档紧跟同语言标准档）。
 *
 * 地球有 6 个有语言的洲，但当前语种都按起源/主体使用区归在亚洲与欧洲；
 * 以后新增非洲/北美洲/南美洲/大洋洲语种时，在 groups 里加分组即可，空分组不会显示。
 */
object AiLanguageGroups {
    val groups: List<AiLanguageGroup> = listOf(
        AiLanguageGroup(
            "亚洲",
            listOf(
                "zh", "zh_small", "yue", "ja", "ko", "th",
                "vi", "vi_small",
                "id", "id_small", "ms", "ms_small", "fil", "fil_small",
                "hi", "hi_small",
                "ur", "ur_small",
                "bn", "bn_small",
                "fa", "fa_small",
                "tr", "ar", "he",
                "my", "my_small", "km", "km_small", "lo", "lo_small",
                "ta", "ta_small", "te", "te_small", "gu", "gu_small",
                "mr", "mr_small", "pa", "pa_small", "ne", "ne_small",
                "si", "si_small", "or", "or_small", "ks", "ks_small",
                "jv", "jv_small", "su", "su_small",
                "ps", "ps_small", "ug", "ug_small",
                "kk", "kk_small", "uz", "uz_small", "ky", "ky_small",
                "mn", "mn_small", "tg", "tg_small",
                "az", "az_small", "ba", "ba_small",
            ),
        ),
        AiLanguageGroup(
            "欧洲",
            listOf(
                "en", "en_small", "de", "fr", "es", "pt", "it", "ru",
                "nl", "sv", "pl", "uk", "be", "hr",
            ),
        ),
    )

    /** 按分组顺序返回存在的语种；includeSmall=false 时精简档不混入洲分组，也不落入“其他”。 */
    fun grouped(
        options: List<AiLanguageOption>,
        includeSmall: Boolean = true,
    ): List<Pair<String, List<AiLanguageOption>>> {
        val byCode = options.associateBy { it.code }
        val used = mutableSetOf<String>()
        val result = mutableListOf<Pair<String, List<AiLanguageOption>>>()
        for (group in groups) {
            val list = group.codes
                .filter { includeSmall || !it.endsWith("_small") }
                .mapNotNull { code ->
                    byCode[code]?.also { used += code }
                }
            if (list.isNotEmpty()) result += group.title to list
        }
        val rest = options.filter { it.code !in used && (includeSmall || !it.code.endsWith("_small")) }
        if (rest.isNotEmpty()) result += "其他" to rest
        return result
    }

    /**
     * 设置面板识别语言选择框：亚洲/欧洲各 5 列，其余条目（精简档等）归入「其他」按 4 列排列，
     * 保证「普通话（精简）」这类长标签完整显示。
     */
    fun groupedForSettings(options: List<AiLanguageOption>): List<AiLanguageDisplayGroup> {
        val byCode = options.associateBy { it.code }
        val result = mutableListOf<AiLanguageDisplayGroup>()
        val used = mutableSetOf<String>()
        for (group in groups) {
            val list = group.codes
                .filter { !it.endsWith("_small") }
                .mapNotNull { code ->
                    byCode[code]?.also { used += code }
                }
            if (list.isNotEmpty()) result += AiLanguageDisplayGroup(group.title, list, columns = 5)
        }
        val other = options.filter { it.code !in used }
        if (other.isNotEmpty()) result += AiLanguageDisplayGroup("其他", other, columns = 4)
        return result
    }
}
