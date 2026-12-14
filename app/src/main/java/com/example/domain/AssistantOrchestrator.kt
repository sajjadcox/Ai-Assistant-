package com.example.domain

import android.content.Context
import com.example.ai.EngineStatus
import com.example.ai.OfflineAiEngine
import com.example.ai.OnlineAssistantEngine
import com.example.ai.PromptTurn
import com.example.core.DeviceInspector
import com.example.core.ZaraUserSettings
import com.example.database.ZaraRepository
import com.example.integrations.MediaAction
import com.example.integrations.MediaAndSmsIntegration
import com.example.integrations.NotificationInboxStore
import com.example.integrations.WeatherBriefingService
import com.example.integrations.ZaraNotificationListenerService
import com.example.safety.AssistantUiPrompt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

sealed interface OrchestratorEvent {
    data class ActionCompleted(val outcome: ActionOutcome) : OrchestratorEvent
    data class StreamToken(val token: String) : OrchestratorEvent
    data class StreamCompleted(val fullText: String, val mode: String, val sourceUrl: String = "") : OrchestratorEvent
    data class Error(val message: String) : OrchestratorEvent
}

class AssistantOrchestrator(
    private val callHandler: CallHandler,
    private val contactHandler: ContactHandler,
    private val webSearchHandler: WebSearchHandler,
    private val youTubeHandler: YouTubeHandler,
    private val imageGenerationHandler: ImageGenerationHandler,
    private val cameraHandler: CameraHandler,
    private val fileHandler: FileHandler,
    private val alarmHandler: AlarmHandler,
    private val reminderHandler: ReminderHandler,
    private val deviceSettingsHandler: DeviceSettingsHandler,
    private val memoryHandler: MemoryHandler,
    private val mediaAndSmsIntegration: MediaAndSmsIntegration,
    private val weatherBriefingService: WeatherBriefingService,
    private val offlineAiEngine: OfflineAiEngine,
    private val onlineAssistantEngine: OnlineAssistantEngine,
    private val deviceInspector: DeviceInspector,
    private val repository: ZaraRepository,
    private val context: Context
) {

    fun processCommand(
        rawCommand: String,
        settings: ZaraUserSettings
    ): Flow<OrchestratorEvent> = flow {
        val isBn = BilingualIntentParser.isBengaliText(rawCommand)
        when (val cmd = BilingualIntentParser.parse(rawCommand)) {
            is ParsedCommand.CallNumber -> emit(
                OrchestratorEvent.ActionCompleted(
                    callHandler.handleNumberCall(cmd.number, settings.directCallEnabled, isBn)
                )
            )
            is ParsedCommand.CallContact -> emit(
                OrchestratorEvent.ActionCompleted(
                    callHandler.handleContactCall(cmd.contactQuery, rawCommand, settings.directCallEnabled, isBn)
                )
            )
            is ParsedCommand.OpenRecentCalls -> emit(
                OrchestratorEvent.ActionCompleted(callHandler.handleRecentCalls(isBn))
            )
            is ParsedCommand.SearchContact -> emit(
                OrchestratorEvent.ActionCompleted(
                    contactHandler.searchContact(cmd.query, rawCommand, isBn)
                )
            )
            is ParsedCommand.WebSearch -> emit(
                OrchestratorEvent.ActionCompleted(
                    webSearchHandler.search(cmd.query, cmd.engine, isBn)
                )
            )
            is ParsedCommand.FetchNews -> emit(
                OrchestratorEvent.ActionCompleted(
                    webSearchHandler.fetchNews(cmd.isBengali)
                )
            )
            is ParsedCommand.TranslateText -> emit(
                OrchestratorEvent.ActionCompleted(
                    webSearchHandler.translate(cmd.text, cmd.sourceLang, cmd.targetLang)
                )
            )
            is ParsedCommand.ReadWebpage -> emit(
                OrchestratorEvent.ActionCompleted(
                    webSearchHandler.extractWebpage(cmd.url, isBn)
                )
            )
            is ParsedCommand.CompareWebpages -> emit(
                OrchestratorEvent.ActionCompleted(
                    webSearchHandler.comparePages(cmd.url1, cmd.url2, isBn)
                )
            )
            is ParsedCommand.YouTube -> emit(
                OrchestratorEvent.ActionCompleted(
                    youTubeHandler.handle(cmd.queryOrUrl, isBn)
                )
            )
            is ParsedCommand.GenerateImage -> emit(
                OrchestratorEvent.ActionCompleted(
                    imageGenerationHandler.handle(cmd.prompt, isBn)
                )
            )
            is ParsedCommand.OpenVision -> emit(
                OrchestratorEvent.ActionCompleted(cameraHandler.handleVisionRequest(isBn))
            )
            is ParsedCommand.OpenDocument -> emit(
                OrchestratorEvent.ActionCompleted(fileHandler.handleDocumentRequest(isBn))
            )
            is ParsedCommand.SetAlarm -> emit(
                OrchestratorEvent.ActionCompleted(
                    alarmHandler.setAlarm(cmd.hour24, cmd.minute, cmd.label, cmd.repeatDaily, isBn)
                )
            )
            is ParsedCommand.SetTimer -> emit(
                OrchestratorEvent.ActionCompleted(
                    alarmHandler.setTimer(cmd.seconds, cmd.label, isBn)
                )
            )
            is ParsedCommand.CreateReminder -> emit(
                OrchestratorEvent.ActionCompleted(
                    reminderHandler.createReminder(cmd.title, cmd.triggerAtMillis, cmd.repeatDaily, isBn)
                )
            )
            is ParsedCommand.OpenWifi -> emit(
                OrchestratorEvent.ActionCompleted(deviceSettingsHandler.openWifi(isBn))
            )
            is ParsedCommand.OpenBluetooth -> emit(
                OrchestratorEvent.ActionCompleted(deviceSettingsHandler.openBluetooth(isBn))
            )
            is ParsedCommand.OpenDisplay -> emit(
                OrchestratorEvent.ActionCompleted(deviceSettingsHandler.openDisplay(isBn))
            )
            is ParsedCommand.OpenNotifications -> emit(
                OrchestratorEvent.ActionCompleted(deviceSettingsHandler.openNotificationSettings(isBn))
            )
            is ParsedCommand.OpenSettings -> emit(
                OrchestratorEvent.ActionCompleted(deviceSettingsHandler.openMainSettings(isBn))
            )
            is ParsedCommand.OpenCamera -> emit(
                OrchestratorEvent.ActionCompleted(deviceSettingsHandler.openCamera(isBn))
            )
            is ParsedCommand.ToggleFlashlight -> emit(
                OrchestratorEvent.ActionCompleted(deviceSettingsHandler.setFlashlight(cmd.on, isBn))
            )
            is ParsedCommand.AdjustVolume -> emit(
                OrchestratorEvent.ActionCompleted(deviceSettingsHandler.adjustVolume(cmd.direction, isBn))
            )
            is ParsedCommand.ReadBattery -> emit(
                OrchestratorEvent.ActionCompleted(deviceSettingsHandler.readBattery(isBn))
            )
            is ParsedCommand.ReadStorage -> emit(
                OrchestratorEvent.ActionCompleted(deviceSettingsHandler.readStorage(isBn))
            )
            is ParsedCommand.LaunchApp -> emit(
                OrchestratorEvent.ActionCompleted(deviceSettingsHandler.launchApp(cmd.appName, isBn))
            )
            is ParsedCommand.SaveMemory -> emit(
                OrchestratorEvent.ActionCompleted(memoryHandler.saveNoteOrMemory(cmd.content, isBn))
            )
            is ParsedCommand.MathCalc -> {
                val evaluated = memoryHandler.mathEval(cmd.raw, isBn)
                if (evaluated != null) {
                    emit(OrchestratorEvent.ActionCompleted(evaluated))
                } else {
                    emit(OrchestratorEvent.Error("Could not parse math expression."))
                }
            }
            is ParsedCommand.SendSms -> {
                val outcome = if (settings.confirmBeforeSms) {
                    ActionOutcome(
                        replyText = if (isBn) {
                            "SMS পাঠানোর আগে অনুগ্রহ করে নিশ্চিত করুন।"
                        } else {
                            "Please confirm before opening the SMS composer."
                        },
                        executionMode = "DEVICE_ACTION",
                        actionSummary = "Confirm SMS",
                        uiPrompt = AssistantUiPrompt.ConfirmSms(cmd.recipient, cmd.message)
                    )
                } else {
                    val ok = mediaAndSmsIntegration.openSmsComposer(cmd.recipient, cmd.message)
                    ActionOutcome(
                        replyText = if (ok) {
                            if (isBn) "SMS অ্যাপে মেসেজ প্রস্তুত করা হয়েছে।" else "Opened SMS composer."
                        } else {
                            if (isBn) "SMS অ্যাপ খোলা যায়নি।" else "Could not open SMS app."
                        },
                        executionMode = "DEVICE_ACTION",
                        actionSummary = "SMS Composer"
                    )
                }
                emit(OrchestratorEvent.ActionCompleted(outcome))
            }
            is ParsedCommand.MediaControl -> {
                val action = runCatching { MediaAction.valueOf(cmd.action) }.getOrDefault(MediaAction.PLAY_PAUSE)
                val ok = mediaAndSmsIntegration.sendMediaCommand(action)
                emit(
                    OrchestratorEvent.ActionCompleted(
                        ActionOutcome(
                            replyText = if (ok) {
                                if (isBn) "মিডিয়া কন্ট্রোল পাঠানো হয়েছে: ${action.label}" else "Media command sent: ${action.label}"
                            } else {
                                if (isBn) "মিডিয়া কন্ট্রোল কাজ করেনি।" else "Could not dispatch media key event."
                            },
                            executionMode = "DEVICE_ACTION",
                            actionSummary = "Media: ${action.label}"
                        )
                    )
                )
            }
            is ParsedCommand.ReadNotifications -> {
                val granted = ZaraNotificationListenerService.isAccessGranted(context)
                val reply = if (!granted) {
                    ZaraNotificationListenerService.openNotificationAccessSettings(context)
                    if (isBn) {
                        "নোটিফিকেশন পড়ার জন্য সিস্টেম সেটিংস থেকে ZARA Notification Access চালু করুন।"
                    } else {
                        "Enable ZARA in Notification Access settings so I can read and summarize notifications."
                    }
                } else {
                    NotificationInboxStore.buildSummary(isBn)
                }
                emit(
                    OrchestratorEvent.ActionCompleted(
                        ActionOutcome(
                            replyText = reply,
                            executionMode = "DEVICE_ACTION",
                            actionSummary = if (granted) "Notifications summarized" else "Notification Access needed"
                        )
                    )
                )
            }
            is ParsedCommand.OpenBatterySaver -> {
                mediaAndSmsIntegration.openBatterySaverSettings()
                emit(
                    OrchestratorEvent.ActionCompleted(
                        ActionOutcome(
                            replyText = if (isBn) "ব্যাটারি সেভার সেটিংস খোলা হয়েছে।" else "Opened Battery Saver settings.",
                            executionMode = "DEVICE_ACTION",
                            actionSummary = "Battery Saver Settings"
                        )
                    )
                )
            }
            is ParsedCommand.GetWeather -> {
                val weather = weatherBriefingService.fetchCurrentWeather(
                    cityName = settings.defaultWeatherCity,
                    lat = settings.defaultWeatherLat.toDouble(),
                    lon = settings.defaultWeatherLon.toDouble()
                )
                val outcome = weather.fold(
                    onSuccess = { w ->
                        ActionOutcome(
                            replyText = if (isBn) {
                                "${w.cityName}-এর আবহাওয়া: ${String.format("%.1f", w.temperatureC)}°C (${w.conditionBn}), অনুভূত ${String.format("%.0f", w.feelsLikeC)}°C, আর্দ্রতা ${w.humidityPercent}% ও বাতাস ${String.format("%.0f", w.windKmh)} km/h।"
                            } else {
                                "${w.cityName} weather: ${String.format("%.1f", w.temperatureC)}°C (${w.conditionEn}), feels like ${String.format("%.0f", w.feelsLikeC)}°C, humidity ${w.humidityPercent}%, wind ${String.format("%.0f", w.windKmh)} km/h."
                            },
                            executionMode = "ONLINE_WEB",
                            actionSummary = "Weather: ${w.shortLabel(isBn)}",
                            sourceUrl = w.sourceUrl
                        )
                    },
                    onFailure = {
                        ActionOutcome(
                            replyText = if (isBn) "ইন্টারনেট না থাকায় লাইভ আবহাওয়া আনা যায়নি।" else "Unable to fetch live weather while offline.",
                            executionMode = "OFFLINE_LOCAL"
                        )
                    }
                )
                emit(OrchestratorEvent.ActionCompleted(outcome))
            }
            is ParsedCommand.GetBriefing -> {
                val snap = deviceInspector.getHardwareSnapshot()
                val weather = weatherBriefingService.fetchCurrentWeather(
                    cityName = settings.defaultWeatherCity,
                    lat = settings.defaultWeatherLat.toDouble(),
                    lon = settings.defaultWeatherLon.toDouble()
                ).getOrNull()
                val news = onlineAssistantEngine.fetchLatestNews(isBn).getOrNull().orEmpty()
                val summary = buildString {
                    append(if (isBn) "আজকের স্মার্ট ব্রিফিং\n" else "Today's Smart Briefing\n")
                    append("• Battery: ${snap.batteryPercent}%${if (snap.isCharging) " (Charging)" else ""}\n")
                    if (weather != null) {
                        append("• Weather (${weather.cityName}): ${weather.shortLabel(isBn)}\n")
                    } else {
                        append(if (isBn) "• আবহাওয়া: অফলাইন (সংযোগ নেই)\n" else "• Weather: Offline (no connection)\n")
                    }
                    if (news.isNotEmpty()) {
                        append(if (isBn) "\nশীর্ষ সংবাদ:\n" else "\nTop Headlines:\n")
                        news.take(3).forEachIndexed { i, n ->
                            append("${i + 1}. ${n.title}\n")
                        }
                    }
                }.trim()
                emit(
                    OrchestratorEvent.ActionCompleted(
                        ActionOutcome(
                            replyText = summary,
                            executionMode = if (weather != null || news.isNotEmpty()) "ONLINE_WEB" else "OFFLINE_LOCAL",
                            actionSummary = "Morning Briefing",
                            sourceUrl = news.firstOrNull()?.link.orEmpty()
                        )
                    )
                )
            }
            is ParsedCommand.Conversational -> {
                val memories = repository.getAllMemoriesOnce().take(6)
                val recent = repository.getRecentMessages(10).map {
                    PromptTurn(role = it.role, content = it.content)
                }
                val memoryNote = if (memories.isNotEmpty()) {
                    "User memories:\n" + memories.joinToString("\n") { "- ${it.title}: ${it.content}" }
                } else ""

                val sysPrompt = buildString {
                    append("You are ZARA, an intelligent, friendly bilingual (Bengali and English) female personal Android assistant. ")
                    append("Reply naturally in the user's language (Bengali if the user writes Bengali/Banglish, English otherwise). ")
                    if (settings.customInstructions.isNotBlank()) {
                        append("\nCustom user instructions: ").append(settings.customInstructions)
                    }
                    if (memoryNote.isNotBlank()) append("\n").append(memoryNote)
                }

                val engineState = offlineAiEngine.status.value
                if (engineState is EngineStatus.Ready || engineState is EngineStatus.Generating) {
                    val fullResponse = StringBuilder()
                    offlineAiEngine.generateStream(
                        userPrompt = cmd.prompt,
                        systemPrompt = sysPrompt,
                        history = recent,
                        maxContextTokens = settings.contextLength
                    ).collect { token ->
                        fullResponse.append(token)
                        emit(OrchestratorEvent.StreamToken(token))
                    }
                    emit(
                        OrchestratorEvent.StreamCompleted(
                            fullText = fullResponse.toString().trim().ifEmpty {
                                if (isBn) "উত্তর তৈরি সম্পন্ন।" else "Response complete."
                            },
                            mode = "OFFLINE_GGUF"
                        )
                    )
                } else if (settings.onlineAssistanceAllowed && deviceInspector.checkNetworkOnline()) {
                    val freeAiReply = onlineAssistantEngine.askFreeOnlineAi(cmd.prompt, sysPrompt, recent).getOrNull()
                    if (!freeAiReply.isNullOrBlank()) {
                        emit(
                            OrchestratorEvent.StreamCompleted(
                                fullText = freeAiReply,
                                mode = "ONLINE_FREE_AI"
                            )
                        )
                    } else {
                        val knowledge = onlineAssistantEngine.queryPublicKnowledge(cmd.prompt).getOrNull()
                        if (knowledge != null) {
                            emit(
                                OrchestratorEvent.StreamCompleted(
                                    fullText = "${knowledge.title}\n\n${knowledge.summary}",
                                    mode = "ONLINE_WEB",
                                    sourceUrl = knowledge.sourceUrl
                                )
                            )
                        } else {
                            emit(
                                OrchestratorEvent.StreamCompleted(
                                    fullText = buildNoModelGuidance(isBn, isOnline = true),
                                    mode = "OFFLINE_LOCAL"
                                )
                            )
                        }
                    }
                } else {
                    emit(
                        OrchestratorEvent.StreamCompleted(
                            fullText = buildNoModelGuidance(isBn, isOnline = false),
                            mode = "OFFLINE_LOCAL"
                        )
                    )
                }
            }
        }
    }

    private fun buildNoModelGuidance(isBengali: Boolean, isOnline: Boolean): String {
        return if (isBengali) {
            buildString {
                append("বর্তমানে কোনো অফলাইন GGUF AI মডেল লোড করা নেই, তাই ফ্রি-ফর্ম অফলাইন চ্যাট/অনুবাদের জন্য Settings > Offline AI Models থেকে একটি Qwen বা Gemma GGUF মডেল ডাউনলোড বা ইমপোর্ট করুন।\n\n")
                append("তবে আপনি এখনই ভয়েস বা টেক্সটে সরাসরি এসব কাজ করতে পারবেন:\n")
                append("• ফোন কল: \"মাকে ফোন করো\" / \"017... কল দাও\"\n")
                append("• ডিভাইস কন্ট্রোল: \"Wi-Fi সেটিংস খোলো\", \"Flashlight চালু করো\", \"Battery কত?\"\n")
                append("• অ্যালার্ম ও রিমাইন্ডার: \"সকাল ৭টায় অ্যালার্ম দাও\"\n")
                append("• ছবি ও ডকুমেন্ট: Camera OCR, PDF/DOCX রিডার, Image Studio\n")
                if (isOnline) append("• ওয়েব ও YouTube: \"Google-এ ... সার্চ করো\", \"YouTube-এ গান চালাও\"")
            }
        } else {
            buildString {
                append("No offline GGUF language model is currently loaded. Go to Settings > Offline AI Models to download or import a Qwen, Gemma, or Llama `.gguf` model for full offline chat, translation, and coding.\n\n")
                append("Right now, you can execute real Android actions immediately:\n")
                append("• Calling: \"Call Mom\" or \"Call 017...\"\n")
                append("• Device Control: \"Open Wi-Fi settings\", \"Turn flashlight on\", \"Battery level\"\n")
                append("• Alarms & Reminders: \"Set alarm for 7:00 AM\"\n")
                append("• Vision & Docs: OCR, QR scan, PDF/DOCX reader, Image Studio\n")
                if (isOnline) append("• Web & YouTube: \"Search Google for ...\", \"Play song on YouTube\"")
            }
        }
    }
}
