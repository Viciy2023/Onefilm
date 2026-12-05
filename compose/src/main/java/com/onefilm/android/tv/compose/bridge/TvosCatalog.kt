package com.onefilm.android.tv.compose.bridge

/** S3：只读 UI 数据出口。实现方不得写入、不得改 Prefers 键。 */

data class TvosOption(
    val value: String,
    val label: String,
)

data class TvosWallpaperOption(
    /** 0=无壁纸，1–4=内置纯色，5=网络壁纸（对应 Setting.getWall）。 */
    val value: Int,
    val label: String,
    /** 卡片取色（0x00RRGGBB → ARGB Int）；0 表示无取色（无壁纸 / 网络壁纸）。 */
    val colorArgb: Int = 0,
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

    /** 无壁纸 + 4 张纯色 + 网络壁纸（值 0–5，对应 Setting.getWall）。 */
    fun wallpaperOptions(): List<TvosWallpaperOption>

    /** AsrCatalog 全集；installed 仅当前语言可判定。 */
    fun aiModelOptions(): List<TvosAiModelOption>

    /** 网盘空间列表（只读）。 */
    fun netdiskSpaces(): List<TvosNetdiskSpaceOption>

    /**
     * 把真实启动页字母 LOGO 画进给定画布（只读）。
     *
     * 复用启动页同一个渲染器，预览与真机启动页字形一致。
     * @param canvas 目标画布（已平移到字母框左上角）
     * @param boxWidth 字母框宽度（px）
     * @param variant 0=点播 OneFilm，1=直播 OneTV
     */
    fun drawSplashLetters(canvas: android.graphics.Canvas, boxWidth: Float, variant: Int) {}
}
