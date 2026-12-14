package com.example

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.EngineStatus
import com.example.ai.GgufModelSpec
import com.example.ai.ModelDownloadState
import com.example.ai.NewsHeadline
import com.example.core.AppLanguage
import com.example.core.DeviceHardwareSnapshot
import com.example.core.ZaraUserSettings
import com.example.database.AutomationWorkflowEntity
import com.example.database.BriefingCacheEntity
import com.example.database.ChatMessageEntity
import com.example.database.ExecutionLogEntity
import com.example.database.GeneratedImageEntity
import com.example.database.InstalledModelEntity
import com.example.database.MemoryItemEntity
import com.example.database.SearchHistoryEntity
import com.example.database.TaskScheduleEntity
import com.example.domain.BilingualIntentParser
import com.example.domain.OrchestratorEvent
import com.example.integrations.ClipboardInsight
import com.example.integrations.ContactMatch
import com.example.integrations.DeviceControlIntegration
import com.example.integrations.MediaAction
import com.example.integrations.NotificationInboxStore
import com.example.integrations.PhotoFilterMode
import com.example.integrations.SearchEngineTarget
import com.example.integrations.StudioTemplate
import com.example.integrations.ZaraNotificationListenerService
import com.example.permissions.ZaraPermissionStatus
import com.example.safety.AssistantUiPrompt
import com.example.ui.theme.ThemeMode
import com.example.voice.VoiceOption
import com.example.voice.VoiceUiState
import com.example.widget.ZaraMorningWidgetProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Calendar
import android.content.Context

enum class ZaraTab(val route: String) {
    HOME("home"),
    CHAT("chat"),
    AUTOMATION("automation"),
    TOOLS("tools"),
    STUDIO("studio"),
    HISTORY("history"),
    SETTINGS("settings")
}

data class StudioUiState(
    val prompt: String = "",
    val selectedTemplate: StudioTemplate = StudioTemplate.SQUARE_ART,
    val useOnlineFree: Boolean = true,
    val isGenerating: Boolean = false,
    val activeImageFile: File? = null,
    val filterMode: PhotoFilterMode = PhotoFilterMode.NONE,
    val brightness: Float = 1f,
    val contrast: Float = 1f,
    val statusMessage: String = ""
)

class ZaraViewModel(private val container: AppContainer) : ViewModel() {

