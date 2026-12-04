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
        handleIntent(intent)
        finish()
    }

    /** 入口可能还停在栈顶：此时系统把新的 VIEW/SEND 投到这里，必须同样处理。 */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
        finish()
    }

    private fun handleIntent(incoming: Intent?) {
        when (incoming) {
            null -> routeLauncher()
            else -> when (incoming.action) {
                Intent.ACTION_MAIN -> routeLauncher()
                Intent.ACTION_SEARCH -> startCompose()
                Intent.ACTION_SEND, Intent.ACTION_VIEW -> {
                    ComposeDependencies.externalIntentHandler.handle(this, incoming)
                    // 入口只负责把地址写进 pending，必须再起 Compose 宿主消费，否则冷启动会丢掉
                    startCompose()
                }
                else -> startCompose()
            }
        }
    }

    /** 只有桌面图标冷启动才按「启动页」分流；搜索/分享/深链保持原行为。 */
    private fun routeLauncher() {
        val target = runCatching {
            Prefers.getInt(StartupTarget.KEY, StartupTarget.VOD)
        }.getOrDefault(StartupTarget.VOD)
        if (StartupTarget.isLive(target)) startLive() else startCompose()
    }

    private fun startLive() {
        startActivity(
            Intent(this, LivePlayerActivity::class.java)
                .putExtra(LivePlayerActivity.EXTRA_FROM_STARTUP, true),
        )
    }

    private fun startCompose() {
        // 复用已存在的宿主：新建实例会出现「旧实例先消费 pending、新实例看到空」的竞态
        startActivity(
            Intent(this, MobileComposeActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
    }
}
