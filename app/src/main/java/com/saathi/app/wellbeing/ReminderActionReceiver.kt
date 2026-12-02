package com.saathi.app.wellbeing

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.saathi.app.MainActivity
import com.saathi.app.R
import com.saathi.app.data.remote.FirebaseBackendClient
import com.saathi.app.notifications.SaathiNotificationChannels
import com.saathi.app.notifications.SaathiNotificationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Handles scheduled reminder alarms, Taken/Skip notification button actions,
 * and automatic rescheduling after device boot or timezone changes.
 */
class ReminderActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        when (action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val store = DataStoreWellbeingStore(context.applicationContext)
                        val state = store.readSnapshot()
                        AlarmManagerReminderScheduler(context.applicationContext)
                            .rescheduleAll(state.reminders)
                    } finally {
                        pending.finish()
                    }
                }
            }

            ACTION_REMINDER_TRIGGER -> {
                val reminderId = intent.getStringExtra(EXTRA_REMINDER_ID) ?: return
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Saathi Reminder"
                val category = intent.getStringExtra(EXTRA_CATEGORY) ?: "routine"
                val medId = intent.getStringExtra(EXTRA_MED_ID).orEmpty()
                val medName = intent.getStringExtra(EXTRA_MED_NAME).orEmpty()
                val dosage = intent.getStringExtra(EXTRA_DOSAGE).orEmpty()
                val instructions = intent.getStringExtra(EXTRA_INSTRUCTIONS).orEmpty()
                val timeLabel = intent.getStringExtra(EXTRA_TIME_LABEL).orEmpty()
                val recurrence = ReminderRecurrence.fromRaw(intent.getStringExtra(EXTRA_RECURRENCE))
                val elderlyUid = intent.getStringExtra(EXTRA_ELDERLY_UID).orEmpty()

                showReminderNotification(
                    context = context,
                    reminderId = reminderId,
                    title = title,
                    category = category,
                    medId = medId,
                    medName = medName,
                    dosage = dosage,
                    instructions = instructions,
                    timeLabel = timeLabel,
                    elderlyUid = elderlyUid
                )

                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val store = DataStoreWellbeingStore(context.applicationContext)
                        val state = store.readSnapshot()
                        val reminder = state.reminders.firstOrNull { it.id == reminderId }
                        if (reminder != null && recurrence == ReminderRecurrence.DAILY && reminder.isActive) {
                            AlarmManagerReminderScheduler(context.applicationContext).scheduleReminder(reminder)
                        }
                    } finally {
                        pending.finish()
                    }
                }
            }

            ACTION_MARK_TAKEN, ACTION_SKIP_DOSE -> {
                val reminderId = intent.getStringExtra(EXTRA_REMINDER_ID) ?: return
                val medId = intent.getStringExtra(EXTRA_MED_ID).orEmpty()
                val medName = intent.getStringExtra(EXTRA_MED_NAME).orEmpty()
                val elderlyUid = intent.getStringExtra(EXTRA_ELDERLY_UID).orEmpty()
                val markTaken = action == ACTION_MARK_TAKEN

                NotificationManagerCompat.from(context).cancel(reminderId.hashCode())

                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val appCtx = context.applicationContext
                        val store = DataStoreWellbeingStore(appCtx)
                        val current = store.readSnapshot()
                        val today = LocalDate.now().toString()
                        val nowTime = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))

                        val doseStatus = if (markTaken) MedicationDoseStatus.TAKEN else MedicationDoseStatus.SKIPPED
                        val remStatus = if (markTaken) ReminderStatus.COMPLETED else ReminderStatus.SKIPPED

                        val updatedMeds = current.medications.map { med ->
                            val matches = (medId.isNotBlank() && med.id == medId) ||
                                (medName.isNotBlank() && med.name.equals(medName, ignoreCase = true))
                            if (matches) {
                                med.copy(
                                    lastStatusDate = today,
                                    status = doseStatus,
                                    takenAtLabel = nowTime,
                                    source = RecordSource.MANUAL,
                                    pendingSync = true
                                )
                            } else {
                                med
                            }
                        }

                        val updatedReminders = current.reminders.map { r ->
                            if (r.id == reminderId) {
                                r.copy(
                                    status = if (r.recurrence == ReminderRecurrence.DAILY) ReminderStatus.UPCOMING else remStatus,
                                    statusDateIso = today,
                                    pendingSync = true
                                )
                            } else {
                                r
                            }
                        }

                        store.saveState(current.copy(medications = updatedMeds, reminders = updatedReminders))

                        val repo = FirebaseWellbeingRepository(FirebaseBackendClient(appCtx))
                        val uid = elderlyUid.ifBlank {
                            FirebaseBackendClient(appCtx).auth?.currentUser?.uid.orEmpty()
                        }
                        if (uid.isNotBlank()) {
                            updatedMeds.firstOrNull {
                                (medId.isNotBlank() && it.id == medId) ||
                                    (medName.isNotBlank() && it.name.equals(medName, ignoreCase = true))
                            }?.let { updatedMed ->
                                repo.updateMedicationDoseStatus(
                                    elderlyUid = uid,
                                    medId = updatedMed.id,
                                    dateIso = today,
                                    status = doseStatus,
                                    timeLabel = nowTime,
                                    source = RecordSource.MANUAL
                                )
                            }
                            updatedReminders.firstOrNull { it.id == reminderId }?.let { rem ->
                                repo.upsertReminder(uid, rem)
                            }
                        }

                        appCtx.sendBroadcast(Intent(ACTION_WELLBEING_SYNCED).setPackage(appCtx.packageName))
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }

    private fun showReminderNotification(
        context: Context,
        reminderId: String,
        title: String,
        category: String,
        medId: String,
        medName: String,
        dosage: String,
        instructions: String,
        timeLabel: String,
        elderlyUid: String
    ) {
        SaathiNotificationManager.ensureChannels(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val notifId = reminderId.hashCode()
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            notifId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bodyText = buildString {
            if (medName.isNotBlank()) append(medName) else append(title)
            if (dosage.isNotBlank()) append(" • $dosage")
            if (timeLabel.isNotBlank()) append(" ($timeLabel)")
            if (instructions.isNotBlank()) append("\n$instructions")
        }

        val builder = NotificationCompat.Builder(context, SaathiNotificationChannels.REMINDERS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPending)

        if (category == "medication" || medName.isNotBlank()) {
            val takenIntent = Intent(context, ReminderActionReceiver::class.java).apply {
                action = ACTION_MARK_TAKEN
                putExtra(EXTRA_REMINDER_ID, reminderId)
                putExtra(EXTRA_MED_ID, medId)
                putExtra(EXTRA_MED_NAME, medName.ifBlank { title })
                putExtra(EXTRA_ELDERLY_UID, elderlyUid)
            }
            val takenPi = PendingIntent.getBroadcast(
                context,
                notifId + 1,
                takenIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val skipIntent = Intent(context, ReminderActionReceiver::class.java).apply {
                action = ACTION_SKIP_DOSE
                putExtra(EXTRA_REMINDER_ID, reminderId)
                putExtra(EXTRA_MED_ID, medId)
                putExtra(EXTRA_MED_NAME, medName.ifBlank { title })
                putExtra(EXTRA_ELDERLY_UID, elderlyUid)
            }
            val skipPi = PendingIntent.getBroadcast(
                context,
                notifId + 2,
                skipIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            builder.addAction(0, "Taken", takenPi)
            builder.addAction(0, "Skip", skipPi)
        } else {
            val doneIntent = Intent(context, ReminderActionReceiver::class.java).apply {
                action = ACTION_MARK_TAKEN
                putExtra(EXTRA_REMINDER_ID, reminderId)
                putExtra(EXTRA_ELDERLY_UID, elderlyUid)
            }
            val donePi = PendingIntent.getBroadcast(
                context,
                notifId + 3,
                doneIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Done", donePi)
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(notifId, builder.build())
        }
    }

    companion object {
        const val ACTION_REMINDER_TRIGGER = "com.saathi.app.ACTION_REMINDER_TRIGGER"
        const val ACTION_MARK_TAKEN = "com.saathi.app.ACTION_REMINDER_MARK_TAKEN"
        const val ACTION_SKIP_DOSE = "com.saathi.app.ACTION_REMINDER_SKIP_DOSE"
        const val ACTION_WELLBEING_SYNCED = "com.saathi.app.ACTION_WELLBEING_SYNCED"

        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_CATEGORY = "extra_category"
        const val EXTRA_MED_ID = "extra_med_id"
        const val EXTRA_MED_NAME = "extra_med_name"
        const val EXTRA_DOSAGE = "extra_dosage"
        const val EXTRA_INSTRUCTIONS = "extra_instructions"
        const val EXTRA_TIME_LABEL = "extra_time_label"
        const val EXTRA_RECURRENCE = "extra_recurrence"
        const val EXTRA_ELDERLY_UID = "extra_elderly_uid"
    }
}
