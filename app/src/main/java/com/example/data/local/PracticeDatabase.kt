package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PracticeSessionEntity::class,
        LiveTalkEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class PracticeDatabase : RoomDatabase() {
    abstract fun practiceSessionDao(): PracticeSessionDao
    abstract fun liveTalkDao(): LiveTalkDao

    companion object {
        @Volatile
        private var INSTANCE: PracticeDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `live_talks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `scenarioName` TEXT NOT NULL,
                        `scenarioLabel` TEXT NOT NULL,
                        `personaName` TEXT NOT NULL,
                        `languageCode` TEXT NOT NULL,
                        `durationSeconds` INTEGER NOT NULL,
                        `turnCount` INTEGER NOT NULL,
                        `wordsSpoken` INTEGER NOT NULL,
                        `averageFluency` INTEGER,
                        `isLiveVoice` INTEGER NOT NULL,
                        `messagesJson` TEXT NOT NULL,
                        `isFavorite` INTEGER NOT NULL,
                        `timestampMs` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }

        fun getInstance(context: Context): PracticeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PracticeDatabase::class.java,
                    "fluentai_practice.db",
                ).addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
