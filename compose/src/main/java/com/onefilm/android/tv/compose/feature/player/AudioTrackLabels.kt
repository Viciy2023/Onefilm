package com.onefilm.android.tv.compose.feature.player

import com.onefilm.android.tv.compose.bridge.LegacyTrack

/**
 * 音轨显示名：把 media3 的语言码翻成中文名，再拼编码与声道，例如「国语 · AAC 2.0」。
 *
 * media3 的 `Format.language` 是 ISO 639-2（少数给 639-1），未标注时常见 `und`。
 */
internal fun audioLanguageLabel(code: String?): String =
    when (code.orEmpty().lowercase().trim()) {
        "zho", "chi", "cmn", "zh", "zh-cn", "zh-hans", "zh-hant" -> "国语"
        "yue", "cantonese" -> "粤语"
        "eng", "en" -> "英语"
        "jpn", "ja" -> "日语"
        "kor", "ko" -> "韩语"
        "fra", "fre", "fr" -> "法语"
        "deu", "ger", "de" -> "德语"
        "spa", "es" -> "西班牙语"
        "rus", "ru" -> "俄语"
        "tha", "th" -> "泰语"
        "vie", "vi" -> "越南语"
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
    else -> "$channels 声道"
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
        else -> "未标注"
    }
    val extras = listOf(codecLabel(track.codec), channelLabel(track.channels)).filter { it.isNotBlank() }
    return if (extras.isEmpty()) base else "$base · ${extras.joinToString(" ")}"
}
