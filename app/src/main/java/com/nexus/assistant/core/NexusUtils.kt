package com.nexus.assistant.core

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import com.example.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object NotificationChannels {
    const val FLOATING_ID = "nexus_floating_assistant"
    const val CAPTURE_ID = "nexus_screen_capture"
    const val REMINDERS_ID = "nexus_reminders"

    fun ensureAll(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            nm.createNotificationChannel(
                NotificationChannel(
                    FLOATING_ID,
                    context.getString(R.string.fgs_floating_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = context.getString(R.string.fgs_floating_channel_desc)
                    setShowBadge(false)
                }
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    CAPTURE_ID,
                    context.getString(R.string.fgs_capture_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = context.getString(R.string.fgs_capture_channel_desc)
                    setShowBadge(false)
                }
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    REMINDERS_ID,
                    context.getString(R.string.reminders_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.reminders_channel_desc)
                }
            )
        }
    }
}

object ClipboardUtils {
    fun copyText(context: Context, text: String, label: String = "NEXUS", toastMsg: String? = null) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        if (!toastMsg.isNullOrBlank()) {
            Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
        }
    }

    fun readCurrentText(context: Context): String? {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
        val clip = cm.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        return clip.getItemAt(0)?.coerceToText(context)?.toString()?.takeIf { it.isNotBlank() }
    }
}

object ShareUtils {
    fun shareText(context: Context, text: String, subject: String? = null) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            if (!subject.isNullOrBlank()) putExtra(Intent.EXTRA_SUBJECT, subject)
        }
        val chooser = Intent.createChooser(sendIntent, "NEXUS").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun openUrl(context: Context, url: String) {
        val normalized = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}

object FormatUtils {
    fun formatTimestamp(millis: Long, language: AppLanguage): String {
        val locale = if (language == AppLanguage.ARABIC) Locale("ar") else Locale.ENGLISH
        val pattern = "d MMM • HH:mm"
        return SimpleDateFormat(pattern, locale).format(Date(millis))
    }

    fun formatDateTime(millis: Long, language: AppLanguage): String {
        val locale = if (language == AppLanguage.ARABIC) Locale("ar") else Locale.ENGLISH
        return SimpleDateFormat("yyyy-MM-dd HH:mm", locale).format(Date(millis))
    }

    fun formatBytes(bytes: Long): String {
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        }
    }
}
