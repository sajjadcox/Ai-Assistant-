package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoMode
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.automation.AutomationBroadcastReceiver
import com.example.features.automation.AutomationScreen
import com.example.features.chat.ChatScreen
import com.example.features.components.AssistantPromptDialog
import com.example.features.components.BiometricLockScreen
import com.example.features.history.HistoryScreen
import com.example.features.home.HomeScreen
import com.example.features.settings.SettingsScreen
import com.example.features.studio.ImageStudioScreen
import com.example.features.tools.ToolsHubScreen
import com.example.ui.theme.ZaraTheme
import com.example.widget.ZaraMorningWidgetProvider
import java.io.File

class MainActivity : FragmentActivity() {

    private val viewModel: ZaraViewModel by viewModels {
        ZaraViewModelFactory((application as ZaraApplication).container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val isAppLocked by viewModel.isAppLocked.collectAsStateWithLifecycle()

            ZaraTheme(themeMode = settings.themeMode) {
                if (isAppLocked) {
                    LaunchedEffect(Unit) {
                        launchBiometricPrompt { viewModel.unlockApp() }
                    }
                    BiometricLockScreen(
                        onUnlockRequested = {
                            launchBiometricPrompt { viewModel.unlockApp() }
                        }
                    )
                } else {
                    ZaraRootScaffold(
                        viewModel = viewModel,
                        createCameraPhotoUri = { createTempCameraUri() }
                    )
                }
            }
        }
        val pendingWidgetAction = intent?.getStringExtra(ZaraMorningWidgetProvider.EXTRA_WIDGET_ACTION)
        val pendingRoutineCmd = intent?.getStringExtra(AutomationBroadcastReceiver.EXTRA_WORKFLOW_CMD)
        if (!pendingRoutineCmd.isNullOrBlank()) {
            viewModel.sendCommand(pendingRoutineCmd, navigateToChat = false)
        } else when (pendingWidgetAction) {
            ZaraMorningWidgetProvider.ACTION_VOICE -> viewModel.startVoiceListening()
            ZaraMorningWidgetProvider.ACTION_SEARCH -> viewModel.selectTab(ZaraTab.TOOLS)
            ZaraMorningWidgetProvider.ACTION_CALL -> viewModel.selectTab(ZaraTab.TOOLS)
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshDeviceAndPermissions(this)
    }

    private fun createTempCameraUri(): Uri {
        val photoFile = File(cacheDir, "zara_vision_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            this,
            "${packageName}.fileprovider",
            photoFile
        )
    }

    private fun launchBiometricPrompt(onSuccess: () -> Unit) {
        val manager = BiometricManager.from(this)
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (manager.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            onSuccess()
            return
        }
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock ZARA")
            .setSubtitle("Verify your identity to access ZARA Assistant")
            .setAllowedAuthenticators(authenticators)
            .build()
        prompt.authenticate(info)
    }
}

@Composable
private fun ZaraRootScaffold(
    viewModel: ZaraViewModel,
    createCameraPhotoUri: () -> Uri
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val engineStatus by viewModel.engineStatus.collectAsStateWithLifecycle()
    val downloadState by viewModel.downloadState.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val micLevel by viewModel.micLevel.collectAsStateWithLifecycle()
    val isProcessing by viewModel.isProcessing.collectAsStateWithLifecycle()
    val streamingMessage by viewModel.streamingMessage.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()
    val installedModels by viewModel.installedModels.collectAsStateWithLifecycle()
    val generatedImages by viewModel.generatedImages.collectAsStateWithLifecycle()
    val availableVoices by viewModel.availableVoices.collectAsStateWithLifecycle()
    val bengaliVoiceInfo by viewModel.bengaliVoiceInfo.collectAsStateWithLifecycle()
    val isTorchOn by viewModel.isTorchOn.collectAsStateWithLifecycle()
    val mediaVolume by viewModel.mediaVolume.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val liveNews by viewModel.liveNews.collectAsStateWithLifecycle()
    val translationResult by viewModel.translationResult.collectAsStateWithLifecycle()
    val inlineWebSummary by viewModel.inlineWebSummary.collectAsStateWithLifecycle()
    val inlineContactResults by viewModel.inlineContactResults.collectAsStateWithLifecycle()
    val isToolsBusy by viewModel.isToolsBusy.collectAsStateWithLifecycle()
    val lastVisionResult by viewModel.lastVisionResult.collectAsStateWithLifecycle()
    val lastDocumentResult by viewModel.lastDocumentResult.collectAsStateWithLifecycle()
    val workflows by viewModel.workflows.collectAsStateWithLifecycle()
    val executionLogs by viewModel.executionLogs.collectAsStateWithLifecycle()
    val briefingCache by viewModel.briefingCache.collectAsStateWithLifecycle()
    val clipboardInsight by viewModel.clipboardInsight.collectAsStateWithLifecycle()
    val isMuted by viewModel.isMuted.collectAsStateWithLifecycle()
    val undoLabel by viewModel.undoLabel.collectAsStateWithLifecycle()
    val notificationAccessGranted by viewModel.notificationAccessGranted.collectAsStateWithLifecycle()
    val notificationSummary by viewModel.notificationSummary.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val activePrompt by viewModel.activePrompt.collectAsStateWithLifecycle()
    val hardware by viewModel.hardwareSnapshot.collectAsStateWithLifecycle()
    val permissions by viewModel.permissionStatuses.collectAsStateWithLifecycle()
    val studioState by viewModel.studioState.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val triggerVisionPicker by viewModel.triggerVisionPicker.collectAsStateWithLifecycle()
    val triggerDocumentPicker by viewModel.triggerDocumentPicker.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var pendingRetryCommand by remember { mutableStateOf<String?>(null) }
    var showVisionSourceChooser by remember { mutableStateOf(false) }
    var cameraCaptureUri by remember { mutableStateOf<Uri?>(null) }

    // System Back returns to Home tab from secondary tabs
    BackHandler(enabled = selectedTab != ZaraTab.HOME) {
        viewModel.selectTab(ZaraTab.HOME)
    }

    LaunchedEffect(toastMessage, undoLabel) {
        toastMessage?.let { msg ->
            val result = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = if (undoLabel != null) "Undo" else null,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed && undoLabel != null) {
                viewModel.performUndo()
            }
            viewModel.clearToast()
        }
    }

