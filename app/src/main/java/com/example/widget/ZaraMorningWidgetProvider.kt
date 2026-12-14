package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.provider.AlarmClock
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Interactive Android Home Screen Widget for ZARA Morning Briefing & Quick Assistant Actions.
 */
class ZaraMorningWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        const val EXTRA_WIDGET_ACTION = "extra_widget_action"
        const val ACTION_VOICE = "VOICE"
        const val ACTION_SEARCH = "SEARCH"
        const val ACTION_CALL = "CALL"

        fun requestRefreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, ZaraMorningWidgetProvider::class.java))
            for (id in ids) {
                updateWidget(context, manager, id)
            }
        }

        private fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val prefs = context.getSharedPreferences("zara_widget_cache", Context.MODE_PRIVATE)
            val weatherText = prefs.getString("weather", "Open ZARA to refresh weather") ?: ""
            val headlineText = prefs.getString("headline", "Tap to view today's briefing & reminders") ?: ""
            val remindersCount = prefs.getInt("reminders", 0)

            val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val pct = if (level >= 0 && scale > 0) (level * 100) / scale else -1

            val dateStr = SimpleDateFormat("EEE, d MMM • hh:mm a", Locale.getDefault()).format(Date())

            val views = RemoteViews(context.packageName, R.layout.zara_widget_morning).apply {
                setTextViewText(R.id.widget_date_time, dateStr)
                setTextViewText(R.id.widget_battery, if (pct >= 0) "$pct%" else "--")
                setTextViewText(R.id.widget_weather, weatherText)
                setTextViewText(R.id.widget_headline, "$headlineText • Reminders: $remindersCount")

                setOnClickPendingIntent(R.id.widget_btn_voice, buildLaunchPending(context, 101, ACTION_VOICE))
                setOnClickPendingIntent(R.id.widget_btn_search, buildLaunchPending(context, 102, ACTION_SEARCH))
                setOnClickPendingIntent(R.id.widget_btn_call, buildLaunchPending(context, 103, ACTION_CALL))
                setOnClickPendingIntent(R.id.widget_btn_alarm, buildAlarmPending(context))
            }
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun buildLaunchPending(context: Context, reqCode: Int, action: String): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_WIDGET_ACTION, action)
            }
            return PendingIntent.getActivity(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun buildAlarmPending(context: Context): PendingIntent {
            val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            return PendingIntent.getActivity(
                context,
                104,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
