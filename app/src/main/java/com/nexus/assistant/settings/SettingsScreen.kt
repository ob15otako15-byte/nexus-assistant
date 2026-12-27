package com.nexus.assistant.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.nexus.assistant.core.AppContainer
import com.nexus.assistant.core.AppLanguage
import com.nexus.assistant.core.LocalAppStrings
import com.nexus.assistant.core.Routes
import com.nexus.assistant.data.AiProviderType
import com.nexus.assistant.data.UserSettings
import com.nexus.assistant.floating.FloatingAssistantService
import com.nexus.assistant.ui.theme.AppThemeMode
import com.nexus.assistant.ui.theme.GlassCard
import com.nexus.assistant.ui.theme.IconBadge
import com.nexus.assistant.ui.theme.LocalNexusAccents
import com.nexus.assistant.ui.theme.SectionHeader
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    container: AppContainer,
    settings: UserSettings,
    onNavigate: (String) -> Unit
) {
    val s = LocalAppStrings.current
    val isAr = s.language == AppLanguage.ARABIC
    val accents = LocalNexusAccents.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val canOverlay = Settings.canDrawOverlays(context)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = s.navSettings,
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Language & Theme
        item { SectionHeader(s.settingsAppearance) }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconBadge(Icons.Rounded.Language, accents.cyan, accents.glowCyan, 38.dp, 19.dp)
                    Text(s.settingsLanguage, style = MaterialTheme.typography.titleSmall)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.language == AppLanguage.ARABIC,
                        onClick = { scope.launch { container.preferences.setLanguage(AppLanguage.ARABIC) } },
                        label = { Text("العربية (RTL)") },
                        modifier = Modifier.testTag("settings_lang_ar")
                    )
                    FilterChip(
                        selected = settings.language == AppLanguage.ENGLISH,
                        onClick = { scope.launch { container.preferences.setLanguage(AppLanguage.ENGLISH) } },
                        label = { Text("English (LTR)") },
                        modifier = Modifier.testTag("settings_lang_en")
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconBadge(Icons.Rounded.Palette, accents.violet, accents.glowViolet, 38.dp, 19.dp)
                    Text(s.settingsTheme, style = MaterialTheme.typography.titleSmall)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.themeMode == AppThemeMode.DARK,
                        onClick = { scope.launch { container.preferences.setThemeMode(AppThemeMode.DARK) } },
                        label = { Text(s.themeDark) },
                        modifier = Modifier.testTag("settings_theme_dark")
                    )
                    FilterChip(
                        selected = settings.themeMode == AppThemeMode.LIGHT,
                        onClick = { scope.launch { container.preferences.setThemeMode(AppThemeMode.LIGHT) } },
                        label = { Text(s.themeLight) },
                        modifier = Modifier.testTag("settings_theme_light")
                    )
                    FilterChip(
                        selected = settings.themeMode == AppThemeMode.SYSTEM,
                        onClick = { scope.launch { container.preferences.setThemeMode(AppThemeMode.SYSTEM) } },
                        label = { Text(s.themeSystem) }
                    )
                }
            }
        }

        // Floating Bubble Settings
        item { SectionHeader(s.settingsFloating) }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IconBadge(Icons.Rounded.BubbleChart, accents.cyan, accents.glowCyan, 40.dp, 20.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.floatingBubble, style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (!canOverlay) (if (isAr) "اضغط لمنح صلاحية الظهور فوق التطبيقات" else "Tap to grant overlay permission")
                            else if (settings.floatingEnabled && !settings.floatingPaused) s.floatingActive
                            else if (settings.floatingPaused) s.floatingPaused else s.floatingOff,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.floatingEnabled && canOverlay && !settings.floatingPaused,
                        onCheckedChange = { enable ->
                            if (!Settings.canDrawOverlays(context)) {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:${context.packageName}")
                                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            } else if (enable) {
                                FloatingAssistantService.start(context)
                            } else {
                                FloatingAssistantService.stop(context)
                            }
                        }
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    if (isAr) "شفافية الفقاعة: ${(settings.floatingOpacity * 100).toInt()}%"
                    else "Bubble opacity: ${(settings.floatingOpacity * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = settings.floatingOpacity,
                    onValueChange = { valF ->
                        scope.launch { container.preferences.setFloatingOpacity(valF) }
                    },
                    valueRange = 0.5f..1.0f
                )
            }
        }

        // Sub-pages
        item {
            SettingsNavRow(
                icon = Icons.Rounded.AutoAwesome,
                accent = accents.violet,
                title = s.settingsAiProvider,
                subtitle = if (settings.aiProviderType != AiProviderType.NONE && settings.hasAiApiKey)
                    "${settings.aiProviderType.name} • ${settings.aiModel}"
                else (if (isAr) "غير مُعدّ (وضع الأداة المحلية)" else "Unconfigured (Local Utility)"),
                tag = "settings_ai_row",
                onClick = { onNavigate(Routes.AI_CONFIG) }
            )
        }
        item {
            SettingsNavRow(
                icon = Icons.Rounded.Security,
                accent = accents.emerald,
                title = s.settingsPermissions,
                subtitle = if (isAr) "مراجعة الصلاحيات وفتح الإعدادات" else "Review and manage runtime permissions",
                tag = "settings_permissions_row",
                onClick = { onNavigate(Routes.PERMISSIONS) }
            )
        }
        item {
            SettingsNavRow(
                icon = Icons.Rounded.PrivacyTip,
                accent = accents.cyan,
                title = s.settingsPrivacy,
                subtitle = if (isAr) "التشفير المحلي، وضع الخصوصية، النسخ الاحتياطي، المسح" else "Local encryption, privacy mode, export, wipe",
                tag = "settings_privacy_row",
                onClick = { onNavigate(Routes.PRIVACY) }
            )
        }
        item {
            SettingsNavRow(
                icon = Icons.Rounded.BugReport,
                accent = accents.amber,
                title = s.settingsDiagnostics,
                subtitle = if (isAr) "الإصدار، النظام، الذاكرة، حزم الترجمة، حالة AI" else "Version, Android API, RAM, packs, AI status",
                tag = "settings_diagnostics_row",
                onClick = { onNavigate(Routes.DIAGNOSTICS) }
            )
        }
        item {
            SettingsNavRow(
                icon = Icons.Rounded.Info,
                accent = MaterialTheme.colorScheme.onSurfaceVariant,
                title = s.settingsAbout,
                subtitle = "NEXUS v1.0.0 • ${s.tagline}",
                tag = "settings_about_row",
                onClick = { onNavigate(Routes.ABOUT) }
            )
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth().testTag(tag),
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(14.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconBadge(icon, accent, accent.copy(alpha = 0.14f), 42.dp, 21.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
