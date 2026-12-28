package com.onefilm.android.tv.compose.bridge

data class UpdateInfo(
    val version: String,
    val notes: String,
    val url: String,
    val force: Boolean,
)

/**
 * Compose 宿主通过这个桥接层检查/下载更新，避免 compose 模块反向依赖 app 模块。
 */
interface UpdateDataSource {
    fun check(onResult: (UpdateInfo?) -> Unit)
    /** 手动点击「检查更新」：默认行为与 check 一致；实现类应忽略「忽略版本」与自动检查开关过滤。 */
    fun checkManual(onResult: (UpdateInfo?) -> Unit) = check(onResult)
    fun download(
        url: String,
        onProgress: (Int) -> Unit,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    )
    fun cancelDownload()
    fun ignore()
}

/** 更新弹窗退出与忽略版本策略（纯函数，供 TV/Mobile/LITE 共用与 JVM 单测）。 */
object UpdateDialogPolicy {
    @JvmStatic
    fun canDismiss(force: Boolean, downloading: Boolean, hasError: Boolean, installReady: Boolean): Boolean =
        !downloading && (!force || hasError || installReady)

    @JvmStatic
    fun shouldSkipIgnoredVersion(code: Int, ignoredVersion: Int, manual: Boolean): Boolean =
        !manual && code > 0 && code <= ignoredVersion
}
