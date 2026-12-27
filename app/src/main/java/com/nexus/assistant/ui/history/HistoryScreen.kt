package com.nexus.assistant.ui.history

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.assistant.core.AppContainer
import com.nexus.assistant.core.ClipboardUtils
import com.nexus.assistant.core.FormatUtils
import com.nexus.assistant.core.LocalAppStrings
import com.nexus.assistant.core.Routes
import com.nexus.assistant.ui.theme.EmptyStateView
import com.nexus.assistant.ui.theme.GlassCard
import com.nexus.assistant.ui.theme.IconBadge
import com.nexus.assistant.ui.theme.LocalNexusAccents

private data class HistoryEntry(
    val id: String,
    val type: String, // CLIP, TRANS, OCR, NOTE
    val title: String,
    val preview: String,
    val copyText: String?,
    val timestamp: Long,
    val icon: ImageVector,
    val route: String
)

@Composable
fun HistoryScreen(
    container: AppContainer,
    onNavigate: (String) -> Unit
) {
    val s = LocalAppStrings.current
    val accents = LocalNexusAccents.current
    val context = LocalContext.current

    val clips by container.repository.clipboardItems.collectAsStateWithLifecycle(emptyList())
    val trans by container.repository.translations.collectAsStateWithLifecycle(emptyList())
    val ocrs by container.repository.ocrRecords.collectAsStateWithLifecycle(emptyList())
    val notes by container.repository.notes.collectAsStateWithLifecycle(emptyList())

    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") }

    val unified = remember(clips, trans, ocrs, notes, search, filter, s.language) {
        buildList {
            clips.forEach {
                val p = if (it.isLocked) "🔒 ••••••" else it.content
                add(HistoryEntry("c_${it.id}", "CLIP", s.toolClipboard, p, if (it.isLocked) null else it.content, it.createdAt, Icons.Rounded.ContentPaste, Routes.CLIPBOARD))
            }
            trans.forEach {
                add(HistoryEntry("t_${it.id}", "TRANS", "${it.sourceLang.uppercase()} → ${it.targetLang.uppercase()}", it.translatedText, it.translatedText, it.createdAt, Icons.Rounded.Translate, Routes.TRANSLATE))
            }
            ocrs.forEach {
                add(HistoryEntry("o_${it.id}", "OCR", "${s.toolOcr} (${it.source})", it.extractedText, it.extractedText, it.createdAt, Icons.Rounded.DocumentScanner, Routes.OCR))
            }
            notes.forEach {
                add(HistoryEntry("n_${it.id}", "NOTE", it.title.ifBlank { s.toolNotes }, it.body, it.body, it.updatedAt, Icons.Rounded.EditNote, Routes.NOTES))
            }
        }
            .filter { filter == "ALL" || it.type == filter }
            .filter { search.isBlank() || it.title.contains(search, true) || it.preview.contains(search, true) }
            .sortedByDescending { it.timestamp }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(s.navHistory, style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text(s.search) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("ALL" to s.all, "CLIP" to s.toolClipboard, "TRANS" to s.toolTranslate, "OCR" to "OCR", "NOTE" to s.toolNotes)
                    .forEach { (k, label) ->
                        FilterChip(selected = filter == k, onClick = { filter = k }, label = { Text(label) })
                    }
            }
        }

        if (unified.isEmpty()) {
            EmptyStateView(Icons.Rounded.History, s.noRecentActivity, s.noRecentActivityDesc)
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(unified, key = { it.id }) { item ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onNavigate(item.route) }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            IconBadge(item.icon, accents.cyan, accents.glowCyan, 40.dp, 20.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                Text(
                                    item.preview,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    FormatUtils.formatTimestamp(item.timestamp, s.language),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (item.copyText != null) {
                                IconButton(onClick = { ClipboardUtils.copyText(context, item.copyText, toastMsg = s.copied) }) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = s.copy)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
