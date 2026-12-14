package com.example.features.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ai.EngineStatus
import com.example.safety.AssistantUiPrompt
import com.example.ui.theme.ZaraOfflineAmber
import com.example.ui.theme.ZaraOnlineGreen
import com.example.ui.theme.ZaraOrbIdle
import com.example.ui.theme.ZaraOrbListening
import com.example.ui.theme.ZaraOrbProcessing
import com.example.ui.theme.ZaraOrbSpeaking
import kotlin.math.cos
import kotlin.math.sin

enum class OrbMode {
    IDLE,
    LISTENING,
    PROCESSING,
    SPEAKING
}

@Composable
fun ZaraAnimatedOrb(
    mode: OrbMode,
    micLevel: Float,
    modifier: Modifier = Modifier,
    orbSize: Dp = 220.dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "zara_orb")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (mode) {
                    OrbMode.LISTENING -> 580
                    OrbMode.PROCESSING -> 750
                    OrbMode.SPEAKING -> 500
                    OrbMode.IDLE -> 2400
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_pulse"
    )
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (mode == OrbMode.PROCESSING) 2200 else 8500,
                easing = LinearEasing
            )
        ),
        label = "orb_rotation"
    )
    val counterRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing)
        ),
        label = "orb_counter"
    )
    val animatedMic by animateFloatAsState(
        targetValue = if (mode == OrbMode.LISTENING) micLevel else 0f,
        animationSpec = spring(),
        label = "mic_level"
    )

    val coreColor = when (mode) {
        OrbMode.IDLE -> ZaraOrbIdle
        OrbMode.LISTENING -> ZaraOrbListening
        OrbMode.PROCESSING -> ZaraOrbProcessing
        OrbMode.SPEAKING -> ZaraOrbSpeaking
    }
    val secondaryColor = MaterialTheme.colorScheme.secondary

    Box(
        modifier = modifier.size(orbSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = (size.minDimension / 2f) * 0.44f * pulse * (1f + animatedMic * 0.24f)

            // Deep cosmic ambient glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = 0.42f),
                        secondaryColor.copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseRadius * 2.15f
                ),
                radius = baseRadius * 2.15f,
                center = center
            )

            // Subtle outer telemetry ring
            drawCircle(
                color = coreColor.copy(alpha = 0.16f),
                radius = baseRadius * 1.68f,
                center = center,
                style = Stroke(width = 1.5f)
            )

            // Dual counter-rotating holographic arcs
            drawArc(
                color = coreColor.copy(alpha = 0.85f),
                startAngle = rotation,
                sweepAngle = 125f,
                useCenter = false,
                topLeft = Offset(center.x - baseRadius * 1.28f, center.y - baseRadius * 1.28f),
                size = androidx.compose.ui.geometry.Size(baseRadius * 2.56f, baseRadius * 2.56f),
                style = Stroke(width = 5.5f, cap = StrokeCap.Round)
            )
            drawArc(
                color = secondaryColor.copy(alpha = 0.65f),
                startAngle = rotation + 180f,
                sweepAngle = 95f,
                useCenter = false,
                topLeft = Offset(center.x - baseRadius * 1.28f, center.y - baseRadius * 1.28f),
                size = androidx.compose.ui.geometry.Size(baseRadius * 2.56f, baseRadius * 2.56f),
                style = Stroke(width = 3.5f, cap = StrokeCap.Round)
            )
            drawArc(
                color = coreColor.copy(alpha = 0.42f),
                startAngle = counterRotation,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(center.x - baseRadius * 1.50f, center.y - baseRadius * 1.50f),
                size = androidx.compose.ui.geometry.Size(baseRadius * 3.00f, baseRadius * 3.00f),
                style = Stroke(width = 2.5f, cap = StrokeCap.Round)
            )

            // Glass halo border
            drawCircle(
                color = Color.White.copy(alpha = 0.25f),
                radius = baseRadius * 1.03f,
                center = center,
                style = Stroke(width = 2.5f)
            )

            // Luminous 3D-shaded inner neural sphere
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.96f),
                        coreColor,
                        secondaryColor.copy(alpha = 0.82f),
                        Color(0xFF061326)
                    ),
                    center = Offset(center.x - baseRadius * 0.28f, center.y - baseRadius * 0.28f),
                    radius = baseRadius * 1.22f
                ),
                radius = baseRadius,
                center = center
            )

            // Orbiting energy satellites
            val rad1 = Math.toRadians(rotation.toDouble())
            drawCircle(
                color = Color.White,
                radius = 7f,
                center = Offset(
                    center.x + (baseRadius * 1.28f * cos(rad1)).toFloat(),
                    center.y + (baseRadius * 1.28f * sin(rad1)).toFloat()
                )
            )
            val rad2 = Math.toRadians(counterRotation.toDouble())
            drawCircle(
                color = secondaryColor,
                radius = 5.5f,
                center = Offset(
                    center.x + (baseRadius * 1.50f * cos(rad2)).toFloat(),
                    center.y + (baseRadius * 1.50f * sin(rad2)).toFloat()
                )
            )
        }
    }
}

