package com.ryanbarry.questlog

import android.app.Application
import androidx.work.Configuration
import com.ryanbarry.questlog.work.QuestlogWorkerFactory

/**
 * Builds the dependency container and gives WorkManager a custom WorkerFactory.
 * The default WorkManager initializer is removed in the manifest so this configuration is used.
 */
class QuestlogApplication : Application(), Configuration.Provider {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(this)
        container.reminderNotifier.createChannel()
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(QuestlogWorkerFactory(container.gameRepository, container.reminderNotifier))
            .build()
}
