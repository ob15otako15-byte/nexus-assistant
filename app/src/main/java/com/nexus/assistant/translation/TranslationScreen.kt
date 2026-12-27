package com.nexus.assistant.translation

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.mlkit.nl.translate.TranslateLanguage
import com.nexus.assistant.assistant.AiResult
import com.nexus.assistant.assistant.AssistantAction
import com.nexus.assistant.core.AppContainer
import com.nexus.assistant.core.AppLanguage
import com.nexus.assistant.core.ClipboardUtils
import com.nexus.assistant.core.LocalAppStrings
import com.nexus.assistant.core.ShareUtils
import com.nexus.assistant.data.AiProviderType
import com.nexus.assistant.data.TranslationEntity
import com.nexus.assistant.data.UserSettings
import com.nexus.assistant.settings.SettingsSubTopBar
import com.nexus.assistant.ui.theme.GlassCard
import com.nexus.assistant.ui.theme.LocalNexusAccents
import com.nexus.assistant.ui.theme.NexusGradientButton
import com.nexus.assistant.ui.theme.StatusPill
import kotlinx.coroutines.launch

@Composable
fun TranslationScreen(
    container: AppContainer,
    settings: UserSettings,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val s = LocalAppStrings.current
    val isAr = s.language == AppLanguage.ARABIC
    val accents = LocalNexusAccents.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val history by container.repository.translations.collectAsStateWithLifecycle(emptyList())

    var tab by remember { mutableStateOf(0) } // 0 translate, 1 packs
    var sourceLang by remember { mutableStateOf(TranslateLanguage.ENGLISH) }
    var targetLang by remember { mutableStateOf(TranslateLanguage.ARABIC) }
    var sourceText by remember { mutableStateOf("") }
    var outputText by remember { mutableStateOf("") }
    var lastEngine by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var downloaded by remember { mutableStateOf<Set<String>>(emptySet()) }
    var downloadingCode by remember { mutableStateOf<String?>(null) }
    var srcMenuOpen by remember { mutableStateOf(false) }
    var dstMenuOpen by remember { mutableStateOf(false) }
    var missingHint by remember { mutableStateOf<Pair<String, String>?>(null) }

    LaunchedEffect(Unit) {
        downloaded = container.translationEngine.getDownloadedLanguageCodes()
        val handoff = container.consumeTranslateHandoff()
        if (!handoff.isNullOrBlank()) {
            sourceText = handoff
            val detected = container.translationEngine.detectLanguage(handoff)
            if (detected == TranslateLanguage.ARABIC) {
                sourceLang = TranslateLanguage.ARABIC
                targetLang = TranslateLanguage.ENGLISH
            } else if (detected != null && SUPPORTED_TRANSLATE_LANGUAGES.any { it.code == detected }) {
                sourceLang = detected
                targetLang = TranslateLanguage.ARABIC
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSubTopBar(s.toolTranslate, onBack)
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = tab == 0,
                onClick = { tab = 0 },
                label = { Text(s.toolTranslate) },
                modifier = Modifier.testTag("translate_tab_main")
            )
            FilterChip(
                selected = tab == 1,
                onClick = { tab = 1 },
                label = {
                    Text(
                        if (isAr) "حزم اللغة (${downloaded.size})"
                        else "Language Packs (${downloaded.size})"
                    )
                },
                modifier = Modifier.testTag("translate_tab_packs")
            )
        }

        if (tab == 0) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Language selector + swap
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { srcMenuOpen = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(container.translationEngine.labelFor(sourceLang, isAr), maxLines = 1)
                            }
                            DropdownMenu(expanded = srcMenuOpen, onDismissRequest = { srcMenuOpen = false }) {
                                SUPPORTED_TRANSLATE_LANGUAGES.forEach { opt ->
                                    DropdownMenuItem(
                                        text = { Text("${if (isAr) opt.nameAr else opt.nameEn} ${if (opt.code in downloaded) "✓" else ""}") },
                                        onClick = { sourceLang = opt.code; srcMenuOpen = false }
                                    )
                                }
                            }
                        }
                        IconButton(onClick = {
                            val tmp = sourceLang; sourceLang = targetLang; targetLang = tmp
                            if (outputText.isNotBlank()) {
                                val t = sourceText; sourceText = outputText; outputText = t
                            }
                        }) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = "Swap languages", tint = accents.cyan)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { dstMenuOpen = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(container.translationEngine.labelFor(targetLang, isAr), maxLines = 1)
                            }
                            DropdownMenu(expanded = dstMenuOpen, onDismissRequest = { dstMenuOpen = false }) {
                                SUPPORTED_TRANSLATE_LANGUAGES.forEach { opt ->
                                    DropdownMenuItem(
                                        text = { Text("${if (isAr) opt.nameAr else opt.nameEn} ${if (opt.code in downloaded) "✓" else ""}") },
                                        onClick = { targetLang = opt.code; dstMenuOpen = false }
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = sourceText,
                        onValueChange = { sourceText = it },
                        label = { Text(if (isAr) "النص المصدر" else "Source text") },
                        minLines = 4,
                        trailingIcon = {
                            if (sourceText.isNotEmpty()) {
                                IconButton(onClick = { sourceText = ""; outputText = ""; missingHint = null }) {
                                    Icon(Icons.Rounded.Clear, contentDescription = s.clear)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("translate_source_input")
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NexusGradientButton(
                            text = if (isAr) "ترجمة محلية (Offline)" else "Translate Offline",
                            icon = Icons.Rounded.Translate,
                            enabled = sourceText.isNotBlank() && !busy,
                            modifier = Modifier.weight(1f).testTag("translate_offline_btn"),
                            onClick = {
                                busy = true
                                missingHint = null
                                scope.launch {
                                    when (val res = container.translationEngine.translateOffline(sourceText, sourceLang, targetLang)) {
                                        is TranslateOutcome.Success -> {
                                            outputText = res.text
                                            lastEngine = res.engine
                                            container.repository.saveTranslation(
                                                TranslationEntity(
                                                    sourceText = sourceText.trim(),
                                                    translatedText = res.text,
                                                    sourceLang = sourceLang,
                                                    targetLang = targetLang,
                                                    engine = res.engine
                                                )
                                            )
                                        }
                                        is TranslateOutcome.ModelMissing -> {
                                            missingHint = res.sourceCode to res.targetCode
                                            outputText = ""
                                        }
                                        is TranslateOutcome.Failure -> {
                                            Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                                        }
                                    }
                                    busy = false
                                }
                            }
                        )
                        if (settings.aiProviderType != AiProviderType.NONE && settings.hasAiApiKey) {
                            OutlinedButton(
                                enabled = sourceText.isNotBlank() && !busy,
                                onClick = {
                                    busy = true
                                    scope.launch {
                                        val prompt = "Translate from $sourceLang to $targetLang. Return only the translation:\n$sourceText"
                                        when (val res = container.aiServiceManager.respond(prompt, emptyList(), AssistantAction.TRANSLATE_SIMPLIFY, isAr)) {
                                            is AiResult.Success -> {
                                                outputText = res.text
                                                lastEngine = "${res.engineLabel} (Online)"
                                                container.repository.saveTranslation(
                                                    TranslationEntity(
                                                        sourceText = sourceText.trim(),
                                                        translatedText = res.text,
                                                        sourceLang = sourceLang,
                                                        targetLang = targetLang,
                                                        engine = lastEngine
                                                    )
                                                )
                                            }
                                            is AiResult.Failure -> Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                                        }
                                        busy = false
                                    }
                                }
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = "AI Translate")
                            }
                        }
                    }
                }

                if (busy) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }

                missingHint?.let { (src, dst) ->
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                if (isAr) "يجب تنزيل حزمة اللغة للترجمة دون إنترنت ($src / $dst — حوالي 30 MB لكل حزمة)."
                                else "Language pack required for offline translation ($src / $dst — ~30 MB each).",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = { tab = 1 }) {
                                Icon(Icons.Rounded.CloudDownload, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(if (isAr) "إدارة حزم اللغة" else "Open Language Packs")
                            }
                        }
                    }
                }

                if (outputText.isNotBlank()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(
                                    lastEngine.ifBlank { "ML Kit Offline" },
                                    if (lastEngine.contains("Online")) accents.violet else accents.emerald,
                                    if (lastEngine.contains("Online")) accents.glowViolet else accents.emeraldContainer
                                )
                                Row {
                                    IconButton(onClick = { ClipboardUtils.copyText(context, outputText, toastMsg = s.copied) }) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = s.copy)
                                    }
                                    IconButton(onClick = { ShareUtils.shareText(context, outputText) }) {
                                        Icon(Icons.Rounded.Share, contentDescription = s.share)
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(outputText, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }

                if (history.isNotEmpty()) {
                    item {
                        Text(
                            if (isAr) "سجل الترجمة" else "Translation History",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    items(history.take(10), key = { it.id }) { rec ->
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                sourceText = rec.sourceText
                                outputText = rec.translatedText
                                sourceLang = rec.sourceLang
                                targetLang = rec.targetLang
                                lastEngine = rec.engine
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${rec.sourceLang.uppercase()} → ${rec.targetLang.uppercase()} • ${rec.engine}", style = MaterialTheme.typography.labelSmall, color = accents.cyan)
                                IconButton(onClick = { scope.launch { container.repository.deleteTranslation(rec) } }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = s.delete, tint = accents.rose)
                                }
                            }
                            Text(rec.sourceText, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(rec.translatedText, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        } else {
            // Language Pack Manager Tab
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (isAr) "التنزيل عبر Wi-Fi فقط" else "Wi-Fi Only Downloads", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (isAr) "موصى به لتوفير بيانات الهاتف (~30 MB لكل حزمة)" else "Recommended to save mobile data (~30 MB/pack)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.wifiOnlyModels,
                                onCheckedChange = { scope.launch { container.preferences.setWifiOnlyModels(it) } }
                            )
                        }
                    }
                }
                items(SUPPORTED_TRANSLATE_LANGUAGES, key = { it.code }) { opt ->
                    val isInstalled = opt.code in downloaded
                    val isBusy = downloadingCode == opt.code
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${opt.nameAr} • ${opt.nameEn}", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (isInstalled) (if (isAr) "مثبّتة • جاهزة دون إنترنت" else "Installed • Ready offline")
                                    else "~${opt.estimatedSizeMb} MB",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isInstalled) accents.emerald else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            when {
                                isBusy -> CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.dp)
                                isInstalled -> IconButton(onClick = {
                                    scope.launch {
                                        container.translationEngine.deleteLanguage(opt.code)
                                        downloaded = container.translationEngine.getDownloadedLanguageCodes()
                                    }
                                }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = s.delete, tint = accents.rose)
                                }
                                else -> Button(
                                    onClick = {
                                        downloadingCode = opt.code
                                        scope.launch {
                                            val res = container.translationEngine.downloadLanguage(opt.code, settings.wifiOnlyModels)
                                            downloadingCode = null
                                            if (res.isSuccess) {
                                                downloaded = container.translationEngine.getDownloadedLanguageCodes()
                                                Toast.makeText(context, "${opt.nameEn} downloaded", Toast.LENGTH_SHORT).show()
                                            } else {
                                                Toast.makeText(
                                                    context,
                                                    res.exceptionOrNull()?.localizedMessage ?: "Download failed (check Wi-Fi/internet)",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            }
                                        }
                                    }
                                ) {
                                    Text(if (isAr) "تنزيل" else "Download")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
