package com.example.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ChatMessageEntity::class,
        MemoryItemEntity::class,
        TaskScheduleEntity::class,
        SearchHistoryEntity::class,
        InstalledModelEntity::class,
        GeneratedImageEntity::class,
        AutomationWorkflowEntity::class,
        ExecutionLogEntity::class,
        BriefingCacheEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class ZaraDatabase : RoomDatabase() {
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun memoryItemDao(): MemoryItemDao
    abstract fun taskScheduleDao(): TaskScheduleDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun installedModelDao(): InstalledModelDao
    abstract fun generatedImageDao(): GeneratedImageDao
    abstract fun automationWorkflowDao(): AutomationWorkflowDao
    abstract fun executionLogDao(): ExecutionLogDao
    abstract fun briefingCacheDao(): BriefingCacheDao

    companion object {
        @Volatile
        private var INSTANCE: ZaraDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `automation_workflows` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `naturalLanguageCommand` TEXT NOT NULL,
                        `triggerType` TEXT NOT NULL,
                        `triggerParam` TEXT NOT NULL,
                        `actionsJson` TEXT NOT NULL,
                        `isEnabled` INTEGER NOT NULL,
                        `lastRunAt` INTEGER NOT NULL,
                        `lastStatus` TEXT NOT NULL,
                        `lastError` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `execution_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `source` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `detail` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `briefing_cache` (
                        `id` INTEGER NOT NULL,
                        `cityName` TEXT NOT NULL,
                        `weatherSummary` TEXT NOT NULL,
                        `temperatureC` TEXT NOT NULL,
                        `weatherCondition` TEXT NOT NULL,
                        `newsJson` TEXT NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): ZaraDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZaraDatabase::class.java,
                    "zara_local.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
