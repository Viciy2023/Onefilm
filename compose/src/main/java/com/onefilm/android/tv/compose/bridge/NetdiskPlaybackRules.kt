package com.onefilm.android.tv.compose.bridge

/**
 * 网盘连播与历史恢复的纯规则（跨端共享、无 Android 依赖，可直接单测）。
 */
object NetdiskPlaybackRules {

    private val VIDEO_EXTS = setOf(
        "mp4", "mkv", "avi", "mov", "ts", "m2ts", "mts", "flv", "wmv", "webm", "m4v",
        "mpg", "mpeg", "vob", "rmvb", "rm", "3gp", "ogv", "asf", "divx", "f4v",
    )

    fun isVideoFileName(name: String): Boolean {
        val clean = name.substringBefore('?').substringBefore('#').trim()
        val dot = clean.lastIndexOf('.')
        if (dot < 0 || dot == clean.lastIndexOf('/') + 1) return false
        val ext = clean.substring(dot + 1).lowercase(java.util.Locale.US)
        return ext in VIDEO_EXTS
    }

    fun isPlayableEntry(entry: NetdiskEntry): Boolean =
        !entry.isDirectory && isVideoFileName(entry.name.ifBlank { entry.path })

    /** 过滤当前目录可播视频，保持原有排序顺序。 */
    fun filterPlayableVideos(entries: List<NetdiskEntry>): List<NetdiskEntry> =
        entries.filter(::isPlayableEntry)

    fun indexOfPath(videos: List<NetdiskEntry>, targetPath: String): Int =
        videos.indexOfFirst { it.path == targetPath }.coerceAtLeast(0)

    /** 计算父目录路径：file:// 绝对路径回推父文件目录；相对路径按 / 截断，根目录返回空串。 */
    fun parentPathOf(path: String): String {
        val p = path.trimEnd('/')
        if (p.startsWith("file://")) {
            val local = java.io.File(p.removePrefix("file://"))
            val parent = local.parentFile?.path ?: return ""
            val root = local.toPath().root?.toString().orEmpty()
            return if (parent == root) "file://$parent" else "file://$parent"
        }
        if (p.startsWith("content://")) return ""
        val idx = p.lastIndexOf('/')
        return if (idx <= 0) "" else p.substring(0, idx).trim('/')
    }

    /** 判断历史里存的 episodeUrl 是否仍是可用的网盘原始路径（而非过期的 http 签名直链）。 */
    fun isUsableStoredPath(storedUrl: String?): Boolean {
        val s = storedUrl?.trim().orEmpty()
        if (s.isBlank()) return false
        return !s.startsWith("http://", ignoreCase = true) && !s.startsWith("https://", ignoreCase = true)
    }
}
