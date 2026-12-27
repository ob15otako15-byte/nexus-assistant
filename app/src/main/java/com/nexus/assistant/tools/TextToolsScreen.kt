package com.nexus.assistant.tools

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.nexus.assistant.core.AppContainer
import com.nexus.assistant.core.AppLanguage
import com.nexus.assistant.core.ClipboardUtils
import com.nexus.assistant.core.LocalAppStrings
import com.nexus.assistant.core.Routes
import com.nexus.assistant.core.ShareUtils
import com.nexus.assistant.domain.TextUtilities
import com.nexus.assistant.settings.SettingsSubTopBar
import com.nexus.assistant.ui.theme.GlassCard
import com.nexus.assistant.ui.theme.LocalNexusAccents

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TextToolsScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val s = LocalAppStrings.current
    val isAr = s.language == AppLanguage.ARABIC
    val accents = LocalNexusAccents.current
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }

    val stats = remember(text) { TextUtilities.computeStats(text) }

    val openDocLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.onSuccess { text = it }
        }
    }
    val saveDocLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
            }.onSuccess {
                Toast.makeText(context, if (isAr) "تم حفظ الملف" else "File saved", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSubTopBar(s.toolTextFormatter, onBack)
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(if (isAr) "الصق أو اكتب النص هنا" else "Paste or type text here") },
                    minLines = 6,
                    modifier = Modifier.fillMaxWidth().testTag("text_tools_input")
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { openDocLauncher.launch(arrayOf("text/plain", "text/markdown", "*/*")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.FileOpen, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (isAr) "استيراد ملف" else "Import File")
                    }
                    OutlinedButton(
                        onClick = { saveDocLauncher.launch("nexus_text_${System.currentTimeMillis()}.txt") },
                        enabled = text.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (isAr) "تصدير TXT" else "Export TXT")
                    }
                }
            }
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(s.toolWordCounter, style = MaterialTheme.typography.titleSmall, color = accents.cyan)
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StatChip(if (isAr) "كلمات" else "Words", "${stats.words}")
                        StatChip(if (isAr) "أحرف" else "Chars", "${stats.characters}")
                        StatChip(if (isAr) "أسطر" else "Lines", "${stats.lines}")
                        StatChip(if (isAr) "دقائق" else "Min", "${stats.readingMinutes}")
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (isAr) "جمل: ${stats.sentences} • فقرات: ${stats.paragraphs} • أحرف عربية: ${stats.arabicChars} • لاتينية: ${stats.latinChars}"
                        else "Sentences: ${stats.sentences} • Paragraphs: ${stats.paragraphs} • Arabic: ${stats.arabicChars} • Latin: ${stats.latinChars}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(if (isAr) "أدوات التنظيف والتنسيق" else "Formatting & Cleanup", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AssistChip(onClick = { text = TextUtilities.cleanWhitespace(text) }, label = { Text(if (isAr) "تنظيف المسافات" else "Clean Spaces") })
                        AssistChip(onClick = { text = TextUtilities.removeEmptyLines(text) }, label = { Text(if (isAr) "حذف الأسطر الفارغة" else "Remove Blank Lines") })
                        AssistChip(onClick = { text = TextUtilities.removeDuplicateLines(text) }, label = { Text(if (isAr) "إزالة المكرر" else "Deduplicate Lines") })
                        AssistChip(onClick = { text = TextUtilities.sortLines(text) }, label = { Text(if (isAr) "ترتيب تصاعدي" else "Sort A-Z") })
                        AssistChip(onClick = { text = TextUtilities.lineNumber(text) }, label = { Text(if (isAr) "ترقيم الأسطر" else "Number Lines") })
                        AssistChip(onClick = { text = TextUtilities.normalizeArabic(text) }, label = { Text(if (isAr) "توحيد الحروف العربية" else "Normalize Arabic") })
                        AssistChip(onClick = { text = TextUtilities.removeDiacritics(text) }, label = { Text(if (isAr) "إزالة التشكيل" else "Strip Diacritics") })
                        AssistChip(onClick = { text = text.uppercase() }, label = { Text("UPPERCASE") })
                        AssistChip(onClick = { text = text.lowercase() }, label = { Text("lowercase") })
                        AssistChip(onClick = { text = TextUtilities.extractiveSummarize(text, 3) }, label = { Text(if (isAr) "تلخيص محلي" else "Local Summary") })
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { ClipboardUtils.copyText(context, text, toastMsg = s.copied) }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = s.copy)
                    }
                    IconButton(onClick = {
                        if (text.isNotBlank()) {
                            container.sendToTranslate(text)
                            onNavigate(Routes.TRANSLATE)
                        }
                    }) { Icon(Icons.Rounded.Translate, contentDescription = s.sendToTranslate) }
                    IconButton(onClick = {
                        if (text.isNotBlank()) {
                            container.sendToAssistant(text)
                            onNavigate(Routes.ASSISTANT)
                        }
                    }) { Icon(Icons.Rounded.AutoAwesome, contentDescription = s.sendToAssistant) }
                    IconButton(onClick = { if (text.isNotBlank()) ShareUtils.shareText(context, text) }) {
                        Icon(Icons.Rounded.Share, contentDescription = s.share)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatChip(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
