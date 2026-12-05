package com.onefilm.android.tv.composebridge

import android.content.Context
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

/**
 * S3：只读 UI 数据出口。
 *
 * 只读取现有配置与列表，不写入、不改 Prefers 键、不触发下载。
 */
class AppTvosCatalog(private val context: Context) : TvosCatalog {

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
            ),
        ) + (1..4).map { index ->
            TvosWallpaperOption(
                value = index,
                label = context.getString(R.string.settings_wall_solid, index),
            )
        } + TvosWallpaperOption(
            value = 5,
            label = context.getString(R.string.settings_wall_network),
        )

    override fun aiModelOptions(): List<TvosAiModelOption> {
        val currentCode = runCatching { ComposeDependencies.aiSubtitle?.languageCode() }.getOrNull()
        val installed = runCatching { ComposeDependencies.aiModel?.isInstalled() == true }.getOrDefault(false)
        return runCatching {
            AsrCatalog.all().map { model ->
                TvosAiModelOption(
                    code = model.code,
                    label = model.label,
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
}
