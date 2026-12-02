package com.saathi.app.model

import androidx.compose.runtime.Immutable
import java.time.LocalDate

enum class FamilyTaskStatus(val firestoreValue: String) {
    PENDING("PENDING"),
    COMPLETED("COMPLETED"),
    SKIPPED("SKIPPED");

    companion object {
        fun fromRaw(raw: String?): FamilyTaskStatus =
            entries.firstOrNull { it.firestoreValue.equals(raw?.trim(), ignoreCase = true) }
                ?: PENDING
    }
}

@Immutable
data class FamilyMissionTask(
    val id: String,
    val elderlyUid: String,
    val title: String,
    val description: String = "",
    val source: String = "FAMILY",
    val createdBy: String = "",
    val status: FamilyTaskStatus = FamilyTaskStatus.PENDING,
    val createdAtMillis: Long = 0L,
    val scheduledDate: String = LocalDate.now().toString(),
    val scheduledTimeLabel: String = "",
    val completedAtMillis: Long? = null,
    val skippedAtMillis: Long? = null
) {
    fun isOverdueOn(todayIso: String): Boolean =
        status == FamilyTaskStatus.PENDING &&
            scheduledDate.isNotBlank() &&
            scheduledDate < todayIso

    fun isDueTodayOrBefore(todayIso: String): Boolean =
        scheduledDate.isBlank() || scheduledDate <= todayIso

    fun isUpcomingAfter(todayIso: String): Boolean =
        status == FamilyTaskStatus.PENDING &&
            scheduledDate.isNotBlank() &&
            scheduledDate > todayIso
}
