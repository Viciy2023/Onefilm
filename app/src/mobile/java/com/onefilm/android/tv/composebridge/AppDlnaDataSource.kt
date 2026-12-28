package com.onefilm.android.tv.composebridge

import com.onefilm.android.tv.App
import com.onefilm.android.tv.bean.CastVideo
import com.onefilm.android.tv.compose.bridge.DlnaDataSource
import com.onefilm.android.tv.compose.bridge.DlnaDevice
import com.onefilm.android.tv.dlna.DLNACast
import com.onefilm.android.tv.dlna.DLNACastManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class AppDlnaDataSource : DlnaDataSource {

    override suspend fun devices(): List<DlnaDevice> = withContext(Dispatchers.Main) {
        val manager = DLNACastManager.get()
        manager.init(App.get())
        manager.search()
        delay(1_800)
        manager.registered.map { DlnaDevice(it.uuid.orEmpty(), it.name.orEmpty()) }
    }

    override fun cast(
        deviceId: String,
        title: String,
        url: String,
        positionMs: Long,
        headers: Map<String, String>,
    ) {
        castWithCallback(deviceId, title, url, positionMs, headers) { _, _ -> }
    }

    override fun castWithCallback(
        deviceId: String,
        title: String,
        url: String,
        positionMs: Long,
        headers: Map<String, String>,
        onResult: (success: Boolean, message: String?) -> Unit,
    ) {
        android.util.Log.i("OneFilmCast", "cast title=$title positionMs=$positionMs url=$url")
        val manager = DLNACastManager.get()
        val device = manager.registered.firstOrNull { it.uuid == deviceId }
        if (device == null) {
            onResult(false, "投屏设备不在线")
            return
        }
        val done = java.util.concurrent.atomic.AtomicBoolean(false)
        DLNACast(
            CastVideo(title, url, positionMs, headers),
            Runnable { if (done.compareAndSet(false, true)) onResult(true, null) },
        ).cast(device) { msg ->
            if (done.compareAndSet(false, true)) onResult(false, msg ?: "投屏失败")
        }
    }
}
