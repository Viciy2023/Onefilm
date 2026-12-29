package com.onefilm.android.tv.compose.feature.player

import com.onefilm.android.tv.compose.bridge.LegacyTrack

/**
 * 音轨显示名：把 media3 的语言码翻成中文名，再拼编码与声道，例如「国语 · AAC 2.0」。
 *
 * media3 的 `Format.language` 是 ISO 639-2（少数给 639-1），未标注时常见 `und`。
 */
internal fun audioTrackLangTag(): String {
    val tag = runCatching { com.onefilm.android.tv.compose.bridge.LanguageBridge.current() }.getOrDefault("")
    if (tag.isNotBlank()) return tag
    return java.util.Locale.getDefault().language.orEmpty()
}

private fun isTraditionalTag(tag: String): Boolean {
    val l = tag.lowercase()
    return l.contains("zh-tw") || l.contains("zh-hk") || l.contains("zh-hant") || l == "zh-tw"
}

private fun pickByLang(zhCN: String, zhTW: String, en: String, vi: String, th: String): String {
    val tag = audioTrackLangTag().lowercase().replace('_', '-')
    return when {
        tag.startsWith("zh") -> if (isTraditionalTag(tag)) zhTW else zhCN
        tag.startsWith("vi") -> vi
        tag.startsWith("th") -> th
        else -> en
    }
}

internal fun audioLanguageLabel(code: String?): String =
    when (code.orEmpty().lowercase().trim()) {
        "zho", "chi", "cmn", "zh", "zh-cn", "zh-hans" -> pickByLang("国语", "國語", "Chinese", "Tiếng Trung", "จีน")
        "zh-hant", "zh-tw" -> pickByLang("国语", "國語", "Chinese", "Tiếng Trung", "จีน")
        "yue", "cantonese" -> pickByLang("粤语", "粵語", "Cantonese", "Tiếng Quảng Đông", "กวางตุ้ง")
        "eng", "en" -> pickByLang("英语", "英語", "English", "Tiếng Anh", "อังกฤษ")
        "jpn", "ja" -> pickByLang("日语", "日語", "Japanese", "Tiếng Nhật", "ญี่ปุ่น")
        "kor", "ko" -> pickByLang("韩语", "韓語", "Korean", "Tiếng Hàn", "เกาหลี")
        "fra", "fre", "fr" -> pickByLang("法语", "法語", "French", "Tiếng Pháp", "ฝรั่งเศส")
        "deu", "ger", "de" -> pickByLang("德语", "德語", "German", "Tiếng Đức", "เยอรมัน")
        "spa", "es" -> pickByLang("西班牙语", "西班牙語", "Spanish", "Tiếng Tây Ban Nha", "สเปน")
        "rus", "ru" -> pickByLang("俄语", "俄語", "Russian", "Tiếng Nga", "รัสเซีย")
        "tha", "th" -> pickByLang("泰语", "泰語", "Thai", "Tiếng Thái", "ไทย")
        "vie", "vi" -> pickByLang("越南语", "越南語", "Vietnamese", "Tiếng Việt", "เวียดนาม")
        "und" -> ""
        else -> code.orEmpty().trim()
    }

private fun codecLabel(codec: String): String {
    val value = codec.lowercase()
    return when {
        value.contains("mp4a") || value.contains("aac") -> "AAC"
        value.contains("ec-3") || value.contains("eac3") -> "EAC3"
        value.contains("ac-3") || value.contains("ac3") -> "AC3"
        value.contains("dts") -> "DTS"
        value.contains("truehd") -> "TrueHD"
        value.contains("opus") -> "Opus"
        value.contains("flac") -> "FLAC"
        value.contains("mp3") -> "MP3"
        else -> ""
    }
}

private fun channelLabel(channels: Int): String = when {
    channels <= 0 -> ""
    channels == 1 -> "1.0"
    channels == 2 -> "2.0"
    channels == 3 -> "2.1"
    channels == 6 -> "5.1"
    channels == 8 -> "7.1"
    else -> {
        val unit = pickByLang("声道", "聲道", "ch", "kênh", "ช่อง")
        if (audioTrackLangTag().lowercase().startsWith("zh")) "$channels $unit" else "$channels $unit"
    }
}

/**
 * 音轨面板与底栏标签共用的显示名。
 *
 * 优先级：容器里的 `label`（如「国语 TrueHD」）→ 语言码中文名 → 「未标注」，
 * 再追加编码与声道，避免老片只显示 `und`。
 */
internal fun audioTrackDisplayName(track: LegacyTrack): String {
    val raw = track.name.trim()
    val langName = audioLanguageLabel(track.language)
    val base = when {
        raw.isNotEmpty() && !raw.equals("und", ignoreCase = true) && !raw.equals(track.language, true) -> raw
        langName.isNotEmpty() -> langName
        else -> pickByLang("未标注", "未標註", "Unlabeled", "Không rõ", "ไม่ระบุ")
    }
    val extras = listOf(codecLabel(track.codec), channelLabel(track.channels)).filter { it.isNotBlank() }
    return if (extras.isEmpty()) base else "$base · ${extras.joinToString(" ")}"
}
