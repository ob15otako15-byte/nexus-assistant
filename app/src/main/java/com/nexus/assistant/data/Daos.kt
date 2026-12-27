package com.nexus.assistant.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ClipboardDao {
    @Query("SELECT * FROM clipboard_items ORDER BY isPinned DESC, createdAt DESC")
    fun observeAll(): Flow<List<ClipboardEntity>>

    @Query("SELECT * FROM clipboard_items ORDER BY isPinned DESC, createdAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<ClipboardEntity>>

    @Query("SELECT * FROM clipboard_items")
    suspend fun getAllOnce(): List<ClipboardEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ClipboardEntity): Long

    @Update
    suspend fun update(item: ClipboardEntity)

    @Delete
    suspend fun delete(item: ClipboardEntity)

    @Query("DELETE FROM clipboard_items WHERE isPinned = 0 AND isFavorite = 0 AND isLocked = 0 AND createdAt < :cutoffMillis")
    suspend fun deleteOldUnpinned(cutoffMillis: Long): Int

    @Query("DELETE FROM clipboard_items")
    suspend fun clearAll()
}

@Dao
interface TranslationDao {
    @Query("SELECT * FROM translations ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<TranslationEntity>>

    @Query("SELECT * FROM translations ORDER BY createdAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<TranslationEntity>>

    @Query("SELECT * FROM translations")
    suspend fun getAllOnce(): List<TranslationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: TranslationEntity): Long

    @Delete
    suspend fun delete(item: TranslationEntity)

    @Query("DELETE FROM translations")
    suspend fun clearAll()
}

@Dao
interface OcrDao {
    @Query("SELECT * FROM ocr_records ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<OcrEntity>>

    @Query("SELECT * FROM ocr_records")
    suspend fun getAllOnce(): List<OcrEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: OcrEntity): Long

    @Delete
    suspend fun delete(item: OcrEntity)

    @Query("DELETE FROM ocr_records")
    suspend fun clearAll()
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes ORDER BY isPinned DESC, updatedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes")
    suspend fun getAllOnce(): List<NoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: NoteEntity): Long

    @Update
    suspend fun update(item: NoteEntity)

    @Delete
    suspend fun delete(item: NoteEntity)

    @Query("DELETE FROM notes")
    suspend fun clearAll()
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY isCompleted ASC, triggerAtMillis ASC")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE isCompleted = 0")
    suspend fun getActiveOnce(): List<ReminderEntity>

    @Query("SELECT * FROM reminders")
    suspend fun getAllOnce(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ReminderEntity): Long

    @Update
    suspend fun update(item: ReminderEntity)

    @Delete
    suspend fun delete(item: ReminderEntity)

    @Query("DELETE FROM reminders")
    suspend fun clearAll()
}

@Dao
interface RoutineDao {
    @Query("SELECT * FROM routines ORDER BY id ASC")
    fun observeAll(): Flow<List<RoutineEntity>>

    @Query("SELECT COUNT(*) FROM routines")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: RoutineEntity): Long

    @Update
    suspend fun update(item: RoutineEntity)

    @Delete
    suspend fun delete(item: RoutineEntity)

    @Query("DELETE FROM routines")
    suspend fun clearAll()
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_threads ORDER BY updatedAt DESC")
    fun observeThreads(): Flow<List<ChatThreadEntity>>

    @Query("SELECT * FROM chat_messages WHERE threadId = :threadId ORDER BY createdAt ASC, id ASC")
    fun observeMessages(threadId: Long): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE threadId = :threadId ORDER BY createdAt ASC, id ASC")
    suspend fun getMessagesOnce(threadId: Long): List<ChatMessageEntity>

    @Query("SELECT * FROM chat_threads ORDER BY updatedAt DESC LIMIT 1")
    suspend fun getLatestThread(): ChatThreadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertThread(thread: ChatThreadEntity): Long

    @Update
    suspend fun updateThread(thread: ChatThreadEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(msg: ChatMessageEntity): Long

    @Delete
    suspend fun deleteMessage(msg: ChatMessageEntity)

    @Query("DELETE FROM chat_messages WHERE threadId = :threadId")
    suspend fun clearMessagesInThread(threadId: Long)

    @Query("DELETE FROM chat_threads WHERE id = :threadId")
    suspend fun deleteThreadById(threadId: Long)

    @Query("DELETE FROM chat_messages")
    suspend fun clearAllMessages()

    @Query("DELETE FROM chat_threads")
    suspend fun clearAllThreads()
}
