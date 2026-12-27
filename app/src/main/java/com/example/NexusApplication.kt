package com.example

import android.app.Application
import com.nexus.assistant.automation.CleanupWorker
import com.nexus.assistant.core.AppContainer
import com.nexus.assistant.core.NotificationChannels
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NexusApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationChannels.ensureAll(this)
        appScope.launch {
            container.repository.seedDefaultRoutinesIfEmpty()
        }
        CleanupWorker.schedulePeriodic(this)
    }
}
