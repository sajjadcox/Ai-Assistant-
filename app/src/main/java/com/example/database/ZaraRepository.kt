package com.example.database

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class ExportedMemoryPayload(
    val exportedAt: Long,
    val memories: List<ExportedMemoryEntry>,
    val conversations: List<ExportedChatEntry>,
    val tasks: List<ExportedTaskEntry>
)

@Serializable
data class ExportedMemoryEntry(
    val category: String,
    val title: String,
    val content: String,
    val updatedAt: Long
)

@Serializable
data class ExportedChatEntry(
    val role: String,
    val content: String,
    val executionMode: String,
    val timestamp: Long
)

@Serializable
data class ExportedTaskEntry(
    val title: String,
    val type: String,
    val triggerAtMillis: Long,
    val isCompleted: Boolean
)

class ZaraRepository(private val db: ZaraDatabase) {

    private val chatDao = db.chatMessageDao()
    private val memoryDao = db.memoryItemDao()
    private val taskDao = db.taskScheduleDao()
    private val searchDao = db.searchHistoryDao()
    private val modelDao = db.installedModelDao()
    private val imageDao = db.generatedImageDao()
    private val workflowDao = db.automationWorkflowDao()
    private val logDao = db.executionLogDao()
    private val briefingDao = db.briefingCacheDao()

    val messages: Flow<List<ChatMessageEntity>> = chatDao.observeAllMessages()
    val memories: Flow<List<MemoryItemEntity>> = memoryDao.observeAllMemories()
    val tasks: Flow<List<TaskScheduleEntity>> = taskDao.observeAllTasks()
    val searchHistory: Flow<List<SearchHistoryEntity>> = searchDao.observeSearchHistory()
    val installedModels: Flow<List<InstalledModelEntity>> = modelDao.observeInstalledModels()
    val generatedImages: Flow<List<GeneratedImageEntity>> = imageDao.observeGeneratedImages()
    val workflows: Flow<List<AutomationWorkflowEntity>> = workflowDao.observeAllWorkflows()
    val executionLogs: Flow<List<ExecutionLogEntity>> = logDao.observeLogs()
    val briefingCache: Flow<BriefingCacheEntity?> = briefingDao.observeBriefing()

    suspend fun addMessage(message: ChatMessageEntity): Long = chatDao.insertMessage(message)
    suspend fun getRecentMessages(limit: Int = 16): List<ChatMessageEntity> =
        chatDao.getRecentMessages(limit).reversed()
    suspend fun clearConversationHistory() = chatDao.clearAllMessages()

    suspend fun saveMemory(category: String, title: String, content: String): Long =
        memoryDao.insertMemory(
            MemoryItemEntity(category = category, title = title, content = content)
        )

    suspend fun updateMemory(item: MemoryItemEntity) =
        memoryDao.updateMemory(item.copy(updatedAt = System.currentTimeMillis()))

    suspend fun deleteMemory(id: Long) = memoryDao.deleteMemoryById(id)
    suspend fun getAllMemoriesOnce(): List<MemoryItemEntity> = memoryDao.getAllMemoriesOnce()

    suspend fun addTask(task: TaskScheduleEntity): Long = taskDao.insertTask(task)
    suspend fun toggleTaskCompleted(task: TaskScheduleEntity) =
        taskDao.updateTask(task.copy(isCompleted = !task.isCompleted))
    suspend fun deleteTask(id: Long) = taskDao.deleteTaskById(id)

    suspend fun logSearch(query: String, engine: String, url: String) =
        searchDao.insertSearch(SearchHistoryEntity(query = query, engine = engine, url = url))
    suspend fun clearSearchHistory() = searchDao.clearSearchHistory()

    suspend fun upsertInstalledModel(model: InstalledModelEntity) = modelDao.upsertModel(model)
    suspend fun getInstalledModel(id: String): InstalledModelEntity? = modelDao.getModelById(id)
    suspend fun deleteInstalledModel(id: String) = modelDao.deleteModelById(id)

    suspend fun saveGeneratedImage(image: GeneratedImageEntity): Long = imageDao.insertImage(image)
    suspend fun deleteGeneratedImage(id: Long) = imageDao.deleteImageById(id)

    suspend fun insertWorkflow(workflow: AutomationWorkflowEntity): Long = workflowDao.insertWorkflow(workflow)
    suspend fun updateWorkflow(workflow: AutomationWorkflowEntity) = workflowDao.updateWorkflow(workflow)
    suspend fun deleteWorkflow(id: Long) = workflowDao.deleteWorkflowById(id)
    suspend fun getWorkflowById(id: Long): AutomationWorkflowEntity? = workflowDao.getWorkflowById(id)
    suspend fun getEnabledWorkflows(): List<AutomationWorkflowEntity> = workflowDao.getEnabledWorkflows()

    suspend fun logExecution(source: String, title: String, status: String, detail: String): Long =
        logDao.insertLog(ExecutionLogEntity(source = source, title = title, status = status, detail = detail))
    suspend fun clearExecutionLogs() = logDao.clearLogs()

    suspend fun getBriefingOnce(): BriefingCacheEntity? = briefingDao.getBriefingOnce()
    suspend fun saveBriefingCache(cache: BriefingCacheEntity) = briefingDao.upsertBriefing(cache)

    suspend fun clearAllPersonalData() {
        chatDao.clearAllMessages()
        memoryDao.clearAllMemories()
        taskDao.clearAllTasks()
        searchDao.clearSearchHistory()
        logDao.clearLogs()
    }

    suspend fun exportPersonalDataJson(): String {
        val allMemories = memoryDao.getAllMemoriesOnce()
        val recentChats = chatDao.getRecentMessages(500).reversed()
        val allTasks = taskDao.getAllTasksOnce()
        val payload = ExportedMemoryPayload(
            exportedAt = System.currentTimeMillis(),
            memories = allMemories.map {
                ExportedMemoryEntry(it.category, it.title, it.content, it.updatedAt)
            },
            conversations = recentChats.map {
                ExportedChatEntry(it.role, it.content, it.executionMode, it.timestamp)
            },
            tasks = allTasks.map {
                ExportedTaskEntry(it.title, it.type, it.triggerAtMillis, it.isCompleted)
            }
        )
        val json = Json { prettyPrint = true }
        return json.encodeToString(payload)
    }
}
