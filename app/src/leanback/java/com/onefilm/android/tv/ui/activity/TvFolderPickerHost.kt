package com.onefilm.android.tv.ui.activity

import android.app.Activity
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import com.onefilm.android.tv.compose.design.tvos.TvosFolderPicker
import com.onefilm.android.tv.compose.design.tvos.TvosTheme

/**
 * 在 XML FileActivity 上弹出 TV/LITE 统一的「选择目录」框 TvosFolderPicker（网盘选择目录同款组件）。
 * 弹窗本身是独立 Compose Dialog（自带遮罩与返回键处理），关闭时销毁宿主 ComposeView。
 */
object TvFolderPickerHost {
    interface Callback {
        fun onDismiss()
        fun onPick(path: String)
    }

    @Volatile
    private var activeView: ComposeView? = null

    @JvmStatic
    fun show(activity: Activity, initial: String, callback: Callback) {
        dismiss(activity)
        val mode = com.github.catvod.utils.Prefers.getInt("compose_theme_mode", 0)
        val dark = when (mode) {
            0 -> false
            1 -> true
            else -> (activity.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                    android.content.res.Configuration.UI_MODE_NIGHT_YES
        }
        val parent = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        val view = ComposeView(activity)
        view.setContent {
            TvosTheme(darkTheme = dark) {
                TvosFolderPicker(
                    initial = initial,
                    onDismiss = {
                        removeActive()
                        callback.onDismiss()
                    },
                    onPick = { path ->
                        removeActive()
                        callback.onPick(path)
                    },
                )
            }
        }
        activeView = view
        parent.addView(view, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        view.bringToFront()
    }

    @JvmStatic
    fun dismiss(activity: Activity) {
        removeActive()
    }

    private fun removeActive() {
        val v = activeView ?: return
        activeView = null
        (v.parent as? ViewGroup)?.removeView(v)
    }
}
