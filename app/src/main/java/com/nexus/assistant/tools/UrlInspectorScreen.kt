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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.nexus.assistant.core.AppLanguage
import com.nexus.assistant.core.ClipboardUtils
import com.nexus.assistant.core.LocalAppStrings
import com.nexus.assistant.core.ShareUtils
import com.nexus.assistant.domain.TextUtilities
import com.nexus.assistant.settings.SettingsSubTopBar
import com.nexus.assistant.ui.theme.GlassCard
import com.nexus.assistant.ui.theme.JetBrainsMonoFontFamily
import com.nexus.assistant.ui.theme.LocalNexusAccents
import com.nexus.assistant.ui.theme.StatusPill

@Composable
fun UrlInspectorScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val s = LocalAppStrings.current
    val isAr = s.language == AppLanguage.ARABIC
    val accents = LocalNexusAccents.current
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    val report = remember(input) { TextUtilities.inspectUrl(input) }

    Column(modifier = Modifier.fillMaxSize()) {
        SettingsSubTopBar(s.toolUrlInspector, onBack)
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text(if (isAr) "ألصق رابطاً لتحليله وتنظيفه" else "Paste URL to inspect & clean") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (input.isNotBlank()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        if (!report.valid) {
                            Text(
                                if (isAr) "الرابط غير صالح" else "Invalid URL format",
                                color = accents.rose
                            )
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatusPill(
                                    if (report.isHttps) "HTTPS" else "HTTP (Unencrypted)",
                                    if (report.isHttps) accents.emerald else accents.amber,
                                    if (report.isHttps) accents.emeraldContainer else accents.amberContainer
                                )
                                if (report.strippedTrackers.isNotEmpty()) {
                                    StatusPill(
                                        "${report.strippedTrackers.size} trackers removed",
                                        accents.cyan,
                                        accents.glowCyan
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Text("Host: ${report.host}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily))
                            Text("Path: ${report.path}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily))
                            Spacer(Modifier.height(10.dp))
                            Text(if (isAr) "الرابط النظيف:" else "Cleaned URL:", style = MaterialTheme.typography.labelMedium, color = accents.cyan)
                            Text(report.cleanUrl, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily))
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { ClipboardUtils.copyText(context, report.cleanUrl, toastMsg = s.copied) }) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(s.copy)
                                }
                                OutlinedButton(onClick = { ShareUtils.shareText(context, report.cleanUrl) }) {
                                    Icon(Icons.Rounded.Share, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(s.share)
                                }
                                OutlinedButton(onClick = { ShareUtils.openUrl(context, report.cleanUrl) }) {
                                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = null)
                                }
                            }
                        }
                    }
                }
                if (report.queryParams.isNotEmpty()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text(if (isAr) "معلمات الرابط (Query Parameters)" else "Query Parameters", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(6.dp))
                            report.queryParams.forEach { (k, v) ->
                                val isTracker = k in report.strippedTrackers
                                Text(
                                    "$k = $v" + if (isTracker) "  [tracker]" else "",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = if (isTracker) accents.amber else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
