package com.nexus.assistant.ui.home

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.nexus.assistant.core.AppContainer
import com.nexus.assistant.core.FormatUtils
import com.nexus.assistant.core.LocalAppStrings
import com.nexus.assistant.core.Routes
import com.nexus.assistant.data.AiProviderType
import com.nexus.assistant.data.UserSettings
import com.nexus.assistant.floating.FloatingAssistantService
import com.nexus.assistant.ui.theme.EmptyStateView
import com.nexus.assistant.ui.theme.GlassCard
import com.nexus.assistant.ui.theme.IconBadge
import com.nexus.assistant.ui.theme.LocalNexusAccents
import com.nexus.assistant.ui.theme.NexusGradientButton
import com.nexus.assistant.ui.theme.SectionHeader
import com.nexus.assistant.ui.theme.SpaceGroteskFontFamily
import com.nexus.assistant.ui.theme.StatusPill
import java.util.Calendar

private data class QuickActionItem(
    val title: String,
    val icon: ImageVector,
    val route: String,
    val accent: Color,
    val tag: String
)

private data class ActivityRow(
    val id: String,
    val title: String,
    val subtitle: String,
    val timestamp: Long,
    val icon: ImageVector,
    val route: String
)

@Composable
fun HomeScreen(
    container: AppContainer,
    settings: UserSettings,
    onNavigate: (String) -> Unit
) {
    val s = LocalAppStrings.current
    val accents = LocalNexusAccents.current
    val context = LocalContext.current

    val recentClips by container.repository.recentClipboard.collectAsStateWithLifecycle(emptyList())
    val recentTrans by container.repository.recentTranslations.collectAsStateWithLifecycle(emptyList())
    val recentNotes by container.repository.recentNotes.collectAsStateWithLifecycle(emptyList())

    val greeting = remember(s.language) {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> s.greetingMorning
            hour < 18 -> s.greetingAfternoon
            else -> s.greetingEvening
        }
    }

    val canOverlay = Settings.canDrawOverlays(context)
    val floatingActive = settings.floatingEnabled && canOverlay && !settings.floatingPaused

    val quickActions = listOf(
        QuickActionItem(s.toolTranslate, Icons.Rounded.Translate, Routes.TRANSLATE, accents.cyan, "home_qa_translate"),
        QuickActionItem(s.toolOcr, Icons.Rounded.DocumentScanner, Routes.OCR, accents.violet, "home_qa_ocr"),
        QuickActionItem(s.toolClipboard, Icons.Rounded.ContentPaste, Routes.CLIPBOARD, accents.emerald, "home_qa_clipboard"),
        QuickActionItem(s.toolQr, Icons.Rounded.QrCode2, Routes.QR, accents.amber, "home_qa_qr"),
        QuickActionItem(s.toolNotes, Icons.Rounded.EditNote, Routes.NOTES, accents.cyan, "home_qa_notes"),
        QuickActionItem(s.toolReminders, Icons.Rounded.NotificationsActive, Routes.REMINDERS, accents.rose, "home_qa_reminders")
    )

    val activity = remember(recentClips, recentTrans, recentNotes, s.language) {
        buildList {
            recentClips.forEach {
                val preview = if (it.isLocked) "🔒 ••••••" else it.content.take(56)
                add(ActivityRow("c_${it.id}", s.toolClipboard, preview, it.createdAt, Icons.Rounded.ContentPaste, Routes.CLIPBOARD))
            }
            recentTrans.forEach {
                add(ActivityRow("t_${it.id}", "${it.sourceLang.uppercase()} → ${it.targetLang.uppercase()}", it.translatedText.take(56), it.createdAt, Icons.Rounded.Translate, Routes.TRANSLATE))
            }
            recentNotes.forEach {
                add(ActivityRow("n_${it.id}", it.title.ifBlank { s.toolNotes }, it.body.take(56), it.updatedAt, Icons.Rounded.EditNote, Routes.NOTES))
            }
        }.sortedByDescending { it.timestamp }.take(6)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "NEXUS",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                StatusPill(
                    text = if (canOverlay) s.permissionsCenter else s.needed,
                    dotColor = if (canOverlay) accents.emerald else accents.amber,
                    containerColor = if (canOverlay) accents.emeraldContainer else accents.amberContainer,
                    modifier = Modifier.testTag("home_permissions_pill")
                )
            }
        }

        // Hero Assistant Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .border(1.dp, accents.glassBorder, RoundedCornerShape(26.dp))
                    .background(Color(0xFF0A1222))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.nexus_hero_bg_1798369708303),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .matchParentSize()
                        .alpha(0.75f)
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xAA070B14),
                                    Color(0x660B1120),
                                    Color(0xAA170F2E)
                                )
                            )
                        )
                )
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = accents.cyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (settings.aiProviderType != AiProviderType.NONE && settings.hasAiApiKey)
                                s.onlineBadge else s.localUtilityBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = accents.cyan
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = s.heroSubtitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Spacer(Modifier.height(14.dp))
                    NexusGradientButton(
                        text = s.heroCta,
                        icon = Icons.Rounded.AutoAwesome,
                        modifier = Modifier.testTag("home_ask_assistant_btn"),
                        onClick = { onNavigate(Routes.ASSISTANT) }
                    )
                }
            }
        }

        // Floating Bubble Live Control Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IconBadge(
                        icon = Icons.Rounded.BubbleChart,
                        tint = if (floatingActive) accents.cyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        backgroundColor = if (floatingActive) accents.glowCyan else MaterialTheme.colorScheme.surfaceVariant
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = s.floatingBubble,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val statusText = when {
                            !canOverlay -> s.needed
                            floatingActive -> s.floatingActive
                            settings.floatingPaused -> s.floatingPaused
                            else -> s.floatingOff
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (floatingActive) accents.emerald else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = floatingActive,
                        modifier = Modifier.testTag("home_floating_switch"),
                        onCheckedChange = { enable ->
                            if (!Settings.canDrawOverlays(context)) {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(intent)
                            } else if (enable) {
                                FloatingAssistantService.start(context)
                            } else {
                                FloatingAssistantService.stop(context)
                            }
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = accents.cyan)
                    )
                }
            }
        }

        // Quick Actions Grid (2 rows x 3 columns)
        item {
            SectionHeader(title = s.quickActions, actionLabel = s.navTools, onAction = { onNavigate(Routes.TOOLS) })
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                quickActions.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { item ->
                            GlassCard(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag(item.tag),
                                shape = RoundedCornerShape(18.dp),
                                contentPadding = PaddingValues(12.dp),
                                onClick = { onNavigate(item.route) }
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    IconBadge(
                                        icon = item.icon,
                                        tint = item.accent,
                                        backgroundColor = item.accent.copy(alpha = 0.14f),
                                        size = 42.dp,
                                        iconSize = 21.dp
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Feature Status Strip
        item {
            SectionHeader(title = s.featureStatus, actionLabel = s.permissionsCenter, onAction = { onNavigate(Routes.PERMISSIONS) })
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusPill(
                    text = "${s.toolTranslate} • ${s.offlineBadge}",
                    dotColor = accents.emerald,
                    containerColor = accents.emeraldContainer,
                    modifier = Modifier.weight(1f)
                )
                StatusPill(
                    text = if (settings.privacyMode) "Privacy ON" else "Privacy OFF",
                    dotColor = if (settings.privacyMode) accents.cyan else accents.amber,
                    containerColor = if (settings.privacyMode) accents.glowCyan else accents.amberContainer,
                    modifier = Modifier.weight(0.75f)
                )
            }
        }

        // Recent Activity
        item {
            SectionHeader(title = s.recentActivity, actionLabel = s.navHistory, onAction = { onNavigate(Routes.HISTORY) })
        }

        if (activity.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    EmptyStateView(
                        icon = Icons.Rounded.History,
                        title = s.noRecentActivity,
                        subtitle = s.noRecentActivityDesc
                    )
                }
            }
        } else {
            items(activity, key = { it.id }) { row ->
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(12.dp),
                    onClick = { onNavigate(row.route) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        IconBadge(
                            icon = row.icon,
                            tint = accents.cyan,
                            backgroundColor = accents.glowCyan,
                            size = 38.dp,
                            iconSize = 18.dp,
                            shape = RoundedCornerShape(12.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = row.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                            Text(
                                text = row.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = FormatUtils.formatTimestamp(row.timestamp, s.language),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