    val settings: StateFlow<ZaraUserSettings> = container.preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, ZaraUserSettings())

    val isOnline: StateFlow<Boolean> = container.deviceInspector.isOnline
    val engineStatus: StateFlow<EngineStatus> = container.offlineAiEngine.status
    val downloadState: StateFlow<ModelDownloadState> = container.ggufModelManager.downloadState
    val voiceState: StateFlow<VoiceUiState> = container.voiceManager.voiceState
    val micLevel: StateFlow<Float> = container.voiceManager.micLevel
    val availableVoices: StateFlow<List<VoiceOption>> = container.voiceManager.availableVoices
    val bengaliVoiceInfo: StateFlow<String> = container.voiceManager.bengaliVoiceInfo
    val launchSystemVoiceFallback: SharedFlow<Intent> = container.voiceManager.launchSystemVoiceFallback
    val isTorchOn: StateFlow<Boolean> = container.deviceControlIntegration.isTorchOn

    val messages: StateFlow<List<ChatMessageEntity>> = container.repository.messages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val memories: StateFlow<List<MemoryItemEntity>> = container.repository.memories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tasks: StateFlow<List<TaskScheduleEntity>> = container.repository.tasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val searchHistory: StateFlow<List<SearchHistoryEntity>> = container.repository.searchHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val installedModels: StateFlow<List<InstalledModelEntity>> = container.repository.installedModels
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val generatedImages: StateFlow<List<GeneratedImageEntity>> = container.repository.generatedImages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedTab = MutableStateFlow(ZaraTab.HOME)
    val selectedTab: StateFlow<ZaraTab> = _selectedTab.asStateFlow()

    private val _streamingMessage = MutableStateFlow("")
    val streamingMessage: StateFlow<String> = _streamingMessage.asStateFlow()

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    private val _activePrompt = MutableStateFlow<AssistantUiPrompt?>(null)
    val activePrompt: StateFlow<AssistantUiPrompt?> = _activePrompt.asStateFlow()

    private val _hardwareSnapshot = MutableStateFlow(container.deviceInspector.getHardwareSnapshot())
    val hardwareSnapshot: StateFlow<DeviceHardwareSnapshot> = _hardwareSnapshot.asStateFlow()

    private val _permissionStatuses = MutableStateFlow(container.permissionManager.getAllPermissionStatuses())
    val permissionStatuses: StateFlow<List<ZaraPermissionStatus>> = _permissionStatuses.asStateFlow()

    private val _studioState = MutableStateFlow(StudioUiState())
    val studioState: StateFlow<StudioUiState> = _studioState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _triggerVisionPicker = MutableStateFlow(false)
    val triggerVisionPicker: StateFlow<Boolean> = _triggerVisionPicker.asStateFlow()

    private val _triggerDocumentPicker = MutableStateFlow(false)
    val triggerDocumentPicker: StateFlow<Boolean> = _triggerDocumentPicker.asStateFlow()

    private val _isAppLocked = MutableStateFlow(false)
    val isAppLocked: StateFlow<Boolean> = _isAppLocked.asStateFlow()

    // Tools Hub states
    private val _isToolsBusy = MutableStateFlow(false)
    val isToolsBusy: StateFlow<Boolean> = _isToolsBusy.asStateFlow()

    private val _mediaVolume = MutableStateFlow(container.deviceControlIntegration.getMediaVolumeProgress())
    val mediaVolume: StateFlow<Float> = _mediaVolume.asStateFlow()

    private val _installedApps = MutableStateFlow(container.deviceControlIntegration.getInstalledApps())
    val installedApps: StateFlow<List<DeviceControlIntegration.InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _liveNews = MutableStateFlow<List<NewsHeadline>>(emptyList())
    val liveNews: StateFlow<List<NewsHeadline>> = _liveNews.asStateFlow()

    private val _translationResult = MutableStateFlow("")
    val translationResult: StateFlow<String> = _translationResult.asStateFlow()

    private val _inlineWebSummary = MutableStateFlow("")
    val inlineWebSummary: StateFlow<String> = _inlineWebSummary.asStateFlow()

    private val _inlineContactResults = MutableStateFlow<List<ContactMatch>>(emptyList())
    val inlineContactResults: StateFlow<List<ContactMatch>> = _inlineContactResults.asStateFlow()

    private val _lastVisionResult = MutableStateFlow("")
    val lastVisionResult: StateFlow<String> = _lastVisionResult.asStateFlow()

    private val _lastDocumentResult = MutableStateFlow("")
    val lastDocumentResult: StateFlow<String> = _lastDocumentResult.asStateFlow()

    val workflows: StateFlow<List<AutomationWorkflowEntity>> = container.repository.workflows
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val executionLogs: StateFlow<List<ExecutionLogEntity>> = container.repository.executionLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val briefingCache: StateFlow<BriefingCacheEntity?> = container.repository.briefingCache
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _clipboardInsight = MutableStateFlow<ClipboardInsight?>(null)
    val clipboardInsight: StateFlow<ClipboardInsight?> = _clipboardInsight.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _undoLabel = MutableStateFlow<String?>(null)
    val undoLabel: StateFlow<String?> = _undoLabel.asStateFlow()
    private var lastUndoAction: (() -> Unit)? = null

    private val _notificationAccessGranted = MutableStateFlow(false)
    val notificationAccessGranted: StateFlow<Boolean> = _notificationAccessGranted.asStateFlow()

    private val _notificationSummary = MutableStateFlow("")
    val notificationSummary: StateFlow<String> = _notificationSummary.asStateFlow()

    private var commandJob: Job? = null

    init {
        viewModelScope.launch {
            settings.collectLatest { s ->
                container.voiceManager.updateSettings(s.appLanguage, s.ttsSpeed, s.ttsVoiceName)
            }
        }
        viewModelScope.launch {
            val initial = container.preferences.settingsFlow.first()
            if (initial.biometricLockEnabled) {
                _isAppLocked.value = true
            }
            if (initial.activeModelId.isNotEmpty()) {
                val model = container.repository.getInstalledModel(initial.activeModelId)
                if (model != null) {
                    container.offlineAiEngine.loadModel(model, initial.contextLength)
                }
            }
        }
    }

    fun unlockApp() {
        _isAppLocked.value = false
    }

    fun selectTab(tab: ZaraTab) {
        _selectedTab.value = tab
    }

    fun refreshDeviceAndPermissions(context: Context? = null) {
        _hardwareSnapshot.value = container.deviceInspector.getHardwareSnapshot()
        _permissionStatuses.value = container.permissionManager.getAllPermissionStatuses()
        _mediaVolume.value = container.deviceControlIntegration.getMediaVolumeProgress()
        context?.let {
            _notificationAccessGranted.value = ZaraNotificationListenerService.isAccessGranted(it)
            if (settings.value.clipboardSmartBarEnabled) {
                val clip = container.clipboardAssistant.inspectCurrentClipboard()
                if (clip != null) _clipboardInsight.value = clip
            }
        }
    }

    fun dismissClipboard() {
        _clipboardInsight.value = null
    }

    fun toggleMute() {
        val next = !_isMuted.value
        _isMuted.value = next
        if (next) container.voiceManager.stopSpeaking()
    }

    fun performUndo() {
        lastUndoAction?.invoke()
        lastUndoAction = null
        _undoLabel.value = null
        viewModelScope.launch {
            container.repository.logExecution("UNDO", "Reverted last action", "UNDONE", "User tapped Undo")
        }
    }

    private fun registerUndo(label: String, action: () -> Unit) {
        _undoLabel.value = label
        lastUndoAction = action
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun dismissUiPrompt() {
        _activePrompt.value = null
    }

    fun consumeVisionPickerTrigger() {
        _triggerVisionPicker.value = false
    }

    fun consumeDocumentPickerTrigger() {
        _triggerDocumentPicker.value = false
    }

    fun sendCommand(rawCommand: String, navigateToChat: Boolean = false) {
        val trimmed = rawCommand.trim()
        if (trimmed.isEmpty()) return

        if (navigateToChat) _selectedTab.value = ZaraTab.CHAT

        commandJob?.cancel()
        commandJob = viewModelScope.launch {
            _isProcessing.value = true
            _streamingMessage.value = ""

            container.repository.addMessage(
                ChatMessageEntity(
                    role = "USER",
                    content = trimmed,
                    executionMode = if (isOnline.value) "ONLINE_WEB" else "OFFLINE_LOCAL"
                )
            )

            val currentSettings = settings.value
            val steps = BilingualIntentParser.splitChainedCommands(trimmed)
            try {
                for (step in steps) {
                    container.orchestrator.processCommand(step, currentSettings).collect { event ->
                        when (event) {
                            is OrchestratorEvent.StreamToken -> {
                                _streamingMessage.value += event.token
                            }
                            is OrchestratorEvent.StreamCompleted -> {
                                _streamingMessage.value = ""
                                container.repository.addMessage(
                                    ChatMessageEntity(
                                        role = "ASSISTANT",
                                        content = event.fullText,
                                        executionMode = event.mode,
                                        sourceUrl = event.sourceUrl
                                    )
                                )
                                container.repository.logExecution("VOICE/TEXT", step.take(40), "SUCCESS", event.mode)
                                maybeSpeakAndContinue(event.fullText, currentSettings)
                            }
                            is OrchestratorEvent.ActionCompleted -> {
                                _streamingMessage.value = ""
                                val outcome = event.outcome
                                container.repository.addMessage(
                                    ChatMessageEntity(
                                        role = "ASSISTANT",
                                        content = outcome.replyText,
                                        executionMode = outcome.executionMode,
                                        actionSummary = outcome.actionSummary,
                                        sourceUrl = outcome.sourceUrl
                                    )
                                )
                                val statusTag = if (outcome.uiPrompt != null) "NEEDS_CONFIRMATION" else "SUCCESS"
                                container.repository.logExecution("VOICE/TEXT", step.take(40), statusTag, outcome.actionSummary.ifBlank { outcome.replyText.take(80) })
                                outcome.uiPrompt?.let { _activePrompt.value = it }
                                outcome.prefillImagePrompt?.let { p ->
                                    _studioState.value = _studioState.value.copy(prompt = p)
                                }
                                when (outcome.navigateToTab) {
                                    "studio" -> _selectedTab.value = ZaraTab.STUDIO
                                    "history" -> _selectedTab.value = ZaraTab.HISTORY
                                    "settings" -> _selectedTab.value = ZaraTab.SETTINGS
                                    "automation" -> _selectedTab.value = ZaraTab.AUTOMATION
                                }
                                if (outcome.openVisionPicker) _triggerVisionPicker.value = true
                                if (outcome.openDocumentPicker) _triggerDocumentPicker.value = true
                                maybeSpeakAndContinue(outcome.replyText, currentSettings)
                            }
                            is OrchestratorEvent.Error -> {
                                _streamingMessage.value = ""
                                container.repository.logExecution("VOICE/TEXT", step.take(40), "FAILED", event.message)
                                container.repository.addMessage(
                                    ChatMessageEntity(
                                        role = "ASSISTANT",
                                        content = event.message,
                                        executionMode = "OFFLINE_LOCAL"
                                    )
                                )
                            }
                        }
                    }
                }
                _isProcessing.value = false
            } catch (e: Exception) {
                _streamingMessage.value = ""
                _isProcessing.value = false
                container.repository.logExecution("VOICE/TEXT", trimmed.take(40), "FAILED", e.message ?: "Error")
                _toastMessage.value = e.message ?: "Command interrupted."
            }
        }
    }

    private fun maybeSpeakAndContinue(replyText: String, currentSettings: ZaraUserSettings) {
        if (currentSettings.autoSpeakReplies && !_isMuted.value) {
            container.voiceManager.speak(replyText) {
                if (currentSettings.conversationMode && !_isMuted.value) {
                    startVoiceListening()
                }
            }
        }
    }

    fun cancelGeneration() {
        container.offlineAiEngine.cancelGeneration()
        commandJob?.cancel()
        val partial = _streamingMessage.value.trim()
        if (partial.isNotEmpty()) {
            viewModelScope.launch {
                container.repository.addMessage(
                    ChatMessageEntity(
                        role = "ASSISTANT",
                        content = "$partial\n[Cancelled]",
                        executionMode = "OFFLINE_GGUF"
                    )
                )
            }
        }
        _streamingMessage.value = ""
        _isProcessing.value = false
    }

    fun startVoiceListening() {
        container.voiceManager.startListening(
            preferOffline = !isOnline.value,
            isWakeWordMode = settings.value.wakeWordEnabled
        ) { recognized ->
            val cleaned = recognized
                .replace(Regex("^(hey zara|ok zara|zara|হেই জারা|জারা)[,\\s]*", RegexOption.IGNORE_CASE), "")
                .trim()
                .ifEmpty { recognized }
            sendCommand(cleaned, navigateToChat = false)
        }
    }

    fun buildSystemVoiceIntent(): Intent = container.voiceManager.buildSystemRecognizerIntent()

    fun handleSystemVoiceResult(recognizedText: String) {
        val cleaned = recognizedText
            .replace(Regex("^(hey zara|ok zara|zara|হেই জারা|জারা)[,\\s]*", RegexOption.IGNORE_CASE), "")
            .trim()
            .ifEmpty { recognizedText.trim() }
        if (cleaned.isNotEmpty()) {
            sendCommand(cleaned, navigateToChat = false)
        }
    }

    fun installBengaliTtsData() {
        if (!container.voiceManager.installBengaliTtsData()) {
            _toastMessage.value = "Could not open Android TTS Voice Installer."
        }
    }

    fun stopVoiceListening() {
        container.voiceManager.stopListening()
    }

    fun speakText(text: String) {
        container.voiceManager.speak(text)
    }

    fun stopSpeaking() {
        container.voiceManager.stopSpeaking()
    }

    fun repeatLastSpeech() {
        container.voiceManager.repeatLastResponse()
    }

    fun confirmPhoneCall(targetName: String, phoneNumber: String, useDirectCall: Boolean) {
        _activePrompt.value = null
        val result = container.phoneCallIntegration.executeCall(targetName, phoneNumber, useDirectCall)
        _toastMessage.value = when (result) {
            is com.example.integrations.CallExecutionResult.DialerOpened -> "Opened dialer for ${result.targetName}"
            is com.example.integrations.CallExecutionResult.DirectCallStarted -> "Calling ${result.targetName}..."
            is com.example.integrations.CallExecutionResult.PermissionRequired -> {
                container.phoneCallIntegration.executeCall(targetName, phoneNumber, useDirectCall = false)
                result.reason
            }
            is com.example.integrations.CallExecutionResult.Error -> result.message
            else -> "Call action processed."
        }
    }

    fun openWhatsAppForNumber(phoneNumber: String) {
        _activePrompt.value = null
        if (!container.phoneCallIntegration.openWhatsAppHandoff(phoneNumber)) {
            _toastMessage.value = "Could not open WhatsApp handoff."
        }
    }

    fun analyzeVisionImage(uri: Uri) {
        viewModelScope.launch {
            _isProcessing.value = true
            val res = container.visionAndDocumentIntegration.analyzeImageUri(uri)
            _isProcessing.value = false
            res.fold(
                onSuccess = { analysis ->
                    val summary = buildString {
                        append("AI Vision Scan (On-Device):\n")
                        if (analysis.barcodes.isNotEmpty()) {
                            append("QR / Barcodes:\n")
                            analysis.barcodes.forEach { append("• ").append(it).append("\n") }
                            append("\n")
                        }
                        if (analysis.detectedObjects.isNotEmpty()) {
                            append("Detected Objects: ").append(analysis.detectedObjects.joinToString(", ")).append("\n\n")
                        }
                        if (analysis.extractedText.isNotBlank()) {
                            append("Extracted Text (OCR):\n").append(analysis.extractedText)
                        } else {
                            append("No readable text detected in this image.")
                        }
                    }
                    _lastVisionResult.value = summary
                    container.repository.addMessage(
                        ChatMessageEntity(
                            role = "ASSISTANT",
                            content = summary,
                            executionMode = "OFFLINE_LOCAL",
                            actionSummary = "On-device Vision OCR",
                            attachmentUri = uri.toString()
                        )
                    )
                    if (settings.value.autoSpeakReplies) {
                        container.voiceManager.speak(summary.take(500))
                    }
                    _toastMessage.value = "Vision scan complete!"
                },
                onFailure = { err ->
                    _toastMessage.value = "Vision analysis failed: ${err.message}"
                }
            )
        }
    }

    fun readDocument(uri: Uri) {
        viewModelScope.launch {
            _isProcessing.value = true
            val res = container.visionAndDocumentIntegration.readDocumentUri(uri)
            _isProcessing.value = false
            res.fold(
                onSuccess = { doc ->
                    val body = buildString {
                        append("Document: ").append(doc.fileName).append("\n")
                        append(doc.summaryHint).append("\n\n")
                        append(doc.extractedText.take(2500))
                    }
                    _lastDocumentResult.value = body
                    container.repository.addMessage(
                        ChatMessageEntity(
                            role = "ASSISTANT",
                            content = body,
                            executionMode = "OFFLINE_LOCAL",
                            actionSummary = "Document Reader (${doc.pageCount}p)",
                            attachmentUri = uri.toString()
                        )
                    )
                    if (settings.value.autoSpeakReplies) {
                        container.voiceManager.speak(doc.summaryHint)
                    }
                    _toastMessage.value = "Loaded ${doc.fileName}"
                },
                onFailure = { err ->
                    _toastMessage.value = "Could not read document: ${err.message}"
                }
            )
        }
    }

    // Studio actions
    fun updateStudioPrompt(prompt: String) {
        _studioState.value = _studioState.value.copy(prompt = prompt)
    }

    fun selectStudioTemplate(template: StudioTemplate) {
        _studioState.value = _studioState.value.copy(selectedTemplate = template)
    }

    fun toggleStudioOnlineMode(useOnline: Boolean) {
        _studioState.value = _studioState.value.copy(useOnlineFree = useOnline)
    }

    fun generateStudioImage() {
        val current = _studioState.value
        viewModelScope.launch {
            _studioState.value = current.copy(isGenerating = true, statusMessage = "")
            val result = if (current.useOnlineFree) {
                container.imageStudioEngine.generateOnlineFree(current.prompt, current.selectedTemplate)
            } else {
                container.imageStudioEngine.createOfflineGraphicComposition(current.prompt, current.selectedTemplate)
            }

            result.fold(
                onSuccess = { file ->
                    val mode = if (current.useOnlineFree) "ONLINE_FREE" else "OFFLINE_STUDIO"
                    container.repository.saveGeneratedImage(
                        GeneratedImageEntity(
                            prompt = current.prompt.ifBlank { current.selectedTemplate.label },
                            style = current.selectedTemplate.label,
                            mode = mode,
                            filePath = file.absolutePath,
                            width = current.selectedTemplate.width,
                            height = current.selectedTemplate.height
                        )
                    )
                    _studioState.value = _studioState.value.copy(
                        isGenerating = false,
                        activeImageFile = file,
                        statusMessage = "Created successfully ($mode)"
                    )
                },
                onFailure = { err ->
                    _studioState.value = _studioState.value.copy(
                        isGenerating = false,
                        statusMessage = err.message ?: "Generation failed"
                    )
                }
            )
        }
    }

    fun importImageIntoStudio(uri: Uri) {
        viewModelScope.launch {
            container.imageStudioEngine.saveUserSelectedImageLocally(uri).fold(
                onSuccess = { file ->
                    _studioState.value = _studioState.value.copy(
                        activeImageFile = file,
                        statusMessage = "Loaded photo into editor"
                    )
                },
                onFailure = { _toastMessage.value = it.message }
            )
        }
    }

    fun applyStudioEdit(
        filterMode: PhotoFilterMode,
        brightness: Float,
        contrast: Float,
        cropRatio: Float?,
        targetWidth: Int? = null,
        bgColorHex: Int? = null
    ) {
        val source = _studioState.value.activeImageFile ?: return
        viewModelScope.launch {
            _studioState.value = _studioState.value.copy(
                isGenerating = true,
                filterMode = filterMode,
                brightness = brightness,
                contrast = contrast
            )
            container.imageStudioEngine.editImageFile(
                sourceFile = source,
                filterMode = filterMode,
                brightness = brightness,
                contrast = contrast,
                cropRatio = cropRatio,
                targetWidth = targetWidth,
                backgroundReplaceHex = bgColorHex
            ).fold(
                onSuccess = { edited ->
                    container.repository.saveGeneratedImage(
                        GeneratedImageEntity(
                            prompt = "Edited (${filterMode.label})",
                            style = "Photo Edit",
                            mode = "OFFLINE_STUDIO",
                            filePath = edited.absolutePath,
                            width = 1024,
                            height = 1024
                        )
                    )
                    _studioState.value = _studioState.value.copy(
                        isGenerating = false,
                        activeImageFile = edited,
                        statusMessage = "Applied ${filterMode.label} edit"
                    )
                },
                onFailure = { err ->
                    _studioState.value = _studioState.value.copy(
                        isGenerating = false,
                        statusMessage = err.message ?: "Edit failed"
                    )
                }
            )
        }
    }

    fun selectGalleryImage(entity: GeneratedImageEntity) {
        val file = File(entity.filePath)
        if (file.exists()) {
            _studioState.value = _studioState.value.copy(activeImageFile = file)
        }
    }

    fun exportActiveStudioImage() {
        val file = _studioState.value.activeImageFile ?: return
        viewModelScope.launch {
            container.imageStudioEngine.exportToDeviceGallery(file).fold(
                onSuccess = { _toastMessage.value = it },
                onFailure = { _toastMessage.value = "Export failed: ${it.message}" }
            )
        }
    }

    fun shareActiveStudioImage() {
        val file = _studioState.value.activeImageFile ?: return
        container.imageStudioEngine.shareImageFile(file)
    }

    // GGUF Model Manager actions
    fun checkModelCompatibility(spec: GgufModelSpec) =
        container.ggufModelManager.checkCompatibility(spec)

    fun downloadGgufModel(spec: GgufModelSpec) {
        viewModelScope.launch {
            container.ggufModelManager.downloadModel(spec).fold(
                onSuccess = { entity ->
                    _toastMessage.value = "${entity.name} downloaded. Tap Activate to load."
                },
                onFailure = { err ->
                    _toastMessage.value = err.message ?: "Download failed"
                }
            )
        }
    }

    fun cancelModelDownload() = container.ggufModelManager.cancelDownload()

    fun importLocalGguf(uri: Uri) {
        viewModelScope.launch {
            container.ggufModelManager.importLocalGguf(uri).fold(
                onSuccess = { entity ->
                    _toastMessage.value = "Imported ${entity.name} safely."
                },
                onFailure = { err ->
                    _toastMessage.value = err.message ?: "Import failed"
                }
            )
        }
    }

    fun activateModel(model: InstalledModelEntity) {
        viewModelScope.launch {
            container.preferences.setActiveModelId(model.id)
            container.offlineAiEngine.loadModel(model, settings.value.contextLength).fold(
                onSuccess = { _toastMessage.value = "${model.name} is now active offline." },
                onFailure = { _toastMessage.value = it.message ?: "Failed to load model." }
            )
        }
    }

    fun unloadActiveModel() {
        viewModelScope.launch {
            container.preferences.setActiveModelId("")
            container.offlineAiEngine.unloadModel()
            _toastMessage.value = "Model unloaded from memory."
        }
    }

    fun deleteInstalledModel(model: InstalledModelEntity) {
        viewModelScope.launch {
            if (settings.value.activeModelId == model.id) {
                container.offlineAiEngine.unloadModel()
                container.preferences.setActiveModelId("")
            }
            container.ggufModelManager.deleteModel(model)
            _toastMessage.value = "Deleted ${model.name}."
        }
    }

    // Memory & Task History actions
    fun saveMemory(category: String, title: String, content: String) {
        viewModelScope.launch {
            container.repository.saveMemory(category, title, content)
            _toastMessage.value = "Memory saved locally."
        }
    }

    fun updateMemory(item: MemoryItemEntity) {
        viewModelScope.launch {
            container.repository.updateMemory(item)
            _toastMessage.value = "Memory updated."
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch { container.repository.deleteMemory(id) }
    }

    fun addTodoTask(title: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            container.repository.addTask(TaskScheduleEntity(title = title.trim(), type = "TODO"))
        }
    }

    fun toggleTask(task: TaskScheduleEntity) {
        viewModelScope.launch { container.repository.toggleTaskCompleted(task) }
    }

    fun deleteTask(id: Long) {
        viewModelScope.launch { container.repository.deleteTask(id) }
    }

    fun clearConversations() {
        viewModelScope.launch {
            container.repository.clearConversationHistory()
            _toastMessage.value = "Conversation history cleared."
        }
    }

    fun clearAllLocalData() {
        viewModelScope.launch {
            container.repository.clearAllPersonalData()
            _toastMessage.value = "All personal memories & history cleared."
        }
    }

    fun shareExportedPersonalData() {
        viewModelScope.launch {
            val json = container.repository.exportPersonalDataJson()
            container.webAndYouTubeIntegration.shareText("ZARA Personal Memory Export", json)
        }
    }

    fun openExternalUrl(url: String) {
        container.webAndYouTubeIntegration.openUrlInBrowser(url)
    }

    fun shareChatText(text: String) {
        container.webAndYouTubeIntegration.shareText("ZARA Assistant", text)
    }

    fun openAppPermissionSettings() = container.permissionManager.openAppPermissionSettings()
    fun toggleFlashlight() {
        val prev = isTorchOn.value
        val next = !prev
        container.deviceControlIntegration.setFlashlight(next).onSuccess {
            registerUndo(if (next) "Flashlight turned ON" else "Flashlight turned OFF") {
                container.deviceControlIntegration.setFlashlight(prev)
            }
            _toastMessage.value = if (next) "Flashlight ON" else "Flashlight OFF"
        }.onFailure {
            _toastMessage.value = it.message
        }
    }

    fun confirmSms(recipient: String, message: String) {
        _activePrompt.value = null
        val ok = container.mediaAndSmsIntegration.openSmsComposer(recipient, message)
        _toastMessage.value = if (ok) "Opened SMS composer." else "Could not open SMS app."
    }

    fun handleClipboardAction(action: String, text: String) {
        when (action) {
            "OPEN_URL" -> openExternalUrl(text)
            "SUMMARIZE" -> sendCommand("Summarize $text", navigateToChat = true)
            "CALL" -> requestCallPrompt(text, text)
            "SMS" -> _activePrompt.value = AssistantUiPrompt.ConfirmSms(text, "")
            "SEARCH" -> webSearchInline(text, SearchEngineTarget.GOOGLE)
            "TRANSLATE" -> {
                _selectedTab.value = ZaraTab.TOOLS
                val src = if (BilingualIntentParser.isBengaliText(text)) "bn" else "en"
                val tgt = if (src == "bn") "en" else "bn"
                translateInline(text, src, tgt)
            }
            "COPY" -> {
                container.clipboardAssistant.copyToClipboard("ZARA", text)
                _toastMessage.value = "Copied to clipboard."
            }
        }
        _clipboardInsight.value = null
    }

    fun refreshMorningBriefing(context: Context) {
        viewModelScope.launch {
            _isToolsBusy.value = true
            val isBn = settings.value.appLanguage != AppLanguage.ENGLISH
            val snap = container.deviceInspector.getHardwareSnapshot()
            _hardwareSnapshot.value = snap
            val weatherRes = container.weatherBriefingService.fetchCurrentWeather(
                cityName = settings.value.defaultWeatherCity,
                lat = settings.value.defaultWeatherLat.toDouble(),
                lon = settings.value.defaultWeatherLon.toDouble()
            )
            val newsRes = container.onlineAssistantEngine.fetchLatestNews(isBn)
            val newsList = newsRes.getOrDefault(emptyList())
            if (newsList.isNotEmpty()) _liveNews.value = newsList

            val weatherText = weatherRes.getOrNull()?.let {
                "${it.cityName}: ${it.shortLabel(isBn)} • Feels ${String.format("%.0f", it.feelsLikeC)}°C • Humidity ${it.humidityPercent}%"
            } ?: briefingCache.value?.weatherSummary.orEmpty()

            val tempC = weatherRes.getOrNull()?.let { "${String.format("%.0f", it.temperatureC)}°C" }
                ?: briefingCache.value?.temperatureC.orEmpty()

            val newsJson = JSONArray().apply {
                newsList.take(5).forEach {
                    put(JSONObject().put("title", it.title).put("source", it.source).put("link", it.link))
                }
            }.toString()

            val updatedCache = BriefingCacheEntity(
                id = 1,
                cityName = settings.value.defaultWeatherCity,
                weatherSummary = weatherText,
                temperatureC = tempC,
                weatherCondition = weatherRes.getOrNull()?.conditionEn.orEmpty(),
                newsJson = newsJson,
                updatedAtMillis = System.currentTimeMillis()
            )
            container.repository.saveBriefingCache(updatedCache)

            // Sync Android Home Screen Widget cache
            val widgetPrefs = context.getSharedPreferences("zara_widget_cache", Context.MODE_PRIVATE)
            widgetPrefs.edit()
                .putString("weather", weatherText.ifBlank { "Offline — no cached weather" })
                .putString("headline", newsList.firstOrNull()?.title ?: "Open ZARA for updates")
                .putInt("reminders", tasks.value.count { !it.isCompleted })
                .apply()
            ZaraMorningWidgetProvider.requestRefreshAll(context)

            _isToolsBusy.value = false
            _toastMessage.value = if (weatherRes.isSuccess || newsRes.isSuccess) {
                "Briefing & Widget updated!"
            } else {
                "Offline: showing cached briefing."
            }
        }
    }

    fun createWorkflowFromNl(name: String, command: String, triggerType: String, triggerParam: String) {
        viewModelScope.launch {
            val actions = BilingualIntentParser.splitChainedCommands(command)
            val saved = container.automationEngine.createWorkflow(name, command, triggerType, triggerParam, actions)
            container.repository.logExecution("AUTOMATION", saved.name, "SUCCESS", "Created (${saved.triggerType}: ${saved.triggerParam})")
            _toastMessage.value = "Automation '${saved.name}' saved!"
        }
    }

    fun toggleWorkflow(workflow: AutomationWorkflowEntity, enabled: Boolean) {
        viewModelScope.launch {
            val updated = workflow.copy(isEnabled = enabled, lastStatus = if (enabled) workflow.lastStatus else "PAUSED")
            container.repository.updateWorkflow(updated)
            if (enabled) container.automationEngine.scheduleTimeTrigger(updated)
            else container.automationEngine.cancelTimeTrigger(updated)
        }
    }

    fun runWorkflowNow(workflow: AutomationWorkflowEntity) {
        viewModelScope.launch {
            container.repository.updateWorkflow(
                workflow.copy(lastRunAt = System.currentTimeMillis(), lastStatus = "SUCCESS", lastError = "")
            )
            container.repository.logExecution("AUTOMATION", workflow.name, "SUCCESS", "Manual run: ${workflow.naturalLanguageCommand}")
            sendCommand(workflow.naturalLanguageCommand, navigateToChat = false)
        }
    }

    fun deleteWorkflow(id: Long) {
        viewModelScope.launch {
            container.repository.getWorkflowById(id)?.let { container.automationEngine.cancelTimeTrigger(it) }
            container.repository.deleteWorkflow(id)
            _toastMessage.value = "Workflow deleted."
        }
    }

    fun clearExecutionLogs() {
        viewModelScope.launch { container.repository.clearExecutionLogs() }
    }

    fun openNotificationAccessSettings(context: Context) {
        ZaraNotificationListenerService.openNotificationAccessSettings(context)
    }

    fun summarizeNotifications() {
        val isBn = settings.value.appLanguage != AppLanguage.ENGLISH
        val summary = NotificationInboxStore.buildSummary(isBn)
        _notificationSummary.value = summary
        if (settings.value.autoSpeakReplies && !_isMuted.value) {
            container.voiceManager.speak(summary)
        }
    }

    fun sendMediaAction(action: MediaAction) {
        val ok = container.mediaAndSmsIntegration.sendMediaCommand(action)
        _toastMessage.value = if (ok) "Sent: ${action.label}" else "Media control unavailable."
    }

    fun openBatterySaver() {
        container.mediaAndSmsIntegration.openBatterySaverSettings()
    }

    fun checkLocationReminders() {
        if (!container.mediaAndSmsIntegration.hasLocationPermission()) {
            _activePrompt.value = AssistantUiPrompt.RequestRuntimePermission(
                permission = Manifest.permission.ACCESS_FINE_LOCATION,
                rationaleBn = "লোকেশন-ভিত্তিক রিমাইন্ডার যাচাই করতে Location অনুমতি দিন। (ব্যাকগ্রাউন্ড লোকেশন ব্যবহার করা হয় না।)",
                rationaleEn = "Allow foreground Location access to check location-based reminders.",
                pendingCommand = "check location"
            )
            return
        }
        val loc = container.mediaAndSmsIntegration.getLastKnownLocation()
        if (loc == null) {
            _toastMessage.value = "Location unavailable right now."
            return
        }
        viewModelScope.launch {
            val matched = workflows.value.filter { it.isEnabled && it.triggerType == "LOCATION" }.firstOrNull { wf ->
                val parts = wf.triggerParam.split(",")
                val tLat = parts.getOrNull(0)?.toDoubleOrNull() ?: return@firstOrNull false
                val tLon = parts.getOrNull(1)?.toDoubleOrNull() ?: return@firstOrNull false
                val radius = parts.getOrNull(2)?.toDoubleOrNull() ?: 500.0
                container.mediaAndSmsIntegration.distanceMeters(loc.latitude, loc.longitude, tLat, tLon) <= radius
            }
            if (matched != null) {
                runWorkflowNow(matched)
            } else {
                _toastMessage.value = "Checked location (${String.format("%.3f", loc.latitude)}, ${String.format("%.3f", loc.longitude)}) — no matching routine."
            }
        }
    }

    // Tools Hub direct execution actions
    fun refreshInstalledApps() {
        _installedApps.value = container.deviceControlIntegration.getInstalledApps()
        _toastMessage.value = "Found ${_installedApps.value.size} installed apps."
    }

    fun launchAppPackage(packageName: String) {
        if (!container.deviceControlIntegration.launchPackage(packageName)) {
            _toastMessage.value = "Could not open app."
        }
    }

    fun setMediaVolume(fraction: Float) {
        val prev = _mediaVolume.value
        val pct = container.deviceControlIntegration.setMediaVolumeProgress(fraction)
        _mediaVolume.value = fraction.coerceIn(0f, 1f)
        registerUndo("Volume set to $pct%") {
            container.deviceControlIntegration.setMediaVolumeProgress(prev)
            _mediaVolume.value = prev
        }
        _toastMessage.value = "Media volume: $pct%"
    }

    fun openDeviceSetting(action: String) {
        container.deviceControlIntegration.openSettingsScreen(action)
    }

    fun openSystemCameraApp() {
        if (!container.deviceControlIntegration.openSystemCamera()) {
            _toastMessage.value = "Camera app unavailable."
        }
    }

    fun fetchLiveNews(isBengali: Boolean) {
        viewModelScope.launch {
            _isToolsBusy.value = true
            container.onlineAssistantEngine.fetchLatestNews(isBengali).fold(
                onSuccess = { list ->
                    _liveNews.value = list
                    _toastMessage.value = "Loaded ${list.size} headlines."
                    if (settings.value.autoSpeakReplies && list.isNotEmpty()) {
                        val headlineSpeech = list.take(3).joinToString("। ") { it.title }
                        container.voiceManager.speak(headlineSpeech)
                    }
                },
                onFailure = { err ->
                    _toastMessage.value = err.message ?: "Could not load news."
                }
            )
            _isToolsBusy.value = false
        }
    }

    fun translateInline(text: String, src: String, tgt: String) {
        viewModelScope.launch {
            _isToolsBusy.value = true
            container.onlineAssistantEngine.translateFree(text, src, tgt).fold(
                onSuccess = { translated ->
                    _translationResult.value = translated
                    if (settings.value.autoSpeakReplies) {
                        container.voiceManager.speak(translated)
                    }
                },
                onFailure = { err ->
                    _toastMessage.value = err.message ?: "Translation failed."
                }
            )
            _isToolsBusy.value = false
        }
    }

    fun webSearchInline(query: String, engine: SearchEngineTarget) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        val url = container.webAndYouTubeIntegration.buildSearchUrl(clean, engine)
        viewModelScope.launch { container.repository.logSearch(clean, engine.name, url) }
        container.webAndYouTubeIntegration.openUrlInBrowser(url)
    }

    fun summarizeUrlInline(url: String) {
        viewModelScope.launch {
            _isToolsBusy.value = true
            container.onlineAssistantEngine.extractWebpageText(url).fold(
                onSuccess = { page ->
                    _inlineWebSummary.value = "${page.title}\n\n${page.extractedText.take(1400)}"
                    container.repository.logSearch(page.title, "WEB_EXTRACT", page.url)
                },
                onFailure = { err ->
                    _inlineWebSummary.value = "Could not extract page: ${err.message}"
                }
            )
            _isToolsBusy.value = false
        }
    }

    fun compareUrlsInline(url1: String, url2: String) {
        viewModelScope.launch {
            _isToolsBusy.value = true
            val p1 = container.onlineAssistantEngine.extractWebpageText(url1).getOrNull()
            val p2 = container.onlineAssistantEngine.extractWebpageText(url2).getOrNull()
            _inlineWebSummary.value = if (p1 != null && p2 != null) {
                "1) ${p1.title}\n${p1.extractedText.take(650)}\n\n2) ${p2.title}\n${p2.extractedText.take(650)}"
            } else {
                "Could not extract public text from one or both URLs. Check both https:// links."
            }
            _isToolsBusy.value = false
        }
    }

    fun searchYouTubeInline(queryOrUrl: String) {
        container.webAndYouTubeIntegration.openYouTubeQueryOrVideo(queryOrUrl).onFailure {
            _toastMessage.value = it.message ?: "YouTube launch failed."
        }
    }

    fun searchContactsInline(query: String) {
        if (!container.permissionManager.isGranted(Manifest.permission.READ_CONTACTS)) {
            _activePrompt.value = AssistantUiPrompt.RequestRuntimePermission(
                permission = Manifest.permission.READ_CONTACTS,
                rationaleBn = "কনট্যাক্ট নাম খুঁজে বের করতে Contacts অনুমতি দিন।",
                rationaleEn = "Grant Contacts permission to search your phonebook.",
                pendingCommand = "Search contact $query"
            )
            return
        }
        container.phoneCallIntegration.searchContacts(query).fold(
            onSuccess = { list ->
                _inlineContactResults.value = list
                if (list.isEmpty()) _toastMessage.value = "No contact matched '$query'."
            },
            onFailure = { err ->
                _toastMessage.value = err.message ?: "Contact search error."
            }
        )
    }

    fun requestCallPrompt(name: String, number: String) {
        _activePrompt.value = AssistantUiPrompt.ConfirmCall(
            targetName = name.ifBlank { number },
            phoneNumber = number,
            useDirectCall = settings.value.directCallEnabled
        )
    }

    fun openRecentCalls() {
        container.phoneCallIntegration.openRecentCalls()
    }

    fun setAlarmInline(hour: Int, minute: Int, label: String, repeatDaily: Boolean) {
        viewModelScope.launch {
            container.alarmReminderIntegration.setSystemAlarm(hour, minute, label, repeatDaily).fold(
                onSuccess = { _toastMessage.value = it },
                onFailure = { _toastMessage.value = it.message ?: "Could not open Clock." }
            )
        }
    }

    fun setTimerInline(seconds: Int) {
        container.alarmReminderIntegration.setSystemTimer(seconds, "ZARA Timer").fold(
            onSuccess = { _toastMessage.value = it },
            onFailure = { _toastMessage.value = it.message ?: "Could not open Clock." }
        )
    }

    fun createReminderInline(title: String, hour: Int, minute: Int, repeatDaily: Boolean) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        viewModelScope.launch {
            container.repository.addTask(
                TaskScheduleEntity(
                    title = title,
                    type = if (repeatDaily) "ROUTINE" else "REMINDER",
                    triggerAtMillis = cal.timeInMillis,
                    repeatDaily = repeatDaily
                )
            )
            val msg = container.alarmReminderIntegration.scheduleLocalReminder(
                triggerAtMillis = cal.timeInMillis,
                title = "ZARA Reminder",
                message = title,
                repeatDaily = repeatDaily
            )
            _toastMessage.value = "Saved reminder: $title"
            if (settings.value.autoSpeakReplies) {
                container.voiceManager.speak("রিমাইন্ডার সেট করা হয়েছে: $title")
            }
        }
    }

    fun openCalendarEvent(title: String) {
        container.alarmReminderIntegration.openCalendarEventDraft(title, System.currentTimeMillis() + 3_600_000L)
    }

    // Settings updates
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { container.preferences.setThemeMode(mode) }
    fun setLanguage(lang: AppLanguage) = viewModelScope.launch { container.preferences.setAppLanguage(lang) }
    fun setTtsSpeed(speed: Float) = viewModelScope.launch { container.preferences.setTtsSpeed(speed) }
    fun setTtsVoice(voiceName: String) = viewModelScope.launch { container.preferences.setTtsVoiceName(voiceName) }
    fun setAutoSpeak(enabled: Boolean) = viewModelScope.launch { container.preferences.setAutoSpeakReplies(enabled) }
    fun setConversationMode(enabled: Boolean) = viewModelScope.launch { container.preferences.setConversationMode(enabled) }
    fun setWakeWordEnabled(enabled: Boolean) = viewModelScope.launch { container.preferences.setWakeWordEnabled(enabled) }
    fun setDirectCallEnabled(enabled: Boolean) = viewModelScope.launch { container.preferences.setDirectCallEnabled(enabled) }
    fun setBiometricLockEnabled(enabled: Boolean) = viewModelScope.launch { container.preferences.setBiometricLockEnabled(enabled) }
    fun setContextLength(len: Int) = viewModelScope.launch { container.preferences.setContextLength(len) }
    fun setCustomInstructions(text: String) = viewModelScope.launch { container.preferences.setCustomInstructions(text) }
    fun setOnlineAllowed(allowed: Boolean) = viewModelScope.launch { container.preferences.setOnlineAssistanceAllowed(allowed) }
    fun setAutoExecuteSafeActions(enabled: Boolean) = viewModelScope.launch { container.preferences.setAutoExecuteSafeActions(enabled) }
    fun setConfirmBeforeSms(enabled: Boolean) = viewModelScope.launch { container.preferences.setConfirmBeforeSms(enabled) }
    fun setClipboardSmartBarEnabled(enabled: Boolean) = viewModelScope.launch {
        container.preferences.setClipboardSmartBarEnabled(enabled)
        if (!enabled) _clipboardInsight.value = null
    }
    fun setBatterySaverThreshold(pct: Int) = viewModelScope.launch { container.preferences.setBatterySaverThreshold(pct) }
    fun setWeatherCity(city: String, lat: Float, lon: Float) = viewModelScope.launch { container.preferences.setWeatherLocation(city, lat, lon) }
    fun setWidgetConfig(weather: Boolean, news: Boolean, battery: Boolean, reminders: Boolean) = viewModelScope.launch {
        container.preferences.setWidgetConfig(weather, news, battery, reminders)
    }

    override fun onCleared() {
        super.onCleared()
        container.voiceManager.release()
    }
}

class ZaraViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return ZaraViewModel(container) as T
    }
}
