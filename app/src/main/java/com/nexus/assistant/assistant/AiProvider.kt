package com.nexus.assistant.assistant

import com.nexus.assistant.data.AiProviderType
import com.nexus.assistant.data.ChatMessageEntity
import com.nexus.assistant.data.NexusPreferences
import com.nexus.assistant.domain.TextUtilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

enum class AssistantAction(val promptAr: String, val promptEn: String) {
    EXPLAIN(
        "اشرح النص التالي بأسلوب واضح وبسيط:",
        "Explain the following text clearly and simply:"
    ),
    SUMMARIZE(
        "لخّص النص التالي بإيجاز:",
        "Summarize the following text concisely:"
    ),
    REWRITE(
        "أعد صياغة النص التالي بأسلوب احترافي وأوضح:",
        "Rewrite the following text more clearly and professionally:"
    ),
    TRANSLATE_SIMPLIFY(
        "ترجم النص التالي إلى العربية (أو الإنجليزية إذا كان عربياً) وبسّط معناه:",
        "Translate the following text (English↔Arabic) and simplify the meaning:"
    ),
    KEY_POINTS(
        "استخرج النقاط الرئيسية والمهام المطلوبة من النص التالي:",
        "Extract key points and actionable tasks from the following text:"
    ),
    TECH_TERMS(
        "اشرح المصطلحات التقنية الموجودة في النص التالي:",
        "Explain the technical terms found in the following text:"
    ),
    STUDY_NOTES(
        "حوّل النص التالي إلى ملاحظات دراسية منظمة:",
        "Convert the following text into structured study notes:"
    ),
    QA(
        "أجب عن السؤال بالاعتماد على النص المرفق:",
        "Answer the question based strictly on the provided text:"
    )
}

sealed interface AiResult {
    data class Success(val text: String, val engineLabel: String) : AiResult
    data class Failure(val message: String, val engineLabel: String) : AiResult
}

/**
 * Provider-independent AI service interface.
 * Supports:
 * 1) User-configured OpenAI-compatible Chat Completions endpoint (BYOK encrypted via Keystore)
 * 2) User-configured Google Gemini REST endpoint (BYOK encrypted via Keystore)
 * 3) Transparent offline Local Utility Mode (deterministic algorithms, NEVER fake LLM replies)
 */
