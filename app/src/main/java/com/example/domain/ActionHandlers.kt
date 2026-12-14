package com.example.domain

import android.Manifest
import android.media.AudioManager
import android.provider.Settings
import com.example.ai.OnlineAssistantEngine
import com.example.core.DeviceInspector
import com.example.database.TaskScheduleEntity
import com.example.database.ZaraRepository
import com.example.integrations.AlarmReminderIntegration
import com.example.integrations.DeviceControlIntegration
import com.example.integrations.PhoneCallIntegration
import com.example.integrations.SearchEngineTarget
import com.example.integrations.WebAndYouTubeIntegration
import com.example.permissions.PermissionManager
import com.example.safety.AssistantUiPrompt
import com.example.safety.SafeMathEvaluator
import java.util.Calendar

data class ActionOutcome(
    val replyText: String,
    val executionMode: String, // "DEVICE_ACTION", "ONLINE_WEB", "OFFLINE_LOCAL", "OFFLINE_GGUF"
    val actionSummary: String = "",
    val sourceUrl: String = "",
    val uiPrompt: AssistantUiPrompt? = null,
    val navigateToTab: String? = null,
    val prefillImagePrompt: String? = null,
    val openVisionPicker: Boolean = false,
    val openDocumentPicker: Boolean = false
)

class CallHandler(
    private val phoneCallIntegration: PhoneCallIntegration,
    private val permissionManager: PermissionManager
) {
    fun handleNumberCall(number: String, directCall: Boolean, isBengali: Boolean): ActionOutcome {
        return ActionOutcome(
            replyText = if (isBengali) {
                "$number নম্বরে কল করার জন্য নিশ্চিত করুন।"
            } else {
                "Please confirm calling $number."
            },
            executionMode = "DEVICE_ACTION",
            actionSummary = "Call confirmation: $number",
            uiPrompt = AssistantUiPrompt.ConfirmCall(
                targetName = number,
                phoneNumber = number,
                useDirectCall = directCall
            )
        )
    }

    fun handleContactCall(
        contactQuery: String,
        originalCommand: String,
        directCall: Boolean,
        isBengali: Boolean
    ): ActionOutcome {
        if (!permissionManager.isGranted(Manifest.permission.READ_CONTACTS)) {
            return ActionOutcome(
                replyText = if (isBengali) {
                    "'$contactQuery'-কে খুঁজতে Contacts অনুমতি প্রয়োজন।"
                } else {
                    "Contacts permission is required to search for '$contactQuery'."
                },
                executionMode = "DEVICE_ACTION",
                actionSummary = "Contacts permission needed",
                uiPrompt = AssistantUiPrompt.RequestRuntimePermission(
                    permission = Manifest.permission.READ_CONTACTS,
                    rationaleBn = "কনট্যাক্ট নাম থেকে ফোন নম্বর খুঁজে বের করতে Contacts অনুমতি দিন।",
                    rationaleEn = "Allow Contacts access so ZARA can look up $contactQuery.",
                    pendingCommand = originalCommand
                )
            )
        }

        val matches = phoneCallIntegration.searchContacts(contactQuery).getOrDefault(emptyList())
        return when {
            matches.isEmpty() -> ActionOutcome(
                replyText = if (isBengali) {
                    "আপনার কনট্যাক্টে '$contactQuery' নামে কাউকে খুঁজে পাইনি।"
                } else {
                    "No contact matching '$contactQuery' was found on your phone."
                },
                executionMode = "DEVICE_ACTION",
                actionSummary = "Contact not found"
            )
            matches.size == 1 -> {
                val m = matches.first()
                ActionOutcome(
                    replyText = if (isBengali) {
                        "${m.displayName} (${m.phoneNumber})-কে কল করার জন্য নিশ্চিত করুন।"
                    } else {
                        "Confirm calling ${m.displayName} (${m.phoneNumber})."
                    },
                    executionMode = "DEVICE_ACTION",
                    actionSummary = "Confirm call: ${m.displayName}",
                    uiPrompt = AssistantUiPrompt.ConfirmCall(
                        targetName = m.displayName,
                        phoneNumber = m.phoneNumber,
                        useDirectCall = directCall
                    )
                )
            }
            else -> ActionOutcome(
                replyText = if (isBengali) {
                    "'$contactQuery' নামে একাধিক কনট্যাক্ট পাওয়া গেছে। কাকে কল করবেন নির্বাচন করুন:"
                } else {
                    "Multiple contacts matched '$contactQuery'. Choose who to call:"
                },
                executionMode = "DEVICE_ACTION",
                actionSummary = "Contact disambiguation (${matches.size})",
                uiPrompt = AssistantUiPrompt.DisambiguateContacts(contactQuery, matches)
            )
        }
    }

    fun handleRecentCalls(isBengali: Boolean): ActionOutcome {
        val opened = phoneCallIntegration.openRecentCalls()
        return ActionOutcome(
            replyText = if (opened) {
                if (isBengali) "আপনার Recent Calls তালিকা খোলা হয়েছে।" else "Opened your phone's Recent Calls."
            } else {
                if (isBengali) "Recent Calls অ্যাপ খোলা যায়নি।" else "Could not open Recent Calls."
            },
            executionMode = "DEVICE_ACTION",
            actionSummary = "Opened Recent Calls"
        )
    }
}

