package com.saathi.app.wellbeing

import androidx.compose.runtime.Immutable

enum class WellbeingExerciseType {
    BREATHING,
    MEDITATION
}

enum class MoodOption(val label: String, val emoji: String) {
    HAPPY("Happy", "😊"),
    CALM("Calm", "😌"),
    TIRED("Tired", "😴"),
    WORRIED("Worried", "😟"),
    LONELY("Lonely", "😔"),
    UNWELL("Unwell", "🤒");

    companion object {
        fun fromRaw(raw: String): MoodOption =
            entries.firstOrNull {
                it.name.equals(raw.trim(), ignoreCase = true) ||
                    it.label.equals(raw.trim(), ignoreCase = true)
            } ?: CALM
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
    val lastTakenDate: String? = null,
    val takenAtLabel: String? = null
) {
    fun isTakenOn(dateIso: String): Boolean = lastTakenDate == dateIso
}

@Immutable
data class SaathiReminder(
    val id: String,
    val title: String,
    val category: String = "routine",
    val timeLabel: String = "8:00 PM",
    val dateIso: String = "",
    val isActive: Boolean = true,
    val completedDate: String? = null,
    val createdBy: String = "senior",
    val createdAtMillis: Long = 0L
)

@Immutable
data class WellbeingMoodEntry(
    val id: String,
    val mood: String,
    val note: String = "",
    val dateIso: String = "",
    val timeLabel: String = "",
    val timestampMillis: Long = 0L
)

@Immutable
data class WellbeingSleepEntry(
    val id: String,
    val dateIso: String,
    val quality: String,
    val hoursSlept: Double = 7.0,
    val note: String = "",
    val timestampMillis: Long = 0L
)

@Immutable
data class WellbeingState(
    val medications: List<MedicationScheduleItem> = defaultSampleMedications(),
    val reminders: List<SaathiReminder> = emptyList(),
    val moodHistory: List<WellbeingMoodEntry> = emptyList(),
    val sleepHistory: List<WellbeingSleepEntry> = emptyList(),
    val waterDateIso: String? = null,
    val waterGlassesToday: Int = 0,
    val waterGoalGlasses: Int = 8,
    val exerciseDateIso: String? = null,
    val breathingMinutesToday: Int = 0,
    val meditationMinutesToday: Int = 0,
    val activeExercise: WellbeingExerciseType? = null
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
