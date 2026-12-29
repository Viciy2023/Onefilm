package com.onefilm.android.tv.composebridge

import android.content.Context
import android.graphics.Canvas
import com.google.gson.JsonParser
import com.onefilm.android.tv.aisubtitle.AsrCatalog
import com.onefilm.android.tv.api.config.VodConfig
import com.onefilm.android.tv.compose.R
import com.onefilm.android.tv.compose.bridge.ComposeDependencies
import com.onefilm.android.tv.compose.bridge.TvosAiModelOption
import com.onefilm.android.tv.compose.bridge.TvosCatalog
import com.onefilm.android.tv.compose.bridge.TvosNetdiskSpaceOption
import com.onefilm.android.tv.compose.bridge.TvosOption
import com.onefilm.android.tv.compose.bridge.TvosWallpaperOption
import com.onefilm.android.tv.core.ui.SplashLettersRenderer
import com.onefilm.android.tv.ui.custom.CustomWallView

/**
 * S3：只读 UI 数据出口。
 *
 * 只读取现有配置与列表，不写入、不改 Prefers 键、不触发下载。
 */
class AppTvosCatalog(private val context: Context) : TvosCatalog {

    /** 启动页预览共用渲染器；按 variant 缓存，避免每次重组重建字体。 */
    private val splashRenderers = HashMap<Int, SplashLettersRenderer>()

    /** 与 AsrCatalog 的 minPrimaryBytes 对齐，仅用于显示。 */
    private val modelSizes = mapOf(
        "zh" to "150 MB",
        "zh_small" to "20 MB",
        "en" to "60 MB",
        "en_small" to "30 MB",
        "de" to "60 MB",
        "fr" to "60 MB",
        "es" to "140 MB",
        "ko" to "30 MB",
        "ru" to "100 MB",
        "yue" to "120 MB",
        "ja" to "10 MB",
        "th" to "157 MB",
        "vi" to "77 MB",
        "vi_small" to "34 MB",
        "pt" to "156 MB",
        "it" to "156 MB",
        "ar" to "141 MB",
        "hi" to "250 MB",
        "hi_small" to "104 MB",
        "tr" to "156 MB",
        "nl" to "156 MB",
        "he" to "156 MB",
        "sv" to "156 MB",
        // 2026-12-18 新增：Dolphin 多语（标准 250MB / 精简 104MB）+ bn / fa / NeMo 多语
        "id" to "250 MB", "id_small" to "104 MB",
        "ms" to "250 MB", "ms_small" to "104 MB",
        "fil" to "250 MB", "fil_small" to "104 MB",
        "ur" to "250 MB", "ur_small" to "104 MB",
        "ta" to "250 MB", "ta_small" to "104 MB",
        "te" to "250 MB", "te_small" to "104 MB",
        "gu" to "250 MB", "gu_small" to "104 MB",
        "mr" to "250 MB", "mr_small" to "104 MB",
        "pa" to "250 MB", "pa_small" to "104 MB",
        "ne" to "250 MB", "ne_small" to "104 MB",
        "si" to "250 MB", "si_small" to "104 MB",
        "or" to "250 MB", "or_small" to "104 MB",
        "ks" to "250 MB", "ks_small" to "104 MB",
        "my" to "250 MB", "my_small" to "104 MB",
        "km" to "250 MB", "km_small" to "104 MB",
        "lo" to "250 MB", "lo_small" to "104 MB",
        "jv" to "250 MB", "jv_small" to "104 MB",
        "su" to "250 MB", "su_small" to "104 MB",
        "ps" to "250 MB", "ps_small" to "104 MB",
        "ug" to "250 MB", "ug_small" to "104 MB",
        "uz" to "250 MB", "uz_small" to "104 MB",
        "kk" to "250 MB", "kk_small" to "104 MB",
        "ky" to "250 MB", "ky_small" to "104 MB",
        "mn" to "250 MB", "mn_small" to "104 MB",
        "tg" to "250 MB", "tg_small" to "104 MB",
        "az" to "250 MB", "az_small" to "104 MB",
        "ba" to "250 MB", "ba_small" to "104 MB",
        "bn" to "94 MB", "bn_small" to "104 MB",
        "fa" to "132 MB", "fa_small" to "38 MB",
        "uk" to "132 MB", "pl" to "132 MB", "be" to "132 MB", "hr" to "132 MB",
    )

    override fun dohOptions(): List<TvosOption> = runCatching {
        VodConfig.get().doh.orEmpty().map { TvosOption(value = it.toString(), label = it.name.orEmpty()) }
    }.getOrDefault(emptyList())

    override fun wallpaperOptions(): List<TvosWallpaperOption> =
        listOf(
            // 0 = 无壁纸（CustomWallView 在 wall == 0 时不绘制任何壁纸）。
            TvosWallpaperOption(
                value = 0,
                label = context.getString(R.string.settings_wall_none),
                colorArgb = 0,
            ),
        ) + (1..4).map { index ->
            TvosWallpaperOption(
                value = index,
                label = context.getString(R.string.settings_wall_solid, index),
                colorArgb = CustomWallView.wallColor(index),
            )
        } + TvosWallpaperOption(
            value = 5,
            label = context.getString(R.string.settings_wall_network),
            colorArgb = 0,
        ) + TvosWallpaperOption(
            value = 6,
            label = context.getString(R.string.settings_wall_custom),
            colorArgb = 0,
        )

    override fun aiModelOptions(): List<TvosAiModelOption> {
        val currentCode = runCatching { ComposeDependencies.aiSubtitle?.languageCode() }.getOrNull()
        val installed = runCatching { ComposeDependencies.aiModel?.isInstalled() == true }.getOrDefault(false)
        return runCatching {
            AsrCatalog.all().map { model ->
                TvosAiModelOption(
                    code = model.code,
                    label = aiLanguageLabel(context, model),
                    sizeLabel = modelSizes[model.code].orEmpty(),
                    installed = installed && model.code == currentCode,
                )
            }
        }.getOrDefault(emptyList())
    }

    override fun netdiskSpaces(): List<TvosNetdiskSpaceOption> = runCatching {
        ComposeDependencies.netdiskDataSource.listDrives().map { drive ->
            TvosNetdiskSpaceOption(
                id = drive.id,
                name = drive.name,
                kindLabel = when (drive.type) {
                    0 -> "本地文件夹"
                    1 -> "WebDAV"
                    2 -> "Alist 网页"
                    else -> "网盘"
                },
                address = addressOf(drive.configJson),
            )
        }
    }.getOrDefault(emptyList())

    private fun addressOf(configJson: String): String = runCatching {
        val json = JsonParser.parseString(configJson).asJsonObject
        listOf("url", "path", "uri", "root", "baseUrl").firstNotNullOfOrNull { key ->
            json.get(key)?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }
        }
    }.getOrNull().orEmpty()

    override fun drawSplashLetters(canvas: Canvas, boxWidth: Float, variant: Int) {
        val renderer = splashRenderers.getOrPut(variant) {
            SplashLettersRenderer(
                SplashLettersRenderer.Variant.ONEFILM,
            )
        }
        renderer.layout(boxWidth)
        // 取动画结束帧：字形归位、下划光条停在 14% 常亮，正好是静态预览需要的样子。
        renderer.draw(canvas, SplashLettersRenderer.TOTAL_DURATION_MS)
    }
}