class ContactHandler(
    private val phoneCallIntegration: PhoneCallIntegration,
    private val permissionManager: PermissionManager
) {
    fun searchContact(query: String, originalCommand: String, isBengali: Boolean): ActionOutcome {
        if (!permissionManager.isGranted(Manifest.permission.READ_CONTACTS)) {
            return ActionOutcome(
                replyText = if (isBengali) {
                    "কনট্যাক্ট সার্চের জন্য Contacts অনুমতি প্রয়োজন।"
                } else {
                    "Contacts permission is needed to search contacts."
                },
                executionMode = "DEVICE_ACTION",
                uiPrompt = AssistantUiPrompt.RequestRuntimePermission(
                    permission = Manifest.permission.READ_CONTACTS,
                    rationaleBn = "কনট্যাক্টস পড়ার অনুমতি দিন।",
                    rationaleEn = "Grant Contacts permission to search your address book.",
                    pendingCommand = originalCommand
                )
            )
        }
        val matches = phoneCallIntegration.searchContacts(query).getOrDefault(emptyList())
        return if (matches.isEmpty()) {
            ActionOutcome(
                replyText = if (isBengali) "'$query' নামে কোনো কনট্যাক্ট পাওয়া যায়নি।" else "No contact found for '$query'.",
                executionMode = "DEVICE_ACTION"
            )
        } else {
            val summary = matches.joinToString("\n") { "• ${it.displayName} (${it.typeLabel}): ${it.phoneNumber}" }
            ActionOutcome(
                replyText = if (isBengali) "পাওয়া কনট্যাক্টসমূহ:\n$summary" else "Found contacts:\n$summary",
                executionMode = "DEVICE_ACTION",
                actionSummary = "Contact search (${matches.size})"
            )
        }
    }
}

