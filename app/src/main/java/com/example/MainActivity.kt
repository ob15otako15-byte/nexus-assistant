package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.nexus.assistant.core.Routes
import com.nexus.assistant.ui.NexusMainApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Extends FragmentActivity so AndroidX BiometricPrompt can authenticate locked clipboard entries.
 * Handles incoming ACTION_SEND and ACTION_PROCESS_TEXT intents gracefully.
 */
class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as NexusApplication
        handleIncomingIntent(intent, app)
        setContent {
            NexusMainApp(container = app.container)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val app = application as NexusApplication
        handleIncomingIntent(intent, app)
    }

    private fun handleIncomingIntent(intent: Intent?, app: NexusApplication) {
        if (intent == null) return
        val targetRoute = intent.getStringExtra(EXTRA_TARGET_ROUTE)
        if (!targetRoute.isNullOrBlank()) {
            app.container.navigateTo(targetRoute)
            intent.removeExtra(EXTRA_TARGET_ROUTE)
            return
        }

        when (intent.action) {
            Intent.ACTION_SEND -> {
                if (intent.type == "text/plain") {
                    val shared = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
                    if (shared.isNotBlank()) {
                        lifecycleScope.launch {
                            val privacy = app.container.preferences.settingsFlow.first().privacyMode
                            app.container.repository.saveClip(shared, privacyMode = privacy)
                            app.container.sendToTranslate(shared)
                        }
                    }
                }
            }
            Intent.ACTION_PROCESS_TEXT -> {
                val selected = intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.trim().orEmpty()
                if (selected.isNotBlank()) {
                    app.container.sendToTranslate(selected)
                    app.container.navigateTo(Routes.TRANSLATE)
                }
            }
        }
    }

    companion object {
        const val EXTRA_TARGET_ROUTE = "nexus_target_route"
    }
}