    LaunchedEffect(triggerVisionPicker) {
        if (triggerVisionPicker) {
            showVisionSourceChooser = true
            viewModel.consumeVisionPickerTrigger()
        }
    }

    // Reliable System Voice Recognizer fallback (handles devices/emulators where inline SpeechRecognizer fails)
    val systemVoiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotEmpty()) {
                viewModel.handleSystemVoiceResult(spoken)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.launchSystemVoiceFallback.collect { intent ->
            runCatching { systemVoiceLauncher.launch(intent) }
        }
    }

    // Launchers
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshDeviceAndPermissions()
        if (granted) viewModel.startVoiceListening()
    }

    val genericPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshDeviceAndPermissions()
        val retry = pendingRetryCommand
        pendingRetryCommand = null
        if (granted && !retry.isNullOrBlank()) {
            viewModel.sendCommand(retry)
        }
    }

    val cameraCaptureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = cameraCaptureUri
        if (success && uri != null) {
            viewModel.analyzeVisionImage(uri)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshDeviceAndPermissions()
        if (granted) {
            val uri = createCameraPhotoUri()
            cameraCaptureUri = uri
            cameraCaptureLauncher.launch(uri)
        }
    }

    // Zero-permission Photo Picker for Vision OCR
    val visionPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { viewModel.analyzeVisionImage(it) }
    }

    // Zero-permission Photo Picker for Image Studio Editor
    val studioPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { viewModel.importImageIntoStudio(it) }
    }

    // SAF Document Picker (PDF, TXT, CSV, DOCX)
    val documentPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.readDocument(it) }
    }

    // SAF GGUF Model Importer
    val ggufPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importLocalGguf(it) }
    }

    LaunchedEffect(triggerDocumentPicker) {
        if (triggerDocumentPicker) {
            documentPicker.launch(
                arrayOf(
                    "application/pdf",
                    "text/plain",
                    "text/csv",
                    "text/markdown",
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                )
            )
            viewModel.consumeDocumentPickerTrigger()
        }
    }

    val startVoiceWithPermission: () -> Unit = {
        val granted = permissions.firstOrNull { it.permission == Manifest.permission.RECORD_AUDIO }?.isGranted == true
        if (granted) {
            viewModel.startVoiceListening()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val navItems = listOf(
        Triple(ZaraTab.HOME, "Home", Icons.Filled.Home to Icons.Outlined.Home),
        Triple(ZaraTab.CHAT, "Chat", Icons.Filled.ChatBubble to Icons.Outlined.ChatBubbleOutline),
        Triple(ZaraTab.AUTOMATION, "Auto", Icons.Filled.AutoMode to Icons.Outlined.AutoMode),
        Triple(ZaraTab.TOOLS, "Tools", Icons.Filled.Dashboard to Icons.Outlined.Dashboard),
        Triple(ZaraTab.HISTORY, "Memory", Icons.Filled.History to Icons.Outlined.History)
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        navItems.forEach { (tab, label, icons) ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) icons.first else icons.second,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        navItems.forEach { (tab, label, icons) ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) icons.first else icons.second,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                when (selectedTab) {
                    ZaraTab.HOME -> HomeScreen(
                        isOnline = isOnline,
                        engineStatus = engineStatus,
                        voiceState = voiceState,
                        micLevel = micLevel,
                        bengaliVoiceInfo = bengaliVoiceInfo,
                        isProcessing = isProcessing,
                        conversationModeEnabled = settings.conversationMode,
                        isMuted = isMuted,
                        batteryPercent = hardware.batteryPercent,
                        batterySaverThreshold = settings.batterySaverThreshold,
                        briefingWeatherLabel = briefingCache?.weatherSummary.orEmpty(),
                        clipboardInsight = clipboardInsight,
                        recentMessages = messages,
                        onSendCommand = { viewModel.sendCommand(it, navigateToChat = false) },
                        onStartVoice = startVoiceWithPermission,
                        onLaunchSystemVoice = {
                            runCatching { systemVoiceLauncher.launch(viewModel.buildSystemVoiceIntent()) }
                        },
                        onStopVoice = { viewModel.stopVoiceListening() },
                        onStopSpeaking = { viewModel.stopSpeaking() },
                        onRepeatSpeech = { viewModel.repeatLastSpeech() },
                        onToggleMute = { viewModel.toggleMute() },
                        onToggleConversationMode = { viewModel.setConversationMode(!settings.conversationMode) },
                        onSpeakText = { viewModel.speakText(it) },
                        onRefreshBriefing = { viewModel.refreshMorningBriefing(context) },
                        onOpenBatterySaver = { viewModel.openBatterySaver() },
                        onClipboardAction = { act, txt -> viewModel.handleClipboardAction(act, txt) },
                        onDismissClipboard = { viewModel.dismissClipboard() },
                        onOpenVision = { showVisionSourceChooser = true },
                        onOpenDocuments = {
                            documentPicker.launch(
                                arrayOf(
                                    "application/pdf",
                                    "text/plain",
                                    "text/csv",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                                )
                            )
                        },
                        onOpenChat = { viewModel.selectTab(ZaraTab.CHAT) },
                        onOpenSettings = { viewModel.selectTab(ZaraTab.SETTINGS) },
                        modifier = Modifier.weight(1f)
                    )
                    ZaraTab.AUTOMATION -> AutomationScreen(
                        isOnline = isOnline,
                        isBusy = isToolsBusy,
                        batteryPercent = hardware.batteryPercent,
                        briefingCache = briefingCache,
                        liveNews = liveNews,
                        workflows = workflows,
                        executionLogs = executionLogs,
                        notificationAccessGranted = notificationAccessGranted,
                        notificationSummary = notificationSummary,
                        upcomingReminderCount = tasks.count { !it.isCompleted },
                        onCreateWorkflowFromNl = { name, cmd, tType, tParam ->
                            viewModel.createWorkflowFromNl(name, cmd, tType, tParam)
                        },
                        onToggleWorkflow = { wf, en -> viewModel.toggleWorkflow(wf, en) },
                        onRunWorkflowNow = { wf -> viewModel.runWorkflowNow(wf) },
                        onDeleteWorkflow = { id -> viewModel.deleteWorkflow(id) },
                        onRefreshBriefing = { viewModel.refreshMorningBriefing(context) },
                        onOpenUrl = { viewModel.openExternalUrl(it) },
                        onOpenNotificationAccess = { viewModel.openNotificationAccessSettings(context) },
                        onSummarizeNotifications = { viewModel.summarizeNotifications() },
                        onMediaAction = { viewModel.sendMediaAction(it) },
                        onOpenBatterySaver = { viewModel.openBatterySaver() },
                        onClearLogs = { viewModel.clearExecutionLogs() },
                        onCheckLocationReminders = { viewModel.checkLocationReminders() },
                        modifier = Modifier.weight(1f)
                    )
                    ZaraTab.CHAT -> ChatScreen(
                        messages = messages,
                        streamingText = streamingMessage,
                        isProcessing = isProcessing,
                        isOnline = isOnline,
                        engineStatus = engineStatus,
                        voiceState = voiceState,
                        onSendCommand = { viewModel.sendCommand(it) },
                        onCancelGeneration = { viewModel.cancelGeneration() },
                        onStartVoice = startVoiceWithPermission,
                        onStopVoice = { viewModel.stopVoiceListening() },
                        onSpeakText = { viewModel.speakText(it) },
                        onShareText = { viewModel.shareChatText(it) },
                        onOpenUrl = { viewModel.openExternalUrl(it) },
                        onOpenVision = { showVisionSourceChooser = true },
                        onOpenDocument = {
                            documentPicker.launch(
                                arrayOf(
                                    "application/pdf",
                                    "text/plain",
                                    "text/csv",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                                )
                            )
                        },
                        onClearHistory = { viewModel.clearConversations() },
                        modifier = Modifier.weight(1f)
                    )
                    ZaraTab.TOOLS -> ToolsHubScreen(
                        isOnline = isOnline,
                        isToolsBusy = isToolsBusy,
                        engineStatus = engineStatus,
                        hardware = hardware,
                        bengaliVoiceInfo = bengaliVoiceInfo,
                        isTorchOn = isTorchOn,
                        mediaVolume = mediaVolume,
                        installedApps = installedApps,
                        liveNews = liveNews,
                        translationResult = translationResult,
                        inlineWebSummary = inlineWebSummary,
                        inlineContactResults = inlineContactResults,
                        lastVisionResult = lastVisionResult,
                        lastDocumentResult = lastDocumentResult,
                        onSpeakSampleBn = {
                            viewModel.speakText("নমস্কার, আমি জারা। বললেই কাজ — আপনার পার্সোনাল এআই অ্যাসিস্ট্যান্ট।")
                        },
                        onInstallTtsData = { viewModel.installBengaliTtsData() },
                        onTranslate = { text, src, tgt -> viewModel.translateInline(text, src, tgt) },
                        onSpeakText = { viewModel.speakText(it) },
                        onFetchNews = { isBn -> viewModel.fetchLiveNews(isBn) },
                        onWebSearch = { q, eng -> viewModel.webSearchInline(q, eng) },
                        onSummarizeUrl = { url -> viewModel.summarizeUrlInline(url) },
                        onCompareUrls = { u1, u2 -> viewModel.compareUrlsInline(u1, u2) },
                        onOpenUrl = { viewModel.openExternalUrl(it) },
                        onSearchYouTube = { viewModel.searchYouTubeInline(it) },
                        onSearchContacts = { viewModel.searchContactsInline(it) },
                        onCallTarget = { name, num -> viewModel.requestCallPrompt(name, num) },
                        onWhatsAppTarget = { viewModel.openWhatsAppForNumber(it) },
                        onOpenRecentCalls = { viewModel.openRecentCalls() },
                        onToggleTorch = { viewModel.toggleFlashlight() },
                        onMediaVolumeChange = { viewModel.setMediaVolume(it) },
                        onOpenDeviceSetting = { viewModel.openDeviceSetting(it) },
                        onOpenCameraApp = { viewModel.openSystemCameraApp() },
                        onRefreshApps = { viewModel.refreshInstalledApps() },
                        onLaunchAppPackage = { viewModel.launchAppPackage(it) },
                        onOpenVision = { showVisionSourceChooser = true },
                        onOpenDocuments = {
                            documentPicker.launch(
                                arrayOf(
                                    "application/pdf",
                                    "text/plain",
                                    "text/csv",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                                )
                            )
                        },
                        onOpenStudio = { viewModel.selectTab(ZaraTab.STUDIO) },
                        onSetAlarm = { h, m, lbl, rep -> viewModel.setAlarmInline(h, m, lbl, rep) },
                        onSetTimer = { sec -> viewModel.setTimerInline(sec) },
                        onCreateReminder = { t, h, m, rep -> viewModel.createReminderInline(t, h, m, rep) },
                        onOpenCalendarEvent = { viewModel.openCalendarEvent(it) },
                        onOpenSettings = { viewModel.selectTab(ZaraTab.SETTINGS) },
                        modifier = Modifier.weight(1f)
                    )
                    ZaraTab.STUDIO -> ImageStudioScreen(
                        state = studioState,
                        gallery = generatedImages,
                        isOnline = isOnline,
                        onPromptChange = { viewModel.updateStudioPrompt(it) },
                        onSelectTemplate = { viewModel.selectStudioTemplate(it) },
                        onToggleOnlineMode = { viewModel.toggleStudioOnlineMode(it) },
                        onGenerate = { viewModel.generateStudioImage() },
                        onPickPhoto = {
                            studioPhotoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onApplyEdit = { filter, b, c, crop, resize, bg ->
                            viewModel.applyStudioEdit(filter, b, c, crop, resize, bg)
                        },
                        onSelectGalleryImage = { viewModel.selectGalleryImage(it) },
                        onSaveToDevice = { viewModel.exportActiveStudioImage() },
                        onShareImage = { viewModel.shareActiveStudioImage() },
                        modifier = Modifier.weight(1f)
                    )
                    ZaraTab.HISTORY -> HistoryScreen(
                        memories = memories,
                        tasks = tasks,
                        searchHistory = searchHistory,
                        messages = messages,
                        onSaveMemory = { c, t, body -> viewModel.saveMemory(c, t, body) },
                        onUpdateMemory = { viewModel.updateMemory(it) },
                        onDeleteMemory = { viewModel.deleteMemory(it) },
                        onAddTodo = { viewModel.addTodoTask(it) },
                        onToggleTask = { viewModel.toggleTask(it) },
                        onDeleteTask = { viewModel.deleteTask(it) },
                        onOpenUrl = { viewModel.openExternalUrl(it) },
                        onExportPersonalData = { viewModel.shareExportedPersonalData() },
                        onClearAllData = { viewModel.clearAllLocalData() },
                        modifier = Modifier.weight(1f)
                    )
                    ZaraTab.SETTINGS -> SettingsScreen(
                        settings = settings,
                        hardware = hardware,
                        engineStatus = engineStatus,
                        downloadState = downloadState,
                        installedModels = installedModels,
                        availableVoices = availableVoices,
                        bengaliVoiceInfo = bengaliVoiceInfo,
                        permissions = permissions,
                        checkCompatibility = { viewModel.checkModelCompatibility(it) },
                        onDownloadModel = { viewModel.downloadGgufModel(it) },
                        onCancelDownload = { viewModel.cancelModelDownload() },
                        onImportLocalGguf = { ggufPicker.launch(arrayOf("*/*")) },
                        onActivateModel = { viewModel.activateModel(it) },
                        onUnloadModel = { viewModel.unloadActiveModel() },
                        onDeleteModel = { viewModel.deleteInstalledModel(it) },
                        onThemeChange = { viewModel.setThemeMode(it) },
                        onLanguageChange = { viewModel.setLanguage(it) },
                        onTtsSpeedChange = { viewModel.setTtsSpeed(it) },
                        onTtsVoiceChange = { viewModel.setTtsVoice(it) },
                        onInstallTtsData = { viewModel.installBengaliTtsData() },
                        onAutoSpeakChange = { viewModel.setAutoSpeak(it) },
                        onConversationModeChange = { viewModel.setConversationMode(it) },
                        onWakeWordChange = { viewModel.setWakeWordEnabled(it) },
                        onDirectCallChange = { viewModel.setDirectCallEnabled(it) },
                        onBiometricLockChange = { viewModel.setBiometricLockEnabled(it) },
                        onContextLengthChange = { viewModel.setContextLength(it) },
                        onCustomInstructionsSave = { viewModel.setCustomInstructions(it) },
                        onOnlineAllowedChange = { viewModel.setOnlineAllowed(it) },
                        onRequestPermission = { perm -> genericPermissionLauncher.launch(perm) },
                        onOpenAppSettings = { viewModel.openAppPermissionSettings() },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    activePrompt?.let { prompt ->
        AssistantPromptDialog(
            prompt = prompt,
            onDismiss = { viewModel.dismissUiPrompt() },
            onConfirmCall = { name, number, direct ->
                viewModel.confirmPhoneCall(name, number, direct)
            },
            onConfirmSms = { recipient, message ->
                viewModel.confirmSms(recipient, message)
            },
            onWhatsAppHandoff = { number -> viewModel.openWhatsAppForNumber(number) },
            onRequestPermission = { perm, cmd ->
                viewModel.dismissUiPrompt()
                pendingRetryCommand = cmd
                genericPermissionLauncher.launch(perm)
            }
        )
    }

    if (showVisionSourceChooser) {
        AlertDialog(
            onDismissRequest = { showVisionSourceChooser = false },
            title = { Text("ZARA AI Vision (On-Device)") },
            text = { Text("Extract text (OCR), identify objects, or scan QR/barcodes offline from camera or gallery.") },
            confirmButton = {
                Button(onClick = {
                    showVisionSourceChooser = false
                    val camGranted = permissions.firstOrNull { it.permission == Manifest.permission.CAMERA }?.isGranted == true
                    if (camGranted) {
                        val uri = createCameraPhotoUri()
                        cameraCaptureUri = uri
                        cameraCaptureLauncher.launch(uri)
                    } else {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                }) {
                    Text("Take Photo")
                }
            },
            dismissButton = {
                Row {
                    OutlinedButton(onClick = {
                        showVisionSourceChooser = false
                        visionPhotoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }) {
                        Text("Pick Photo")
                    }
                    TextButton(onClick = { showVisionSourceChooser = false }) {
                        Text("Cancel")
                    }
                }
            }
        )
    }
}
