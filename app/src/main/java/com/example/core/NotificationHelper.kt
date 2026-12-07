package com.example.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R

object NotificationHelper {
    private const val CHANNEL_ID = "thawra_plus_messages"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "إشعارات المحادثات • تورة AI",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "تنبيهات الرسائل الواردة في محادثات تورة AI"
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    fun showMessageNotification(context: Context, senderName: String, preview: String, notificationId: Int = 1001) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        ensureChannel(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(senderName)
            .setContentText(preview)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }

    fun showSupportReplyNotification(
        context: Context,
        ticketNumber: String,
        replyPreview: String,
        notificationId: Int = 2001
    ) {
        showMessageNotification(
            context = context,
            senderName = "الدعم الفني • $ticketNumber",
            preview = replyPreview,
            notificationId = notificationId
        )
    }

    fun showSubscriptionStatusNotification(
        context: Context,
        title: String,
        body: String,
        notificationId: Int = 3001
    ) {
        showMessageNotification(
            context = context,
            senderName = title,
            preview = body,
            notificationId = notificationId
        )
    }

    fun showDeveloperAlertNotification(
        context: Context,
        title: String,
        body: String,
        notificationId: Int = 4001
    ) {
        showMessageNotification(
            context = context,
            senderName = "لوحة المطوّر • $title",
            preview = body,
            notificationId = notificationId
        )
    }
}
