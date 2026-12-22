package com.onefilm.android.tv.composebridge

/** 关于页「渠道」文案：端 + 已安装架构。 */
object AppChannel {

    fun label(packageName: String, primaryCpuAbi: String?, supportedAbis: List<String>): String {
        val pkg = packageName.orEmpty()
        return when {
            pkg.endsWith(".lite") -> "LITE · armeabi-v7a"
            pkg.endsWith(".mobile") -> "Mobile · " + (supportedAbis.firstOrNull() ?: "—")
            else -> "TV · " + (primaryCpuAbi?.takeIf { it.isNotBlank() }
                ?: supportedAbis.firstOrNull()
                ?: "—")
        }
    }
}
