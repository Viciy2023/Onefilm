package com.onefilm.android.tv.compose.bridge

import androidx.compose.runtime.State

/**
 * AI 字幕模型仓库（下载 / 校验 / 安装 / 删除）。
 *
 * <p>LITE 不注入（保持 null），设置页因此不显示下载入口。
 */
interface AiModelBridge {

    /** 当前语种对应的数据集名（清单里的 `dataset`）。 */
    val dataset: String

    /** 展示名（清单里的 `label`）。 */
    val label: String

    /** 清单里的模型总字节数（未取到清单时为 0）。 */
    val totalBytes: Long

    /** 是否正在下载（跨面板生命周期：离开设置页再进来仍可见）。 */
    val downloading: State<Boolean>

    /** 下载进度 0..100。 */
    val progressPct: State<Int>

    /** 是否已安装且校验通过。 */
    fun isInstalled(): Boolean

    /** 已安装占用字节数。 */
    fun installedBytes(): Long

    /**
     * 开始下载（内部后台线程）。
     *
     * @param onProgress 进度回调（主线程）：已下载字节 / 总字节
     * @param onDone     结束回调（主线程）：成功与否 + 失败原因
     * @return 用于取消下载
     */
    fun download(
        onProgress: (downloaded: Long, total: Long) -> Unit,
        onDone: (ok: Boolean, message: String?) -> Unit,
    ): AutoCloseable

    /** 删除已安装的模型。 */
    fun delete()

    // ---- 按模型 code 操作（模型库逐行下载/删除；默认实现保持旧行为） ----

    /** 正在下载的模型 code；null 表示空闲。 */
    val downloadingCode: State<String?>

    /** 指定模型是否已安装且校验通过。 */
    fun isInstalled(code: String): Boolean = isInstalled()

    /** 指定模型已安装占用字节数。 */
    fun installedBytes(code: String): Long = installedBytes()

    /** 下载指定模型（不影响当前识别语种）。 */
    fun download(
        code: String,
        onProgress: (downloaded: Long, total: Long) -> Unit,
        onDone: (ok: Boolean, message: String?) -> Unit,
    ): AutoCloseable = download(onProgress, onDone)

    /** 删除指定模型。 */
    fun delete(code: String) = delete()

    /** 取消尚未开始下载的排队任务（默认无队列桥为空实现）。 */
    fun cancelQueued(code: String) {}

    /** 当前排队等待下载的模型 code 列表（顺序执行）。 */
    val queuedCodes: State<List<String>>
        get() = constantEmptyState()
}

private fun constantEmptyState(): State<List<String>> =
    object : State<List<String>> {
        override val value: List<String> get() = emptyList()
    }

/**
 * 通用模型下载队列（Android 与 PC 共用纯调度类）：
 * 同一时间只跑一个任务；多余提交自动排队去重；前一个完成后自动开始下一个并回调各自的 onDone。
 */
class ModelDownloadQueue(
    private val startWork: (code: String, onProgress: (Long, Long) -> Unit, done: (ok: Boolean, message: String?) -> Unit) -> AutoCloseable,
) {
    private data class Entry(
        val code: String,
        val onProgress: (Long, Long) -> Unit,
        val onDone: (Boolean, String?) -> Unit,
    )

    private val lock = Any()
    private val pending = ArrayList<Entry>()
    private var activeCode: String? = null
    private var activeHandle: AutoCloseable? = null
    private val queuedState = androidx.compose.runtime.mutableStateOf<List<String>>(emptyList())

    val queuedCodes: State<List<String>> get() = queuedState

    fun isActiveOrQueued(code: String): Boolean = synchronized(lock) { activeCode == code || pending.any { it.code == code } }

    fun submit(
        code: String,
        onProgress: (Long, Long) -> Unit,
        onDone: (Boolean, String?) -> Unit,
    ): AutoCloseable {
        val entry = Entry(code, onProgress, onDone)
        synchronized(lock) {
            if (activeCode == code || pending.any { it.code == code }) {
                return AutoCloseable {}
            }
            pending.add(entry)
            queuedState.value = pending.map { it.code }
        }
        drainNext()
        return AutoCloseable {
            cancel(code)
        }
    }

    fun cancelQueued(code: String) {
        synchronized(lock) {
            pending.removeAll { it.code == code }
            queuedState.value = pending.map { it.code }
        }
    }

    private fun cancel(code: String) {
        synchronized(lock) {
            val removed = pending.removeAll { it.code == code }
            queuedState.value = pending.map { it.code }
            if (!removed && activeCode == code) {
                runCatching { activeHandle?.close() }
            }
        }
    }

    private fun drainNext() {
        val nextEntry: Entry
        synchronized(lock) {
            if (activeCode != null || pending.isEmpty()) return
            nextEntry = pending.removeAt(0)
            activeCode = nextEntry.code
            queuedState.value = pending.map { it.code }
        }
        var finishedSync = false
        val handle = try {
            startWork(nextEntry.code, nextEntry.onProgress) { ok, msg ->
                nextEntry.onDone(ok, msg)
                val more = synchronized(lock) {
                    if (activeCode == nextEntry.code) {
                        activeCode = null
                        activeHandle = null
                        pending.isNotEmpty()
                    } else false
                }
                if (more) drainNext()
            }
        } catch (t: Throwable) {
            nextEntry.onDone(false, t.message ?: "启动下载失败")
            null
        }
        synchronized(lock) {
            if (activeCode == nextEntry.code) {
                activeHandle = handle
            } else {
                finishedSync = true
            }
        }
        if (finishedSync) {
            // startWork 在返回 handle 前已同步回调完成并触发下一轮（极端小任务）：当前 handle 直接释放
            runCatching { handle?.close() }
        }
    }
}
