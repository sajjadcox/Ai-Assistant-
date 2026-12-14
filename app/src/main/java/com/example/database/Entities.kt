package com.example.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: String = "default",
    val role: String, // "USER", "ASSISTANT", "SYSTEM"
    val content: String,
    val executionMode: String = "OFFLINE_LOCAL", // "OFFLINE_GGUF", "OFFLINE_LOCAL", "ONLINE_WEB", "DEVICE_ACTION"
    val actionSummary: String = "",
    val sourceUrl: String = "",
    val attachmentUri: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "memory_items")
data class MemoryItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String, // "PREFERENCE", "NOTE", "ROUTINE", "FAVORITE_CONTACT", "INSTRUCTION"
    val title: String,
    val content: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "task_schedules")
data class TaskScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: String, // "ALARM", "TIMER", "REMINDER", "TODO", "ROUTINE"
    val triggerAtMillis: Long = 0L,
    val repeatDaily: Boolean = false,
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val query: String,
    val engine: String, // "GOOGLE", "BING", "YOUTUBE", "WEB_EXTRACT"
    val url: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "installed_models")
data class InstalledModelEntity(
    @PrimaryKey val id: String,
    val name: String,
    val family: String,
    val fileName: String,
    val localPath: String,
    val sizeBytes: Long,
    val minRamGb: Double,
    val contextLength: Int,
    val license: String,
    val isCustomImport: Boolean = false,
    val downloadedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "generated_images")
data class GeneratedImageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val prompt: String,
    val style: String,
    val mode: String, // "OFFLINE_STUDIO", "ONLINE_FREE"
    val filePath: String,
    val width: Int,
    val height: Int,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "automation_workflows")
data class AutomationWorkflowEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val naturalLanguageCommand: String,
    val triggerType: String, // "TIME", "BATTERY_LOW", "CONNECTIVITY", "LOCATION", "VOICE_PHRASE"
    val triggerParam: String, // e.g., "07:00", "20", "ONLINE", "23.8103,90.4125,500", "good night"
    val actionsJson: String, // JSON array of command strings
    val isEnabled: Boolean = true,
    val lastRunAt: Long = 0L,
    val lastStatus: String = "", // "SUCCESS", "FAILED", "PAUSED"
    val lastError: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "execution_logs")
data class ExecutionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val source: String, // "VOICE", "TEXT", "AUTOMATION", "CLIPBOARD", "WIDGET"
    val title: String,
    val status: String, // "SUCCESS", "FAILED", "NEEDS_CONFIRMATION", "UNDONE"
    val detail: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "briefing_cache")
data class BriefingCacheEntity(
    @PrimaryKey val id: Int = 1,
    val cityName: String = "Dhaka",
    val weatherSummary: String = "",
    val temperatureC: String = "",
    val weatherCondition: String = "",
    val newsJson: String = "[]",
    val updatedAtMillis: Long = 0L
)
