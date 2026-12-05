package com.onefilm.android.tv.compose.bridge

/** S3：只读 UI 数据出口。实现方不得写入、不得改 Prefers 键。 */

data class TvosOption(
    val value: String,
    val label: String,
)

data class TvosWallpaperOption(
    val value: Int,
    val label: String,
)

data class TvosAiModelOption(
    val code: String,
    val label: String,
    val sizeLabel: String,
    val installed: Boolean,
)

data class TvosNetdiskSpaceOption(
    val id: Int,
    val name: String,
    val kindLabel: String,
    val address: String,
)

interface TvosCatalog {
    /** 接口 `doh` 列表；「跟随配置」由 UI 按当前值补在最前。 */
    fun dohOptions(): List<TvosOption>

    /** 4 张纯色 + 网络壁纸（值 1–5，对应 Setting.getWall）。 */
    fun wallpaperOptions(): List<TvosWallpaperOption>

    /** AsrCatalog 全集；installed 仅当前语言可判定。 */
    fun aiModelOptions(): List<TvosAiModelOption>

    /** 网盘空间列表（只读）。 */
    fun netdiskSpaces(): List<TvosNetdiskSpaceOption>
}
