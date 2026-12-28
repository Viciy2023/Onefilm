package com.onefilm.android.tv.composebridge

import com.onefilm.android.tv.App
import com.onefilm.android.tv.compose.bridge.UpdateDataSource
import com.onefilm.android.tv.compose.bridge.UpdateInfo
import com.onefilm.android.tv.setting.Setting
import com.onefilm.android.tv.utils.Download
import com.onefilm.android.tv.utils.FileUtil
import com.onefilm.android.tv.utils.Task
import com.onefilm.android.tv.utils.UpdateManifest
import com.github.catvod.utils.Path
import java.io.File

class AppUpdateDataSource : UpdateDataSource {

    private var download: Download? = null
    /** 最近一次提示的版本号，供 ignore() 精确跳过这一个版本。 */
    private var lastPromptCode: Int = 0

    override fun check(onResult: (UpdateInfo?) -> Unit) = doCheck(manual = false, onResult)

    override fun checkManual(onResult: (UpdateInfo?) -> Unit) = doCheck(manual = true, onResult)

    private fun doCheck(manual: Boolean, onResult: (UpdateInfo?) -> Unit) {
        if (!manual && !Setting.getUpdate()) {
            onResult(null)
            return
        }
        Task.execute {
            val info = runCatching { UpdateManifest.fetch() }.getOrNull()
            val result = if (info != null && UpdateManifest.isNewer(info)) {
                // 「忽略版本」只跳过自动检查；用户手动点击「检查更新」时必须能看到并下载。
                if (com.onefilm.android.tv.compose.bridge.UpdateDialogPolicy.shouldSkipIgnoredVersion(info.code, Setting.getIgnoredVersion(), manual)) {
                    null
                } else {
                    lastPromptCode = info.code
                    UpdateInfo(
                        version = info.version,
                        notes = info.notes.orEmpty(),
                        url = info.url,
                        force = Setting.getForceUpdate(),
                    )
                }
            } else {
                null
            }
            App.post { onResult(result) }
        }
    }

    override fun download(
        url: String,
        onProgress: (Int) -> Unit,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        download?.cancel()
        val task = Download.create(url, Path.cache("update.apk"))
        download = task
        task.start(object : Download.Callback {
            override fun progress(progress: Int) {
                onProgress(progress)
            }

            override fun error(msg: String) {
                onError(msg)
            }

            override fun success(file: File) {
                val ctx = App.get()
                // Android 8+ 未授予「安装未知应用」权限时先引导授权，不盲目调安装器也不把更新当成功关闭
                if (android.os.Build.VERSION.SDK_INT >= 26 && !ctx.packageManager.canRequestPackageInstalls()) {
                    runCatching {
                        val intent = android.content.Intent(
                            android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            android.net.Uri.parse("package:${ctx.packageName}"),
                        ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        ctx.startActivity(intent)
                    }
                    onError(ctx.getString(com.onefilm.android.tv.R.string.app_update_unknown_sources))
                    return
                }
                runCatching { FileUtil.openFile(file) }
                    .onFailure { onError(it.message.orEmpty()); return }
                onSuccess()
            }
        })
    }

    override fun cancelDownload() {
        download?.cancel()
        download = null
    }

    override fun ignore() {
        // 只忽略刚才提示的那个版本，绝不再关掉「检查更新」总开关。
        if (lastPromptCode > 0) Setting.putIgnoredVersion(lastPromptCode)
    }
}
