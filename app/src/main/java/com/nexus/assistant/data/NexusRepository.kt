package com.nexus.assistant.data

import com.nexus.assistant.security.KeystoreCryptoManager
import com.nexus.assistant.security.SensitiveContentDetector
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

sealed interface SaveClipResult {
    data class Saved(val id: Long) : SaveClipResult
    data class SkippedSensitive(val reason: String) : SaveClipResult
    data object Empty : SaveClipResult
}

class NexusRepository(
    private val db: NexusDatabase,
    private val crypto: KeystoreCryptoManager
) {
    // Clipboard
    val clipboardItems: Flow<List<ClipboardEntity>> = db.clipboardDao().observeAll()
    val recentClipboard: Flow<List<ClipboardEntity>> = db.clipboardDao().observeRecent(5)

    suspend fun saveClip(
        rawText: String,
        privacyMode: Boolean,
        category: String = "general",
        forceLock: Boolean = false,
        bypassSensitiveBlock: Boolean = false
    ): SaveClipResult {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return SaveClipResult.Empty
        val analysis = SensitiveContentDetector.analyze(trimmed)
        if (privacyMode && analysis.isSensitive && !bypassSensitiveBlock && !forceLock) {
            return SaveClipResult.SkippedSensitive(analysis.reason ?: "sensitive")
        }
        val shouldEncrypt = forceLock || (analysis.isSensitive && bypassSensitiveBlock)
        val storedContent = if (shouldEncrypt) crypto.encrypt(trimmed) else trimmed
        val id = db.clipboardDao().insert(
            ClipboardEntity(
                content = storedContent,
                contentType = analysis.contentType.name,
                category = category,
                isLocked = shouldEncrypt,
                isSensitiveDetected = analysis.isSensitive
            )
        )
        return SaveClipResult.Saved(id)
    }

    fun revealClipContent(item: ClipboardEntity): String {
        return if (item.isLocked) crypto.decrypt(item.content) else item.content
    }

    suspend fun updateClip(item: ClipboardEntity, newPlainText: String? = null) {
        val updated = if (newPlainText != null) {
            val content = if (item.isLocked) crypto.encrypt(newPlainText) else newPlainText
            val analysis = SensitiveContentDetector.analyze(newPlainText)
            item.copy(
                content = content,
                contentType = analysis.contentType.name,
                isSensitiveDetected = analysis.isSensitive
            )
        } else item
        db.clipboardDao().update(updated)
    }

    suspend fun toggleLockClip(item: ClipboardEntity) {
        val targetLocked = !item.isLocked
        val plain = revealClipContent(item)
        val newContent = if (targetLocked) crypto.encrypt(plain) else plain
        db.clipboardDao().update(item.copy(isLocked = targetLocked, content = newContent))
    }

    suspend fun deleteClip(item: ClipboardEntity) = db.clipboardDao().delete(item)
    suspend fun cleanupOldClips(olderThanDays: Int): Int {
        if (olderThanDays <= 0) return 0
        val cutoff = System.currentTimeMillis() - (olderThanDays.toLong() * 86_400_000L)
        return db.clipboardDao().deleteOldUnpinned(cutoff)
    }

    // Translations
    val translations: Flow<List<TranslationEntity>> = db.translationDao().observeAll()
    val recentTranslations: Flow<List<TranslationEntity>> = db.translationDao().observeRecent(5)
    suspend fun saveTranslation(item: TranslationEntity) = db.translationDao().insert(item)
    suspend fun deleteTranslation(item: TranslationEntity) = db.translationDao().delete(item)

    // OCR
    val ocrRecords: Flow<List<OcrEntity>> = db.ocrDao().observeAll()
    suspend fun saveOcr(text: String, source: String, engine: String): Long =
        db.ocrDao().insert(OcrEntity(extractedText = text, source = source, engine = engine))
    suspend fun deleteOcr(item: OcrEntity) = db.ocrDao().delete(item)

    // Notes
    val notes: Flow<List<NoteEntity>> = db.noteDao().observeAll()
    val recentNotes: Flow<List<NoteEntity>> = db.noteDao().observeRecent(5)
    suspend fun saveNote(note: NoteEntity): Long = db.noteDao().insert(note.copy(updatedAt = System.currentTimeMillis()))
    suspend fun updateNote(note: NoteEntity) = db.noteDao().update(note.copy(updatedAt = System.currentTimeMillis()))
    suspend fun deleteNote(note: NoteEntity) = db.noteDao().delete(note)

    // Reminders
    val reminders: Flow<List<ReminderEntity>> = db.reminderDao().observeAll()
    suspend fun saveReminder(item: ReminderEntity): Long = db.reminderDao().insert(item)
    suspend fun updateReminder(item: ReminderEntity) = db.reminderDao().update(item)
    suspend fun deleteReminder(item: ReminderEntity) = db.reminderDao().delete(item)
    suspend fun getReminderById(id: Long): ReminderEntity? = db.reminderDao().getById(id)
    suspend fun getActiveReminders(): List<ReminderEntity> = db.reminderDao().getActiveOnce()

    // Routines
    val routines: Flow<List<RoutineEntity>> = db.routineDao().observeAll()
    suspend fun saveRoutine(item: RoutineEntity): Long = db.routineDao().insert(item)
    suspend fun updateRoutine(item: RoutineEntity) = db.routineDao().update(item)
    suspend fun deleteRoutine(item: RoutineEntity) = db.routineDao().delete(item)

    suspend fun seedDefaultRoutinesIfEmpty() {
        if (db.routineDao().count() == 0) {
            db.routineDao().insert(
                RoutineEntity(
                    name = "Quick Translate • ترجمة سريعة",
                    description = "Opens translator immediately for rapid English↔Arabic work.",
                    triggerType = "MANUAL",
                    actionsSpec = "OPEN:tool/translate"
                )
            )
            db.routineDao().insert(
                RoutineEntity(
                    name = "Smart Clip Summary • ملخص الحافظة",
                    description = "Opens Assistant preloaded with offline text tools.",
                    triggerType = "MANUAL",
                    actionsSpec = "OPEN:assistant"
                )
            )
            db.routineDao().insert(
                RoutineEntity(
                    name = "Weekly Clipboard Cleanup • تنظيف أسبوعي",
                    description = "Removes unpinned, unlocked clipboard records older than 7 days.",
                    triggerType = "DAILY",
                    actionsSpec = "CLEANUP:7"
                )
            )
        }
    }

    // Chat
    val chatThreads: Flow<List<ChatThreadEntity>> = db.chatDao().observeThreads()
    fun observeMessages(threadId: Long): Flow<List<ChatMessageEntity>> = db.chatDao().observeMessages(threadId)
    suspend fun getMessagesOnce(threadId: Long): List<ChatMessageEntity> = db.chatDao().getMessagesOnce(threadId)

    suspend fun getOrCreateDefaultThread(defaultTitle: String): ChatThreadEntity {
        return db.chatDao().getLatestThread() ?: run {
            val id = db.chatDao().insertThread(ChatThreadEntity(title = defaultTitle))
            ChatThreadEntity(id = id, title = defaultTitle)
        }
    }

    suspend fun createThread(title: String): Long =
        db.chatDao().insertThread(ChatThreadEntity(title = title))

    suspend fun insertMessage(msg: ChatMessageEntity): Long {
        val id = db.chatDao().insertMessage(msg)
        db.chatDao().updateThread(
            ChatThreadEntity(
                id = msg.threadId,
                title = msg.content.take(36).ifBlank { "Chat" },
                updatedAt = System.currentTimeMillis()
            )
        )
        return id
    }

    suspend fun clearThread(threadId: Long) = db.chatDao().clearMessagesInThread(threadId)
    suspend fun deleteThread(threadId: Long) {
        db.chatDao().clearMessagesInThread(threadId)
        db.chatDao().deleteThreadById(threadId)
    }

    suspend fun clearAllLocalData() {
        db.clipboardDao().clearAll()
        db.translationDao().clearAll()
        db.ocrDao().clearAll()
        db.noteDao().clearAll()
        db.reminderDao().clearAll()
        db.routineDao().clearAll()
        db.chatDao().clearAllMessages()
        db.chatDao().clearAllThreads()
    }

    /** Export non-locked notes, clipboard, translations, OCR, and reminders to JSON string. */
    suspend fun exportBackupJson(): String {
        val root = JSONObject()
        root.put("app", "NEXUS")
        root.put("exportedAt", System.currentTimeMillis())

        val notesArr = JSONArray()
        db.noteDao().getAllOnce().forEach {
            notesArr.put(JSONObject().apply {
                put("title", it.title)
                put("body", it.body)
                put("tags", it.tags)
                put("isPinned", it.isPinned)
                put("updatedAt", it.updatedAt)
            })
        }
        root.put("notes", notesArr)

        val clipArr = JSONArray()
        db.clipboardDao().getAllOnce().filter { !it.isLocked }.forEach {
            clipArr.put(JSONObject().apply {
                put("content", it.content)
                put("contentType", it.contentType)
                put("category", it.category)
                put("isPinned", it.isPinned)
                put("createdAt", it.createdAt)
            })
        }
        root.put("clipboard", clipArr)

        val transArr = JSONArray()
        db.translationDao().getAllOnce().forEach {
            transArr.put(JSONObject().apply {
                put("sourceText", it.sourceText)
                put("translatedText", it.translatedText)
                put("sourceLang", it.sourceLang)
                put("targetLang", it.targetLang)
                put("engine", it.engine)
                put("createdAt", it.createdAt)
            })
        }
        root.put("translations", transArr)

        val ocrArr = JSONArray()
        db.ocrDao().getAllOnce().forEach {
            ocrArr.put(JSONObject().apply {
                put("extractedText", it.extractedText)
                put("source", it.source)
                put("engine", it.engine)
                put("createdAt", it.createdAt)
            })
        }
        root.put("ocr", ocrArr)

        return root.toString(2)
    }

    /** Import JSON backup safely (ignores malformed sections). Returns imported record count. */
    suspend fun importBackupJson(jsonText: String): Int {
        val root = JSONObject(jsonText)
        var count = 0
        root.optJSONArray("notes")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                db.noteDao().insert(
                    NoteEntity(
                        title = o.optString("title"),
                        body = o.optString("body"),
                        tags = o.optString("tags"),
                        isPinned = o.optBoolean("isPinned"),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
                count++
            }
        }
        root.optJSONArray("clipboard")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val txt = o.optString("content")
                if (txt.isNotBlank()) {
                    db.clipboardDao().insert(
                        ClipboardEntity(
                            content = txt,
                            contentType = o.optString("contentType", "TEXT"),
                            category = o.optString("category", "general"),
                            isPinned = o.optBoolean("isPinned"),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                    count++
                }
            }
        }
        root.optJSONArray("translations")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                db.translationDao().insert(
                    TranslationEntity(
                        sourceText = o.optString("sourceText"),
                        translatedText = o.optString("translatedText"),
                        sourceLang = o.optString("sourceLang", "en"),
                        targetLang = o.optString("targetLang", "ar"),
                        engine = o.optString("engine", "Imported"),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                )
                count++
            }
        }
        return count
    }
}
