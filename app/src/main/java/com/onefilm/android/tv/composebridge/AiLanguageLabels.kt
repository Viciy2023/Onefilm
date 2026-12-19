package com.onefilm.android.tv.composebridge

import android.content.Context
import com.onefilm.android.tv.compose.R
import com.onefilm.android.tv.aisubtitle.AsrCatalog

/**
 * 识别语种的显示名：按当前界面语言本地化（values / zh-rCN / zh-rTW / vi / th）。
 * AsrCatalog.label 仍保留中文作为兜底（无对应字符串资源时使用）。
 */
internal fun aiLanguageLabel(context: Context, model: AsrCatalog): String {
    val res = when (model.code) {
        "zh" -> R.string.ai_lang_zh
        "zh_small" -> R.string.ai_lang_zh_small
        "yue" -> R.string.ai_lang_yue
        "en" -> R.string.ai_lang_en
        "en_small" -> R.string.ai_lang_en_small
        "ja" -> R.string.ai_lang_ja
        "ko" -> R.string.ai_lang_ko
        "th" -> R.string.ai_lang_th
        "vi" -> R.string.ai_lang_vi
        "vi_small" -> R.string.ai_lang_vi_small
        "es" -> R.string.ai_lang_es
        "fr" -> R.string.ai_lang_fr
        "de" -> R.string.ai_lang_de
        "ru" -> R.string.ai_lang_ru
        "pt" -> R.string.ai_lang_pt
        "it" -> R.string.ai_lang_it
        "ar" -> R.string.ai_lang_ar
        "hi" -> R.string.ai_lang_hi
        "hi_small" -> R.string.ai_lang_hi_small
        "tr" -> R.string.ai_lang_tr
        "nl" -> R.string.ai_lang_nl
        "he" -> R.string.ai_lang_he
        "sv" -> R.string.ai_lang_sv
        else -> 0
    }
    return if (res != 0) context.getString(res) else model.label
}
