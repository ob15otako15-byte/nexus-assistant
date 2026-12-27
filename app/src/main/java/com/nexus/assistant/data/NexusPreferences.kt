package com.nexus.assistant.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nexus.assistant.core.AppLanguage
import com.nexus.assistant.security.KeystoreCryptoManager
import com.nexus.assistant.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.nexusDataStore: DataStore<Preferences> by preferencesDataStore(name = "nexus_settings")

enum class AiProviderType(val id: String) {
    NONE("none"),
    OPENAI_COMPATIBLE("openai"),
    GEMINI_REST("gemini");

    companion object {
        fun fromId(id: String?): AiProviderType = entries.firstOrNull { it.id == id } ?: NONE
    }
}

data class UserSettings(
    val language: AppLanguage = AppLanguage.ARABIC,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val onboardingDone: Boolean = false,
    val privacyMode: Boolean = true,
    val autoCleanupDays: Int = 30,
    val wifiOnlyModels: Boolean = true,
    val floatingEnabled: Boolean = false,
    val floatingPaused: Boolean = false,
    val floatingX: Int = 0,
    val floatingY: Int = 260,
    val floatingOpacity: Float = 0.94f,
    val floatingExpandedDefault: Boolean = false,
    val aiProviderType: AiProviderType = AiProviderType.NONE,
    val aiBaseUrl: String = "https://api.openai.com/v1/chat/completions",
    val aiModel: String = "gpt-4o-mini",
    val hasAiApiKey: Boolean = false,
    val lastAiStatus: String = "unconfigured"
)

