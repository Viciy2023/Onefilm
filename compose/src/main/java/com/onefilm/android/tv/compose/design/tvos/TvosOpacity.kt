package com.onefilm.android.tv.compose.design.tvos

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 全局「主题透明度」：所有面板 / 卡片的底板共用这一个值。
 *
 * 0.00–1.00，默认 0.92；设置页里用遥控器左右键按 2% 调节，也支持拖动。
 * 值是 Compose State，改动后所有读取它的页面会自动重组。
 */
object TvosOpacity {
    private const val PREFS = "tvos_ui"
    private const val KEY = "panel_alpha"
    private const val DEFAULT = 0.92f

    var alpha by mutableStateOf(DEFAULT)
        private set

    private var prefs: android.content.SharedPreferences? = null

    fun init(context: Context) {
        if (prefs != null) return
        val sp = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = sp
        alpha = sp.getFloat(KEY, DEFAULT).coerceIn(0f, 1f)
    }

    fun set(value: Float) {
        alpha = value.coerceIn(0f, 1f)
        prefs?.edit()?.putFloat(KEY, alpha)?.apply()
    }

    fun reset() = set(DEFAULT)
}
