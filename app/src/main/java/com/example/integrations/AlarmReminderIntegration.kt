package com.example.integrations

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.CalendarContract
import java.util.Calendar

class AlarmReminderIntegration(private val context: Context) {

    fun setSystemAlarm(
        hour24: Int,
        minute: Int,
        label: String,
        repeatDaily: Boolean = false
    ): Result<String> {
        return runCatching {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour24.coerceIn(0, 23))
                putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
                putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "ZARA Alarm" })
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                if (repeatDaily) {
                    putExtra(
                        AlarmClock.EXTRA_DAYS,
                        arrayListOf(
                            Calendar.SUNDAY,
                            Calendar.MONDAY,
                            Calendar.TUESDAY,
                            Calendar.WEDNESDAY,
                            Calendar.THURSDAY,
                            Calendar.FRIDAY,
                            Calendar.SATURDAY
                        )
                    )
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            val formatted = String.format("%02d:%02d", hour24.coerceIn(0, 23), minute.coerceIn(0, 59))
            "Opened Clock app to confirm alarm for $formatted ($label)."
        }
    }

    fun setSystemTimer(seconds: Int, label: String): Result<String> {
        return runCatching {
            val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, seconds.coerceAtLeast(1))
                putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "ZARA Timer" })
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Opened Clock app to confirm ${seconds}s timer."
        }
    }

    fun scheduleLocalReminder(
        triggerAtMillis: Long,
        title: String,
        message: String,
        repeatDaily: Boolean
    ): String {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val requestCode = (System.currentTimeMillis() and 0x7FFFFFFF).toInt()
        val intent = Intent(context, ReminderBroadcastReceiver::class.java).apply {
            putExtra(ReminderBroadcastReceiver.EXTRA_TITLE, title)
            putExtra(ReminderBroadcastReceiver.EXTRA_MESSAGE, message)
            putExtra(ReminderBroadcastReceiver.EXTRA_NOTIFICATION_ID, requestCode)
        }
        val pending = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (repeatDaily) {
            alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                AlarmManager.INTERVAL_DAY,
                pending
            )
            return "Daily reminder saved. Note: Android battery optimization may slightly shift notification timing."
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pending
            )
            return "Reminder scheduled locally via Android AlarmManager."
        }
    }

    fun openCalendarEventDraft(title: String, startMillis: Long): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_INSERT).apply {
                data = CalendarContract.Events.CONTENT_URI
                putExtra(CalendarContract.Events.TITLE, title)
                putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
                putExtra(CalendarContract.EXTRA_EVENT_END_TIME, startMillis + 3_600_000L)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
