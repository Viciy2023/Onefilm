package com.onefilm.android.tv.compose.feature.player

import com.onefilm.android.tv.compose.bridge.DownloadedSubtitle
import com.onefilm.android.tv.compose.bridge.SubtitleLanguagePicker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleLanguagePickerTest {

    @Test
    fun chineseAudioPrefersSimplifiedChineseOverEnglishAndTraditional() {
        val files = listOf(
            DownloadedSubtitle("Show.eng.srt", "/tmp/a.srt", "en"),
            DownloadedSubtitle("Show.cht.srt", "/tmp/b.srt", "cht"),
            DownloadedSubtitle("Show.chs.srt", "/tmp/c.srt", "chs"),
        )
        val ranked = SubtitleLanguagePicker.rank(files, "zho")
        assertEquals("/tmp/c.srt", ranked.first().path)
        assertTrue(ranked.size == 3)
    }

    @Test
    fun englishAudioPrefersEnglishFirst() {
        val files = listOf(
            DownloadedSubtitle("Show.chs.srt", "/tmp/c.srt", "chs"),
            DownloadedSubtitle("Show.en.srt", "/tmp/a.srt", "eng"),
        )
        val ranked = SubtitleLanguagePicker.rank(files, "eng")
        assertEquals("/tmp/a.srt", ranked.first().path)
    }

    @Test
    fun bilingualSubtitleGetsBoost() {
        val files = listOf(
            DownloadedSubtitle("Show.chs.srt", "/tmp/c.srt", "chs"),
            DownloadedSubtitle("Show.简英双语.srt", "/tmp/d.srt", "zh"),
        )
        val ranked = SubtitleLanguagePicker.rank(files, "eng")
        assertTrue(SubtitleLanguagePicker.score(files[1], "zh") > SubtitleLanguagePicker.score(files[0], "zh"))
    }

    @Test
    fun emptyListReturnsEmpty() {
        assertTrue(SubtitleLanguagePicker.rank(emptyList(), "zho").isEmpty())
    }
}
