package com.example.automation

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R

/**
 * Fires when a user-scheduled TIME automation workflow is due.
 * Posts an interactive notification so tapping opens ZARA and executes the routine transparently
 * (fully compliant with Android 10+ background activity launch restrictions).
 */
class AutomationBroadcastReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val workflowId = intent.getLongExtra(EXTRA_WORKFLOW_ID, -1L)
        val name = intent.getStringExtra(EXTRA_WORKFLOW_NAME) ?: "ZARA Routine"
        val cmd = intent.getStringExtra(EXTRA_WORKFLOW_CMD).orEmpty()

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "zara_automations"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "ZARA Scheduled Automations",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            nm.createNotificationChannel(channel)
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_RUN_WORKFLOW_ID, workflowId)
            putExtra(EXTRA_WORKFLOW_CMD, cmd)
        }
        val pi = PendingIntent.getActivity(
            context,
            (workflowId and 0x7FFF).toInt().coerceAtLeast(1),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("ZARA Routine Ready: $name")
            .setContentText("Tap to run: ${cmd.ifBlank { name }}")
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        nm.notify((30_000 + (workflowId and 0x7FFF)).toInt(), notification)
    }

    companion object {
        const val EXTRA_WORKFLOW_ID = "extra_workflow_id"
        const val EXTRA_WORKFLOW_NAME = "extra_workflow_name"
        const val EXTRA_WORKFLOW_CMD = "extra_workflow_cmd"
        const val EXTRA_RUN_WORKFLOW_ID = "extra_run_workflow_id"
    }
}
