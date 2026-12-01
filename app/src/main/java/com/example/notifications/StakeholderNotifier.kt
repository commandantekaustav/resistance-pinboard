package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.data.model.WorkspaceNotification

/**
 * Zero-cost local Android notifier for task assignment requests, approval decisions
 * (including common-ancestor overrides), schedule changes, and completion updates.
 * Driven by Firestore realtime listeners and offline-resilient background sync with no paid push server.
 */
object StakeholderNotifier {
    const val CHANNEL_ID = "atisa_stakeholder_updates"
    private const val CHANNEL_NAME = "Task Approvals & Status Updates"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Alerts for cross-subtree task requests, upward assignments, Owner schedule approvals, and task completion."
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun showLocalNotification(context: Context, notification: WorkspaceNotification) {
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(notification.title.ifBlank { "Atisa Task Update" })
            .setContentText(notification.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(notification.body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)

        val notifId = (notification.id.hashCode() and 0x7fffffff).takeIf { it != 0 } ?: 1001
        NotificationManagerCompat.from(context).notify(notifId, builder.build())
    }
}
