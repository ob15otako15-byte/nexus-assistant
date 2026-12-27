package com.nexus.assistant.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "clipboard_items")
data class ClipboardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val content: String, // Stored encrypted (ENCv1:...) when isLocked == true
    val contentType: String, // URL, EMAIL, PHONE, CODE, TEXT
    val category: String = "general",
    val isPinned: Boolean = false,
    val isFavorite: Boolean = false,
    val isLocked: Boolean = false,
    val isSensitiveDetected: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "translations")
data class TranslationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceText: String,
    val translatedText: String,
    val sourceLang: String,
    val targetLang: String,
    val engine: String, // "ML Kit Offline" or "Remote AI"
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "ocr_records")
data class OcrEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val extractedText: String,
    val source: String, // "GALLERY", "CAMERA", "SCREEN"
    val engine: String, // "ML Kit Latin On-Device"
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    val tags: String = "",
    val isPinned: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String = "",
    val triggerAtMillis: Long,
    val repeatDaily: Boolean = false,
    val isCompleted: Boolean = false,
    val priority: Int = 1, // 0 low, 1 normal, 2 high
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String,
    val triggerType: String, // "MANUAL", "DAILY"
    val actionsSpec: String, // e.g. "CLEAN_CLIPBOARD|NOTIFY:Cleaned" or "OPEN:tool/translate"
    val isEnabled: Boolean = true,
    val lastRunAt: Long? = null
)

@Entity(tableName = "chat_threads")
data class ChatThreadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val threadId: Long,
    val role: String, // "USER" or "ASSISTANT"
    val content: String,
    val engineLabel: String = "Local Utility",
    val isError: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
