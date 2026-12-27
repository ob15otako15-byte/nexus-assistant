package com.nexus.assistant.tools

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.assistant.core.AppContainer
import com.nexus.assistant.core.AppLanguage
import com.nexus.assistant.core.ClipboardUtils
import com.nexus.assistant.core.FormatUtils
import com.nexus.assistant.core.LocalAppStrings
import com.nexus.assistant.core.Routes
import com.nexus.assistant.core.ShareUtils
import com.nexus.assistant.data.NoteEntity
import com.nexus.assistant.settings.SettingsSubTopBar
import com.nexus.assistant.ui.theme.EmptyStateView
import com.nexus.assistant.ui.theme.GlassCard
import com.nexus.assistant.ui.theme.LocalNexusAccents
import com.nexus.assistant.ui.theme.StatusPill
import kotlinx.coroutines.launch

@Composable
fun NotesScreen(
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
    val notes by container.repository.notes.collectAsStateWithLifecycle(emptyList())

    var search by remember { mutableStateOf("") }
    var editingNote by remember { mutableStateOf<NoteEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var titleInput by remember { mutableStateOf("") }
    var bodyInput by remember { mutableStateOf("") }
    var tagsInput by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val handoff = container.consumeNoteHandoff()
        if (!handoff.isNullOrBlank()) {
            editingNote = null
            titleInput = ""
            bodyInput = handoff
            tagsInput = "snippet"
            showEditor = true
        }
    }

    val filtered = remember(notes, search) {
        notes.filter {
            search.isBlank() || it.title.contains(search, true) || it.body.contains(search, true) || it.tags.contains(search, true)
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingNote = null
                    titleInput = ""; bodyInput = ""; tagsInput = ""
                    showEditor = true
                },
                containerColor = accents.cyan,
                contentColor = Color(0xFF06101B),
                modifier = Modifier.testTag("notes_add_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = s.add)
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            SettingsSubTopBar(s.toolNotes, onBack)
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text(s.search) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            )
            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Rounded.EditNote,
                    title = s.empty,
                    subtitle = if (isAr) "أضف ملاحظة أو مقتطفاً نصياً لحفظه محلياً." else "Add a note or snippet to store locally."
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { note ->
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                editingNote = note
                                titleInput = note.title
                                bodyInput = note.body
                                tagsInput = note.tags
                                showEditor = true
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    note.title.ifBlank { s.toolNotes },
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    FormatUtils.formatTimestamp(note.updatedAt, s.language),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                note.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (note.tags.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                StatusPill(note.tags, accents.violet, accents.glowViolet)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                IconButton(onClick = { ClipboardUtils.copyText(context, note.body, toastMsg = s.copied) }) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = s.copy)
                                }
                                IconButton(onClick = {
                                    container.sendToTranslate(note.body)
                                    onNavigate(Routes.TRANSLATE)
                                }) {
                                    Icon(Icons.Rounded.Translate, contentDescription = s.sendToTranslate)
                                }
                                IconButton(onClick = { ShareUtils.shareText(context, "${note.title}\n\n${note.body}") }) {
                                    Icon(Icons.Rounded.Share, contentDescription = s.share)
                                }
                                IconButton(onClick = {
                                    scope.launch { container.repository.updateNote(note.copy(isPinned = !note.isPinned)) }
                                }) {
                                    Icon(
                                        Icons.Rounded.PushPin,
                                        contentDescription = s.pin,
                                        tint = if (note.isPinned) accents.cyan else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { scope.launch { container.repository.deleteNote(note) } }) {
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

    if (showEditor) {
        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text(if (editingNote == null) s.add else s.edit) },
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
                        value = bodyInput,
                        onValueChange = { bodyInput = it },
                        label = { Text(if (isAr) "المحتوى" else "Content") },
                        minLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tagsInput,
                        onValueChange = { tagsInput = it },
                        label = { Text(if (isAr) "وسم (اختياري)" else "Tag (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val existing = editingNote
                    showEditor = false
                    scope.launch {
                        if (existing == null) {
                            container.repository.saveNote(
                                NoteEntity(title = titleInput.trim(), body = bodyInput.trim(), tags = tagsInput.trim())
                            )
                        } else {
                            container.repository.updateNote(
                                existing.copy(title = titleInput.trim(), body = bodyInput.trim(), tags = tagsInput.trim())
                            )
                        }
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showEditor = false }) { Text(s.cancel) } }
        )
    }
}
