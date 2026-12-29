package com.onefilm.android.tv.mobileui

import android.app.Activity
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import com.onefilm.android.tv.compose.design.OneFilmTheme
import com.onefilm.android.tv.mobileui.MobileFolderPicker

/** 在手机 XML Activity 里弹出与手机网盘一致的 MobileFolderPicker（MobileDialogCard + MobileDialogButton 统一弹窗）。 */
object MobileFolderPickerHost {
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
            OneFilmTheme(darkTheme = dark) {
                MobileFolderPicker(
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
