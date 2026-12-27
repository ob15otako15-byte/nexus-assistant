package com.nexus.assistant.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ClipboardEntity::class,
        TranslationEntity::class,
        OcrEntity::class,
        NoteEntity::class,
        ReminderEntity::class,
        RoutineEntity::class,
        ChatThreadEntity::class,
        ChatMessageEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NexusDatabase : RoomDatabase() {
    abstract fun clipboardDao(): ClipboardDao
    abstract fun translationDao(): TranslationDao
    abstract fun ocrDao(): OcrDao
    abstract fun noteDao(): NoteDao
    abstract fun reminderDao(): ReminderDao
    abstract fun routineDao(): RoutineDao
    abstract fun chatDao(): ChatDao

    companion object {
        const val DB_NAME = "nexus_local.db"

        fun create(context: Context): NexusDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                NexusDatabase::class.java,
                DB_NAME
            )
                .fallbackToDestructiveMigration(true)
                .build()
        }
    }
}
