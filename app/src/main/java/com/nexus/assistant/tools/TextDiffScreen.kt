package com.nexus.assistant.tools

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nexus.assistant.core.AppLanguage
import com.nexus.assistant.core.LocalAppStrings
import com.nexus.assistant.domain.DiffLineKind
import com.nexus.assistant.domain.TextUtilities
import com.nexus.assistant.settings.SettingsSubTopBar
import com.nexus.assistant.ui.theme.GlassCard
import com.nexus.assistant.ui.theme.JetBrainsMonoFontFamily
import com.nexus.assistant.ui.theme.LocalNexusAccents

@Composable
fun TextDiffScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val s = LocalAppStrings.current
    val isAr = s.language == AppLanguage.ARABIC
    val accents = LocalNexusAccents.current
    var original by remember { mutableStateOf("") }
    var modified by remember { mutableStateOf("") }
    val diff = remember(original, modified) {
        if (original.isEmpty() && modified.isEmpty()) emptyList()
        else TextUtilities.computeDiff(original, modified)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSubTopBar(s.toolTextDiff, onBack)
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                OutlinedTextField(
                    value = original,
                    onValueChange = { original = it },
                    label = { Text(if (isAr) "النص الأصلي" else "Original Text") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                OutlinedTextField(
                    value = modified,
                    onValueChange = { modified = it },
                    label = { Text(if (isAr) "النص المعدّل" else "Modified Text") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (diff.isNotEmpty()) {
                item {
                    val added = diff.count { it.kind == DiffLineKind.ADDED }
                    val removed = diff.count { it.kind == DiffLineKind.REMOVED }
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            if (isAr) "النتيجة: +$added مضافة • -$removed محذوفة"
                            else "Result: +$added added • -$removed removed",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }
                items(diff) { line ->
                    val (bg, prefix, textColor) = when (line.kind) {
                        DiffLineKind.ADDED -> Triple(accents.emeraldContainer, "+ ", accents.emerald)
                        DiffLineKind.REMOVED -> Triple(accents.roseContainer, "- ", accents.rose)
                        DiffLineKind.SAME -> Triple(Color.Transparent, "  ", MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        text = prefix + line.text,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = textColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(bg)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}
