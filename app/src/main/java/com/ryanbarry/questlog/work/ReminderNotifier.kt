package com.ryanbarry.questlog.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ryanbarry.questlog.MainActivity
import com.ryanbarry.questlog.R

/** Shows the "you haven't played these in a while" reminder. An interface so worker tests can record calls. */
interface ReminderNotifier {
    /** Returns true if a notification was actually posted (false when notifications are not allowed). */
    fun notifyStaleGames(titles: List<String>): Boolean
}

class AndroidReminderNotifier(private val context: Context) : ReminderNotifier {

    /** Channels must exist before posting on Android 8+. Creating an existing channel is a no-op. */
    fun createChannel() {
        val channel = NotificationChannel(CHANNEL_ID, "Backlog reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Reminders about games you're playing but haven't logged in a while"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun notifyStaleGames(titles: List<String>): Boolean {
        if (titles.isEmpty() || !canPostNotifications()) return false

        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val title = if (titles.size == 1) "Still playing ${titles.first()}?" else "${titles.size} games are waiting for you"
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_controller)
            .setContentTitle(title)
            .setContentText("You haven't logged a session in ${StaleGameReminderWorker.STALE_AFTER_DAYS} days.")
            .setStyle(NotificationCompat.BigTextStyle().bigText(titles.joinToString("\n")))
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        return true
    }

    private fun canPostNotifications(): Boolean {
        // POST_NOTIFICATIONS is a runtime permission from Android 13; older versions only have the app-level switch.
        val permissionOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return permissionOk && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private companion object {
        const val CHANNEL_ID = "backlog_reminders"
        const val NOTIFICATION_ID = 1001
    }
}
