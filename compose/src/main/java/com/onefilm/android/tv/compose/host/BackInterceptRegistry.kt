package com.onefilm.android.tv.compose.host

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState

/**
 * TV 局部返回拦截注册表：后进先出（与 Compose BackHandler 优先级语义一致）。
 *
 * 由宿主外层统一常开的 BackHandler 最先调用 [dispatch]，消费成功即不再执行外层路由回退，
 * 彻底消除子页面 BackHandler 因组合先后不同而被外层一刀切回主页截胡的问题。
 */
class BackInterceptRegistry {
    private val callbacks = ArrayList<() -> Boolean>()

    @Synchronized
    fun register(onBack: () -> Boolean): () -> Unit {
        callbacks.add(onBack)
        return {
            synchronized(this) { callbacks.remove(onBack) }
        }
    }

    @Synchronized
    fun dispatch(): Boolean {
        // 逆序快照遍历，避免回调内部改页面状态导致注销时迭代器并发修改
        val snapshot = callbacks.toList().asReversed()
        for (cb in snapshot) {
            if (cb()) return true
        }
        return false
    }
}

/** 进程内唯一 TV 返回拦截单例。 */
object TvBackIntercept {
    private val registry = BackInterceptRegistry()

    fun register(onBack: () -> Boolean): () -> Unit = registry.register(onBack)

    @JvmStatic
    fun dispatch(): Boolean = registry.dispatch()
}

/**
 * 在 TV 宿主内注册局部返回拦截；返回 true 表示已消费，false 表示放行给外层。
 */
@Composable
fun RegisterBackIntercept(enabled: Boolean = true, onBack: () -> Boolean) {
    val currentOnBack by rememberUpdatedState(onBack)
    DisposableEffect(enabled) {
        val unregister = if (enabled) TvBackIntercept.register { currentOnBack() } else null
        onDispose { unregister?.invoke() }
    }
}
