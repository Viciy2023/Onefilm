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
        "id" -> R.string.ai_lang_id
        "id_small" -> R.string.ai_lang_id_small
        "ms" -> R.string.ai_lang_ms
        "ms_small" -> R.string.ai_lang_ms_small
        "fil" -> R.string.ai_lang_fil
        "fil_small" -> R.string.ai_lang_fil_small
        "ur" -> R.string.ai_lang_ur
        "ur_small" -> R.string.ai_lang_ur_small
        "ta" -> R.string.ai_lang_ta
        "ta_small" -> R.string.ai_lang_ta_small
        "te" -> R.string.ai_lang_te
        "te_small" -> R.string.ai_lang_te_small
        "gu" -> R.string.ai_lang_gu
        "gu_small" -> R.string.ai_lang_gu_small
        "mr" -> R.string.ai_lang_mr
        "mr_small" -> R.string.ai_lang_mr_small
        "pa" -> R.string.ai_lang_pa
        "pa_small" -> R.string.ai_lang_pa_small
        "ne" -> R.string.ai_lang_ne
        "ne_small" -> R.string.ai_lang_ne_small
        "si" -> R.string.ai_lang_si
        "si_small" -> R.string.ai_lang_si_small
        "or" -> R.string.ai_lang_or
        "or_small" -> R.string.ai_lang_or_small
        "ks" -> R.string.ai_lang_ks
        "ks_small" -> R.string.ai_lang_ks_small
        "my" -> R.string.ai_lang_my
        "my_small" -> R.string.ai_lang_my_small
        "km" -> R.string.ai_lang_km
        "km_small" -> R.string.ai_lang_km_small
        "lo" -> R.string.ai_lang_lo
        "lo_small" -> R.string.ai_lang_lo_small
        "jv" -> R.string.ai_lang_jv
        "jv_small" -> R.string.ai_lang_jv_small
        "su" -> R.string.ai_lang_su
        "su_small" -> R.string.ai_lang_su_small
        "ps" -> R.string.ai_lang_ps
        "ps_small" -> R.string.ai_lang_ps_small
        "ug" -> R.string.ai_lang_ug
        "ug_small" -> R.string.ai_lang_ug_small
        "uz" -> R.string.ai_lang_uz
        "uz_small" -> R.string.ai_lang_uz_small
        "kk" -> R.string.ai_lang_kk
        "kk_small" -> R.string.ai_lang_kk_small
        "ky" -> R.string.ai_lang_ky
        "ky_small" -> R.string.ai_lang_ky_small
        "mn" -> R.string.ai_lang_mn
        "mn_small" -> R.string.ai_lang_mn_small
        "tg" -> R.string.ai_lang_tg
        "tg_small" -> R.string.ai_lang_tg_small
        "az" -> R.string.ai_lang_az
        "az_small" -> R.string.ai_lang_az_small
        "ba" -> R.string.ai_lang_ba
        "ba_small" -> R.string.ai_lang_ba_small
        "bn" -> R.string.ai_lang_bn
        "bn_small" -> R.string.ai_lang_bn_small
        "fa" -> R.string.ai_lang_fa
        "fa_small" -> R.string.ai_lang_fa_small
        "uk" -> R.string.ai_lang_uk
        "pl" -> R.string.ai_lang_pl
        "be" -> R.string.ai_lang_be
        "hr" -> R.string.ai_lang_hr
        else -> 0
    }
    return if (res != 0) context.getString(res) else model.label
}
