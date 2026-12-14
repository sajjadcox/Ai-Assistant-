package com.example.ai

import com.example.database.InstalledModelEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

enum class ModelFamily(val displayName: String) {
    QWEN("Qwen"),
    GEMMA("Gemma"),
    LLAMA("Llama"),
    CUSTOM("Custom GGUF")
}

data class GgufModelSpec(
    val id: String,
    val name: String,
    val family: ModelFamily,
    val fileName: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val minRamGb: Double,
    val recommendedContext: Int,
    val license: String,
    val descriptionEn: String,
    val descriptionBn: String,
    val quantization: String
)

object CuratedGgufCatalog {
    val models: List<GgufModelSpec> = listOf(
        GgufModelSpec(
            id = "qwen25-0.5b-instruct-q4",
            name = "Qwen 2.5 0.5B Instruct",
            family = ModelFamily.QWEN,
            fileName = "qwen2.5-0.5b-instruct-q4_k_m.gguf",
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf",
            sizeBytes = 491_000_000L,
            minRamGb = 2.0,
            recommendedContext = 2048,
            license = "Apache 2.0",
            descriptionEn = "Ultra-lightweight multilingual model with fast response speed on entry-level phones.",
            descriptionBn = "কম র‍্যাম ও ফোনের জন্য দ্রুতগতির বাংলা-ইংরেজি অফলাইন মডেল।",
            quantization = "Q4_K_M"
        ),
        GgufModelSpec(
            id = "qwen25-1.5b-instruct-q4",
            name = "Qwen 2.5 1.5B Instruct",
            family = ModelFamily.QWEN,
            fileName = "qwen2.5-1.5b-instruct-q4_k_m.gguf",
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf",
            sizeBytes = 1_120_000_000L,
            minRamGb = 4.0,
            recommendedContext = 2048,
            license = "Apache 2.0",
            descriptionEn = "Balanced Bengali & English reasoning, summarization, and coding assistant.",
            descriptionBn = "বাংলা ও ইংরেজিতে উন্নত উত্তর, অনুবাদ এবং কোডিংয়ের জন্য আদর্শ।",
            quantization = "Q4_K_M"
        ),
        GgufModelSpec(
            id = "llama32-1b-instruct-q4",
            name = "Llama 3.2 1B Instruct",
            family = ModelFamily.LLAMA,
            fileName = "Llama-3.2-1B-Instruct-Q4_K_M.gguf",
            downloadUrl = "https://huggingface.co/bartowski/Llama-3.2-1B-Instruct-GGUF/resolve/main/Llama-3.2-1B-Instruct-Q4_K_M.gguf",
            sizeBytes = 808_000_000L,
            minRamGb = 3.0,
            recommendedContext = 2048,
            license = "Llama 3.2 Community",
            descriptionEn = "Compact mobile-optimized assistant model by Meta.",
            descriptionBn = "মোবাইল ডিভাইসের জন্য দ্রুত ও কার্যকরী অ্যাসিস্ট্যান্ট মডেল।",
            quantization = "Q4_K_M"
        ),
        GgufModelSpec(
            id = "gemma2-2b-it-q4",
            name = "Gemma 2 2B Instruct",
            family = ModelFamily.GEMMA,
            fileName = "gemma-2-2b-it-Q4_K_M.gguf",
            downloadUrl = "https://huggingface.co/bartowski/gemma-2-2b-it-GGUF/resolve/main/gemma-2-2b-it-Q4_K_M.gguf",
            sizeBytes = 1_710_000_000L,
            minRamGb = 6.0,
            recommendedContext = 2048,
            license = "Gemma Terms of Use",
            descriptionEn = "High-quality writing, explanation, and reasoning for 6GB+ RAM devices.",
            descriptionBn = "৬ জিবি+ র‍্যামের ফোনের জন্য উচ্চমানের লেখা ও বিশ্লেষণ মডেল।",
            quantization = "Q4_K_M"
        )
    )
}

sealed interface EngineStatus {
    data object Unloaded : EngineStatus
    data class Loading(val modelName: String) : EngineStatus
    data class Ready(
        val modelId: String,
        val modelName: String,
        val sizeBytes: Long,
        val contextLength: Int
    ) : EngineStatus
    data class Generating(val modelName: String) : EngineStatus
    data class Error(val message: String) : EngineStatus
}

sealed interface ModelDownloadState {
    data object Idle : ModelDownloadState
    data class Downloading(
        val modelId: String,
        val modelName: String,
        val progress: Float,
        val bytesRead: Long,
        val totalBytes: Long
    ) : ModelDownloadState
    data class Completed(val modelId: String) : ModelDownloadState
    data class Failed(val modelId: String, val reason: String) : ModelDownloadState
}

data class PromptTurn(
    val role: String,
    val content: String
)

interface OfflineAiEngine {
    val status: StateFlow<EngineStatus>
    suspend fun loadModel(model: InstalledModelEntity, contextLength: Int): Result<Unit>
    suspend fun unloadModel()
    fun generateStream(
        userPrompt: String,
        systemPrompt: String,
        history: List<PromptTurn>,
        maxContextTokens: Int
    ): Flow<String>
    fun cancelGeneration()
}
