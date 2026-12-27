package com.nexus.assistant.clipboard

import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.assistant.core.AppContainer
import com.nexus.assistant.core.AppLanguage
import com.nexus.assistant.core.ClipboardUtils
import com.nexus.assistant.core.FormatUtils
import com.nexus.assistant.core.LocalAppStrings
import com.nexus.assistant.core.ShareUtils
import com.nexus.assistant.data.ClipboardEntity
import com.nexus.assistant.data.SaveClipResult
import com.nexus.assistant.data.UserSettings
import com.nexus.assistant.security.DeviceAuthManager
import com.nexus.assistant.settings.SettingsSubTopBar
import com.nexus.assistant.ui.theme.EmptyStateView
import com.nexus.assistant.ui.theme.GlassCard
import com.nexus.assistant.ui.theme.LocalNexusAccents
import com.nexus.assistant.ui.theme.StatusPill
import kotlinx.coroutines.launch

@Composable
fun ClipboardScreen(
    container: AppContainer,
    settings: UserSettings,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val s = LocalAppStrings.current
    val isAr = s.language == AppLanguage.ARABIC
    val accents = LocalNexusAccents.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val allItems by container.repository.clipboardItems.collectAsStateWithLifecycle(emptyList())
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") }
    var unlockedIds by remember { mutableStateOf(setOf<Long>()) }
    var showAddDialog by remember { mutableStateOf(false) }
    var newClipText by remember { mutableStateOf("") }
    var newClipCategory by remember { mutableStateOf("general") }
    var newClipLock by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<ClipboardEntity?>(null) }
    var editText by remember { mutableStateOf("") }

    val filtered = remember(allItems, search, filter, unlockedIds) {
        allItems.filter { item ->
            val matchFilter = when (filter) {
                "PINNED" -> item.isPinned
                "FAV" -> item.isFavorite
                "URL", "EMAIL", "PHONE", "CODE" -> item.contentType == filter
                else -> true
            }
            val display = if (item.isLocked && item.id !in unlockedIds) "" else container.repository.revealClipContent(item)
            val matchSearch = search.isBlank() || display.contains(search, ignoreCase = true) || item.category.contains(search, ignoreCase = true)
            matchFilter && matchSearch
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { newClipText = ""; newClipLock = false; showAddDialog = true },
                containerColor = accents.cyan,
                contentColor = Color(0xFF06101B),
                modifier = Modifier.testTag("clipboard_add_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = s.add)
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            SettingsSubTopBar(s.toolClipboard, onBack)
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val pasted = ClipboardUtils.readCurrentText(context)
                            if (pasted.isNullOrBlank()) {
                                Toast.makeText(
                                    context,
                                    if (isAr) "الحافظة فارغة أو تم تقييد القراءة" else "Clipboard empty",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                scope.launch {
                                    when (val res = container.repository.saveClip(pasted, settings.privacyMode)) {
                                        is SaveClipResult.Saved -> Toast.makeText(
                                            context,
                                            if (isAr) "تم استيراد النص إلى الحافظة" else "Clip imported",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        is SaveClipResult.SkippedSensitive -> Toast.makeText(
                                            context,
                                            if (isAr) "تم التجاهل لحماية الخصوصية (${res.reason})" else "Skipped by Privacy Mode (${res.reason})",
                                            Toast.LENGTH_LONG
                                        ).show()
                                        SaveClipResult.Empty -> Unit
                                    }
                                }
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("clipboard_import_btn")
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (isAr) "لصق واستيراد" else "Paste & Import")
                    }
                    StatusPill(
                        text = if (settings.privacyMode) (if (isAr) "الخصوصية: نشطة" else "Privacy: ON")
                        else (if (isAr) "الخصوصية: إيقاف" else "Privacy: OFF"),
                        dotColor = if (settings.privacyMode) accents.emerald else accents.amber,
                        containerColor = if (settings.privacyMode) accents.emeraldContainer else accents.amberContainer
                    )
                }

                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text(s.search) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("clipboard_search_input")
                )

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("ALL" to s.all, "PINNED" to s.pin, "FAV" to "★", "URL" to "URL", "EMAIL" to "Email", "PHONE" to "Phone", "CODE" to "Code")
                        .forEach { (key, label) ->
                            FilterChip(
                                selected = filter == key,
                                onClick = { filter = key },
                                label = { Text(label) }
                            )
                        }
                }
            }

            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Rounded.ContentPaste,
                    title = s.empty,
                    subtitle = if (isAr) "اضغط «لصق واستيراد» أو شارك نصاً من أي تطبيق إلى NEXUS." else "Tap Paste & Import or share text from any app into NEXUS."
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        val lockedHidden = item.isLocked && item.id !in unlockedIds
                        val plain = if (lockedHidden) "" else container.repository.revealClipContent(item)

                        GlassCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(
                                        text = item.contentType,
                                        dotColor = accents.cyan,
                                        containerColor = accents.glowCyan
                                    )
                                    if (item.isLocked) {
                                        StatusPill(
                                            text = if (lockedHidden) "Locked" else "Unlocked",
                                            dotColor = accents.violet,
                                            containerColor = accents.glowViolet
                                        )
                                    }
                                }
                                Text(
                                    FormatUtils.formatTimestamp(item.createdAt, s.language),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = if (lockedHidden) (if (isAr) "🔒 محتوى مشفّر — اضغط القفل لفتحه" else "🔒 Encrypted entry — tap lock to unlock") else plain,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                if (!lockedHidden) {
                                    IconButton(onClick = { ClipboardUtils.copyText(context, plain, toastMsg = s.copied) }) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = s.copy)
                                    }
                                    IconButton(onClick = {
                                        container.sendToTranslate(plain)
                                        onNavigate(com.nexus.assistant.core.Routes.TRANSLATE)
                                    }) {
                                        Icon(Icons.Rounded.Translate, contentDescription = s.sendToTranslate)
                                    }
                                    IconButton(onClick = {
                                        container.sendToAssistant(plain)
                                        onNavigate(com.nexus.assistant.core.Routes.ASSISTANT)
                                    }) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = s.sendToAssistant)
                                    }
                                    IconButton(onClick = { ShareUtils.shareText(context, plain) }) {
                                        Icon(Icons.Rounded.Share, contentDescription = s.share)
                                    }
                                    IconButton(onClick = {
                                        editingItem = item
                                        editText = plain
                                    }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = s.edit)
                                    }
                                }
                                IconButton(onClick = {
                                    val activity = context as? FragmentActivity
                                    if (item.isLocked && lockedHidden) {
                                        if (activity != null && DeviceAuthManager.isAvailable(context)) {
                                            DeviceAuthManager.authenticate(
                                                activity,
                                                if (isAr) "فتح عنصر محمي" else "Unlock Private Clip",
                                                if (isAr) "تحقق من هويتك لعرض النص المشفر" else "Authenticate to view encrypted text",
                                                onSuccess = { unlockedIds = unlockedIds + item.id },
                                                onError = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
                                            )
                                        } else {
                                            unlockedIds = unlockedIds + item.id
                                        }
                                    } else {
                                        scope.launch { container.repository.toggleLockClip(item) }
                                        unlockedIds = unlockedIds - item.id
                                    }
                                }) {
                                    Icon(
                                        if (item.isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                        contentDescription = "Lock",
                                        tint = if (item.isLocked) accents.violet else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = {
                                    scope.launch { container.repository.updateClip(item.copy(isFavorite = !item.isFavorite)) }
                                }) {
                                    Icon(
                                        Icons.Rounded.Star,
                                        contentDescription = "Favorite",
                                        tint = if (item.isFavorite) accents.amber else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = {
                                    scope.launch { container.repository.updateClip(item.copy(isPinned = !item.isPinned)) }
                                }) {
                                    Icon(
                                        Icons.Rounded.PushPin,
                                        contentDescription = s.pin,
                                        tint = if (item.isPinned) accents.cyan else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { scope.launch { container.repository.deleteClip(item) } }) {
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

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(if (isAr) "إضافة نص إلى الحافظة" else "Add Clipboard Entry") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newClipText,
                        onValueChange = { newClipText = it },
                        label = { Text(if (isAr) "النص" else "Text") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newClipCategory,
                        onValueChange = { newClipCategory = it },
                        label = { Text(if (isAr) "التصنيف" else "Category") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FilterChip(
                        selected = newClipLock,
                        onClick = { newClipLock = !newClipLock },
                        label = { Text(if (isAr) "قفل وتشفير بـ Keystore" else "Lock & Encrypt (Keystore)") },
                        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val txt = newClipText
                    showAddDialog = false
                    scope.launch {
                        container.repository.saveClip(
                            rawText = txt,
                            privacyMode = settings.privacyMode,
                            category = newClipCategory.ifBlank { "general" },
                            forceLock = newClipLock,
                            bypassSensitiveBlock = newClipLock
                        )
                    }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text(s.cancel) } }
        )
    }

    if (editingItem != null) {
        AlertDialog(
            onDismissRequest = { editingItem = null },
            title = { Text(s.edit) },
            text = {
                OutlinedTextField(
                    value = editText,
                    onValueChange = { editText = it },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val target = editingItem!!
                    val updated = editText
                    editingItem = null
                    scope.launch { container.repository.updateClip(target, updated) }
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { editingItem = null }) { Text(s.cancel) } }
        )
    }
}