class WebSearchHandler(
    private val webAndYouTubeIntegration: WebAndYouTubeIntegration,
    private val onlineAssistantEngine: OnlineAssistantEngine,
    private val deviceInspector: DeviceInspector,
    private val repository: ZaraRepository
) {
    suspend fun search(
        query: String,
        engine: SearchEngineTarget,
        isBengali: Boolean
    ): ActionOutcome {
        val cleanQuery = query.trim().ifEmpty { "Bangladesh news" }
        val url = webAndYouTubeIntegration.buildSearchUrl(cleanQuery, engine)
        repository.logSearch(cleanQuery, engine.name, url)

        if (!deviceInspector.checkNetworkOnline()) {
            return ActionOutcome(
                replyText = if (isBengali) {
                    "ইন্টারনেট সংযোগ নেই। অনলাইনে যুক্ত হলে '$cleanQuery' সার্চ করতে পারবেন।"
                } else {
                    "You are currently offline. Connect to the internet to search '$cleanQuery'."
                },
                executionMode = "OFFLINE_LOCAL",
                actionSummary = "Search blocked (offline)"
            )
        }

        val instant = onlineAssistantEngine.queryPublicKnowledge(cleanQuery).getOrNull()
        val opened = webAndYouTubeIntegration.openUrlInBrowser(url)
        val reply = buildString {
            if (instant != null) {
                append(instant.title).append("\n")
                append(instant.summary.take(700))
                append("\n\n")
            }
            if (opened) {
                append(
                    if (isBengali) {
                        "${engine.name}-এ '$cleanQuery' ব্রাউজারে খোলা হয়েছে।"
                    } else {
                        "Opened ${engine.name} search for '$cleanQuery' in your browser."
                    }
                )
            } else {
                append(
                    if (isBengali) {
                        "ব্রাউজার খোলা যায়নি, তবে লিংক প্রস্তুত আছে।"
                    } else {
                        "Could not launch browser directly; link saved below."
                    }
                )
            }
        }
        return ActionOutcome(
            replyText = reply,
            executionMode = "ONLINE_WEB",
            actionSummary = "${engine.name} Search: $cleanQuery",
            sourceUrl = instant?.sourceUrl ?: url
        )
    }

    suspend fun extractWebpage(url: String, isBengali: Boolean): ActionOutcome {
        if (!deviceInspector.checkNetworkOnline()) {
            return ActionOutcome(
                replyText = if (isBengali) "ওয়েবপেজ পড়তে ইন্টারনেট সংযোগ প্রয়োজন।" else "Internet connection required to read webpages.",
                executionMode = "OFFLINE_LOCAL"
            )
        }
        val result = onlineAssistantEngine.extractWebpageText(url)
        return result.fold(
            onSuccess = { page ->
                repository.logSearch(page.title, "WEB_EXTRACT", page.url)
                ActionOutcome(
                    replyText = "${page.title}\n\n${page.extractedText.take(1400)}",
                    executionMode = "ONLINE_WEB",
                    actionSummary = "Extracted webpage",
                    sourceUrl = page.url
                )
            },
            onFailure = { err ->
                webAndYouTubeIntegration.openUrlInBrowser(url)
                ActionOutcome(
                    replyText = if (isBengali) {
                        "সরাসরি টেক্সট বের করা যায়নি (${err.message}); ওয়েবপেজটি ব্রাউজারে খোলা হয়েছে।"
                    } else {
                        "Direct extraction unavailable (${err.message}); opened webpage in browser."
                    },
                    executionMode = "ONLINE_WEB",
                    sourceUrl = url
                )
            }
        )
    }

    suspend fun comparePages(url1: String, url2: String, isBengali: Boolean): ActionOutcome {
        if (!deviceInspector.checkNetworkOnline()) {
            return ActionOutcome(
                replyText = if (isBengali) "দুটি ওয়েবসাইট তুলনা করতে ইন্টারনেট প্রয়োজন।" else "Internet is required to compare two websites.",
                executionMode = "OFFLINE_LOCAL"
            )
        }
        val p1 = onlineAssistantEngine.extractWebpageText(url1).getOrNull()
        val p2 = onlineAssistantEngine.extractWebpageText(url2).getOrNull()
        if (p1 == null || p2 == null) {
            return ActionOutcome(
                replyText = if (isBengali) {
                    "এক বা একাধিক ওয়েবসাইট থেকে পাবলিক টেক্সট সংগ্রহ করা যায়নি। বৈধ পাবলিক https লিংক দিন।"
                } else {
                    "Could not extract public text from one or both URLs. Provide two valid public https:// links."
                },
                executionMode = "ONLINE_WEB"
            )
        }
        val summary = buildString {
            append("1) ").append(p1.title).append(" (").append(p1.url).append(")\n")
            append(p1.extractedText.take(600)).append("\n\n")
            append("2) ").append(p2.title).append(" (").append(p2.url).append(")\n")
            append(p2.extractedText.take(600))
        }
        return ActionOutcome(
            replyText = summary,
            executionMode = "ONLINE_WEB",
            actionSummary = "Compared 2 webpages",
            sourceUrl = p1.url
        )
    }

    suspend fun fetchNews(isBengali: Boolean): ActionOutcome {
        if (!deviceInspector.checkNetworkOnline()) {
            return ActionOutcome(
                replyText = if (isBengali) "আজকের খবর দেখতে ইন্টারনেট সংযোগ প্রয়োজন।" else "Connect to the internet to fetch live news headlines.",
                executionMode = "OFFLINE_LOCAL"
            )
        }
        return onlineAssistantEngine.fetchLatestNews(isBengali).fold(
            onSuccess = { headlines ->
                val text = buildString {
                    append(if (isBengali) "আজকের শীর্ষ সংবাদ:\n\n" else "Today's Top Headlines:\n\n")
                    headlines.take(6).forEachIndexed { idx, item ->
                        append("${idx + 1}. ${item.title} (${item.source})\n")
                    }
                }.trim()
                ActionOutcome(
                    replyText = text,
                    executionMode = "ONLINE_WEB",
                    actionSummary = "Live News (${headlines.size})",
                    sourceUrl = headlines.firstOrNull()?.link.orEmpty()
                )
            },
            onFailure = { err ->
                ActionOutcome(
                    replyText = err.message ?: "Unable to fetch news.",
                    executionMode = "ONLINE_WEB"
                )
            }
        )
    }

    suspend fun translate(text: String, src: String, tgt: String): ActionOutcome {
        return onlineAssistantEngine.translateFree(text, src, tgt).fold(
            onSuccess = { translated ->
                ActionOutcome(
                    replyText = translated,
                    executionMode = "ONLINE_WEB",
                    actionSummary = "Translated ($src → $tgt)"
                )
            },
            onFailure = { err ->
                ActionOutcome(
                    replyText = err.message ?: "Translation unavailable offline without a loaded GGUF model.",
                    executionMode = "OFFLINE_LOCAL"
                )
            }
        )
    }
}