class NexusPreferences(
    private val context: Context,
    private val crypto: KeystoreCryptoManager
) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME = stringPreferencesKey("theme_mode")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val PRIVACY_MODE = booleanPreferencesKey("privacy_mode")
        val AUTO_CLEANUP_DAYS = intPreferencesKey("auto_cleanup_days")
        val WIFI_ONLY_MODELS = booleanPreferencesKey("wifi_only_models")
        val FLOATING_ENABLED = booleanPreferencesKey("floating_enabled")
        val FLOATING_PAUSED = booleanPreferencesKey("floating_paused")
        val FLOATING_X = intPreferencesKey("floating_x")
        val FLOATING_Y = intPreferencesKey("floating_y")
        val FLOATING_OPACITY = floatPreferencesKey("floating_opacity")
        val FLOATING_EXPANDED_DEFAULT = booleanPreferencesKey("floating_expanded_default")
        val AI_PROVIDER = stringPreferencesKey("ai_provider")
        val AI_BASE_URL = stringPreferencesKey("ai_base_url")
        val AI_MODEL = stringPreferencesKey("ai_model")
        val AI_API_KEY_ENC = stringPreferencesKey("ai_api_key_enc")
        val AI_LAST_STATUS = stringPreferencesKey("ai_last_status")
    }

    val settingsFlow: Flow<UserSettings> = context.nexusDataStore.data.map { prefs ->
        UserSettings(
            language = if (prefs[Keys.LANGUAGE] == "en") AppLanguage.ENGLISH else AppLanguage.ARABIC,
            themeMode = when (prefs[Keys.THEME]) {
                "light" -> AppThemeMode.LIGHT
                "system" -> AppThemeMode.SYSTEM
                else -> AppThemeMode.DARK
            },
            onboardingDone = prefs[Keys.ONBOARDING_DONE] ?: false,
            privacyMode = prefs[Keys.PRIVACY_MODE] ?: true,
            autoCleanupDays = prefs[Keys.AUTO_CLEANUP_DAYS] ?: 30,
            wifiOnlyModels = prefs[Keys.WIFI_ONLY_MODELS] ?: true,
            floatingEnabled = prefs[Keys.FLOATING_ENABLED] ?: false,
            floatingPaused = prefs[Keys.FLOATING_PAUSED] ?: false,
            floatingX = prefs[Keys.FLOATING_X] ?: 0,
            floatingY = prefs[Keys.FLOATING_Y] ?: 260,
            floatingOpacity = prefs[Keys.FLOATING_OPACITY] ?: 0.94f,
            floatingExpandedDefault = prefs[Keys.FLOATING_EXPANDED_DEFAULT] ?: false,
            aiProviderType = AiProviderType.fromId(prefs[Keys.AI_PROVIDER]),
            aiBaseUrl = prefs[Keys.AI_BASE_URL] ?: "https://api.openai.com/v1/chat/completions",
            aiModel = prefs[Keys.AI_MODEL] ?: "gpt-4o-mini",
            hasAiApiKey = !prefs[Keys.AI_API_KEY_ENC].isNullOrBlank(),
            lastAiStatus = prefs[Keys.AI_LAST_STATUS] ?: "unconfigured"
        )
    }

    suspend fun setLanguage(lang: AppLanguage) {
        context.nexusDataStore.edit { it[Keys.LANGUAGE] = lang.code }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.nexusDataStore.edit {
            it[Keys.THEME] = when (mode) {
                AppThemeMode.DARK -> "dark"
                AppThemeMode.LIGHT -> "light"
                AppThemeMode.SYSTEM -> "system"
            }
        }
    }

    suspend fun setOnboardingDone(done: Boolean) {
        context.nexusDataStore.edit { it[Keys.ONBOARDING_DONE] = done }
    }

    suspend fun setPrivacyMode(enabled: Boolean) {
        context.nexusDataStore.edit { it[Keys.PRIVACY_MODE] = enabled }
    }

    suspend fun setAutoCleanupDays(days: Int) {
        context.nexusDataStore.edit { it[Keys.AUTO_CLEANUP_DAYS] = days }
    }

    suspend fun setWifiOnlyModels(wifiOnly: Boolean) {
        context.nexusDataStore.edit { it[Keys.WIFI_ONLY_MODELS] = wifiOnly }
    }

    suspend fun setFloatingState(enabled: Boolean, paused: Boolean) {
        context.nexusDataStore.edit {
            it[Keys.FLOATING_ENABLED] = enabled
            it[Keys.FLOATING_PAUSED] = paused
        }
    }

    suspend fun saveFloatingPosition(x: Int, y: Int) {
        context.nexusDataStore.edit {
            it[Keys.FLOATING_X] = x
            it[Keys.FLOATING_Y] = y
        }
    }

    suspend fun setFloatingOpacity(opacity: Float) {
        context.nexusDataStore.edit { it[Keys.FLOATING_OPACITY] = opacity.coerceIn(0.45f, 1.0f) }
    }

    suspend fun setFloatingExpandedDefault(expanded: Boolean) {
        context.nexusDataStore.edit { it[Keys.FLOATING_EXPANDED_DEFAULT] = expanded }
    }

    suspend fun saveAiConfig(
        provider: AiProviderType,
        baseUrl: String,
        model: String,
        apiKeyPlain: String?
    ) {
        context.nexusDataStore.edit { prefs ->
            prefs[Keys.AI_PROVIDER] = provider.id
            prefs[Keys.AI_BASE_URL] = baseUrl.trim()
            prefs[Keys.AI_MODEL] = model.trim()
            if (apiKeyPlain != null) {
                prefs[Keys.AI_API_KEY_ENC] = if (apiKeyPlain.isBlank()) "" else crypto.encrypt(apiKeyPlain.trim())
            }
            prefs[Keys.AI_LAST_STATUS] = if (provider == AiProviderType.NONE) "unconfigured" else "configured"
        }
    }

    suspend fun clearAiCredentials() {
        context.nexusDataStore.edit { prefs ->
            prefs[Keys.AI_PROVIDER] = AiProviderType.NONE.id
            prefs[Keys.AI_API_KEY_ENC] = ""
            prefs[Keys.AI_LAST_STATUS] = "unconfigured"
        }
    }

    suspend fun setLastAiStatus(status: String) {
        context.nexusDataStore.edit { it[Keys.AI_LAST_STATUS] = status }
    }

    suspend fun getDecryptedAiApiKey(): String {
        val enc = context.nexusDataStore.data.first()[Keys.AI_API_KEY_ENC].orEmpty()
        if (enc.isBlank()) return ""
        return crypto.decrypt(enc)
    }
}
