package com.saathi.app.wellbeing

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

data class ReminderScheduleOutcome(
    val scheduled: Boolean,
    val exact: Boolean,
    val triggerAtMillis: Long,
    val notificationsPermitted: Boolean,
    val errorReason: String? = null
)

interface ReminderScheduleGateway {
    fun scheduleReminder(reminder: SaathiReminder): ReminderScheduleOutcome
    fun cancelReminder(reminderId: String)
    fun rescheduleAll(reminders: List<SaathiReminder>): Int
    fun nextTriggerMillis(reminder: SaathiReminder, fromNowMillis: Long = System.currentTimeMillis()): Long
}

/**
 * Schedules persistent local reminder alarms via AlarmManager in the user's local timezone.
 * Respects Android 12+ exact-alarm restrictions and Android 13+ notification permissions.
 */
class AlarmManagerReminderScheduler(
    private val context: Context
) : ReminderScheduleGateway {

    override fun nextTriggerMillis(reminder: SaathiReminder, fromNowMillis: Long): Long {
        val zone = runCatching { ZoneId.of(reminder.timeZoneId) }.getOrElse { ZoneId.systemDefault() }
        val localTime = LocalTime.of(
            reminder.hour24.coerceIn(0, 23),
            reminder.minute.coerceIn(0, 59)
        )
        val parsedDate = reminder.dateIso.takeIf { it.isNotBlank() }?.let {
            runCatching { LocalDate.parse(it) }.getOrNull()
        }

        return if (reminder.recurrence == ReminderRecurrence.DAILY) {
            val today = LocalDate.now(zone)
            var candidate = LocalDateTime.of(today, localTime).atZone(zone).toInstant().toEpochMilli()
            if (candidate <= fromNowMillis) {
                candidate = LocalDateTime.of(today.plusDays(1), localTime).atZone(zone).toInstant().toEpochMilli()
            }
            candidate
        } else {
            val baseDate = parsedDate ?: LocalDate.now(zone)
            val explicit = LocalDateTime.of(baseDate, localTime).atZone(zone).toInstant().toEpochMilli()
            if (reminder.scheduledTriggerMillis > fromNowMillis) {
                reminder.scheduledTriggerMillis
            } else if (explicit > fromNowMillis) {
                explicit
            } else {
                LocalDateTime.of(baseDate.plusDays(1), localTime).atZone(zone).toInstant().toEpochMilli()
            }
        }
    }

    override fun scheduleReminder(reminder: SaathiReminder): ReminderScheduleOutcome {
        if (!reminder.isActive || reminder.status == ReminderStatus.COMPLETED || reminder.status == ReminderStatus.SKIPPED) {
            cancelReminder(reminder.id)
            return ReminderScheduleOutcome(
                scheduled = false,
                exact = false,
                triggerAtMillis = 0L,
                notificationsPermitted = hasNotificationPermission(),
                errorReason = "Reminder is not active."
            )
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            ?: return ReminderScheduleOutcome(
                scheduled = false,
                exact = false,
                triggerAtMillis = 0L,
                notificationsPermitted = hasNotificationPermission(),
                errorReason = "AlarmManager is unavailable on this device."
            )

        val notificationsOk = hasNotificationPermission()
        val triggerAt = nextTriggerMillis(reminder)
        if (triggerAt <= 0L) {
            return ReminderScheduleOutcome(
                scheduled = false,
                exact = false,
                triggerAtMillis = 0L,
                notificationsPermitted = notificationsOk,
                errorReason = "Invalid trigger timestamp."
            )
        }

        val pendingIntent = buildTriggerPendingIntent(reminder)
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { alarmManager.canScheduleExactAlarms() }.getOrDefault(false)
        } else {
            true
        }

        val scheduledResult = runCatching {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        }

        return if (scheduledResult.isSuccess) {
            ReminderScheduleOutcome(
                scheduled = true,
                exact = canExact,
                triggerAtMillis = triggerAt,
                notificationsPermitted = notificationsOk
            )
        } else {
            ReminderScheduleOutcome(
                scheduled = false,
                exact = false,
                triggerAtMillis = triggerAt,
                notificationsPermitted = notificationsOk,
                errorReason = scheduledResult.exceptionOrNull()?.message ?: "Failed to schedule alarm."
            )
        }
    }

    override fun cancelReminder(reminderId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ReminderActionReceiver::class.java).apply {
            action = ReminderActionReceiver.ACTION_REMINDER_TRIGGER
        }
        val pi = PendingIntent.getBroadcast(
            context,
            reminderId.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        runCatching { alarmManager.cancel(pi) }
        pi.cancel()
    }

    override fun rescheduleAll(reminders: List<SaathiReminder>): Int {
        var count = 0
        reminders.filter { it.isActive }.forEach { reminder ->
            if (scheduleReminder(reminder).scheduled) count++
        }
        return count
    }

    private fun hasNotificationPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    private fun buildTriggerPendingIntent(reminder: SaathiReminder): PendingIntent {
        val intent = Intent(context, ReminderActionReceiver::class.java).apply {
            action = ReminderActionReceiver.ACTION_REMINDER_TRIGGER
            putExtra(ReminderActionReceiver.EXTRA_REMINDER_ID, reminder.id)
            putExtra(ReminderActionReceiver.EXTRA_TITLE, reminder.title)
            putExtra(ReminderActionReceiver.EXTRA_CATEGORY, reminder.category)
            putExtra(ReminderActionReceiver.EXTRA_MED_ID, reminder.medicationId.orEmpty())
            putExtra(ReminderActionReceiver.EXTRA_MED_NAME, reminder.medicationName.orEmpty())
            putExtra(ReminderActionReceiver.EXTRA_DOSAGE, reminder.dosage.orEmpty())
            putExtra(ReminderActionReceiver.EXTRA_INSTRUCTIONS, reminder.instructions)
            putExtra(ReminderActionReceiver.EXTRA_TIME_LABEL, reminder.timeLabel)
            putExtra(ReminderActionReceiver.EXTRA_RECURRENCE, reminder.recurrence.name)
            putExtra(ReminderActionReceiver.EXTRA_ELDERLY_UID, reminder.elderlyUid)
        }
        return PendingIntent.getBroadcast(
            context,
            reminder.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