class AiServiceManager(
    private val preferences: NexusPreferences
) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun respond(
        userPrompt: String,
        history: List<ChatMessageEntity>,
        action: AssistantAction?,
        isArabic: Boolean
    ): AiResult = withContext(Dispatchers.IO) {
        val settings = preferences.settingsFlow.first()
        val apiKey = preferences.getDecryptedAiApiKey()

        if (settings.aiProviderType == AiProviderType.NONE || apiKey.isBlank()) {
            val local = runLocalUtility(userPrompt, action, isArabic)
            return@withContext AiResult.Success(local, if (isArabic) "أداة محلية (دون AI)" else "Local Utility (Offline)")
        }

        val result = when (settings.aiProviderType) {
            AiProviderType.OPENAI_COMPATIBLE -> callOpenAiCompatible(
                baseUrl = settings.aiBaseUrl.ifBlank { "https://api.openai.com/v1/chat/completions" },
                model = settings.aiModel.ifBlank { "gpt-4o-mini" },
                apiKey = apiKey,
                prompt = userPrompt,
                history = history
            )
            AiProviderType.GEMINI_REST -> callGeminiRest(
                model = settings.aiModel.ifBlank { "gemini-2.0-flash" },
                apiKey = apiKey,
                prompt = userPrompt,
                history = history
            )
            AiProviderType.NONE -> AiResult.Failure("Unconfigured", "Local Utility")
        }

        when (result) {
            is AiResult.Success -> preferences.setLastAiStatus("connected")
            is AiResult.Failure -> preferences.setLastAiStatus("error")
        }
        result
    }

    suspend fun testConnection(isArabic: Boolean): AiResult = withContext(Dispatchers.IO) {
        val settings = preferences.settingsFlow.first()
        val apiKey = preferences.getDecryptedAiApiKey()
        if (settings.aiProviderType == AiProviderType.NONE || apiKey.isBlank()) {
            return@withContext AiResult.Failure(
                if (isArabic) "يرجى اختيار مزود وإدخال مفتاح API أولاً." else "Select a provider and enter an API key first.",
                "Unconfigured"
            )
        }
        val ping = "Reply with exactly: OK"
        val res = when (settings.aiProviderType) {
            AiProviderType.OPENAI_COMPATIBLE -> callOpenAiCompatible(
                settings.aiBaseUrl.ifBlank { "https://api.openai.com/v1/chat/completions" },
                settings.aiModel.ifBlank { "gpt-4o-mini" },
                apiKey,
                ping,
                emptyList()
            )
            AiProviderType.GEMINI_REST -> callGeminiRest(
                settings.aiModel.ifBlank { "gemini-2.0-flash" },
                apiKey,
                ping,
                emptyList()
            )
            AiProviderType.NONE -> AiResult.Failure("Unconfigured", "Unconfigured")
        }
        preferences.setLastAiStatus(if (res is AiResult.Success) "connected" else "error")
        res
    }

    private fun callOpenAiCompatible(
        baseUrl: String,
        model: String,
        apiKey: String,
        prompt: String,
        history: List<ChatMessageEntity>
    ): AiResult {
        val messagesArr = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", "You are NEXUS, a helpful personal Android assistant. Reply in the user's language (Arabic or English). Be accurate and concise."))
            history.takeLast(8).forEach { m ->
                val role = if (m.role == "USER") "user" else "assistant"
                put(JSONObject().put("role", role).put("content", m.content))
            }
            put(JSONObject().put("role", "user").put("content", prompt))
        }
        val bodyJson = JSONObject()
            .put("model", model)
            .put("messages", messagesArr)
            .toString()

        val req = Request.Builder()
            .url(baseUrl)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(bodyJson.toRequestBody(jsonMediaType))
            .build()

        return try {
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val hint = when (resp.code) {
                        401, 403 -> "HTTP ${resp.code}: Invalid API key or access denied."
                        429 -> "HTTP 429: Rate limit or quota exceeded."
                        else -> "HTTP ${resp.code}: ${extractErrorMessage(raw)}"
                    }
                    return AiResult.Failure(hint, "Remote AI ($model)")
                }
                val text = JSONObject(raw)
                    .optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    .orEmpty()
                    .trim()
                if (text.isBlank()) AiResult.Failure("Empty response from provider.", "Remote AI ($model)")
                else AiResult.Success(text, "Remote AI ($model)")
            }
        } catch (e: IOException) {
            AiResult.Failure("Network error: ${e.localizedMessage ?: "Check internet connection."}", "Remote AI ($model)")
        } catch (e: Exception) {
            AiResult.Failure("Error: ${e.localizedMessage ?: "Invalid response."}", "Remote AI ($model)")
        }
    }

    private fun callGeminiRest(
        model: String,
        apiKey: String,
        prompt: String,
        history: List<ChatMessageEntity>
    ): AiResult {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
        val contents = JSONArray().apply {
            history.takeLast(8).forEach { m ->
                val role = if (m.role == "USER") "user" else "model"
                put(JSONObject().put("role", role).put("parts", JSONArray().put(JSONObject().put("text", m.content))))
            }
            put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", prompt))))
        }
        val bodyJson = JSONObject()
            .put("contents", contents)
            .toString()

        val req = Request.Builder()
            .url(url)
            .addHeader("Content-Type", "application/json")
            .post(bodyJson.toRequestBody(jsonMediaType))
            .build()

        return try {
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val hint = when (resp.code) {
                        400, 403 -> "HTTP ${resp.code}: Check API key or model name ($model)."
                        429 -> "HTTP 429: Quota or rate limit exceeded."
                        else -> "HTTP ${resp.code}: ${extractErrorMessage(raw)}"
                    }
                    return AiResult.Failure(hint, "Gemini REST ($model)")
                }
                val text = JSONObject(raw)
                    .optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text")
                    .orEmpty()
                    .trim()
                if (text.isBlank()) AiResult.Failure("Empty response from provider.", "Gemini REST ($model)")
                else AiResult.Success(text, "Gemini REST ($model)")
            }
        } catch (e: IOException) {
            AiResult.Failure("Network error: ${e.localizedMessage ?: "Check internet connection."}", "Gemini REST ($model)")
        } catch (e: Exception) {
            AiResult.Failure("Error: ${e.localizedMessage ?: "Invalid response."}", "Gemini REST ($model)")
        }
    }

    private fun extractErrorMessage(raw: String): String {
        return runCatching {
            JSONObject(raw).optJSONObject("error")?.optString("message")
        }.getOrNull().takeIf { !it.isNullOrBlank() } ?: raw.take(140)
    }

    /**
     * Honest deterministic offline text processing when no remote AI API is configured.
     * Explicitly states its local utility nature instead of returning fake conversational answers.
     */
    private fun runLocalUtility(input: String, action: AssistantAction?, isArabic: Boolean): String {
        val cleaned = TextUtilities.cleanWhitespace(input)
        val stats = TextUtilities.computeStats(cleaned)
        val header = if (isArabic) {
            "⚙️ [وضع الأداة المحلية — لا يوجد مزود AI سحابي مُعدّ]\n"
        } else {
            "⚙️ [Local Utility Mode — No remote AI provider configured]\n"
        }
        val body = when (action) {
            AssistantAction.SUMMARIZE -> {
                val sum = TextUtilities.extractiveSummarize(cleaned, 3)
                if (isArabic) "ملخص استخراجي محلي:\n$sum" else "Local extractive summary:\n$sum"
            }
            AssistantAction.KEY_POINTS -> TextUtilities.extractKeyPointsAndTasks(cleaned, isArabic)
            AssistantAction.STUDY_NOTES -> TextUtilities.buildStudyOutline(cleaned, isArabic)
            AssistantAction.REWRITE -> {
                val normalized = TextUtilities.removeDuplicateLines(cleaned)
                if (isArabic) "نص منظف ومُنسّق محلياً (دون إعادة صياغة توليدية):\n$normalized"
                else "Locally cleaned & deduplicated text (no generative rewrite without AI provider):\n$normalized"
            }
            else -> {
                val sum = TextUtilities.extractiveSummarize(cleaned, 2)
                if (isArabic) {
                    "إحصاءات النص: ${stats.words} كلمة • ${stats.characters} حرف • ${stats.sentences} جملة • قراءة ~${stats.readingMinutes} د\n\n" +
                        "أهم الجمل:\n$sum\n\n" +
                        "💡 للردود الذكية الكاملة (شرح، ترجمة متقدمة، محادثة)، أضف مزود AI ومفتاحك الخاص في الإعدادات ← مزود الذكاء الاصطناعي."
                } else {
                    "Text stats: ${stats.words} words • ${stats.characters} chars • ${stats.sentences} sentences • ~${stats.readingMinutes} min read\n\n" +
                        "Key sentences:\n$sum\n\n" +
                        "💡 For full LLM explanations, rewriting, and Q&A, configure your own API key in Settings → AI Provider."
                }
            }
        }
        return header + body
    }
}
