package com.example.features.settings

import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.CompatibilityReport
import com.example.ai.CuratedGgufCatalog
import com.example.ai.EngineStatus
import com.example.ai.GgufModelSpec
import com.example.ai.ModelDownloadState
import com.example.core.AppLanguage
import com.example.core.DeviceHardwareSnapshot
import com.example.core.ZaraUserSettings
import com.example.database.InstalledModelEntity
import com.example.permissions.ZaraPermissionStatus
import com.example.ui.theme.ThemeMode
import com.example.voice.VoiceOption

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: ZaraUserSettings,
    hardware: DeviceHardwareSnapshot,
    engineStatus: EngineStatus,
    downloadState: ModelDownloadState,
    installedModels: List<InstalledModelEntity>,
    availableVoices: List<VoiceOption>,
    bengaliVoiceInfo: String,
    permissions: List<ZaraPermissionStatus>,
    checkCompatibility: (GgufModelSpec) -> CompatibilityReport,
    onDownloadModel: (GgufModelSpec) -> Unit,
    onCancelDownload: () -> Unit,
    onImportLocalGguf: () -> Unit,
    onActivateModel: (InstalledModelEntity) -> Unit,
    onUnloadModel: () -> Unit,
    onDeleteModel: (InstalledModelEntity) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onTtsSpeedChange: (Float) -> Unit,
    onTtsVoiceChange: (String) -> Unit,
    onInstallTtsData: () -> Unit,
    onAutoSpeakChange: (Boolean) -> Unit,
    onConversationModeChange: (Boolean) -> Unit,
    onWakeWordChange: (Boolean) -> Unit,
    onDirectCallChange: (Boolean) -> Unit,
    onBiometricLockChange: (Boolean) -> Unit,
    onContextLengthChange: (Int) -> Unit,
    onCustomInstructionsSave: (String) -> Unit,
    onOnlineAllowedChange: (Boolean) -> Unit,
    onRequestPermission: (String) -> Unit,
    onOpenAppSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scroll = rememberScrollState()
    var customInstr by remember(settings.customInstructions) { mutableStateOf(settings.customInstructions) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "ZARA Settings & AI Brain",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            // 1. Hardware & Offline GGUF Engine Status
            SectionCard(title = "Offline AI Engine (llama.cpp GGUF)") {
                Text(
                    text = "Device RAM: ${String.format("%.1f", hardware.totalRamGb)} GB (${String.format("%.2f", hardware.availableRamGb)} GB free) • Free Storage: ${String.format("%.2f", hardware.freeStorageGb)} GB",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(8.dp))

                when (engineStatus) {
                    is EngineStatus.Ready -> {
                        Text("Active Model: ${engineStatus.modelName} (ctx ${engineStatus.contextLength})", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(onClick = onUnloadModel) { Text("Unload Model") }
                    }
                    is EngineStatus.Loading -> {
                        Text("Loading ${engineStatus.modelName}...", style = MaterialTheme.typography.bodyMedium)
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                    }
                    is EngineStatus.Error -> {
                        Text(engineStatus.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    else -> {
                        Text("No GGUF model loaded. Download or import one below to enable offline LLM chat.", style = MaterialTheme.typography.bodySmall)
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text("Context Window: ${settings.contextLength} tokens", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = settings.contextLength.toFloat(),
                    onValueChange = { onContextLengthChange(it.toInt()) },
                    valueRange = 512f..4096f,
                    steps = 6
                )

                OutlinedButton(
                    onClick = onImportLocalGguf,
                    modifier = Modifier.fillMaxWidth().testTag("import_gguf_button")
                ) {
                    Icon(Icons.Filled.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Import Local .gguf Model (SAF)")
                }

                if (downloadState is ModelDownloadState.Downloading) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Downloading ${downloadState.modelName} (${(downloadState.progress * 100).toInt()}%)",
                            style = MaterialTheme.typography.labelMedium
                        )
                        IconButton(onClick = onCancelDownload) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel download")
                        }
                    }
                    LinearProgressIndicator(
                        progress = { downloadState.progress },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Installed models list
                if (installedModels.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text("Installed Models", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    installedModels.forEach { model ->
                        val isActive = (engineStatus as? EngineStatus.Ready)?.modelId == model.id
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(model.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${model.sizeBytes / (1024 * 1024)} MB • ${model.license}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!isActive) {
                                    Button(onClick = { onActivateModel(model) }) { Text("Load") }
                                } else {
                                    Text("Active", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                                }
                                IconButton(onClick = { onDeleteModel(model) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete model")
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text("Compatible GGUF Catalog (Free Open-Weights)", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                CuratedGgufCatalog.models.forEach { spec ->
                    val installed = installedModels.any { it.id == spec.id }
                    val compat = remember(hardware, spec.id) { checkCompatibility(spec) }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${spec.name} (${spec.quantization})", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${spec.sizeBytes / (1024 * 1024)} MB • Min RAM ${spec.minRamGb} GB • ${spec.license}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (!installed) {
                                    Button(
                                        onClick = { onDownloadModel(spec) },
                                        enabled = downloadState !is ModelDownloadState.Downloading
                                    ) {
                                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Get")
                                    }
                                } else {
                                    Text("Installed", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(spec.descriptionBn, style = MaterialTheme.typography.bodySmall)
                            if (!compat.isCompatible) {
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (!compat.hasEnoughRam) "Low RAM warning for this model" else "Insufficient free storage",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Voice & Language
            SectionCard(title = "Voice & Language • ভাষা ও ভয়েস") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = settings.appLanguage == lang,
                            onClick = { onLanguageChange(lang) },
                            label = { Text(lang.labelEn) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("TTS Speech Speed: ${String.format("%.2fx", settings.ttsSpeed)}", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = settings.ttsSpeed,
                    onValueChange = onTtsSpeedChange,
                    valueRange = 0.6f..1.8f
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = bengaliVoiceInfo,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        OutlinedButton(
                            onClick = onInstallTtsData,
                            modifier = Modifier.fillMaxWidth().testTag("settings_install_tts_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Install Bengali Female TTS Voice Data")
                        }
                    }
                }
                if (availableVoices.isNotEmpty()) {
                    Text("Installed Voices (BN / EN)", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        availableVoices.take(8).forEach { v ->
                            FilterChip(
                                selected = settings.ttsVoiceName == v.name,
                                onClick = { onTtsVoiceChange(v.name) },
                                label = { Text("${v.localeLabel}${if (v.isOfflineCapable) " (Offline)" else ""}") }
                            )
                        }
                    }
                }
                SettingToggleRow("Auto-Speak Replies", "Read ZARA's replies aloud via TTS", settings.autoSpeakReplies, onAutoSpeakChange)
                SettingToggleRow("Conversation Mode", "Automatically listen again after ZARA finishes speaking", settings.conversationMode, onConversationModeChange)
                SettingToggleRow(
                    "Opt-in Wake Word Mode",
                    "Battery-conscious wake phrase detection only while active in foreground (never hidden)",
                    settings.wakeWordEnabled,
                    onWakeWordChange
                )
            }

            // 3. Appearance & Custom Instructions
            SectionCard(title = "Appearance & Custom Instructions") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onThemeChange(mode) },
                            label = { Text(mode.name) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = customInstr,
                    onValueChange = { customInstr = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Custom Assistant Instructions") },
                    placeholder = { Text("e.g., Always reply concisely in Bengali") },
                    minLines = 2
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = { onCustomInstructionsSave(customInstr) }) {
                    Text("Save Instructions")
                }
            }

            // 4. Calling, Online & Security
            SectionCard(title = "Privacy, Calling & Security") {
                SettingToggleRow(
                    "Allow Free Online Lookup",
                    "Enables Wikipedia/DuckDuckGo, web search, and YouTube handoff when online",
                    settings.onlineAssistanceAllowed,
                    onOnlineAllowedChange
                )
                SettingToggleRow(
                    "Direct Calling (ACTION_CALL)",
                    "Off = opens safe Dialer; On = places call directly (requires CALL_PHONE)",
                    settings.directCallEnabled,
                    onDirectCallChange
                )
                SettingToggleRow(
                    "Biometric App Lock",
                    "Require fingerprint, face, or device PIN on launch",
                    settings.biometricLockEnabled,
                    onBiometricLockChange
                )
            }

            // 5. Permission Dashboard
            SectionCard(title = "Permission Dashboard • অনুমতি তালিকা") {
                permissions.forEach { perm ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (perm.isGranted) Icons.Filled.CheckCircle else Icons.Filled.Security,
                            contentDescription = null,
                            tint = if (perm.isGranted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(perm.titleEn, style = MaterialTheme.typography.titleSmall)
                            Text(perm.purposeBn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (perm.isGranted) {
                            Text("Granted", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        } else {
                            OutlinedButton(onClick = { onRequestPermission(perm.permission) }) {
                                Text("Allow")
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = onOpenAppSettings, modifier = Modifier.fillMaxWidth()) {
                    Text("Open Android System App Permissions")
                }
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
