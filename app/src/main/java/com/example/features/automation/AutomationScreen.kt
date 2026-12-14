package com.example.features.automation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.WbSunny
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.NewsHeadline
import com.example.database.AutomationWorkflowEntity
import com.example.database.BriefingCacheEntity
import com.example.database.ExecutionLogEntity
import com.example.integrations.MediaAction
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutomationScreen(
    isOnline: Boolean,
    isBusy: Boolean,
    batteryPercent: Int,
    briefingCache: BriefingCacheEntity?,
    liveNews: List<NewsHeadline>,
    workflows: List<AutomationWorkflowEntity>,
    executionLogs: List<ExecutionLogEntity>,
    notificationAccessGranted: Boolean,
    notificationSummary: String,
    upcomingReminderCount: Int,
    onCreateWorkflowFromNl: (name: String, command: String, triggerType: String, triggerParam: String) -> Unit,
    onToggleWorkflow: (AutomationWorkflowEntity, Boolean) -> Unit,
    onRunWorkflowNow: (AutomationWorkflowEntity) -> Unit,
    onDeleteWorkflow: (Long) -> Unit,
    onRefreshBriefing: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onSummarizeNotifications: () -> Unit,
    onMediaAction: (MediaAction) -> Unit,
    onOpenBatterySaver: () -> Unit,
    onClearLogs: () -> Unit,
    onCheckLocationReminders: () -> Unit,
    modifier: Modifier = Modifier
) {
    var wfName by rememberSaveable { mutableStateOf("") }
    var wfCommand by rememberSaveable { mutableStateOf("") }
    var selectedTrigger by rememberSaveable { mutableStateOf("TIME") }
    var triggerParam by rememberSaveable { mutableStateOf("07:00") }

    val triggerOptions = listOf(
        "TIME" to "Time",
        "BATTERY_LOW" to "Battery %",
        "CONNECTIVITY" to "Wi-Fi/Net",
        "LOCATION" to "Location",
        "VOICE_PHRASE" to "Voice"
    )

    val dateFormat = rememberDateFormatter()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surfaceContainerLow
                    )
                )
            ),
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Automation & Briefing",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "স্বয়ংক্রিয় রুটিন, সকালের ব্রিফিং ও লগ",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onRefreshBriefing,
                    modifier = Modifier.testTag("automation_refresh_briefing")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh Briefing")
                }
            }

            if (isBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            // 1. Morning Briefing Card (Weather + News + Battery + Reminders)
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.WbSunny, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Daily Briefing • সকালের ব্রিফিং", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (isOnline) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = if (isOnline) "Online" else "Offline Cache",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    val weatherText = briefingCache?.weatherSummary?.takeIf { it.isNotBlank() }
                        ?: if (isOnline) "Tap Refresh to load free Open-Meteo local weather." else "No cached weather available while offline."
                    Text(weatherText, style = MaterialTheme.typography.bodyMedium)

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(
                            onClick = onOpenBatterySaver,
                            leadingIcon = { Icon(Icons.Filled.BatterySaver, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Battery $batteryPercent%") }
                        )
                        AssistChip(
                            onClick = {},
                            label = { Text("Reminders: $upcomingReminderCount") }
                        )
                        if (briefingCache != null && briefingCache.updatedAtMillis > 0L) {
                            AssistChip(
                                onClick = {},
                                label = { Text("Updated ${dateFormat.format(Date(briefingCache.updatedAtMillis))}") }
                            )
                        }
                    }

                    if (liveNews.isNotEmpty()) {
                        liveNews.take(3).forEach { news ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { if (news.link.isNotBlank()) onOpenUrl(news.link) }
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(news.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(news.source, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }

            // 2. Advanced Natural-Language Automation Builder
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AutoMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Create Automation Workflow", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    OutlinedTextField(
                        value = wfName,
                        onValueChange = { wfName = it },
                        modifier = Modifier.fillMaxWidth().testTag("automation_name_input"),
                        label = { Text("রুটিনের নাম / Workflow Name (e.g., Morning Routine)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = wfCommand,
                        onValueChange = { wfCommand = it },
                        modifier = Modifier.fillMaxWidth().testTag("automation_command_input"),
                        label = { Text("কমান্ড চেইন (\"এবং\" / \"then\" দিয়ে একাধিক কাজ)") },
                        placeholder = { Text("আজকের খবর বলো এবং ব্যাটারি কত বলো") },
                        minLines = 2
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        triggerOptions.forEach { (code, label) ->
                            FilterChip(
                                selected = selectedTrigger == code,
                                onClick = {
                                    selectedTrigger = code
                                    triggerParam = when (code) {
                                        "TIME" -> "07:00"
                                        "BATTERY_LOW" -> "20"
                                        "CONNECTIVITY" -> "ONLINE"
                                        "LOCATION" -> "23.8103,90.4125,500"
                                        else -> wfName.ifBlank { "morning mode" }
                                    }
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = triggerParam,
                        onValueChange = { triggerParam = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            Text(
                                when (selectedTrigger) {
                                    "TIME" -> "সময় (HH:mm, যেমন 07:00)"
                                    "BATTERY_LOW" -> "ব্যাটারি % (যেমন 20)"
                                    "CONNECTIVITY" -> "ONLINE অথবা OFFLINE"
                                    "LOCATION" -> "Lat,Lon,RadiusMeters"
                                    else -> "কাস্টম ভয়েস ফ্রেজ"
                                }
                            )
                        },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (wfCommand.isNotBlank()) {
                                    onCreateWorkflowFromNl(
                                        wfName.ifBlank { wfCommand.take(28) },
                                        wfCommand,
                                        selectedTrigger,
                                        triggerParam
                                    )
                                    wfName = ""
                                    wfCommand = ""
                                }
                            },
                            enabled = wfCommand.isNotBlank(),
                            modifier = Modifier.weight(1f).testTag("automation_save_button")
                        ) {
                            Icon(Icons.Filled.AddTask, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Routine")
                        }
                        OutlinedButton(onClick = onCheckLocationReminders) {
                            Text("Check Location")
                        }
                    }
                }
            }

            // 3. Saved Workflows List
            if (workflows.isNotEmpty()) {
                Text("Saved Automations (${workflows.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                workflows.forEach { wf ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(wf.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${wf.triggerType}: ${wf.triggerParam}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Switch(
                                    checked = wf.isEnabled,
                                    onCheckedChange = { onToggleWorkflow(wf, it) }
                                )
                            }
                            Text(wf.naturalLanguageCommand, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (wf.lastStatus.isNotBlank()) {
                                Text(
                                    text = "Last: ${wf.lastStatus}${if (wf.lastError.isNotBlank()) " — ${wf.lastError}" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (wf.lastStatus == "FAILED") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onRunWorkflowNow(wf) }) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Run Now")
                                }
                                IconButton(onClick = { onDeleteWorkflow(wf.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete workflow")
                                }
                            }
                        }
                    }
                }
            }

            // 4. Smart Notification Assistant & Media Controls
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Notifications & Media Control", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!notificationAccessGranted) {
                            Button(onClick = onOpenNotificationAccess, modifier = Modifier.weight(1f)) {
                                Text("Enable Notification Access")
                            }
                        } else {
                            Button(onClick = onSummarizeNotifications, modifier = Modifier.weight(1f)) {
                                Text("Summarize Notifications")
                            }
                        }
                    }
                    if (notificationSummary.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(notificationSummary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Smart Media Control", style = MaterialTheme.typography.labelLarge)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        IconButton(onClick = { onMediaAction(MediaAction.PREVIOUS) }) {
                            Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous track")
                        }
                        IconButton(onClick = { onMediaAction(MediaAction.PLAY_PAUSE) }) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = "Play or pause")
                        }
                        IconButton(onClick = { onMediaAction(MediaAction.STOP) }) {
                            Icon(Icons.Filled.Stop, contentDescription = "Stop media")
                        }
                        IconButton(onClick = { onMediaAction(MediaAction.NEXT) }) {
                            Icon(Icons.Filled.SkipNext, contentDescription = "Next track")
                        }
                    }
                }
            }

            // 5. Execution History & Error Reports
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Execution History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        if (executionLogs.isNotEmpty()) {
                            TextButton(onClick = onClearLogs) { Text("Clear") }
                        }
                    }
                    if (executionLogs.isEmpty()) {
                        Text(
                            "No executions recorded yet. Commands and routines will log their status here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        executionLogs.take(15).forEach { log ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("[${log.source}] ${log.title}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                    Text(log.detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                Text(
                                    text = log.status,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when (log.status) {
                                        "SUCCESS" -> MaterialTheme.colorScheme.secondary
                                        "FAILED" -> MaterialTheme.colorScheme.error
                                        else -> MaterialTheme.colorScheme.primary
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberDateFormatter(): SimpleDateFormat {
    return androidx.compose.runtime.remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
}
