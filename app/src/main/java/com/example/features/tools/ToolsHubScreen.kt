package com.example.features.tools

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.EngineStatus
import com.example.ai.NewsHeadline
import com.example.core.DeviceHardwareSnapshot
import com.example.integrations.ContactMatch
import com.example.integrations.DeviceControlIntegration
import com.example.integrations.SearchEngineTarget

enum class ToolCategory(val label: String) {
    ALL("All Tools"),
    VOICE_TRANSLATE("Voice & Translate"),
    WEB_NEWS("Web & News"),
    PHONE_DEVICE("Phone & Device"),
    VISION_DOCS("Vision & Docs"),
    CLOCK_BRAIN("Clock & Brain")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolsHubScreen(
    isOnline: Boolean,
    isToolsBusy: Boolean,
    engineStatus: EngineStatus,
    hardware: DeviceHardwareSnapshot,
    bengaliVoiceInfo: String,
    isTorchOn: Boolean,
    mediaVolume: Float,
    installedApps: List<DeviceControlIntegration.InstalledAppInfo>,
    liveNews: List<NewsHeadline>,
    translationResult: String,
    inlineWebSummary: String,
    inlineContactResults: List<ContactMatch>,
    lastVisionResult: String,
    lastDocumentResult: String,
    onSpeakSampleBn: () -> Unit,
    onInstallTtsData: () -> Unit,
    onTranslate: (text: String, src: String, tgt: String) -> Unit,
    onSpeakText: (String) -> Unit,
    onFetchNews: (isBengali: Boolean) -> Unit,
    onWebSearch: (query: String, engine: SearchEngineTarget) -> Unit,
    onSummarizeUrl: (url: String) -> Unit,
    onCompareUrls: (url1: String, url2: String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onSearchYouTube: (String) -> Unit,
    onSearchContacts: (String) -> Unit,
    onCallTarget: (name: String, number: String) -> Unit,
    onWhatsAppTarget: (String) -> Unit,
    onOpenRecentCalls: () -> Unit,
    onToggleTorch: () -> Unit,
    onMediaVolumeChange: (Float) -> Unit,
    onOpenDeviceSetting: (String) -> Unit,
    onOpenCameraApp: () -> Unit,
    onRefreshApps: () -> Unit,
    onLaunchAppPackage: (String) -> Unit,
    onOpenVision: () -> Unit,
    onOpenDocuments: () -> Unit,
    onOpenStudio: () -> Unit,
    onSetAlarm: (hour: Int, minute: Int, label: String, repeatDaily: Boolean) -> Unit,
    onSetTimer: (seconds: Int) -> Unit,
    onCreateReminder: (title: String, hour: Int, minute: Int, repeatDaily: Boolean) -> Unit,
    onOpenCalendarEvent: (title: String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeCategory by rememberSaveable { mutableStateOf(ToolCategory.ALL) }

    // Input states
    var translateInput by rememberSaveable { mutableStateOf("") }
    var translatePairIdx by rememberSaveable { mutableStateOf(0) }
    val translatePairs = listOf(
        Triple("bn", "en", "বাংলা → English"),
        Triple("en", "bn", "English → বাংলা"),
        Triple("bn", "ar", "বাংলা → Arabic"),
        Triple("bn", "hi", "বাংলা → Hindi"),
        Triple("en", "ar", "English → Arabic"),
        Triple("bn", "ur", "বাংলা → Urdu")
    )

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var urlToRead by rememberSaveable { mutableStateOf("") }
    var compareUrl1 by rememberSaveable { mutableStateOf("") }
    var compareUrl2 by rememberSaveable { mutableStateOf("") }
    var youtubeQuery by rememberSaveable { mutableStateOf("") }
    var contactOrPhoneInput by rememberSaveable { mutableStateOf("") }
    var appFilter by rememberSaveable { mutableStateOf("") }
    var sliderVolume by remember(mediaVolume) { mutableFloatStateOf(mediaVolume) }

    var alarmHour by rememberSaveable { mutableStateOf("7") }
    var alarmMin by rememberSaveable { mutableStateOf("0") }
    var alarmLabel by rememberSaveable { mutableStateOf("ZARA Wake Up") }
    var alarmRepeat by rememberSaveable { mutableStateOf(false) }
    var reminderTitle by rememberSaveable { mutableStateOf("") }

    val bgTop = MaterialTheme.colorScheme.background
    val bgBottom = MaterialTheme.colorScheme.surfaceContainerLow

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom))),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 820.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Premium Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ZARA Command Center",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isOnline) "All Online & Offline Tools Active" else "Offline Core Tools Active",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isOnline) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                    )
                }
                OutlinedButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("tools_open_settings")
                ) {
                    Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Settings")
                }
            }

            if (isToolsBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            // Category Filter Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToolCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = activeCategory == cat,
                        onClick = { activeCategory = cat },
                        label = { Text(cat.label) },
                        modifier = Modifier.testTag("tools_cat_${cat.name.lowercase()}")
                    )
                }
            }

            // 1. VOICE & TRANSLATOR LAB
            if (activeCategory == ToolCategory.ALL || activeCategory == ToolCategory.VOICE_TRANSLATE) {
                ToolModuleCard(
                    title = "Bengali Female Voice & Translator",
                    subtitle = "বাঙালি নারী কণ্ঠ পরীক্ষা ও ফ্রি বহুভাষিক অনুবাদ",
                    icon = Icons.Filled.Translate
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = bengaliVoiceInfo,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onSpeakSampleBn,
                                    modifier = Modifier.testTag("tools_test_bn_voice")
                                ) {
                                    Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("কণ্ঠ শুনুন (Test Voice)")
                                }
                                OutlinedButton(
                                    onClick = onInstallTtsData,
                                    modifier = Modifier.testTag("tools_install_tts")
                                ) {
                                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Install BN Voice Pack")
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        translatePairs.forEachIndexed { idx, (_, _, label) ->
                            FilterChip(
                                selected = translatePairIdx == idx,
                                onClick = { translatePairIdx = idx },
                                label = { Text(label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = translateInput,
                        onValueChange = { translateInput = it },
                        modifier = Modifier.fillMaxWidth().testTag("tools_translate_input"),
                        label = { Text("অনুবাদ করার টেক্সট লিখুন / Text to translate") },
                        minLines = 2
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            val pair = translatePairs[translatePairIdx]
                            onTranslate(translateInput, pair.first, pair.second)
                        },
                        enabled = translateInput.isNotBlank() && !isToolsBusy,
                        modifier = Modifier.fillMaxWidth().testTag("tools_translate_button")
                    ) {
                        Text("Translate Now • অনুবাদ করুন")
                    }
                    if (translationResult.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = translationResult,
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { onSpeakText(translationResult) }) {
                                    Icon(Icons.Filled.VolumeUp, contentDescription = "Speak translation")
                                }
                            }
                        }
                    }
                }
            }

            // 2. LIVE NEWS, WEB SEARCH & WEBSITE COMPARATOR
            if (activeCategory == ToolCategory.ALL || activeCategory == ToolCategory.WEB_NEWS) {
                ToolModuleCard(
                    title = "Live News, Web Search & Page Comparator",
                    subtitle = "আজকের লাইভ সংবাদ, Google/Bing সার্চ এবং ২টি ওয়েবসাইট তুলনা",
                    icon = Icons.Filled.Newspaper
                ) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onFetchNews(true) },
                            enabled = !isToolsBusy,
                            modifier = Modifier.testTag("tools_news_bn_button")
                        ) {
                            Icon(Icons.Filled.Newspaper, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("আজকের বাংলা খবর")
                        }
                        OutlinedButton(
                            onClick = { onFetchNews(false) },
                            enabled = !isToolsBusy,
                            modifier = Modifier.testTag("tools_news_en_button")
                        ) {
                            Text("World / BD News (EN)")
                        }
                    }

                    if (liveNews.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        liveNews.take(5).forEach { news ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .clickable { if (news.link.isNotBlank()) onOpenUrl(news.link) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(news.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                        Text(news.source, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Icon(Icons.Filled.OpenInNew, contentDescription = "Open article", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Search Google / Bing • যেকোনো বিষয় খুঁজুন") },
                        singleLine = true
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onWebSearch(searchQuery, SearchEngineTarget.GOOGLE) },
                            enabled = searchQuery.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Google")
                        }
                        OutlinedButton(
                            onClick = { onWebSearch(searchQuery, SearchEngineTarget.BING) },
                            enabled = searchQuery.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Bing")
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = urlToRead,
                        onValueChange = { urlToRead = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Webpage URL to Read & Summarize (https://...)") },
                        singleLine = true
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { onSummarizeUrl(urlToRead) },
                        enabled = urlToRead.isNotBlank() && !isToolsBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Extract & Summarize Webpage")
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = compareUrl1,
                            onValueChange = { compareUrl1 = it },
                            modifier = Modifier.weight(1f),
                            label = { Text("Site 1 URL") },
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = compareUrl2,
                            onValueChange = { compareUrl2 = it },
                            modifier = Modifier.weight(1f),
                            label = { Text("Site 2 URL") },
                            singleLine = true
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { onCompareUrls(compareUrl1, compareUrl2) },
                        enabled = compareUrl1.isNotBlank() && compareUrl2.isNotBlank() && !isToolsBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Compare Two Websites")
                    }

                    if (inlineWebSummary.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Web Result", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    IconButton(onClick = { onSpeakText(inlineWebSummary) }, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.Filled.VolumeUp, contentDescription = "Read aloud", modifier = Modifier.size(16.dp))
                                    }
                                }
                                Text(inlineWebSummary, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = youtubeQuery,
                        onValueChange = { youtubeQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("YouTube Song, Waz, Tutorial or Video URL") },
                        singleLine = true
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = { onSearchYouTube(youtubeQuery) },
                        modifier = Modifier.fillMaxWidth().testTag("tools_youtube_button")
                    ) {
                        Icon(Icons.Filled.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Play / Search on YouTube")
                    }
                }
            }

            // 3. SMART CALLING, DEVICE CONTROL & INSTALLED APPS
            if (activeCategory == ToolCategory.ALL || activeCategory == ToolCategory.PHONE_DEVICE) {
                ToolModuleCard(
                    title = "Smart Calling & Contacts",
                    subtitle = "কনট্যাক্ট সার্চ, ডায়ালার, WhatsApp ও রিসেন্ট কলস",
                    icon = Icons.Filled.Call
                ) {
                    OutlinedTextField(
                        value = contactOrPhoneInput,
                        onValueChange = { contactOrPhoneInput = it },
                        modifier = Modifier.fillMaxWidth().testTag("tools_contact_input"),
                        label = { Text("নাম (মা, বাবা, Rakib) বা ফোন নম্বর লিখুন") },
                        singleLine = true
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onSearchContacts(contactOrPhoneInput) },
                            enabled = contactOrPhoneInput.isNotBlank()
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Search")
                        }
                        OutlinedButton(
                            onClick = { onCallTarget(contactOrPhoneInput, contactOrPhoneInput) },
                            enabled = contactOrPhoneInput.any { it.isDigit() }
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Dial Number")
                        }
                        OutlinedButton(onClick = onOpenRecentCalls) {
                            Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Recent Calls")
                        }
                    }

                    if (inlineContactResults.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        inlineContactResults.forEach { contact ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(contact.displayName, style = MaterialTheme.typography.titleSmall)
                                        Text("${contact.phoneNumber} • ${contact.typeLabel}", style = MaterialTheme.typography.labelSmall)
                                    }
                                    OutlinedButton(onClick = { onWhatsAppTarget(contact.phoneNumber) }) {
                                        Text("WA")
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Button(onClick = { onCallTarget(contact.displayName, contact.phoneNumber) }) {
                                        Text("Call")
                                    }
                                }
                            }
                        }
                    }
                }

                ToolModuleCard(
                    title = "Device Control, Telemetry & Apps",
                    subtitle = "ফ্ল্যাশলাইট, ভলিউম, ব্যাটারি/RAM, সেটিংস ও অ্যাপ লঞ্চার",
                    icon = Icons.Filled.Apps
                ) {
                    // Live Telemetry Chips
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AssistChip(
                            onClick = {},
                            leadingIcon = { Icon(Icons.Filled.BatteryChargingFull, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Battery ${hardware.batteryPercent}%${if (hardware.isCharging) " ⚡" else ""}") }
                        )
                        AssistChip(
                            onClick = {},
                            leadingIcon = { Icon(Icons.Filled.Memory, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("RAM ${String.format("%.1f", hardware.availableRamGb)}/${String.format("%.1f", hardware.totalRamGb)} GB") }
                        )
                        AssistChip(
                            onClick = {},
                            leadingIcon = { Icon(Icons.Filled.Storage, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Free ${String.format("%.1f", hardware.freeStorageGb)} GB") }
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.FlashlightOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Text("Flashlight • ফ্ল্যাশলাইট", style = MaterialTheme.typography.titleSmall)
                        }
                        Switch(
                            checked = isTorchOn,
                            onCheckedChange = { onToggleTorch() },
                            modifier = Modifier.testTag("tools_torch_switch")
                        )
                    }

                    Spacer(Modifier.height(6.dp))
                    Text("Media Volume: ${(sliderVolume * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = sliderVolume,
                        onValueChange = { sliderVolume = it },
                        onValueChangeFinished = { onMediaVolumeChange(sliderVolume) }
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(
                            onClick = { onOpenDeviceSetting(android.provider.Settings.ACTION_WIFI_SETTINGS) },
                            leadingIcon = { Icon(Icons.Filled.Wifi, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Wi-Fi") }
                        )
                        AssistChip(
                            onClick = { onOpenDeviceSetting(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS) },
                            leadingIcon = { Icon(Icons.Filled.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Bluetooth") }
                        )
                        AssistChip(
                            onClick = { onOpenDeviceSetting(android.provider.Settings.ACTION_DISPLAY_SETTINGS) },
                            leadingIcon = { Icon(Icons.Filled.DisplaySettings, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Display") }
                        )
                        AssistChip(
                            onClick = { onOpenDeviceSetting(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS) },
                            leadingIcon = { Icon(Icons.Filled.Notifications, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Notifications") }
                        )
                        AssistChip(
                            onClick = onOpenCameraApp,
                            leadingIcon = { Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Camera") }
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = appFilter,
                            onValueChange = { appFilter = it },
                            modifier = Modifier.weight(1f),
                            label = { Text("Search installed apps (${installedApps.size})") },
                            singleLine = true
                        )
                        IconButton(onClick = onRefreshApps, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh installed apps")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    val visibleApps = remember(installedApps, appFilter) {
                        if (appFilter.isBlank()) installedApps.take(12)
                        else installedApps.filter { it.label.contains(appFilter, ignoreCase = true) }.take(16)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        visibleApps.forEach { app ->
                            AssistChip(
                                onClick = { onLaunchAppPackage(app.packageName) },
                                label = { Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                }
            }

            // 4. AI VISION, DOCUMENT READER & IMAGE STUDIO
            if (activeCategory == ToolCategory.ALL || activeCategory == ToolCategory.VISION_DOCS) {
                ToolModuleCard(
                    title = "AI Vision, Documents & Creative Studio",
                    subtitle = "অফলাইন ML Kit OCR/QR স্ক্যান, PDF/DOCX পাঠক এবং ছবি এডিটর",
                    icon = Icons.Filled.CameraAlt
                ) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onOpenVision, modifier = Modifier.testTag("tools_vision_button")) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("AI Vision Scan (OCR / QR)")
                        }
                        Button(onClick = onOpenDocuments, modifier = Modifier.testTag("tools_docs_button")) {
                            Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Read PDF / DOCX / CSV")
                        }
                        OutlinedButton(onClick = onOpenStudio, modifier = Modifier.testTag("tools_studio_button")) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open Image Studio")
                        }
                    }

                    if (lastVisionResult.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Latest Vision Scan", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    IconButton(onClick = { onSpeakText(lastVisionResult) }, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.Filled.VolumeUp, contentDescription = "Speak vision result", modifier = Modifier.size(16.dp))
                                    }
                                }
                                Text(lastVisionResult.take(600), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    if (lastDocumentResult.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Latest Document Extract", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                    IconButton(onClick = { onSpeakText(lastDocumentResult) }, modifier = Modifier.size(28.dp)) {
                                        Icon(Icons.Filled.VolumeUp, contentDescription = "Speak document", modifier = Modifier.size(16.dp))
                                    }
                                }
                                Text(lastDocumentResult.take(600), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            // 5. ALARMS, TIMERS, CALENDAR & OFFLINE BRAIN
            if (activeCategory == ToolCategory.ALL || activeCategory == ToolCategory.CLOCK_BRAIN) {
                ToolModuleCard(
                    title = "Alarms, Timers, Calendar & Offline Brain",
                    subtitle = "অ্যালার্ম, টাইমার, দৈনিক রিমাইন্ডার এবং অফলাইন GGUF AI মডেল",
                    icon = Icons.Filled.Alarm
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = alarmHour,
                            onValueChange = { if (it.length <= 2) alarmHour = it.filter(Char::isDigit) },
                            modifier = Modifier.weight(1f),
                            label = { Text("Hour (0-23)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = alarmMin,
                            onValueChange = { if (it.length <= 2) alarmMin = it.filter(Char::isDigit) },
                            modifier = Modifier.weight(1f),
                            label = { Text("Min (0-59)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = alarmLabel,
                        onValueChange = { alarmLabel = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Alarm / Reminder Label") },
                        singleLine = true
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Repeat Daily", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = alarmRepeat, onCheckedChange = { alarmRepeat = it })
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            val h = alarmHour.toIntOrNull()?.coerceIn(0, 23) ?: 7
                            val m = alarmMin.toIntOrNull()?.coerceIn(0, 59) ?: 0
                            onSetAlarm(h, m, alarmLabel, alarmRepeat)
                        }) {
                            Icon(Icons.Filled.Alarm, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Set Alarm")
                        }
                        OutlinedButton(onClick = { onSetTimer(60) }) {
                            Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("1m Timer")
                        }
                        OutlinedButton(onClick = { onSetTimer(300) }) { Text("5m Timer") }
                        OutlinedButton(onClick = { onSetTimer(600) }) { Text("10m Timer") }
                    }

                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = reminderTitle,
                        onValueChange = { reminderTitle = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Reminder or Calendar Event Title") },
                        singleLine = true
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val h = alarmHour.toIntOrNull()?.coerceIn(0, 23) ?: 7
                                val m = alarmMin.toIntOrNull()?.coerceIn(0, 59) ?: 0
                                onCreateReminder(reminderTitle.ifBlank { alarmLabel }, h, m, alarmRepeat)
                                reminderTitle = ""
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Save Reminder")
                        }
                        OutlinedButton(
                            onClick = {
                                onOpenCalendarEvent(reminderTitle.ifBlank { "ZARA Event" })
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Event, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Calendar")
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val brainText = when (engineStatus) {
                                is EngineStatus.Ready -> "Offline AI Ready: ${engineStatus.modelName} (ctx ${engineStatus.contextLength})"
                                is EngineStatus.Loading -> "Loading Offline Model: ${engineStatus.modelName}..."
                                is EngineStatus.Generating -> "Generating Offline Response: ${engineStatus.modelName}..."
                                is EngineStatus.Error -> "Offline AI Warning: ${engineStatus.message}"
                                EngineStatus.Unloaded -> "No Offline GGUF Model Loaded — Tap below to download Qwen/Gemma or import .gguf"
                            }
                            Text(brainText, style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Filled.Memory, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Manage Offline GGUF Models & Permissions")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolModuleCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}
