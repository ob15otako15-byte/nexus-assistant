package com.nexus.assistant.core

import android.content.Context
import com.nexus.assistant.assistant.AiServiceManager
import com.nexus.assistant.data.NexusDatabase
import com.nexus.assistant.data.NexusPreferences
import com.nexus.assistant.data.NexusRepository
import com.nexus.assistant.security.KeystoreCryptoManager
import com.nexus.assistant.translation.TranslationEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Simple manual dependency injection container (no annotation-processor bloat).
 * Also carries transient cross-tool text handoff payloads (e.g. OCR -> Translate, Share -> Assistant).
 */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val cryptoManager = KeystoreCryptoManager()
    val database = NexusDatabase.create(appContext)
    val preferences = NexusPreferences(appContext, cryptoManager)
    val repository = NexusRepository(database, cryptoManager)
    val translationEngine = TranslationEngine(appContext)
    val aiServiceManager = AiServiceManager(preferences)

    private val _handoffTranslateText = MutableStateFlow<String?>(null)
    val handoffTranslateText: StateFlow<String?> = _handoffTranslateText.asStateFlow()

    private val _handoffAssistantText = MutableStateFlow<String?>(null)
    val handoffAssistantText: StateFlow<String?> = _handoffAssistantText.asStateFlow()

    private val _handoffOcrText = MutableStateFlow<String?>(null)
    val handoffOcrText: StateFlow<String?> = _handoffOcrText.asStateFlow()

    private val _handoffNoteText = MutableStateFlow<String?>(null)
    val handoffNoteText: StateFlow<String?> = _handoffNoteText.asStateFlow()

    private val _pendingRoute = MutableStateFlow<String?>(null)
    val pendingRoute: StateFlow<String?> = _pendingRoute.asStateFlow()

    fun sendToTranslate(text: String) {
        _handoffTranslateText.value = text
        _pendingRoute.value = Routes.TRANSLATE
    }

    fun consumeTranslateHandoff(): String? {
        val v = _handoffTranslateText.value
        _handoffTranslateText.value = null
        return v
    }

    fun sendToAssistant(text: String) {
        _handoffAssistantText.value = text
        _pendingRoute.value = Routes.ASSISTANT
    }

    fun consumeAssistantHandoff(): String? {
        val v = _handoffAssistantText.value
        _handoffAssistantText.value = null
        return v
    }

    fun deliverOcrResult(text: String) {
        _handoffOcrText.value = text
        _pendingRoute.value = Routes.OCR
    }

    fun consumeOcrHandoff(): String? {
        val v = _handoffOcrText.value
        _handoffOcrText.value = null
        return v
    }

    fun sendToNote(text: String) {
        _handoffNoteText.value = text
        _pendingRoute.value = Routes.NOTES
    }

    fun consumeNoteHandoff(): String? {
        val v = _handoffNoteText.value
        _handoffNoteText.value = null
        return v
    }

    fun navigateTo(route: String) {
        _pendingRoute.value = route
    }

    fun consumePendingRoute(): String? {
        val r = _pendingRoute.value
        _pendingRoute.value = null
        return r
    }
}
