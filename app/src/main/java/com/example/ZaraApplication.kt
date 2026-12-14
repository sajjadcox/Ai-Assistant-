package com.example

import android.app.Application
import com.example.ai.GgufModelManager
import com.example.ai.LlamaCppOfflineEngine
import com.example.ai.OfflineAiEngine
import com.example.ai.OnlineAssistantEngine
import com.example.core.DeviceInspector
import com.example.core.ZaraPreferences
import com.example.database.ZaraDatabase
import com.example.database.ZaraRepository
import com.example.domain.AlarmHandler
import com.example.domain.AssistantOrchestrator
import com.example.domain.CallHandler
import com.example.domain.CameraHandler
import com.example.domain.ContactHandler
import com.example.domain.DeviceSettingsHandler
import com.example.domain.FileHandler
import com.example.domain.ImageGenerationHandler
import com.example.domain.MemoryHandler
import com.example.domain.ReminderHandler
import com.example.domain.WebSearchHandler
import com.example.domain.YouTubeHandler
import com.example.automation.AutomationEngine
import com.example.integrations.AlarmReminderIntegration
import com.example.integrations.ClipboardAssistant
import com.example.integrations.DeviceControlIntegration
import com.example.integrations.ImageStudioEngine
import com.example.integrations.MediaAndSmsIntegration
import com.example.integrations.PhoneCallIntegration
import com.example.integrations.VisionAndDocumentIntegration
import com.example.integrations.WeatherBriefingService
import com.example.integrations.WebAndYouTubeIntegration
import com.example.permissions.PermissionManager
import com.example.voice.VoiceAssistantManager

class AppContainer(application: Application) {
    val deviceInspector = DeviceInspector(application)
    val preferences = ZaraPreferences(application)
    val database = ZaraDatabase.getInstance(application)
    val repository = ZaraRepository(database)
    val permissionManager = PermissionManager(application)

    val ggufModelManager = GgufModelManager(application, deviceInspector, repository)
    val offlineAiEngine: OfflineAiEngine = LlamaCppOfflineEngine(application, deviceInspector)
    val onlineAssistantEngine = OnlineAssistantEngine(deviceInspector)

    val voiceManager = VoiceAssistantManager(application)
    val phoneCallIntegration = PhoneCallIntegration(application)
    val deviceControlIntegration = DeviceControlIntegration(application)
    val alarmReminderIntegration = AlarmReminderIntegration(application)
    val webAndYouTubeIntegration = WebAndYouTubeIntegration(application)
    val visionAndDocumentIntegration = VisionAndDocumentIntegration(application)
    val imageStudioEngine = ImageStudioEngine(application, deviceInspector)
    val weatherBriefingService = WeatherBriefingService(deviceInspector)
    val mediaAndSmsIntegration = MediaAndSmsIntegration(application)
    val clipboardAssistant = ClipboardAssistant(application)
    val automationEngine = AutomationEngine(application, repository)

    val orchestrator = AssistantOrchestrator(
        callHandler = CallHandler(phoneCallIntegration, permissionManager),
        contactHandler = ContactHandler(phoneCallIntegration, permissionManager),
        webSearchHandler = WebSearchHandler(webAndYouTubeIntegration, onlineAssistantEngine, deviceInspector, repository),
        youTubeHandler = YouTubeHandler(webAndYouTubeIntegration, deviceInspector, repository),
        imageGenerationHandler = ImageGenerationHandler(),
        cameraHandler = CameraHandler(),
        fileHandler = FileHandler(),
        alarmHandler = AlarmHandler(alarmReminderIntegration, repository),
        reminderHandler = ReminderHandler(alarmReminderIntegration, repository),
        deviceSettingsHandler = DeviceSettingsHandler(deviceControlIntegration, deviceInspector),
        memoryHandler = MemoryHandler(repository),
        mediaAndSmsIntegration = mediaAndSmsIntegration,
        weatherBriefingService = weatherBriefingService,
        offlineAiEngine = offlineAiEngine,
        onlineAssistantEngine = onlineAssistantEngine,
        deviceInspector = deviceInspector,
        repository = repository,
        context = application
    )
}

class ZaraApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