class YouTubeHandler(
    private val webAndYouTubeIntegration: WebAndYouTubeIntegration,
    private val deviceInspector: DeviceInspector,
    private val repository: ZaraRepository
) {
    suspend fun handle(queryOrUrl: String, isBengali: Boolean): ActionOutcome {
        if (!deviceInspector.checkNetworkOnline()) {
            return ActionOutcome(
                replyText = if (isBengali) {
                    "YouTube চালাতে ইন্টারনেট সংযোগ প্রয়োজন।"
                } else {
                    "Internet connection is needed to open YouTube."
                },
                executionMode = "OFFLINE_LOCAL"
            )
        }
        val clean = queryOrUrl.trim()
        val url = if (clean.startsWith("http")) clean else webAndYouTubeIntegration.buildSearchUrl(clean, SearchEngineTarget.YOUTUBE)
        repository.logSearch(clean.ifEmpty { "YouTube Home" }, "YOUTUBE", url)

        return webAndYouTubeIntegration.openYouTubeQueryOrVideo(clean).fold(
            onSuccess = { msg ->
                ActionOutcome(
                    replyText = if (isBengali) {
                        "YouTube-এ '$clean' খোলা হয়েছে।"
                    } else {
                        msg
                    },
                    executionMode = "ONLINE_WEB",
                    actionSummary = "YouTube handoff: ${clean.ifEmpty { "Home" }}",
                    sourceUrl = url
                )
            },
            onFailure = { err ->
                ActionOutcome(
                    replyText = "YouTube handoff failed: ${err.message}",
                    executionMode = "ONLINE_WEB"
                )
            }
        )
    }
}

class ImageGenerationHandler {
    fun handle(prompt: String, isBengali: Boolean): ActionOutcome {
        return ActionOutcome(
            replyText = if (isBengali) {
                "Image Studio খোলা হচ্ছে — '$prompt' প্রম্পট দিয়ে ছবি তৈরি করুন।"
            } else {
                "Opening Image Studio with your prompt: '$prompt'."
            },
            executionMode = "DEVICE_ACTION",
            actionSummary = "Open Image Studio",
            navigateToTab = "studio",
            prefillImagePrompt = prompt
        )
    }
}

