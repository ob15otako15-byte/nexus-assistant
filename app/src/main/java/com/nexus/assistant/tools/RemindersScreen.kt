package com.nexus.assistant.tools

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.assistant.automation.ReminderScheduler
import com.nexus.assistant.core.AppContainer
import com.nexus.assistant.core.AppLanguage
import com.nexus.assistant.core.FormatUtils
import com.nexus.assistant.core.LocalAppStrings
import com.nexus.assistant.data.ReminderEntity
import com.nexus.assistant.settings.SettingsSubTopBar
import com.nexus.assistant.ui.theme.EmptyStateView
import com.nexus.assistant.ui.theme.GlassCard
import com.nexus.assistant.ui.theme.LocalNexusAccents
import com.nexus.assistant.ui.theme.StatusPill
import kotlinx.coroutines.launch

@Composable
fun RemindersScreen(
    container: AppContainer,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val s = LocalAppStrings.current
    val isAr = s.language == AppLanguage.ARABIC
    val accents = LocalNexusAccents.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val reminders by container.repository.reminders.collectAsStateWithLifecycle(emptyList())

    var showDialog by remember { mutableStateOf(false) }
    var titleInput by remember { mutableStateOf("") }
    var notesInput by remember { mutableStateOf("") }
    var delayMinutes by remember { mutableIntStateOf(60) }
    var repeatDaily by remember { mutableStateOf(false) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(
                context,
                if (isAr) "الإشعارات معطّلة — لن تظهر تنبيهات التذكير" else "Notifications denied — alerts won't appear",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    titleInput = ""; notesInput = ""; delayMinutes = 60; repeatDaily = false
                    showDialog = true
                },
                containerColor = accents.cyan,
                contentColor = Color(0xFF06101B),
                modifier = Modifier.testTag("reminders_add_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = s.add)
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            SettingsSubTopBar(s.toolReminders, onBack)
            if (reminders.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Rounded.NotificationsActive,
                    title = s.empty,
                    subtitle = if (isAr) "أنشئ تذكيراً أو مهمة لتصلك كإشعار محلي." else "Create a task or reminder to schedule a local notification."
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(reminders, key = { it.id }) { rem ->
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = rem.isCompleted,
                                    onCheckedChange = { done ->
                                        scope.launch {
                                            val updated = rem.copy(isCompleted = done)
                                            container.repository.updateReminder(updated)
                                            if (done) ReminderScheduler.cancel(context, rem.id)
                                            else ReminderScheduler.schedule(context, updated)
                                        }
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        rem.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        textDecoration = if (rem.isCompleted) TextDecoration.LineThrough else null
                                    )
                                    if (rem.notes.isNotBlank()) {
                                        Text(rem.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        StatusPill(
                                            FormatUtils.formatDateTime(rem.triggerAtMillis, s.language),
                                            if (rem.isCompleted) accents.emerald else accents.amber,
                                            if (rem.isCompleted) accents.emeraldContainer else accents.amberContainer
                                        )
                                        if (rem.repeatDaily) {
                                            StatusPill(if (isAr) "يومي" else "Daily", accents.violet, accents.glowViolet)
                                        }
                                    }
                                }
                                IconButton(onClick = {
                                    ReminderScheduler.cancel(context, rem.id)
                                    scope.launch { container.repository.deleteReminder(rem) }
                                }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = s.delete, tint = accents.rose)
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(72.dp)) }
                }
            }
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(if (isAr) "تذكير جديد" else "New Reminder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text(if (isAr) "العنوان" else "Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notesInput,
                        onValueChange = { notesInput = it },
                        label = { Text(if (isAr) "ملاحظة (اختياري)" else "Notes (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(if (isAr) "التنبيه بعد:" else "Remind me in:", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(1 to "1m", 15 to "15m", 60 to "1h", 1440 to "1d").forEach { (mins, label) ->
                            FilterChip(
                                selected = delayMinutes == mins,
                                onClick = { delayMinutes = mins },
                                label = { Text(label) }
                            )
                        }
                    }
                    FilterChip(
                        selected = repeatDaily,
                        onClick = { repeatDaily = !repeatDaily },
                        label = { Text(if (isAr) "تكرار يومي" else "Repeat daily") }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = titleInput.isNotBlank(),
                    onClick = {
                        val triggerAt = System.currentTimeMillis() + delayMinutes * 60_000L
                        val item = ReminderEntity(
                            title = titleInput.trim(),
                            notes = notesInput.trim(),
                            triggerAtMillis = triggerAt,
                            repeatDaily = repeatDaily
                        )
                        showDialog = false
                        scope.launch {
                            val id = container.repository.saveReminder(item)
                            ReminderScheduler.schedule(context, item.copy(id = id))
                        }
                    }
                ) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text(s.cancel) } }
        )
    }
}
