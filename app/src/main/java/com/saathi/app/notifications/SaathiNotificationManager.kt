package com.saathi.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.saathi.app.MainActivity
import com.saathi.app.R

object SaathiNotificationChannels {
    const val EMERGENCY_ALERTS = "saathi_emergency_alerts"
    const val PAIRING_REQUESTS = "saathi_pairing_requests"
    const val PAIRING_UPDATES = "saathi_pairing_updates"
    const val REMOTE_SETTINGS = "saathi_remote_settings"
    const val REMINDERS = "saathi_wellbeing_reminders"
}

object SaathiNotificationManager {

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val channels = listOf(
            NotificationChannel(
                SaathiNotificationChannels.EMERGENCY_ALERTS,
                "Emergency SOS Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Critical SOS alerts and GPS location updates from family members."
                enableVibration(true)
                enableLights(true)
            },
            NotificationChannel(
                SaathiNotificationChannels.PAIRING_REQUESTS,
                "Family Pairing Requests",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Approval prompts when a family member requests to link."
                enableVibration(true)
            },
            NotificationChannel(
                SaathiNotificationChannels.PAIRING_UPDATES,
                "Pairing Status Updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Updates when pairing requests are approved or declined."
            },
            NotificationChannel(
                SaathiNotificationChannels.REMOTE_SETTINGS,
                "Remote Settings Updates",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Friendly notifications when family updates Saathi language or accessibility."
            },
            NotificationChannel(
                SaathiNotificationChannels.REMINDERS,
                "Medication & Wellbeing Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Scheduled medicine, activity, and appointment reminders with Taken and Skip actions."
                enableVibration(true)
                enableLights(true)
            }
        )

        manager.createNotificationChannels(channels)
    }

    fun showNotification(
        context: Context,
        channelId: String,
        title: String,
        body: String,
        highPriority: Boolean = false
    ) {
        ensureChannels(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            channelId.hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(
                if (highPriority) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_DEFAULT
            )

        runCatching {
            NotificationManagerCompat.from(context)
                .notify((System.currentTimeMillis() and 0x7FFFFFFF).toInt(), builder.build())
        }
    }
}
