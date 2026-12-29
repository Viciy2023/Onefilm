package com.onefilm.android.tv.ui.activity

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.github.catvod.utils.Prefers
import com.onefilm.android.tv.compose.bridge.ComposeDependencies
import com.onefilm.android.tv.composebridge.StartupTarget

/** Mobile-only launcher. TV keeps EntryActivity + ComposeMainActivity untouched. */
class MobileEntryActivity : Activity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(com.github.catvod.utils.LocaleManager.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent, isColdLaunch = savedInstanceState == null && !processHostStarted)
        finish()
    }

    /** 入口可能还停在栈顶：此时系统把新的 VIEW/SEND 投到这里，必须同样处理。 */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent, isColdLaunch = false)
        finish()
    }

    private fun handleIntent(incoming: Intent?, isColdLaunch: Boolean) {
        when (incoming) {
            null -> routeLauncher(isColdLaunch)
            else -> when (incoming.action) {
                Intent.ACTION_MAIN -> routeLauncher(isColdLaunch)
                Intent.ACTION_SEARCH -> {
                    val kw = incoming.getStringExtra(android.app.SearchManager.QUERY)?.trim().orEmpty()
                        .ifBlank { incoming.data?.getQueryParameter("q").orEmpty().trim() }
                    if (kw.isNotBlank()) {
                        com.onefilm.android.tv.compose.bridge.ExternalSearchRequest.pending = kw
                    }
                    startCompose(reorderOnly = false)
                }
                Intent.ACTION_SEND, Intent.ACTION_VIEW -> {
                    // 不支持的外链只给明确提示，不重启/打断当前播放中的 Compose 宿主
                    if (com.onefilm.android.tv.composebridge.AppExternalIntentHandler.isSupportedIntent(this, incoming)) {
                        ComposeDependencies.externalIntentHandler.handle(this, incoming)
                        startCompose(reorderOnly = false)
                    } else {
                        com.onefilm.android.tv.composebridge.AppExternalIntentHandler.notifyUnsupported(this)
                    }
                }
                else -> startCompose(reorderOnly = false)
            }
        }
    }

    /** 只有冷启动且主界面尚未存在时才按「启动页」分流；热启动点图标只把现有任务原样带回前台。 */
    private fun routeLauncher(isColdLaunch: Boolean) {
        if (!isColdLaunch && !isTaskRoot) {
            // 当前任务栈里已有 WebLogin / FileActivity / 主界面等页面：直接结束透明入口，让系统保留原栈顶页面
            return
        }
        if (!isColdLaunch) {
            startCompose(reorderOnly = true)
            return
        }
        val target = runCatching {
            Prefers.getInt(StartupTarget.KEY, StartupTarget.VOD)
        }.getOrDefault(StartupTarget.VOD)
        if (StartupTarget.isLive(target)) {
            processHostStarted = true
            startLive()
        } else {
            startCompose(reorderOnly = false)
        }
    }

    private fun startLive() {
        startActivity(
            Intent(this, LivePlayerActivity::class.java)
                .putExtra(LivePlayerActivity.EXTRA_FROM_STARTUP, true),
        )
    }

    private fun startCompose(reorderOnly: Boolean) {
        processHostStarted = true
        // 热启动复用已存在宿主：禁用 CLEAR_TOP，避免销毁正在输入/登录的 WebLoginActivity 或 FileActivity
        val flags = if (reorderOnly) {
            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP
        } else {
            Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(
            Intent(this, MobileComposeActivity::class.java).addFlags(flags),
        )
    }

    private companion object {
        @Volatile
        private var processHostStarted: Boolean = false
    }
}