class CameraHandler {
    fun handleVisionRequest(isBengali: Boolean): ActionOutcome {
        return ActionOutcome(
            replyText = if (isBengali) {
                "AI Vision স্ক্যানার খোলা হচ্ছে — ছবি তুলুন বা গ্যালারি থেকে ছবি নির্বাচন করুন।"
            } else {
                "Opening AI Vision scanner — capture a photo or pick an image to read text, QR codes, or objects."
            },
            executionMode = "DEVICE_ACTION",
            actionSummary = "Launch AI Vision",
            openVisionPicker = true
        )
    }
}

class FileHandler {
    fun handleDocumentRequest(isBengali: Boolean): ActionOutcome {
        return ActionOutcome(
            replyText = if (isBengali) {
                "Document Assistant খোলা হচ্ছে — আপনার PDF, DOCX, CSV বা TXT ফাইল নির্বাচন করুন।"
            } else {
                "Opening Document Picker — select a PDF, DOCX, CSV, or TXT file to read and summarize."
            },
            executionMode = "DEVICE_ACTION",
            actionSummary = "Open Document Reader",
            openDocumentPicker = true
        )
    }
}

class AlarmHandler(
    private val alarmReminderIntegration: AlarmReminderIntegration,
    private val repository: ZaraRepository
) {
    suspend fun setAlarm(hour24: Int, minute: Int, label: String, repeatDaily: Boolean, isBengali: Boolean): ActionOutcome {
        val result = alarmReminderIntegration.setSystemAlarm(hour24, minute, label, repeatDaily)
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour24)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        repository.addTask(
            TaskScheduleEntity(
                title = label.ifBlank { String.format("Alarm %02d:%02d", hour24, minute) },
                type = "ALARM",
                triggerAtMillis = cal.timeInMillis,
                repeatDaily = repeatDaily
            )
        )
        return result.fold(
            onSuccess = { msg ->
                val formatted = String.format("%02d:%02d", hour24, minute)
                ActionOutcome(
                    replyText = if (isBengali) {
                        "$formatted-এ অ্যালার্ম সেট করতে Clock অ্যাপ খোলা হয়েছে।"
                    } else {
                        msg
                    },
                    executionMode = "DEVICE_ACTION",
                    actionSummary = "Alarm: $formatted"
                )
            },
            onFailure = {
                ActionOutcome(
                    replyText = "Could not open Clock app to set alarm: ${it.message}",
                    executionMode = "DEVICE_ACTION"
                )
            }
        )
    }

    suspend fun setTimer(seconds: Int, label: String, isBengali: Boolean): ActionOutcome {
        val res = alarmReminderIntegration.setSystemTimer(seconds, label)
        repository.addTask(
            TaskScheduleEntity(
                title = label.ifBlank { "${seconds}s Timer" },
                type = "TIMER",
                triggerAtMillis = System.currentTimeMillis() + seconds * 1000L
            )
        )
        return res.fold(
            onSuccess = { msg ->
                ActionOutcome(
                    replyText = if (isBengali) "${seconds} সেকেন্ডের টাইমার সেট করতে Clock খোলা হয়েছে।" else msg,
                    executionMode = "DEVICE_ACTION",
                    actionSummary = "Timer: ${seconds}s"
                )
            },
            onFailure = {
                ActionOutcome(
                    replyText = "Could not set timer: ${it.message}",
                    executionMode = "DEVICE_ACTION"
                )
            }
        )
    }
}

class ReminderHandler(
    private val alarmReminderIntegration: AlarmReminderIntegration,
    private val repository: ZaraRepository
) {
    suspend fun createReminder(
        title: String,
        triggerAtMillis: Long,
        repeatDaily: Boolean,
        isBengali: Boolean
    ): ActionOutcome {
        repository.addTask(
            TaskScheduleEntity(
                title = title,
                type = if (repeatDaily) "ROUTINE" else "REMINDER",
                triggerAtMillis = triggerAtMillis,
                repeatDaily = repeatDaily
            )
        )
        val note = alarmReminderIntegration.scheduleLocalReminder(
            triggerAtMillis = triggerAtMillis,
            title = "ZARA Reminder",
            message = title,
            repeatDaily = repeatDaily
        )
        return ActionOutcome(
            replyText = if (isBengali) {
                "রিমাইন্ডার সংরক্ষণ করা হয়েছে: \"$title\"। (Android ব্যাটারি সেভিং থাকলে নোটিফিকেশন সময়ে সামান্য পরিবর্তন হতে পারে।)"
            } else {
                "Reminder saved: \"$title\". $note"
            },
            executionMode = "DEVICE_ACTION",
            actionSummary = "Reminder saved"
        )
    }
}

