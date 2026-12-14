package com.example.features.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.EngineStatus
import com.example.database.ChatMessageEntity
import com.example.features.components.OrbMode
import com.example.features.components.StatusHeaderPills
import com.example.features.components.ZaraAnimatedOrb
import com.example.integrations.ClipboardContentType
import com.example.integrations.ClipboardInsight
import com.example.voice.VoiceUiState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AssistChip
import java.util.Calendar
import kotlin.math.sin

@Composable
fun HomeScreen(
    isOnline: Boolean,
    engineStatus: EngineStatus,
    voiceState: VoiceUiState,
    micLevel: Float,
    bengaliVoiceInfo: String,
    isProcessing: Boolean,
    conversationModeEnabled: Boolean,
    isMuted: Boolean,
    batteryPercent: Int,
    batterySaverThreshold: Int,
    briefingWeatherLabel: String,
    clipboardInsight: ClipboardInsight?,
    recentMessages: List<ChatMessageEntity>,
    onSendCommand: (String) -> Unit,
    onStartVoice: () -> Unit,
    onLaunchSystemVoice: () -> Unit,
    onStopVoice: () -> Unit,
    onStopSpeaking: () -> Unit,
    onRepeatSpeech: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleConversationMode: () -> Unit,
    onSpeakText: (String) -> Unit,
    onRefreshBriefing: () -> Unit,
    onOpenBatterySaver: () -> Unit,
    onClipboardAction: (action: String, text: String) -> Unit,
    onDismissClipboard: () -> Unit,
    onOpenVision: () -> Unit,
    onOpenDocuments: () -> Unit,
    onOpenChat: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by rememberSaveable { mutableStateOf("") }

    val orbMode = when {
        voiceState is VoiceUiState.Listening -> OrbMode.LISTENING
        voiceState is VoiceUiState.Speaking -> OrbMode.SPEAKING
        isProcessing -> OrbMode.PROCESSING
        else -> OrbMode.IDLE
    }

    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greeting = when (hour) {
        in 5..11 -> "শুভ সকাল"
        in 12..16 -> "শুভ অপরাহ্ণ"
        in 17..20 -> "শুভ সন্ধ্যা"
        else -> "শুভ রাত্রি"
    }

    val primaryGlow = MaterialTheme.colorScheme.primary
    val bgTop = MaterialTheme.colorScheme.background
    val bgBottom = MaterialTheme.colorScheme.surfaceContainerLow

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom))),
        contentAlignment = Alignment.TopCenter
    ) {
        // Subtle futuristic backdrop aura & coordinate mesh
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryGlow.copy(alpha = 0.11f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.38f),
                    radius = size.minDimension * 0.78f
                ),
                radius = size.minDimension * 0.78f,
                center = Offset(size.width * 0.5f, size.height * 0.38f)
            )
        }

        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Luxury Glass Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.zara_launcher_art_1796872314256),
                            contentDescription = "ZARA Emblem",
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "ZARA",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "বললেই কাজ • AI Assistant",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("home_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Settings & Offline Models",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            StatusHeaderPills(
                isOnline = isOnline,
                engineStatus = engineStatus
            )

            Spacer(Modifier.height(8.dp))

            // Compact Smart Briefing & Battery Alert Strip
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onRefreshBriefing() }
                    .testTag("home_briefing_strip")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Filled.WbSunny,
                            contentDescription = "Weather briefing",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = briefingWeatherLabel.ifBlank { if (isOnline) "Tap for today's briefing" else "Offline • Tap to check" },
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (batteryPercent in 1..batterySaverThreshold) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.clickable { onOpenBatterySaver() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.BatteryAlert, contentDescription = "Low battery", modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onErrorContainer)
                                Spacer(Modifier.width(3.dp))
                                Text("${batteryPercent}% Saver", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    } else if (batteryPercent > 0) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${batteryPercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Live Conversation Mode indicator + Mute toggle row
            Row(
                modifier = Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AssistChip(
                    onClick = onToggleConversationMode,
                    leadingIcon = {
                        Icon(
                            Icons.Filled.Forum,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = if (conversationModeEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    label = { Text(if (conversationModeEnabled) "Live Mode ON" else "Live Mode", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("home_live_mode_chip")
                )
                AssistChip(
                    onClick = onToggleMute,
                    leadingIcon = {
                        Icon(
                            if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = if (isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    },
                    label = { Text(if (isMuted) "Voice Muted" else "Voice ON", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("home_mute_chip")
                )
            }

            // Main Voice Stage (centered, clean, spacious — zero quick action clutter)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "$greeting, আমি জারা",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = bengaliVoiceInfo,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(10.dp))

                ZaraAnimatedOrb(
                    mode = orbMode,
                    micLevel = micLevel,
                    orbSize = 216.dp
                )

                if (orbMode == OrbMode.LISTENING || orbMode == OrbMode.SPEAKING) {
                    VoiceWaveformStrip(
                        active = true,
                        color = if (orbMode == OrbMode.LISTENING) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.tertiary
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                } else {
                    Spacer(Modifier.height(14.dp))
                }

                // Live Transcript / Assistant Feedback Glass Card
                val latestAssistant = recentMessages.lastOrNull { it.role == "ASSISTANT" }
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenChat() }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        when (voiceState) {
                            is VoiceUiState.Listening -> {
                                Text(
                                    text = voiceState.partialText.ifEmpty { "মাইক্রোফোন চালু — বাংলা বা ইংরেজিতে বলুন..." },
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.secondary,
                                    textAlign = TextAlign.Center,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            is VoiceUiState.Speaking -> {
                                Text(
                                    text = voiceState.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            is VoiceUiState.Error -> {
                                Text(
                                    text = voiceState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center
                                )
                                TextButton(onClick = onLaunchSystemVoice) {
                                    Text("System Voice ব্যবহার করুন")
                                }
                            }
                            VoiceUiState.Idle -> {
                                if (isProcessing) {
                                    Text(
                                        text = "উত্তর প্রস্তুত করছি...",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else if (latestAssistant != null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "ZARA • ${latestAssistant.executionMode}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        IconButton(
                                            onClick = { onSpeakText(latestAssistant.content) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.VolumeUp,
                                                contentDescription = "Speak reply",
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = latestAssistant.content,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                } else {
                                    Text(
                                        text = "মাইকে ট্যাপ করে বলুন — \"মাকে ফোন করো\", \"আজকের খবর বলো\", \"YouTube-এ বাংলা গান চালাও\"",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Smart Clipboard Context Bar (Foreground-only, privacy-safe)
            AnimatedVisibility(visible = clipboardInsight != null) {
                clipboardInsight?.let { clip ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .testTag("smart_clipboard_bar")
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = clip.preview,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = onDismissClipboard, modifier = Modifier.size(24.dp)) {
                                    Icon(Icons.Filled.Close, contentDescription = "Dismiss clipboard", modifier = Modifier.size(14.dp))
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                when (clip.type) {
                                    ClipboardContentType.URL -> {
                                        AssistChip(onClick = { onClipboardAction("OPEN_URL", clip.rawText) }, label = { Text("Open Link") })
                                        AssistChip(onClick = { onClipboardAction("SUMMARIZE", clip.rawText) }, label = { Text("Summarize") })
                                    }
                                    ClipboardContentType.PHONE_NUMBER -> {
                                        AssistChip(onClick = { onClipboardAction("CALL", clip.rawText) }, label = { Text("Call") })
                                        AssistChip(onClick = { onClipboardAction("SMS", clip.rawText) }, label = { Text("SMS") })
                                    }
                                    ClipboardContentType.TEXT -> {
                                        AssistChip(onClick = { onClipboardAction("SEARCH", clip.rawText) }, label = { Text("Search") })
                                        AssistChip(onClick = { onClipboardAction("TRANSLATE", clip.rawText) }, label = { Text("Translate") })
                                    }
                                }
                                AssistChip(onClick = { onClipboardAction("COPY", clip.rawText) }, label = { Text("Copy") })
                            }
                        }
                    }
                }
            }

            // Bottom Voice & Glass Command Dock
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    ) {
                        IconButton(
                            onClick = onRepeatSpeech,
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("repeat_voice_button")
                        ) {
                            Icon(Icons.Filled.Replay, contentDescription = "Repeat last voice reply")
                        }
                    }

                    val isListening = voiceState is VoiceUiState.Listening
                    Surface(
                        shape = CircleShape,
                        shadowElevation = 12.dp,
                        border = BorderStroke(
                            2.dp,
                            if (isListening) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                        )
                    ) {
                        FilledIconButton(
                            onClick = { if (isListening) onStopVoice() else onStartVoice() },
                            modifier = Modifier
                                .size(76.dp)
                                .testTag("push_to_talk_button"),
                            shape = CircleShape,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = if (isListening) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                contentColor = if (isListening) {
                                    MaterialTheme.colorScheme.onSecondary
                                } else {
                                    MaterialTheme.colorScheme.onPrimary
                                }
                            )
                        ) {
                            Icon(
                                imageVector = if (isListening) Icons.Filled.GraphicEq else Icons.Filled.Mic,
                                contentDescription = if (isListening) "Stop listening" else "Push to talk",
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = voiceState is VoiceUiState.Speaking) {
                        FilledIconButton(
                            onClick = onStopSpeaking,
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("stop_speaking_button"),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            )
                        ) {
                            Icon(Icons.Filled.Stop, contentDescription = "Stop speaking")
                        }
                    }
                    if (voiceState !is VoiceUiState.Speaking) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        ) {
                            IconButton(
                                onClick = onLaunchSystemVoice,
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("system_voice_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.RecordVoiceOver,
                                    contentDescription = "System Voice Input"
                                )
                            }
                        }
                    }
                }

                // Sleek Glass Text Command Input
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_command_input"),
                    placeholder = {
                        Text(
                            "যেকোনো কথা লিখুন বা বলুন...",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    shape = RoundedCornerShape(26.dp),
                    singleLine = true,
                    leadingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onOpenVision,
                                modifier = Modifier.size(40.dp).testTag("home_vision_button")
                            ) {
                                Icon(Icons.Filled.CameraAlt, contentDescription = "AI Vision scan", modifier = Modifier.size(20.dp))
                            }
                            IconButton(
                                onClick = onOpenDocuments,
                                modifier = Modifier.size(40.dp).testTag("home_doc_button")
                            ) {
                                Icon(Icons.Filled.AttachFile, contentDescription = "Read PDF or Document", modifier = Modifier.size(20.dp))
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (inputText.isNotBlank()) {
                                onSendCommand(inputText)
                                inputText = ""
                            }
                        }
                    ),
                    trailingIcon = {
                        FilledIconButton(
                            onClick = {
                                if (inputText.isNotBlank()) {
                                    onSendCommand(inputText)
                                    inputText = ""
                                }
                            },
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("home_send_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send command")
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    )
                )
            }
        }
    }
}

@Composable
private fun VoiceWaveformStrip(active: Boolean, color: Color) {
    val transition = rememberInfiniteTransition(label = "wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )
    Canvas(
        modifier = Modifier
            .fillMaxWidth(0.55f)
            .height(26.dp)
    ) {
        val bars = 18
        val spacing = size.width / bars
        for (i in 0 until bars) {
            val factor = if (active) (0.35f + 0.65f * kotlin.math.abs(sin(phase + i * 0.55f))) else 0.2f
            val h = size.height * factor
            val x = i * spacing + spacing / 2f
            drawLine(
                color = color,
                start = Offset(x, (size.height - h) / 2f),
                end = Offset(x, (size.height + h) / 2f),
                strokeWidth = 5f,
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
        }
    }
}
