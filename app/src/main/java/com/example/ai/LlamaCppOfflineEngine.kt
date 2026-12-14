package com.example.ai

import android.content.Context
import android.net.Uri
import com.example.core.DeviceInspector
import com.example.database.InstalledModelEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.nehuatl.llamacpp.LlamaHelper
import java.io.File

class LlamaCppOfflineEngine(
    private val context: Context,
    private val deviceInspector: DeviceInspector
) : OfflineAiEngine {

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val llmEventFlow = MutableSharedFlow<LlamaHelper.LLMEvent>(extraBufferCapacity = 256)

    private var llamaHelper: LlamaHelper? = null
    private var loadedModel: InstalledModelEntity? = null
    private var activeGenerationJob: Job? = null

    private val _status = MutableStateFlow<EngineStatus>(EngineStatus.Unloaded)
    override val status: StateFlow<EngineStatus> = _status.asStateFlow()

    override suspend fun loadModel(model: InstalledModelEntity, contextLength: Int): Result<Unit> =
        withContext(Dispatchers.IO) {
            val modelFile = File(model.localPath)
            if (!modelFile.exists()) {
                val msg = "Model file missing on device: ${model.fileName}"
                _status.value = EngineStatus.Error(msg)
                return@withContext Result.failure(IllegalStateException(msg))
            }

            val snapshot = deviceInspector.getHardwareSnapshot()
            if (snapshot.lowMemory || snapshot.availableRamGb < 0.7) {
                val msg = "Insufficient free RAM (${String.format("%.2f", snapshot.availableRamGb)} GB available) to safely load ${model.name}."
                _status.value = EngineStatus.Error(msg)
                return@withContext Result.failure(IllegalStateException(msg))
            }

            _status.value = EngineStatus.Loading(model.name)
            return@withContext try {
                llamaHelper?.release()
                val helper = LlamaHelper(
                    contentResolver = context.contentResolver,
                    scope = engineScope,
                    sharedFlow = llmEventFlow
                )
                helper.load(
                    path = Uri.fromFile(modelFile).toString(),
                    contextLength = contextLength.coerceIn(512, 4096)
                ) {}
                llamaHelper = helper
                loadedModel = model
                _status.value = EngineStatus.Ready(
                    modelId = model.id,
                    modelName = model.name,
                    sizeBytes = model.sizeBytes,
                    contextLength = contextLength.coerceIn(512, 4096)
                )
                Result.success(Unit)
            } catch (e: Throwable) {
                loadedModel = null
                val err = "Could not initialize native llama.cpp engine: ${e.message ?: "Unsupported ABI or corrupt GGUF"}"
                _status.value = EngineStatus.Error(err)
                Result.failure(e)
            }
        }

    override suspend fun unloadModel() {
        withContext(Dispatchers.IO) {
            cancelGeneration()
            runCatching { llamaHelper?.release() }
            llamaHelper = null
            loadedModel = null
            _status.value = EngineStatus.Unloaded
        }
    }

    override fun generateStream(
        userPrompt: String,
        systemPrompt: String,
        history: List<PromptTurn>,
        maxContextTokens: Int
    ): Flow<String> = callbackFlow {
        val helper = llamaHelper
        val model = loadedModel
        if (helper == null || model == null) {
            close(IllegalStateException("No offline GGUF model is currently loaded."))
            return@callbackFlow
        }

        val formattedPrompt = buildFormattedPrompt(
            family = runCatching { ModelFamily.valueOf(model.family) }.getOrDefault(ModelFamily.QWEN),
            systemPrompt = systemPrompt,
            history = history,
            userPrompt = userPrompt,
            maxChars = (maxContextTokens * 3).coerceAtLeast(1200)
        )

        _status.value = EngineStatus.Generating(model.name)

        val collectorJob = engineScope.launch {
            llmEventFlow.collect { event ->
                when (event) {
                    is LlamaHelper.LLMEvent.Ongoing -> {
                        trySend(event.word)
                    }
                    is LlamaHelper.LLMEvent.Done -> {
                        _status.value = EngineStatus.Ready(
                            modelId = model.id,
                            modelName = model.name,
                            sizeBytes = model.sizeBytes,
                            contextLength = maxContextTokens
                        )
                        close()
                    }
                    is LlamaHelper.LLMEvent.Error -> {
                        _status.value = EngineStatus.Error(event.message)
                        close(IllegalStateException(event.message))
                    }
                    else -> Unit
                }
            }
        }

        val predictJob = engineScope.launch {
            try {
                helper.predict(formattedPrompt)
            } catch (e: Throwable) {
                _status.value = EngineStatus.Error(e.message ?: "Inference failed")
                close(e)
            }
        }
        activeGenerationJob = predictJob

        awaitClose {
            collectorJob.cancel()
            if (predictJob.isActive) {
                runCatching { helper.abort() }
                predictJob.cancel()
            }
            loadedModel?.let { m ->
                _status.value = EngineStatus.Ready(
                    modelId = m.id,
                    modelName = m.name,
                    sizeBytes = m.sizeBytes,
                    contextLength = maxContextTokens
                )
            }
        }
    }

    override fun cancelGeneration() {
        runCatching { llamaHelper?.abort() }
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        loadedModel?.let { m ->
            _status.value = EngineStatus.Ready(
                modelId = m.id,
                modelName = m.name,
                sizeBytes = m.sizeBytes,
                contextLength = m.contextLength
            )
        }
    }

    private fun buildFormattedPrompt(
        family: ModelFamily,
        systemPrompt: String,
        history: List<PromptTurn>,
        userPrompt: String,
        maxChars: Int
    ): String {
        val recentTurns = mutableListOf<PromptTurn>()
        var charCount = systemPrompt.length + userPrompt.length + 128
        for (turn in history.reversed()) {
            if (charCount + turn.content.length > maxChars) break
            recentTurns.add(0, turn)
            charCount += turn.content.length
        }

        return when (family) {
            ModelFamily.GEMMA -> buildString {
                append("<start_of_turn>user\n")
                append("System instructions: ").append(systemPrompt).append("\n\n")
                if (recentTurns.isNotEmpty()) {
                    recentTurns.forEach { t ->
                        val label = if (t.role == "USER") "User" else "ZARA"
                        append(label).append(": ").append(t.content).append("\n")
                    }
                    append("User: ")
                }
                append(userPrompt)
                append("<end_of_turn>\n<start_of_turn>model\n")
            }
            ModelFamily.LLAMA -> buildString {
                append("<|begin_of_text|><|start_header_id|>system<|end_header_id|>\n\n")
                append(systemPrompt).append("<|eot_id|>")
                recentTurns.forEach { t ->
                    val role = if (t.role == "USER") "user" else "assistant"
                    append("<|start_header_id|>").append(role).append("<|end_header_id|>\n\n")
                    append(t.content).append("<|eot_id|>")
                }
                append("<|start_header_id|>user<|end_header_id|>\n\n")
                append(userPrompt).append("<|eot_id|>")
                append("<|start_header_id|>assistant<|end_header_id|>\n\n")
            }
            ModelFamily.QWEN, ModelFamily.CUSTOM -> buildString {
                append("<|im_start|>system\n").append(systemPrompt).append("<|im_end|>\n")
                recentTurns.forEach { t ->
                    val role = if (t.role == "USER") "user" else "assistant"
                    append("<|im_start|>").append(role).append("\n").append(t.content).append("<|im_end|>\n")
                }
                append("<|im_start|>user\n").append(userPrompt).append("<|im_end|>\n")
                append("<|im_start|>assistant\n")
            }
        }
    }
}
