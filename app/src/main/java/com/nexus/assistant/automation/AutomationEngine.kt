package com.nexus.assistant.automation

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.MainActivity
import com.example.NexusApplication
import com.example.R
import com.nexus.assistant.core.NotificationChannels
import com.nexus.assistant.data.ReminderEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class CleanupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? NexusApplication ?: return Result.success()
        val settings = app.container.preferences.settingsFlow.first()
        val days = inputData.getInt(KEY_DAYS, settings.autoCleanupDays)
        if (days > 0) {
            app.container.repository.cleanupOldClips(days)
        }
        return Result.success()
    }

    companion object {
        const val KEY_DAYS = "cleanup_days"
        private const val UNIQUE_PERIODIC = "nexus_periodic_clipboard_cleanup"

        fun schedulePeriodic(context: Context) {
            runCatching {
                val req = PeriodicWorkRequestBuilder<CleanupWorker>(24, TimeUnit.HOURS).build()
                WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                    UNIQUE_PERIODIC,
                    ExistingPeriodicWorkPolicy.KEEP,
                    req
                )
            }
        }

        fun runNow(context: Context, days: Int) {
            runCatching {
                val req = OneTimeWorkRequestBuilder<CleanupWorker>()
                    .setInputData(workDataOf(KEY_DAYS to days))
                    .build()
                WorkManager.getInstance(context).enqueue(req)
            }
        }
    }
}

object ReminderScheduler {
    const val EXTRA_REMINDER_ID = "extra_reminder_id"
    const val EXTRA_REMINDER_TITLE = "extra_reminder_title"
    const val EXTRA_REMINDER_NOTES = "extra_reminder_notes"

    fun schedule(context: Context, reminder: ReminderEntity) {
        val now = System.currentTimeMillis()
        val triggerAt = if (reminder.triggerAtMillis <= now) now + 5_000L else reminder.triggerAtMillis
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_REMINDER_ID, reminder.id)
            putExtra(EXTRA_REMINDER_TITLE, reminder.title)
            putExtra(EXTRA_REMINDER_NOTES, reminder.notes)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reminder.id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true
        runCatching {
            if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        }
    }

    fun cancel(context: Context, reminderId: Long) {
        val intent = Intent(context, ReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            reminderId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(pi)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        NotificationChannels.ensureAll(context)
        val id = intent.getLongExtra(ReminderScheduler.EXTRA_REMINDER_ID, System.currentTimeMillis())
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_TITLE) ?: "NEXUS"
        val notes = intent.getStringExtra(ReminderScheduler.EXTRA_REMINDER_NOTES).orEmpty()

        val hasNotifPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else true

        if (hasNotifPerm) {
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_TARGET_ROUTE, "tool/reminders")
            }
            val openPi = PendingIntent.getActivity(
                context,
                id.toInt(),
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(context, NotificationChannels.REMINDERS_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(notes.ifBlank { context.getString(R.string.app_tagline) })
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openPi)
                .build()
            NotificationManagerCompat.from(context).notify(id.toInt(), notification)
        }

        // If repeating daily, schedule next day
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? NexusApplication
                val reminder = app?.container?.repository?.getReminderById(id)
                if (reminder != null && reminder.repeatDaily && !reminder.isCompleted) {
                    val next = reminder.copy(triggerAtMillis = System.currentTimeMillis() + 86_400_000L)
                    app.container.repository.updateReminder(next)
                    ReminderScheduler.schedule(context, next)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? NexusApplication ?: return@launch
                val active = app.container.repository.getActiveReminders()
                active.forEach { ReminderScheduler.schedule(context, it) }
                CleanupWorker.schedulePeriodic(context)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
