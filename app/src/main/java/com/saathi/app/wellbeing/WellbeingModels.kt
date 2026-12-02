package com.saathi.app.wellbeing

import androidx.compose.runtime.Immutable
import java.time.ZoneId

enum class WellbeingExerciseType {
    BREATHING,
    MEDITATION
}

enum class RecordSource(val displayLabel: String) {
    AI_COMPANION("Added by Saathi"),
    MANUAL("Added manually"),
    FAMILY("Updated by family member");

    companion object {
        fun fromRaw(raw: String?): RecordSource =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: MANUAL
    }
}

enum class MedicationDoseStatus(val displayLabel: String) {
    UPCOMING("Upcoming"),
    TAKEN("Taken"),
    SKIPPED("Skipped"),
    MISSED("Missed");

    companion object {
        fun fromRaw(raw: String?): MedicationDoseStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: UPCOMING
    }
}

enum class ReminderRecurrence(val displayLabel: String) {
    ONCE("Today / Once"),
    DAILY("Every day");

    companion object {
        fun fromRaw(raw: String?): ReminderRecurrence {
            val clean = raw?.trim()?.lowercase().orEmpty()
            return if ("daily" in clean || "every" in clean || "day" in clean && "today" !in clean) {
                DAILY
            } else {
                ONCE
            }
        }
    }
}

enum class ReminderStatus(val displayLabel: String) {
    UPCOMING("Upcoming"),
    COMPLETED("Completed"),
    SKIPPED("Skipped"),
    MISSED("Missed");

    companion object {
        fun fromRaw(raw: String?): ReminderStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: UPCOMING
    }
}

enum class MoodOption(val label: String, val emoji: String) {
    HAPPY("Happy", "😊"),
    CALM("Calm", "😌"),
    TIRED("Tired", "😴"),
    WORRIED("Worried", "😟"),
    LONELY("Lonely", "😔"),
    UNWELL("Unwell", "🤒");

    companion object {
        fun fromRaw(raw: String): MoodOption {
            val clean = raw.trim().lowercase()
            return when {
                "sad" in clean || "lonely" in clean || "down" in clean || "alone" in clean -> LONELY
                "anxious" in clean || "worr" in clean || "stress" in clean -> WORRIED
                "sick" in clean || "unwell" in clean || "pain" in clean || "ill" in clean -> UNWELL
                "tired" in clean || "sleepy" in clean || "exhausted" in clean -> TIRED
                "happy" in clean || "good" in clean || "great" in clean || "fine" in clean -> HAPPY
                else -> entries.firstOrNull {
                    it.name.equals(clean, ignoreCase = true) ||
                        it.label.equals(clean, ignoreCase = true)
                } ?: CALM
            }
        }
    }
}

enum class SleepQuality(val label: String) {
    GOOD("Good"),
    OKAY("Okay"),
    POOR("Poor");

    companion object {
        fun fromRaw(raw: String): SleepQuality =
            entries.firstOrNull {
                it.name.equals(raw.trim(), ignoreCase = true) ||
                    it.label.equals(raw.trim(), ignoreCase = true)
            } ?: OKAY
    }
}

@Immutable
data class MedicationScheduleItem(
    val id: String,
    val name: String,
    val dosage: String = "1 tablet",
    val timeSlotLabel: String = "8:00 AM",
    val instructions: String = "After food",
    val lastStatusDate: String? = null,
    val status: MedicationDoseStatus = MedicationDoseStatus.UPCOMING,
    val takenAtLabel: String? = null,
    val source: RecordSource = RecordSource.MANUAL,
    val pendingSync: Boolean = false
) {
    // Compatibility helper preserved for callers
    val lastTakenDate: String?
        get() = if (status == MedicationDoseStatus.TAKEN) lastStatusDate else null

    fun statusOn(dateIso: String): MedicationDoseStatus =
        if (lastStatusDate == dateIso) status else MedicationDoseStatus.UPCOMING

    fun isTakenOn(dateIso: String): Boolean = statusOn(dateIso) == MedicationDoseStatus.TAKEN
    fun isSkippedOn(dateIso: String): Boolean = statusOn(dateIso) == MedicationDoseStatus.SKIPPED
}

