package com.nexus.assistant.translation

import android.content.Context
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class LangOption(
    val code: String,
    val nameAr: String,
    val nameEn: String,
    val estimatedSizeMb: Int = 30
)

val SUPPORTED_TRANSLATE_LANGUAGES = listOf(
    LangOption(TranslateLanguage.ENGLISH, "الإنجليزية", "English", 30),
    LangOption(TranslateLanguage.ARABIC, "العربية", "Arabic", 32),
    LangOption(TranslateLanguage.FRENCH, "الفرنسية", "French", 30),
    LangOption(TranslateLanguage.SPANISH, "الإسبانية", "Spanish", 30),
    LangOption(TranslateLanguage.GERMAN, "الألمانية", "German", 30),
    LangOption(TranslateLanguage.TURKISH, "التركية", "Turkish", 29),
    LangOption(TranslateLanguage.ITALIAN, "الإيطالية", "Italian", 29),
    LangOption(TranslateLanguage.PORTUGUESE, "البرتغالية", "Portuguese", 30),
    LangOption(TranslateLanguage.RUSSIAN, "الروسية", "Russian", 31),
    LangOption(TranslateLanguage.CHINESE, "الصينية", "Chinese", 34),
    LangOption(TranslateLanguage.JAPANESE, "اليابانية", "Japanese", 33),
    LangOption(TranslateLanguage.KOREAN, "الكورية", "Korean", 32),
    LangOption(TranslateLanguage.HINDI, "الهندية", "Hindi", 30),
    LangOption(TranslateLanguage.URDU, "الأردية", "Urdu", 30)
)

sealed interface TranslateOutcome {
    data class Success(val text: String, val engine: String) : TranslateOutcome
    data class ModelMissing(val sourceCode: String, val targetCode: String) : TranslateOutcome
    data class Failure(val message: String) : TranslateOutcome
}

/**
 * Real ML Kit on-device Translation, Language Identification, and Language Pack Manager.
 * Never downloads models automatically without user action.
 */
class TranslationEngine(private val context: Context) {

    private val modelManager: RemoteModelManager by lazy { RemoteModelManager.getInstance() }
    private val langIdentifier by lazy { LanguageIdentification.getClient() }

    suspend fun getDownloadedLanguageCodes(): Set<String> = suspendCancellableCoroutine { cont ->
        modelManager.getDownloadedModels(TranslateRemoteModel::class.java)
            .addOnSuccessListener { models ->
                if (cont.isActive) cont.resume(models.map { it.language }.toSet())
            }
            .addOnFailureListener {
                if (cont.isActive) cont.resume(emptySet())
            }
    }

    suspend fun downloadLanguage(langCode: String, requireWifi: Boolean): Result<Unit> {
        return runCatching {
            val model = TranslateRemoteModel.Builder(langCode).build()
            val conditions = DownloadConditions.Builder().apply {
                if (requireWifi) requireWifi()
            }.build()
            suspendCancellableCoroutine<Unit> { cont ->
                modelManager.download(model, conditions)
                    .addOnSuccessListener { if (cont.isActive) cont.resume(Unit) }
                    .addOnFailureListener { e -> if (cont.isActive) cont.resumeWithException(e) }
            }
        }
    }

    suspend fun deleteLanguage(langCode: String): Result<Unit> {
        return runCatching {
            val model = TranslateRemoteModel.Builder(langCode).build()
            suspendCancellableCoroutine<Unit> { cont ->
                modelManager.deleteDownloadedModel(model)
                    .addOnSuccessListener { if (cont.isActive) cont.resume(Unit) }
                    .addOnFailureListener { e -> if (cont.isActive) cont.resumeWithException(e) }
            }
        }
    }

    suspend fun detectLanguage(text: String): String? = suspendCancellableCoroutine { cont ->
        val sample = text.trim().take(240)
        if (sample.isEmpty()) {
            cont.resume(null)
            return@suspendCancellableCoroutine
        }
        langIdentifier.identifyLanguage(sample)
            .addOnSuccessListener { code ->
                if (cont.isActive) cont.resume(if (code == "und") null else code)
            }
            .addOnFailureListener {
                if (cont.isActive) cont.resume(null)
            }
    }

    suspend fun translateOffline(
        text: String,
        sourceLang: String,
        targetLang: String
    ): TranslateOutcome {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return TranslateOutcome.Failure("Empty text")
        if (sourceLang == targetLang) {
            return TranslateOutcome.Success(trimmed, "ML Kit Offline")
        }

        val installed = getDownloadedLanguageCodes()
        if (sourceLang !in installed || targetLang !in installed) {
            return TranslateOutcome.ModelMissing(sourceLang, targetLang)
        }

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(sourceLang)
            .setTargetLanguage(targetLang)
            .build()
        val translator = Translation.getClient(options)
        return try {
            val output = suspendCancellableCoroutine<String> { cont ->
                translator.translate(trimmed)
                    .addOnSuccessListener { result ->
                        if (cont.isActive) cont.resume(result)
                    }
                    .addOnFailureListener { err ->
                        if (cont.isActive) cont.resumeWithException(err)
                    }
            }
            TranslateOutcome.Success(output, "ML Kit Offline")
        } catch (e: Exception) {
            TranslateOutcome.Failure(e.localizedMessage ?: "Offline translation failed")
        } finally {
            translator.close()
        }
    }

    fun labelFor(code: String, isArabic: Boolean): String {
        val opt = SUPPORTED_TRANSLATE_LANGUAGES.firstOrNull { it.code == code }
        return if (opt != null) {
            if (isArabic) opt.nameAr else opt.nameEn
        } else code.uppercase()
    }
}
