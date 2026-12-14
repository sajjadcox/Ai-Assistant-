package com.example.integrations

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CapturedNotification(
    val key: String,
    val appPackage: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val postTime: Long
)

/**
 * Opt-in Android NotificationListenerService.
 * Strictly local & in-memory (never uploads notifications). Users must explicitly enable
 * Notification Access in Android System Settings.
 */
class ZaraNotificationListenerService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName == packageName) return
        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
            ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        if (title.isEmpty() && text.isEmpty()) return

        val appLabel = runCatching {
            val ai = packageManager.getApplicationInfo(sbn.packageName, 0)
            packageManager.getApplicationLabel(ai).toString()
        }.getOrDefault(sbn.packageName.substringAfterLast('.'))

        val entry = CapturedNotification(
            key = sbn.key,
            appPackage = sbn.packageName,
            appLabel = appLabel,
            title = title,
            text = text.take(240),
            postTime = sbn.postTime
        )
        NotificationInboxStore.add(entry)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn ?: return
        NotificationInboxStore.removeByKey(sbn.key)
    }

    companion object {
        fun isAccessGranted(context: Context): Boolean {
            val flat = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val component = ComponentName(context, ZaraNotificationListenerService::class.java).flattenToString()
            return flat.split(":").any { it.equals(component, ignoreCase = true) || it.contains(context.packageName) }
        }

        fun openNotificationAccessSettings(context: Context): Boolean {
            return runCatching {
                val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }
    }
}

object NotificationInboxStore {
    private val _items = MutableStateFlow<List<CapturedNotification>>(emptyList())
    val items: StateFlow<List<CapturedNotification>> = _items.asStateFlow()

    fun add(entry: CapturedNotification) {
        val current = _items.value.filterNot { it.key == entry.key }
        _items.value = (listOf(entry) + current).take(25)
    }

    fun removeByKey(key: String) {
        _items.value = _items.value.filterNot { it.key == key }
    }

    fun clearAll() {
        _items.value = emptyList()
    }

    fun buildSummary(isBengali: Boolean): String {
        val list = _items.value
        if (list.isEmpty()) {
            return if (isBengali) {
                "বর্তমানে কোনো নতুন নোটিফিকেশন জমা নেই।"
            } else {
                "No recent notifications captured yet."
            }
        }
        val grouped = list.groupBy { it.appLabel }
        return buildString {
            append(
                if (isBengali) "সর্বশেষ ${list.size}টি নোটিফিকেশন (${grouped.size}টি অ্যাপ):\n"
                else "Latest ${list.size} notifications (${grouped.size} apps):\n"
            )
            grouped.entries.take(5).forEach { (app, notifs) ->
                val latest = notifs.first()
                append("• $app (${notifs.size}): ${latest.title.ifBlank { latest.text }}")
                if (latest.title.isNotBlank() && latest.text.isNotBlank()) {
                    append(" — ${latest.text.take(80)}")
                }
                append("\n")
            }
        }.trim()
    }
}
