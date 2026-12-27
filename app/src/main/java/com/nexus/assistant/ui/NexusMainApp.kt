package com.nexus.assistant.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.nexus.assistant.assistant.AssistantScreen
import com.nexus.assistant.automation.AutomationScreen
import com.nexus.assistant.clipboard.ClipboardScreen
import com.nexus.assistant.core.AppContainer
import com.nexus.assistant.core.AppLanguage
import com.nexus.assistant.core.ArabicStrings
import com.nexus.assistant.core.EnglishStrings
import com.nexus.assistant.core.LocalAppStrings
import com.nexus.assistant.core.Routes
import com.nexus.assistant.data.UserSettings
import com.nexus.assistant.ocr.OcrScreen
import com.nexus.assistant.settings.AboutScreen
import com.nexus.assistant.settings.AiConfigScreen
import com.nexus.assistant.settings.DiagnosticsScreen
import com.nexus.assistant.settings.PermissionsScreen
import com.nexus.assistant.settings.PrivacyScreen
import com.nexus.assistant.settings.SettingsScreen
import com.nexus.assistant.tools.NotesScreen
import com.nexus.assistant.tools.QrToolScreen
import com.nexus.assistant.tools.RemindersScreen
import com.nexus.assistant.tools.TextDiffScreen
import com.nexus.assistant.tools.TextToolsScreen
import com.nexus.assistant.tools.ToolsHubScreen
import com.nexus.assistant.tools.UrlInspectorScreen
import com.nexus.assistant.translation.TranslationScreen
import com.nexus.assistant.ui.history.HistoryScreen
import com.nexus.assistant.ui.home.HomeScreen
import com.nexus.assistant.ui.home.OnboardingScreen
import com.nexus.assistant.ui.theme.LocalNexusAccents
import com.nexus.assistant.ui.theme.NexusAmbientBackground
import com.nexus.assistant.ui.theme.NexusTheme
import kotlinx.coroutines.launch

private data class NavTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val tag: String
)

@Composable
fun NexusMainApp(container: AppContainer) {
    val settings by container.preferences.settingsFlow.collectAsStateWithLifecycle(UserSettings())
    val pendingRoute by container.pendingRoute.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    val strings = if (settings.language == AppLanguage.ARABIC) ArabicStrings else EnglishStrings
    val layoutDir = if (settings.language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalAppStrings provides strings,
        LocalLayoutDirection provides layoutDir
    ) {
        NexusTheme(themeMode = settings.themeMode) {
            if (!settings.onboardingDone) {
                OnboardingScreen(
                    onFinish = {
                        scope.launch { container.preferences.setOnboardingDone(true) }
                    }
                )
            } else {
                NexusScaffold(
                    container = container,
                    settings = settings,
                    pendingRoute = pendingRoute
                )
            }
        }
    }
}

@Composable
private fun NexusScaffold(
    container: AppContainer,
    settings: UserSettings,
    pendingRoute: String?
) {
    val s = LocalAppStrings.current
    val accents = LocalNexusAccents.current
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    val tabs = listOf(
        NavTab(Routes.HOME, s.navHome, Icons.Rounded.Home, "nav_home"),
        NavTab(Routes.ASSISTANT, s.navAssistant, Icons.Rounded.AutoAwesome, "nav_assistant"),
        NavTab(Routes.TOOLS, s.navTools, Icons.Rounded.GridView, "nav_tools"),
        NavTab(Routes.HISTORY, s.navHistory, Icons.Rounded.History, "nav_history"),
        NavTab(Routes.SETTINGS, s.navSettings, Icons.Rounded.Settings, "nav_settings")
    )

    val topLevelRoutes = tabs.map { it.route }.toSet()
    val showTopChrome = currentRoute in topLevelRoutes

    val navigateTo: (String) -> Unit = { route ->
        if (route in topLevelRoutes) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            navController.navigate(route) {
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(pendingRoute) {
        if (!pendingRoute.isNullOrBlank()) {
            val target = container.consumePendingRoute()
            if (!target.isNullOrBlank()) navigateTo(target)
        }
    }

    NexusAmbientBackground(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 700.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (showTopChrome && !useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.96f),
                            tonalElevation = 0.dp
                        ) {
                            tabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(tab.route) },
                                    modifier = Modifier.testTag(tab.tag),
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = accents.cyan,
                                        selectedTextColor = accents.cyan,
                                        indicatorColor = accents.glowCyan,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    if (showTopChrome && useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f)
                        ) {
                            tabs.forEach { tab ->
                                NavigationRailItem(
                                    selected = currentRoute == tab.route,
                                    onClick = { navigateTo(tab.route) },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label, maxLines = 1) }
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        NavHost(navController = navController, startDestination = Routes.HOME) {
                            composable(Routes.HOME) {
                                HomeScreen(container, settings, navigateTo)
                            }
                            composable(Routes.ASSISTANT) {
                                AssistantScreen(container, settings, navigateTo)
                            }
                            composable(Routes.TOOLS) {
                                ToolsHubScreen(navigateTo)
                            }
                            composable(Routes.HISTORY) {
                                HistoryScreen(container, navigateTo)
                            }
                            composable(Routes.SETTINGS) {
                                SettingsScreen(container, settings, navigateTo)
                            }
                            // Tool sub-routes
                            composable(Routes.CLIPBOARD) {
                                ClipboardScreen(container, settings, { navController.popBackStack() }, navigateTo)
                            }
                            composable(Routes.OCR) {
                                OcrScreen(container, { navController.popBackStack() }, navigateTo)
                            }
                            composable(Routes.TRANSLATE) {
                                TranslationScreen(container, settings) { navController.popBackStack() }
                            }
                            composable(Routes.AUTOMATION) {
                                AutomationScreen(container, { navController.popBackStack() }, navigateTo)
                            }
                            composable(Routes.NOTES) {
                                NotesScreen(container, { navController.popBackStack() }, navigateTo)
                            }
                            composable(Routes.REMINDERS) {
                                RemindersScreen(container) { navController.popBackStack() }
                            }
                            composable(Routes.QR) {
                                QrToolScreen { navController.popBackStack() }
                            }
                            composable(Routes.TEXT_TOOLS) {
                                TextToolsScreen(container, { navController.popBackStack() }, navigateTo)
                            }
                            composable(Routes.URL_INSPECTOR) {
                                UrlInspectorScreen { navController.popBackStack() }
                            }
                            composable(Routes.TEXT_DIFF) {
                                TextDiffScreen { navController.popBackStack() }
                            }
                            // Settings sub-routes
                            composable(Routes.PERMISSIONS) {
                                PermissionsScreen { navController.popBackStack() }
                            }
                            composable(Routes.PRIVACY) {
                                PrivacyScreen(container, settings) { navController.popBackStack() }
                            }
                            composable(Routes.AI_CONFIG) {
                                AiConfigScreen(container, settings) { navController.popBackStack() }
                            }
                            composable(Routes.DIAGNOSTICS) {
                                DiagnosticsScreen(container, settings) { navController.popBackStack() }
                            }
                            composable(Routes.ABOUT) {
                                AboutScreen { navController.popBackStack() }
                            }
                        }
                    }
                }
            }
        }
    }
}