@Immutable
data class SaathiReminder(
    val id: String,
    val elderlyUid: String = "",
    val medicationId: String? = null,
    val medicationName: String? = null,
    val dosage: String? = null,
    val title: String,
    val category: String = "medication", // medication | activity | appointment | routine
    val timeLabel: String = "8:00 PM",
    val hour24: Int = 20,
    val minute: Int = 0,
    val dateIso: String = "",
    val scheduledTriggerMillis: Long = 0L,
    val timeZoneId: String = ZoneId.systemDefault().id,
    val recurrence: ReminderRecurrence = ReminderRecurrence.DAILY,
    val instructions: String = "",
    val source: RecordSource = RecordSource.MANUAL,
    val status: ReminderStatus = ReminderStatus.UPCOMING,
    val statusDateIso: String? = null,
    val notificationScheduled: Boolean = false,
    val pendingSync: Boolean = false,
    val createdBy: String = "senior",
    val createdAtMillis: Long = 0L
) {
    val isActive: Boolean
        get() = status == ReminderStatus.UPCOMING || recurrence == ReminderRecurrence.DAILY
}

@Immutable
data class WellbeingMoodEntry(
    val id: String,
    val mood: String,
    val note: String = "",
    val dateIso: String = "",
    val timeLabel: String = "",
    val source: RecordSource = RecordSource.MANUAL,
    val pendingSync: Boolean = false,
    val timestampMillis: Long = 0L
)

@Immutable
data class WellbeingSleepEntry(
    val id: String,
    val dateIso: String,
    val quality: String,
    val hoursSlept: Double = 7.0,
    val wakeUpTimeLabel: String? = null,
    val note: String = "",
    val source: RecordSource = RecordSource.MANUAL,
    val pendingSync: Boolean = false,
    val timestampMillis: Long = 0L
)

@Immutable
data class WellbeingActivityEntry(
    val id: String,
    val title: String,
    val note: String = "",
    val category: String = "daily_note", // daily_note | walk | social | exercise
    val dateIso: String = "",
    val timeLabel: String = "",
    val source: RecordSource = RecordSource.MANUAL,
    val pendingSync: Boolean = false,
    val timestampMillis: Long = 0L
)

@Immutable
data class WellbeingState(
    val medications: List<MedicationScheduleItem> = defaultSampleMedications(),
    val reminders: List<SaathiReminder> = emptyList(),
    val moodHistory: List<WellbeingMoodEntry> = emptyList(),
    val sleepHistory: List<WellbeingSleepEntry> = emptyList(),
    val activityLogs: List<WellbeingActivityEntry> = emptyList(),
    val waterDateIso: String? = null,
    val waterGlassesToday: Int = 0,
    val waterGoalGlasses: Int = 8,
    val exerciseDateIso: String? = null,
    val breathingMinutesToday: Int = 0,
    val meditationMinutesToday: Int = 0,
    val activeExercise: WellbeingExerciseType? = null,
    val activeExerciseTargetMinutes: Int = 5
) {
    companion object {
        fun defaultSampleMedications(): List<MedicationScheduleItem> = listOf(
            MedicationScheduleItem(
                id = "med-morning-bp",
                name = "Morning Blood Pressure Tablet",
                dosage = "1 tablet",
                timeSlotLabel = "8:00 AM",
                instructions = "After breakfast"
            ),
            MedicationScheduleItem(
                id = "med-vitamin-d",
                name = "Vitamin D3",
                dosage = "1 capsule",
                timeSlotLabel = "1:00 PM",
                instructions = "After lunch"
            ),
            MedicationScheduleItem(
                id = "med-night-sugar",
                name = "Evening Wellness Tablet",
                dosage = "1 tablet",
                timeSlotLabel = "8:30 PM",
                instructions = "After dinner"
            )
        )
    }
}
