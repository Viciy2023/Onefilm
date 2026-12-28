package com.onefilm.android.tv.compose.bridge

data class DlnaDevice(val id: String, val name: String)

/** 手机端 DLNA 投屏桥接（仅 mobile flavor 注册）。 */
interface DlnaDataSource {
    suspend fun devices(): List<DlnaDevice>

    fun cast(
        deviceId: String,
        title: String,
        url: String,
        positionMs: Long,
        headers: Map<String, String>,
    )

    /**
     * 带结果回调的投屏（默认回退到原 cast 并立即视为已发送），用于「投屏确认成功后再暂停本地播放」。
     */
    fun castWithCallback(
        deviceId: String,
        title: String,
        url: String,
        positionMs: Long,
        headers: Map<String, String>,
        onResult: (success: Boolean, message: String?) -> Unit,
    ) {
        cast(deviceId, title, url, positionMs, headers)
        onResult(true, null)
    }
}
