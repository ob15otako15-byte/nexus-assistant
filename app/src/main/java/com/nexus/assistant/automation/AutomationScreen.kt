package com.nexus.assistant.automation

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.assistant.core.AppContainer
import com.nexus.assistant.core.AppLanguage
import com.nexus.assistant.core.FormatUtils
import com.nexus.assistant.core.LocalAppStrings
import com.nexus.assistant.core.Routes
import com.nexus.assistant.data.RoutineEntity
import com.nexus.assistant.settings.SettingsSubTopBar
import com.nexus.assistant.ui.theme.GlassCard
import com.nexus.assistant.ui.theme.LocalNexusAccents
import com.nexus.assistant.ui.theme.StatusPill
import kotlinx.coroutines.launch

@Composable
fun AutomationScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val s = LocalAppStrings.current
    val isAr = s.language == AppLanguage.ARABIC
    val accents = LocalNexusAccents.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val routines by container.repository.routines.collectAsStateWithLifecycle(emptyList())

    var showCreate by remember { mutableStateOf(false) }
    var nameInput by remember { mutableStateOf("") }
    var actionType by remember { mutableStateOf("OPEN:tool/translate") }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { nameInput = ""; actionType = "OPEN:tool/translate"; showCreate = true },
                containerColor = accents.cyan,
                contentColor = Color(0xFF06101B),
                modifier = Modifier.testTag("automation_add_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = s.add)
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            SettingsSubTopBar(s.toolAutomation, onBack)
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            if (isAr) "روتينات أندرويد الحقيقية والآمنة" else "Safe Native Android Routines",
                            style = MaterialTheme.typography.titleSmall,
                            color = accents.cyan
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (isAr) "تُنفَّذ الروتينات عبر WorkManager و Intents الرسمية دون تعديل إعدادات النظام المحمية."
                            else "Routines execute via WorkManager and standard Android Intents without modifying protected system settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                items(routines, key = { it.id }) { routine ->
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(routine.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    routine.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = routine.isEnabled,
                                onCheckedChange = {
                                    scope.launch { container.repository.updateRoutine(routine.copy(isEnabled = it)) }
                                }
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                text = routine.lastRunAt?.let { FormatUtils.formatTimestamp(it, s.language) } ?: routine.triggerType,
                                dotColor = accents.emerald,
                                containerColor = accents.emeraldContainer
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Button(
                                    enabled = routine.isEnabled,
                                    onClick = {
                                        scope.launch {
                                            container.repository.updateRoutine(routine.copy(lastRunAt = System.currentTimeMillis()))
                                        }
                                        when {
                                            routine.actionsSpec.startsWith("OPEN:") -> {
                                                val target = routine.actionsSpec.removePrefix("OPEN:")
                                                onNavigate(target)
                                            }
                                            routine.actionsSpec.startsWith("CLEANUP:") -> {
                                                val days = routine.actionsSpec.removePrefix("CLEANUP:").toIntOrNull() ?: 7
                                                CleanupWorker.runNow(context, days)
                                                Toast.makeText(
                                                    context,
                                                    if (isAr) "تم جدولة تنظيف الحافظة ($days أيام)" else "Clipboard cleanup scheduled (${days}d)",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (isAr) "تشغيل" else "Run")
                                }
                                IconButton(onClick = { scope.launch { container.repository.deleteRoutine(routine) } }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = s.delete, tint = accents.rose)
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text(if (isAr) "إنشاء روتين جديد" else "Create Routine") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text(if (isAr) "اسم الروتين" else "Routine name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(if (isAr) "الإجراء:" else "Action:", style = MaterialTheme.typography.labelMedium)
                    listOf(
                        "OPEN:${Routes.TRANSLATE}" to s.toolTranslate,
                        "OPEN:${Routes.OCR}" to s.toolOcr,
                        "OPEN:${Routes.CLIPBOARD}" to s.toolClipboard,
                        "CLEANUP:7" to (if (isAr) "تنظيف الحافظة (7 أيام)" else "Cleanup Clips (7d)")
                    ).forEach { (spec, label) ->
                        FilterChip(
                            selected = actionType == spec,
                            onClick = { actionType = spec },
                            label = { Text(label) }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = nameInput.isNotBlank(),
                    onClick = {
                        val routine = RoutineEntity(
                            name = nameInput.trim(),
                            description = actionType,
                            triggerType = "MANUAL",
                            actionsSpec = actionType
                        )
                        showCreate = false
                        scope.launch { container.repository.saveRoutine(routine) }
                    }
                ) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text(s.cancel) } }
        )
    }
}
