package com.ryanbarry.questlog

import android.content.Context
import androidx.work.WorkManager
import com.ryanbarry.questlog.data.local.QuestlogDatabase
import com.ryanbarry.questlog.data.photo.PhotoStorage
import com.ryanbarry.questlog.data.repository.GameRepository
import com.ryanbarry.questlog.data.repository.OfflineGameRepository
import com.ryanbarry.questlog.sensors.AndroidDeviceSensors
import com.ryanbarry.questlog.sensors.DeviceSensors
import com.ryanbarry.questlog.work.AndroidReminderNotifier
import com.ryanbarry.questlog.work.ReminderScheduler
import java.io.File

/**
 * Manual dependency injection: one place that builds the app's long-lived objects.
 * Tests build their own container (for example with an in-memory database) and pass it in.
 */
interface AppContainer {
    val gameRepository: GameRepository
    val photoStorage: PhotoStorage
    val deviceSensors: DeviceSensors
    val reminderNotifier: AndroidReminderNotifier
    val reminderScheduler: ReminderScheduler
}

class DefaultAppContainer(context: Context) : AppContainer {
    private val appContext = context.applicationContext

    override val gameRepository: GameRepository by lazy {
        OfflineGameRepository(QuestlogDatabase.getInstance(appContext))
    }

    override val photoStorage: PhotoStorage by lazy { PhotoStorage(File(appContext.filesDir, "covers")) }

    override val deviceSensors: DeviceSensors by lazy { AndroidDeviceSensors(appContext) }

    override val reminderNotifier: AndroidReminderNotifier by lazy { AndroidReminderNotifier(appContext) }

    // Lazy so WorkManager is first touched after the Application has supplied its configuration.
    override val reminderScheduler: ReminderScheduler by lazy { ReminderScheduler(WorkManager.getInstance(appContext)) }
}
