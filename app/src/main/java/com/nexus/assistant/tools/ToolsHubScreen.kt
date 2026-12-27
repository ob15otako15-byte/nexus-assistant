package com.nexus.assistant.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.nexus.assistant.core.LocalAppStrings
import com.nexus.assistant.core.Routes
import com.nexus.assistant.ui.theme.GlassCard
import com.nexus.assistant.ui.theme.IconBadge
import com.nexus.assistant.ui.theme.LocalNexusAccents
import com.nexus.assistant.ui.theme.StatusPill

private data class ToolEntry(
    val title: String,
    val desc: String,
    val icon: ImageVector,
    val accent: Color,
    val route: String,
    val badge: String,
    val tag: String
)

@Composable
fun ToolsHubScreen(onNavigate: (String) -> Unit) {
    val s = LocalAppStrings.current
    val accents = LocalNexusAccents.current

    val tools = listOf(
        ToolEntry(s.toolTranslate, s.toolTranslateDesc, Icons.Rounded.Translate, accents.cyan, Routes.TRANSLATE, s.offlineBadge, "tool_card_translate"),
        ToolEntry(s.toolOcr, s.toolOcrDesc, Icons.Rounded.DocumentScanner, accents.violet, Routes.OCR, s.offlineBadge, "tool_card_ocr"),
        ToolEntry(s.toolClipboard, s.toolClipboardDesc, Icons.Rounded.ContentPaste, accents.emerald, Routes.CLIPBOARD, s.offlineBadge, "tool_card_clipboard"),
        ToolEntry(s.toolAutomation, s.toolAutomationDesc, Icons.Rounded.AutoMode, accents.amber, Routes.AUTOMATION, s.offlineBadge, "tool_card_automation"),
        ToolEntry(s.toolNotes, s.toolNotesDesc, Icons.Rounded.EditNote, accents.cyan, Routes.NOTES, s.offlineBadge, "tool_card_notes"),
        ToolEntry(s.toolReminders, s.toolRemindersDesc, Icons.Rounded.NotificationsActive, accents.rose, Routes.REMINDERS, s.offlineBadge, "tool_card_reminders"),
        ToolEntry(s.toolQr, s.toolQrDesc, Icons.Rounded.QrCode2, accents.emerald, Routes.QR, s.offlineBadge, "tool_card_qr"),
        ToolEntry(s.toolTextFormatter, s.toolTextFormatterDesc, Icons.Rounded.TextFields, accents.violet, Routes.TEXT_TOOLS, s.offlineBadge, "tool_card_text"),
        ToolEntry(s.toolUrlInspector, s.toolUrlInspectorDesc, Icons.Rounded.Link, accents.cyan, Routes.URL_INSPECTOR, s.offlineBadge, "tool_card_url"),
        ToolEntry(s.toolTextDiff, s.toolTextDiffDesc, Icons.AutoMirrored.Rounded.CompareArrows, accents.amber, Routes.TEXT_DIFF, s.offlineBadge, "tool_card_diff")
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = s.navTools,
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = s.tagline,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(tools, key = { it.route }) { entry ->
            GlassCard(
                modifier = Modifier.fillMaxWidth().testTag(entry.tag),
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(14.dp),
                onClick = { onNavigate(entry.route) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    IconBadge(entry.icon, entry.accent, entry.accent.copy(alpha = 0.14f), 48.dp, 24.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(entry.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, fill = false))
                            StatusPill(
                                text = entry.badge,
                                dotColor = accents.emerald,
                                containerColor = accents.emeraldContainer
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            entry.desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