class DeviceSettingsHandler(
    private val deviceControlIntegration: DeviceControlIntegration,
    private val deviceInspector: DeviceInspector
) {
    fun openWifi(isBengali: Boolean): ActionOutcome {
        deviceControlIntegration.openSettingsScreen(Settings.ACTION_WIFI_SETTINGS)
        return ActionOutcome(
            replyText = if (isBengali) "Wi-Fi সেটিংস খোলা হয়েছে।" else "Opened Wi-Fi settings.",
            executionMode = "DEVICE_ACTION",
            actionSummary = "Wi-Fi Settings"
        )
    }

    fun openBluetooth(isBengali: Boolean): ActionOutcome {
        deviceControlIntegration.openSettingsScreen(Settings.ACTION_BLUETOOTH_SETTINGS)
        return ActionOutcome(
            replyText = if (isBengali) "Bluetooth সেটিংস খোলা হয়েছে।" else "Opened Bluetooth settings.",
            executionMode = "DEVICE_ACTION",
            actionSummary = "Bluetooth Settings"
        )
    }

    fun openDisplay(isBengali: Boolean): ActionOutcome {
        deviceControlIntegration.openSettingsScreen(Settings.ACTION_DISPLAY_SETTINGS)
        return ActionOutcome(
            replyText = if (isBengali) "Display সেটিংস খোলা হয়েছে।" else "Opened Display settings.",
            executionMode = "DEVICE_ACTION",
            actionSummary = "Display Settings"
        )
    }

    fun openNotificationSettings(isBengali: Boolean): ActionOutcome {
        deviceControlIntegration.openSettingsScreen(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        return ActionOutcome(
            replyText = if (isBengali) "Notification সেটিংস খোলা হয়েছে।" else "Opened Notification settings.",
            executionMode = "DEVICE_ACTION",
            actionSummary = "Notification Settings"
        )
    }

    fun openMainSettings(isBengali: Boolean): ActionOutcome {
        deviceControlIntegration.openSettingsScreen(Settings.ACTION_SETTINGS)
        return ActionOutcome(
            replyText = if (isBengali) "ডিভাইস সেটিংস খোলা হয়েছে।" else "Opened device Settings.",
            executionMode = "DEVICE_ACTION",
            actionSummary = "Device Settings"
        )
    }

    fun openCamera(isBengali: Boolean): ActionOutcome {
        val ok = deviceControlIntegration.openSystemCamera()
        return ActionOutcome(
            replyText = if (ok) {
                if (isBengali) "ক্যামেরা খোলা হয়েছে।" else "Opened Camera app."
            } else {
                if (isBengali) "ক্যামেরা অ্যাপ খোলা যায়নি।" else "Could not open Camera app."
            },
            executionMode = "DEVICE_ACTION",
            actionSummary = "Open Camera"
        )
    }

    fun setFlashlight(enabled: Boolean, isBengali: Boolean): ActionOutcome {
        return deviceControlIntegration.setFlashlight(enabled).fold(
            onSuccess = {
                ActionOutcome(
                    replyText = if (isBengali) {
                        if (enabled) "ফ্ল্যাশলাইট চালু করা হয়েছে।" else "ফ্ল্যাশলাইট বন্ধ করা হয়েছে।"
                    } else {
                        if (enabled) "Flashlight turned ON." else "Flashlight turned OFF."
                    },
                    executionMode = "DEVICE_ACTION",
                    actionSummary = if (enabled) "Flashlight ON" else "Flashlight OFF"
                )
            },
            onFailure = { err ->
                ActionOutcome(
                    replyText = "Flashlight control failed: ${err.message}",
                    executionMode = "DEVICE_ACTION"
                )
            }
        )
    }

    fun adjustVolume(direction: Int, isBengali: Boolean): ActionOutcome {
        val result = deviceControlIntegration.adjustVolume(AudioManager.STREAM_MUSIC, direction)
        return ActionOutcome(
            replyText = if (isBengali) "মিডিয়া ভলিউম পরিবর্তন করা হয়েছে: $result" else result,
            executionMode = "DEVICE_ACTION",
            actionSummary = "Volume adjusted"
        )
    }

    fun readBattery(isBengali: Boolean): ActionOutcome {
        val snap = deviceInspector.getHardwareSnapshot()
        val pct = snap.batteryPercent
        val chargingText = if (snap.isCharging) {
            if (isBengali) " (চার্জিং চলছে)" else " (Charging)"
        } else ""
        return ActionOutcome(
            replyText = if (isBengali) {
                "ফোনের বর্তমান ব্যাটারি: $pct%$chargingText"
            } else {
                "Battery level is $pct%$chargingText."
            },
            executionMode = "DEVICE_ACTION",
            actionSummary = "Battery: $pct%"
        )
    }

    fun readStorage(isBengali: Boolean): ActionOutcome {
        val snap = deviceInspector.getHardwareSnapshot()
        val free = deviceInspector.formatBytes(snap.freeStorageBytes)
        val total = deviceInspector.formatBytes(snap.totalStorageBytes)
        return ActionOutcome(
            replyText = if (isBengali) {
                "ফোনে খালি স্টোরেজ আছে $free (মোট $total) এবং মোট RAM ${String.format("%.1f", snap.totalRamGb)} GB।"
            } else {
                "Available storage: $free of $total. Total RAM: ${String.format("%.1f", snap.totalRamGb)} GB."
            },
            executionMode = "DEVICE_ACTION",
            actionSummary = "Storage: $free free"
        )
    }

    fun launchApp(appName: String, isBengali: Boolean): ActionOutcome {
        return deviceControlIntegration.launchInstalledApp(appName).fold(
            onSuccess = { label ->
                ActionOutcome(
                    replyText = if (isBengali) "$label অ্যাপ খোলা হয়েছে।" else "Launched $label.",
                    executionMode = "DEVICE_ACTION",
                    actionSummary = "Launched $label"
                )
            },
            onFailure = { err ->
                ActionOutcome(
                    replyText = if (isBengali) "'$appName' অ্যাপটি পাওয়া যায়নি।" else (err.message ?: "App not found."),
                    executionMode = "DEVICE_ACTION"
                )
            }
        )
    }
}

class MemoryHandler(
    private val repository: ZaraRepository
) {
    suspend fun saveNoteOrMemory(content: String, isBengali: Boolean): ActionOutcome {
        val cleaned = content.trim()
        if (cleaned.isEmpty()) {
            return ActionOutcome(
                replyText = if (isBengali) "কী মনে রাখতে হবে তা বলুন।" else "Tell me what you want me to remember.",
                executionMode = "OFFLINE_LOCAL"
            )
        }
        val title = cleaned.take(42)
        repository.saveMemory(category = "NOTE", title = title, content = cleaned)
        return ActionOutcome(
            replyText = if (isBengali) {
                "আপনার পার্সোনাল মেমোরিতে সংরক্ষণ করা হয়েছে: \"$cleaned\""
            } else {
                "Saved to your private local memory: \"$cleaned\""
            },
            executionMode = "OFFLINE_LOCAL",
            actionSummary = "Memory saved"
        )
    }

    fun mathEval(input: String, isBengali: Boolean): ActionOutcome? {
        val value = SafeMathEvaluator.tryEvaluate(input) ?: return null
        val formatted = if (value % 1.0 == 0.0) value.toLong().toString() else String.format("%.4f", value).trimEnd('0').trimEnd('.')
        return ActionOutcome(
            replyText = if (isBengali) "ফলাফল: $formatted" else "Result: $formatted",
            executionMode = "OFFLINE_LOCAL",
            actionSummary = "Calculated = $formatted"
        )
    }
}
