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
        when (val incoming = intent) {
            null -> routeLauncher()
            else -> when (incoming.action) {
                Intent.ACTION_MAIN -> routeLauncher()
                Intent.ACTION_SEARCH -> startCompose()
                Intent.ACTION_SEND, Intent.ACTION_VIEW -> {
                    ComposeDependencies.externalIntentHandler.handle(this, incoming)
                }
                else -> startCompose()
            }
        }
        finish()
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
        startActivity(Intent(this, MobileComposeActivity::class.java))
    }
}
