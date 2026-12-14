package com.example.automation

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.database.AutomationWorkflowEntity
import com.example.database.ZaraRepository
import com.example.domain.BilingualIntentParser
import org.json.JSONArray
import java.util.Calendar

data class ParsedWorkflowDraft(
    val name: String,
    val triggerType: String,
    val triggerParam: String,
    val actions: List<String>
)

/**
 * Local, battery-efficient automation workflow manager & scheduler.
 * Uses Android AlarmManager for user-approved time routines and explicit checks for
 * battery, connectivity, foreground location, and voice-phrase triggers.
 */
class AutomationEngine(
    private val context: Context,
    private val repository: ZaraRepository
) {
    fun encodeActions(actions: List<String>): String {
        val arr = JSONArray()
        actions.map { it.trim() }.filter { it.isNotEmpty() }.forEach { arr.put(it) }
        return arr.toString()
    }

    fun decodeActions(actionsJson: String): List<String> {
        return runCatching {
            val arr = JSONArray(actionsJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i).trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun parseNaturalLanguageWorkflow(input: String): ParsedWorkflowDraft {
        val clean = input.trim()
        val lower = clean.lowercase()

        // Detect trigger type
        val triggerType: String
        val triggerParam: String
        when {
            lower.contains("battery") || lower.contains("ব্যাটারি") || lower.contains("charge") -> {
                val pct = Regex("""(\d{1,2})\s*%?""").find(convertBnDigits(lower))
                    ?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(5, 80) ?: 20
                triggerType = "BATTERY_LOW"
                triggerParam = pct.toString()
            }
            lower.contains("wifi") || lower.contains("wi-fi") || lower.contains("online") ||
                lower.contains("ইন্টারনেট") || lower.contains("offline") -> {
                triggerType = "CONNECTIVITY"
                triggerParam = if (lower.contains("offline") || lower.contains("বন্ধ")) "OFFLINE" else "ONLINE"
            }
            lower.contains("location") || lower.contains("বাড়ি") || lower.contains("অফিস") ||
                lower.contains("লোকেশন") || lower.contains("arrive") -> {
                triggerType = "LOCATION"
                triggerParam = "23.8103,90.4125,500"
            }
            Regex("""\d{1,2}:\d{2}|\d{1,2}\s*(?:টায়|টা|am|pm)""", RegexOption.IGNORE_CASE)
                .containsMatchIn(convertBnDigits(clean)) -> {
                val time = extractTime(clean) ?: (7 to 0)
                triggerType = "TIME"
                triggerParam = String.format("%02d:%02d", time.first, time.second)
            }
            else -> {
                triggerType = "VOICE_PHRASE"
                triggerParam = clean.take(48)
            }
        }

        // Split chained actions
        val rawActions = BilingualIntentParser.splitChainedCommands(clean)
            .ifEmpty { listOf(clean) }

        val title = clean.take(36).ifBlank { "ZARA Routine" }
        return ParsedWorkflowDraft(
            name = title,
            triggerType = triggerType,
            triggerParam = triggerParam,
            actions = rawActions
        )
    }

    suspend fun createWorkflow(
        name: String,
        naturalLanguageCommand: String,
        triggerType: String,
        triggerParam: String,
        actions: List<String>
    ): AutomationWorkflowEntity {
        val entity = AutomationWorkflowEntity(
            name = name.trim().ifBlank { "ZARA Routine" },
            naturalLanguageCommand = naturalLanguageCommand.trim(),
            triggerType = triggerType,
            triggerParam = triggerParam.trim(),
            actionsJson = encodeActions(actions),
            isEnabled = true
        )
        val id = repository.insertWorkflow(entity)
        val saved = entity.copy(id = id)
        if (saved.triggerType == "TIME") {
            scheduleTimeTrigger(saved)
        }
        return saved
    }

    fun scheduleTimeTrigger(workflow: AutomationWorkflowEntity) {
        if (!workflow.isEnabled || workflow.triggerType != "TIME") return
        val parts = workflow.triggerParam.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: return
        val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = buildPendingIntent(workflow)
        runCatching {
            alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                cal.timeInMillis,
                AlarmManager.INTERVAL_DAY,
                pending
            )
        }
    }

    fun cancelTimeTrigger(workflow: AutomationWorkflowEntity) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        runCatching { alarmManager.cancel(buildPendingIntent(workflow)) }
    }

    private fun buildPendingIntent(workflow: AutomationWorkflowEntity): PendingIntent {
        val intent = Intent(context, AutomationBroadcastReceiver::class.java).apply {
            putExtra(AutomationBroadcastReceiver.EXTRA_WORKFLOW_ID, workflow.id)
            putExtra(AutomationBroadcastReceiver.EXTRA_WORKFLOW_NAME, workflow.name)
            putExtra(AutomationBroadcastReceiver.EXTRA_WORKFLOW_CMD, workflow.naturalLanguageCommand)
        }
        val reqCode = (20_000 + (workflow.id and 0x7FFF).toInt())
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun extractTime(input: String): Pair<Int, Int>? {
        val c = convertBnDigits(input)
        val colon = Regex("""(\d{1,2}):(\d{2})\s*(am|pm|সকাল|রাত|বিকাল|দুপুর)?""", RegexOption.IGNORE_CASE).find(c)
        if (colon != null) {
            var h = colon.groupValues[1].toIntOrNull() ?: return null
            val m = colon.groupValues[2].toIntOrNull() ?: 0
            val p = colon.groupValues[3].lowercase()
            if ((p == "pm" || p == "রাত" || p == "বিকাল" || p == "দুপুর") && h in 1..11) h += 12
            if ((p == "am" || p == "সকাল") && h == 12) h = 0
            return h.coerceIn(0, 23) to m.coerceIn(0, 59)
        }
        val simple = Regex("""(\d{1,2})\s*(?:টায়|টা|am|pm)""", RegexOption.IGNORE_CASE).find(c)
        if (simple != null) {
            var h = simple.groupValues[1].toIntOrNull() ?: return null
            val l = c.lowercase()
            if ((l.contains("pm") || l.contains("রাত") || l.contains("বিকাল")) && h in 1..11) h += 12
            if ((l.contains("am") || l.contains("সকাল")) && h == 12) h = 0
            return h.coerceIn(0, 23) to 0
        }
        return null
    }

    private fun convertBnDigits(text: String): String {
        val map = mapOf('০' to '0', '১' to '1', '২' to '2', '৩' to '3', '৪' to '4', '৫' to '5', '৬' to '6', '৭' to '7', '৮' to '8', '৯' to '9')
        return buildString { text.forEach { append(map[it] ?: it) } }
    }
}
