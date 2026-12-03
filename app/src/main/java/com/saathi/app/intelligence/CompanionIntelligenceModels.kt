package com.saathi.app.intelligence

import androidx.compose.runtime.Immutable
import com.saathi.app.wellbeing.RecordSource

enum class MemoryCategory(val firestoreValue: String, val displayLabel: String) {
    PERSONAL_PREFERENCES("PERSONAL_PREFERENCES", "Personal Preferences"),
    DAILY_ROUTINE("DAILY_ROUTINE", "Daily Routine"),
    IMPORTANT_CONVERSATIONS("IMPORTANT_CONVERSATIONS", "Important Conversations"),
    WELLBEING_PATTERNS("WELLBEING_PATTERNS", "Wellbeing Patterns");

    companion object {
        fun fromRaw(raw: String?): MemoryCategory {
            val clean = raw?.trim()?.uppercase().orEmpty()
            return when {
                clean.contains("PREF") || clean == "MUSIC" || clean == "HOBBY" -> PERSONAL_PREFERENCES
                clean.contains("ROUTINE") || clean.contains("SCHEDULE") -> DAILY_ROUTINE
                clean.contains("PATTERN") || clean.contains("WELLBEING") -> WELLBEING_PATTERNS
                clean.contains("CONV") || clean.contains("EVENT") || clean.contains("APPOINTMENT") -> IMPORTANT_CONVERSATIONS
                else -> entries.firstOrNull { it.name == clean } ?: PERSONAL_PREFERENCES
            }
        }
    }
}

@Immutable
data class SaathiMemoryItem(
    val id: String,
    val elderlyUid: String = "",
    val category: MemoryCategory = MemoryCategory.PERSONAL_PREFERENCES,
    val topicKey: String,
    val fact: String,
    val isConfirmed: Boolean = true,
    val isEmotional: Boolean = false,
    val shareWithFamily: Boolean = false,
    val source: RecordSource = RecordSource.AI_COMPANION,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    val lastReferencedAtMillis: Long = 0L
)

@Immutable
data class PrivacySharingSettings(
    val shareWellbeingSummary: Boolean = true,
    val shareDailyRoutine: Boolean = true,
    val sharePersonalPreferences: Boolean = true,
    // Private conversations and emotional context are never shared unless Grandpa explicitly enables them.
    val shareImportantConversations: Boolean = false,
    val shareEmotionalInsights: Boolean = false,
    val updatedAtMillis: Long = 0L
) {
    fun allowsCategory(category: MemoryCategory, isEmotional: Boolean): Boolean {
        if (isEmotional && !shareEmotionalInsights) return false
        return when (category) {
            MemoryCategory.WELLBEING_PATTERNS -> shareWellbeingSummary
            MemoryCategory.DAILY_ROUTINE -> shareDailyRoutine
            MemoryCategory.PERSONAL_PREFERENCES -> sharePersonalPreferences
            MemoryCategory.IMPORTANT_CONVERSATIONS -> shareImportantConversations
        }
    }
}

@Immutable
data class FamilyNotificationPreferences(
    val notifyRepeatedMissedMeds: Boolean = true,
    val notifyPersistentMoodShift: Boolean = true,
    val notifyLowWaterHabit: Boolean = true,
    val notifyRoutineChanges: Boolean = true,
    val missedMedThresholdCount: Int = 2,
    val lowWaterStreakDays: Int = 3,
    val moodShiftStreakCount: Int = 3,
    val updatedAtMillis: Long = 0L
)

@Immutable
data class DailyWellbeingSnapshot(
    val dateIso: String,
    val waterGlasses: Int = 0,
    val waterGoalGlasses: Int = 8,
    val breathingMinutes: Int = 0,
    val breathingSessions: Int = 0,
    val meditationMinutes: Int = 0,
    val meditationSessions: Int = 0,
    val medicationsTaken: Int = 0,
    val medicationsSkipped: Int = 0,
    val medicationsScheduled: Int = 0,
    val checkedIn: Boolean = false,
    val checkInTime: String? = null,
    val moodLabels: List<String> = emptyList(),
    val sleepHours: Double? = null,
    val wakeUpTimeLabel: String? = null,
    val completedActivities: List<String> = emptyList(),
    val updatedAtMillis: Long = 0L
)

@Immutable
data class RoutineInsightSummary(
    val observedDaysCount: Int = 0,
    val typicalWakeTime: String? = null,
    val usualMedicationTimings: List<String> = emptyList(),
    val averageWaterGlasses: Double? = null,
    val daysMeetingWaterGoal: Int = 0,
    val meditationSessionsLast7Days: Int = 0,
    val breathingSessionsLast7Days: Int = 0,
    val moodPatternNote: String? = null,
    val positiveHighlights: List<String> = emptyList(),
    val gentleSuggestions: List<String> = emptyList()
)

@Immutable
data class FamilyDailyReport(
    val dateIso: String,
    val hasRecordedActivity: Boolean = false,
    val medicationsTaken: Int = 0,
    val medicationsSkipped: Int = 0,
    val medicationsScheduled: Int = 0,
    val medicationSummaryText: String = "",
    val waterGlasses: Int = 0,
    val waterGoalGlasses: Int = 8,
    val breathingSessions: Int = 0,
    val breathingMinutes: Int = 0,
    val meditationSessions: Int = 0,
    val meditationMinutes: Int = 0,
    val recordedMoods: List<String> = emptyList(),
    val completedActivities: List<String> = emptyList(),
    val pendingOrMissedItems: List<String> = emptyList(),
    val routineObservation: String = "",
    val positiveInsights: List<String> = emptyList(),
    val sharedMemories: List<String> = emptyList(),
    val generatedAtMillis: Long = 0L
)

@Immutable
data class FamilyWeeklyReport(
    val weekId: String,
    val startDateIso: String,
    val endDateIso: String,
    val daysWithRecordedData: Int = 0,
    val moodTrendsSummary: String = "",
    val medicationAdherenceSummary: String = "",
    val waterConsistencySummary: String = "",
    val exerciseSummary: String = "",
    val routineChangesSummary: String = "",
    val positiveImprovements: List<String> = emptyList(),
    val familyAttentionNotes: List<String> = emptyList(),
    val generatedAtMillis: Long = 0L
)

@Immutable
data class SaathiFamilyNotification(
    val id: String,
    val category: String, // missed_meds | mood_shift | low_water | routine_change
    val title: String,
    val message: String,
    val dateIso: String,
    val isRead: Boolean = false,
    val timestampMillis: Long = 0L
)
