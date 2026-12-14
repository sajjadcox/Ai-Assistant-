package com.example.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    fun observeAllMessages(): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentMessages(limit: Int = 20): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Update
    suspend fun updateMessage(message: ChatMessageEntity)

    @Query("DELETE FROM chat_messages")
    suspend fun clearAllMessages()
}

@Dao
interface MemoryItemDao {
    @Query("SELECT * FROM memory_items ORDER BY updatedAt DESC")
    fun observeAllMemories(): Flow<List<MemoryItemEntity>>

    @Query("SELECT * FROM memory_items ORDER BY updatedAt DESC")
    suspend fun getAllMemoriesOnce(): List<MemoryItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(item: MemoryItemEntity): Long

    @Update
    suspend fun updateMemory(item: MemoryItemEntity)

    @Query("DELETE FROM memory_items WHERE id = :id")
    suspend fun deleteMemoryById(id: Long)

    @Query("DELETE FROM memory_items")
    suspend fun clearAllMemories()
}

@Dao
interface TaskScheduleDao {
    @Query("SELECT * FROM task_schedules ORDER BY isCompleted ASC, createdAt DESC")
    fun observeAllTasks(): Flow<List<TaskScheduleEntity>>

    @Query("SELECT * FROM task_schedules ORDER BY createdAt DESC")
    suspend fun getAllTasksOnce(): List<TaskScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskScheduleEntity): Long

    @Update
    suspend fun updateTask(task: TaskScheduleEntity)

    @Query("DELETE FROM task_schedules WHERE id = :id")
    suspend fun deleteTaskById(id: Long)

    @Query("DELETE FROM task_schedules")
    suspend fun clearAllTasks()
}

@Dao
interface SearchHistoryDao {
    @Query("SELECT * FROM search_history ORDER BY timestamp DESC LIMIT 100")
    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSearch(entry: SearchHistoryEntity): Long

    @Query("DELETE FROM search_history WHERE id = :id")
    suspend fun deleteSearchById(id: Long)

    @Query("DELETE FROM search_history")
    suspend fun clearSearchHistory()
}

@Dao
interface InstalledModelDao {
    @Query("SELECT * FROM installed_models ORDER BY downloadedAt DESC")
    fun observeInstalledModels(): Flow<List<InstalledModelEntity>>

    @Query("SELECT * FROM installed_models WHERE id = :id LIMIT 1")
    suspend fun getModelById(id: String): InstalledModelEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertModel(model: InstalledModelEntity)

    @Query("DELETE FROM installed_models WHERE id = :id")
    suspend fun deleteModelById(id: String)
}

@Dao
interface GeneratedImageDao {
    @Query("SELECT * FROM generated_images ORDER BY createdAt DESC")
    fun observeGeneratedImages(): Flow<List<GeneratedImageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertImage(image: GeneratedImageEntity): Long

    @Query("DELETE FROM generated_images WHERE id = :id")
    suspend fun deleteImageById(id: Long)
}

@Dao
interface AutomationWorkflowDao {
    @Query("SELECT * FROM automation_workflows ORDER BY createdAt DESC")
    fun observeAllWorkflows(): Flow<List<AutomationWorkflowEntity>>

    @Query("SELECT * FROM automation_workflows WHERE isEnabled = 1")
    suspend fun getEnabledWorkflows(): List<AutomationWorkflowEntity>

    @Query("SELECT * FROM automation_workflows WHERE id = :id LIMIT 1")
    suspend fun getWorkflowById(id: Long): AutomationWorkflowEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkflow(workflow: AutomationWorkflowEntity): Long

    @Update
    suspend fun updateWorkflow(workflow: AutomationWorkflowEntity)

    @Query("DELETE FROM automation_workflows WHERE id = :id")
    suspend fun deleteWorkflowById(id: Long)
}

@Dao
interface ExecutionLogDao {
    @Query("SELECT * FROM execution_logs ORDER BY timestamp DESC LIMIT 100")
    fun observeLogs(): Flow<List<ExecutionLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: ExecutionLogEntity): Long

    @Query("DELETE FROM execution_logs")
    suspend fun clearLogs()
}

@Dao
interface BriefingCacheDao {
    @Query("SELECT * FROM briefing_cache WHERE id = 1 LIMIT 1")
    fun observeBriefing(): Flow<BriefingCacheEntity?>

    @Query("SELECT * FROM briefing_cache WHERE id = 1 LIMIT 1")
    suspend fun getBriefingOnce(): BriefingCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBriefing(cache: BriefingCacheEntity)
}