@Composable
fun StatusHeaderPills(
    isOnline: Boolean,
    engineStatus: EngineStatus,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = (if (isOnline) ZaraOnlineGreen else ZaraOfflineAmber).copy(alpha = 0.16f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isOnline) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                    contentDescription = if (isOnline) "Online" else "Offline",
                    tint = if (isOnline) ZaraOnlineGreen else ZaraOfflineAmber,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (isOnline) "Online" else "Offline",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isOnline) ZaraOnlineGreen else ZaraOfflineAmber
                )
            }
        }

        val (modelLabel, modelColor) = when (engineStatus) {
            is EngineStatus.Ready -> engineStatus.modelName to MaterialTheme.colorScheme.primary
            is EngineStatus.Generating -> "Streaming: ${engineStatus.modelName}" to ZaraOrbProcessing
            is EngineStatus.Loading -> "Loading ${engineStatus.modelName}..." to MaterialTheme.colorScheme.tertiary
            is EngineStatus.Error -> "Engine Warning" to MaterialTheme.colorScheme.error
            EngineStatus.Unloaded -> "Local Core" to MaterialTheme.colorScheme.onSurfaceVariant
        }

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Memory,
                    contentDescription = "AI Engine status",
                    tint = modelColor,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = modelLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = modelColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun AssistantPromptDialog(
    prompt: AssistantUiPrompt,
    onDismiss: () -> Unit,
    onConfirmCall: (String, String, Boolean) -> Unit,
    onConfirmSms: (String, String) -> Unit,
    onWhatsAppHandoff: (String) -> Unit,
    onRequestPermission: (String, String) -> Unit
) {
    when (prompt) {
        is AssistantUiPrompt.ConfirmCall -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                icon = { Icon(Icons.Filled.Call, contentDescription = "Confirm Call") },
                title = { Text("Confirm Call / কল নিশ্চিত করুন") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = prompt.targetName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = prompt.phoneNumber,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (prompt.useDirectCall) {
                                "Direct Call is enabled and will start immediately."
                            } else {
                                "Opens your phone's Dialer so you can choose SIM & tap Call."
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { onConfirmCall(prompt.targetName, prompt.phoneNumber, prompt.useDirectCall) },
                        modifier = Modifier.testTag("confirm_call_button")
                    ) {
                        Text(if (prompt.useDirectCall) "Call Now" else "Open Dialer")
                    }
                },
                dismissButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { onWhatsAppHandoff(prompt.phoneNumber) }) {
                            Text("WhatsApp")
                        }
                        TextButton(onClick = onDismiss) {
                            Text("Cancel")
                        }
                    }
                }
            )
        }
        is AssistantUiPrompt.DisambiguateContacts -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("Select Contact (${prompt.query})") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        prompt.matches.forEach { contact ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onConfirmCall(contact.displayName, contact.phoneNumber, false)
                                    },
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(contact.displayName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${contact.phoneNumber} • ${contact.typeLabel}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                }
            )
        }
        is AssistantUiPrompt.RequestRuntimePermission -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                icon = { Icon(Icons.Filled.Security, contentDescription = "Permission needed") },
                title = { Text("Permission Needed / অনুমতি প্রয়োজন") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(prompt.rationaleBn, style = MaterialTheme.typography.bodyMedium)
                        Text(prompt.rationaleEn, style = MaterialTheme.typography.bodySmall)
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { onRequestPermission(prompt.permission, prompt.pendingCommand) },
                        modifier = Modifier.testTag("grant_permission_button")
                    ) {
                        Text("Allow / অনুমতি দিন")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) { Text("Not Now") }
                }
            )
        }
        is AssistantUiPrompt.ConfirmSms -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                icon = { Icon(Icons.Filled.Call, contentDescription = "Confirm SMS") },
                title = { Text("Confirm SMS / মেসেজ নিশ্চিত করুন") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (prompt.recipient.isNotBlank()) {
                            Text("To: ${prompt.recipient}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Text(prompt.message.ifBlank { "(Empty message)" }, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Opens your default SMS app so you can review and tap Send.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { onConfirmSms(prompt.recipient, prompt.message) },
                        modifier = Modifier.testTag("confirm_sms_button")
                    ) {
                        Text("Open SMS App")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                }
            )
        }
    }
}

@Composable
fun BiometricLockScreen(
    onUnlockRequested: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(88.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "ZARA Locked",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            Text(
                text = "ZARA is Locked",
                style = MaterialTheme.typography.headlineMedium
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Authenticate with your fingerprint, face, or device PIN to access your personal assistant and local memory.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(28.dp))
            Button(
                onClick = onUnlockRequested,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("unlock_biometric_button")
            ) {
                Text("Unlock ZARA")
            }
        }
    }
}
