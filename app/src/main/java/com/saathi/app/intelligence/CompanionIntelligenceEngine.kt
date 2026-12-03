package com.saathi.app.intelligence

import com.saathi.app.model.FamilyMissionTask
import com.saathi.app.model.FamilyTaskStatus
import com.saathi.app.wellbeing.MedicationDoseStatus
import com.saathi.app.wellbeing.MoodOption
import com.saathi.app.wellbeing.WellbeingState
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.IsoFields
import kotlin.math.roundToInt

/**
 * Pure-Kotlin intelligence layer providing:
 * 1. Relevant-memory retrieval & deduplication (never passing full transcripts).
 * 2. Multi-day routine pattern analysis strictly from genuine historical records.
 * 3. Privacy-enforced Daily and Weekly family reports without fabricated stats.
 * 4. Conservative, non-clinical intelligent family notifications.
 */
object CompanionIntelligenceEngine {

    fun normalizeTopicKey(rawTopic: String, fallbackCategory: MemoryCategory): String {
        val clean = rawTopic.trim().lowercase()
            .replace(Regex("[^a-z0-9\\s]+"), " ")
            .trim()
            .replace(Regex("\\s+"), "_")
            .take(48)
        return clean.ifBlank { fallbackCategory.name.lowercase() }
    }

    /**
     * Deduplicates and updates existing memory matching (category, topicKey) or creates a new item.
     * Respects PrivacySharingSettings by default so private conversations are never auto-exposed.
     */
    fun upsertMemorySmart(
        existing: List<SaathiMemoryItem>,
        incoming: SaathiMemoryItem,
        privacySettings: PrivacySharingSettings
    ): Pair<SaathiMemoryItem, List<SaathiMemoryItem>> {
        val normalizedKey = normalizeTopicKey(incoming.topicKey, incoming.category)
        val match = existing.firstOrNull {
            it.category == incoming.category && it.topicKey.equals(normalizedKey, ignoreCase = true)
        }
        val effectiveShare = if (incoming.shareWithFamily) {
            privacySettings.allowsCategory(incoming.category, incoming.isEmotional)
        } else {
            false
        }
        val nowMs = incoming.updatedAtMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
        val resolved = if (match != null) {
            match.copy(
                fact = incoming.fact.trim(),
                isConfirmed = incoming.isConfirmed || match.isConfirmed,
                isEmotional = incoming.isEmotional || match.isEmotional,
                shareWithFamily = if (incoming.isEmotional && !privacySettings.shareEmotionalInsights) false else effectiveShare,
                source = incoming.source,
                updatedAtMillis = nowMs
            )
        } else {
            incoming.copy(
                topicKey = normalizedKey,
                fact = incoming.fact.trim(),
                shareWithFamily = effectiveShare,
                createdAtMillis = incoming.createdAtMillis.takeIf { it > 0L } ?: nowMs,
                updatedAtMillis = nowMs
            )
        }
        val updatedList = (listOf(resolved) + existing.filterNot { it.id == resolved.id })
            .sortedByDescending { it.updatedAtMillis }
            .take(120)
        return resolved to updatedList
    }

    /**
     * Retrieves only the most relevant memories for a query or topic, keeping prompt size compact.
     */
    fun retrieveRelevantMemories(
        query: String?,
        memories: List<SaathiMemoryItem>,
        categoryFilter: MemoryCategory? = null,
        maxItems: Int = 8
    ): List<SaathiMemoryItem> {
        val filtered = if (categoryFilter != null) {
            memories.filter { it.category == categoryFilter }
        } else {
            memories
        }
        if (filtered.isEmpty()) return emptyList()

        val tokens = query.orEmpty().lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 }
            .toSet()

        val wantsMusic = tokens.any { it in setOf("music", "song", "songs", "play", "sing", "bhajan") }
        val wantsMovie = tokens.any { it in setOf("movie", "movies", "film", "watch", "show") }
        val wantsFood = tokens.any { it in setOf("food", "eat", "meal", "tea", "coffee", "breakfast", "lunch", "dinner") }
        val wantsYesterdayOrConv = tokens.any { it in setOf("yesterday", "remember", "told", "said", "family", "appointment", "doctor", "talk", "visit") }
        val wantsRoutine = tokens.any { it in setOf("wake", "sleep", "routine", "now", "morning", "evening", "medicine", "walk", "do") }

        return filtered
            .sortedByDescending { mem ->
                var score = 0.0
                val haystack = "${mem.topicKey} ${mem.fact}".lowercase()
                tokens.forEach { tok ->
                    if (haystack.contains(tok)) score += 12.0
                }
                if (wantsMusic && (haystack.contains("music") || haystack.contains("song"))) score += 15.0
                if (wantsMovie && (haystack.contains("movie") || haystack.contains("film"))) score += 15.0
                if (wantsFood && (haystack.contains("food") || haystack.contains("tea") || haystack.contains("meal"))) score += 14.0
                if (wantsYesterdayOrConv && mem.category == MemoryCategory.IMPORTANT_CONVERSATIONS) score += 10.0
                if (wantsRoutine && mem.category == MemoryCategory.DAILY_ROUTINE) score += 10.0
                if (mem.isConfirmed) score += 4.0
                // Gentle recency preference
                score += (mem.updatedAtMillis / 1_000_000_000_000.0).coerceIn(0.0, 2.0)
                score
            }
            .take(maxItems.coerceIn(1, 20))
    }

    /**
     * Derives observed multi-day routine intelligence solely from genuine recorded data.
     */
    fun analyzeRoutine(
        snapshots: List<DailyWellbeingSnapshot>,
        wellbeing: WellbeingState,
        todayIso: String
    ): RoutineInsightSummary {
        val sortedDays = snapshots
            .filter { it.dateIso <= todayIso }
            .sortedByDescending { it.dateIso }
            .take(14)
        val recent7 = sortedDays.take(7)

        val wakeTimes = sortedDays.mapNotNull { it.wakeUpTimeLabel?.takeIf { t -> t.isNotBlank() } }
            .ifEmpty { wellbeing.sleepHistory.mapNotNull { it.wakeUpTimeLabel?.takeIf { t -> t.isNotBlank() } } }
        val typicalWake = if (wakeTimes.size >= 2) {
            wakeTimes.groupingBy { it.lowercase() }.eachCount().maxByOrNull { it.value }?.key
                ?.let { key -> wakeTimes.firstOrNull { it.equals(key, ignoreCase = true) } }
        } else {
            null
        }

        val medTimings = wellbeing.medications
            .map { "${it.name} (${it.timeSlotLabel})" }
            .distinct()

        val recordedWaterDays = sortedDays.filter { it.waterGlasses > 0 }
        val avgWater = if (recordedWaterDays.size >= 2) {
            val rawAvg = recordedWaterDays.map { it.waterGlasses }.average()
            (rawAvg * 10.0).roundToInt() / 10.0
        } else {
            null
        }
        val goalDays = sortedDays.count { it.waterGlasses >= it.waterGoalGlasses }

        val medSessions7 = recent7.sumOf { it.meditationSessions }
        val breathSessions7 = recent7.sumOf { it.breathingSessions }

        // Mood pattern strictly requires >= 3 recorded moods over history (no 1-day speculation)
        val allRecentMoods = wellbeing.moodHistory.take(10).map { it.mood }
        val moodPattern = if (allRecentMoods.size >= 3) {
            val top = allRecentMoods.groupingBy { it }.eachCount().maxByOrNull { it.value }
            if (top != null && top.value >= 2) {
                "Mostly ${top.key} across ${allRecentMoods.size} recent check-ins"
            } else {
                "Mixed moods recorded across ${allRecentMoods.size} recent check-ins"
            }
        } else {
            null
        }

        val highlights = mutableListOf<String>()
        if (goalDays >= 2) {
            highlights += "Met hydration target on $goalDays of the last ${sortedDays.size} days."
        }
        if (medSessions7 > 0 || breathSessions7 > 0) {
            highlights += "Completed $medSessions7 meditation and $breathSessions7 breathing sessions this week."
        }

        val suggestions = mutableListOf<String>()
        if (avgWater != null && avgWater < 5.0) {
            suggestions += "Water intake averages $avgWater glasses on recorded days; gentle reminders may help."
        }

        return RoutineInsightSummary(
            observedDaysCount = sortedDays.size,
            typicalWakeTime = typicalWake,
            usualMedicationTimings = medTimings,
            averageWaterGlasses = avgWater,
            daysMeetingWaterGoal = goalDays,
            meditationSessionsLast7Days = medSessions7,
            breathingSessionsLast7Days = breathSessions7,
            moodPatternNote = moodPattern,
            positiveHighlights = highlights,
            gentleSuggestions = suggestions
        )
    }

    /**
     * Builds today's (or any specific date's) snapshot strictly from real WellbeingState & check-in.
     */
    fun buildDailySnapshot(
        dateIso: String,
        wellbeing: WellbeingState,
        checkedInToday: Boolean,
        checkInTime: String?,
        existingSnapshot: DailyWellbeingSnapshot? = null
    ): DailyWellbeingSnapshot {
        val isWaterToday = wellbeing.waterDateIso == dateIso
        val isExToday = wellbeing.exerciseDateIso == dateIso
        val medsTaken = wellbeing.medications.count { it.isTakenOn(dateIso) }
        val medsSkipped = wellbeing.medications.count { it.isSkippedOn(dateIso) }
        val moodsOnDate = wellbeing.moodHistory.filter { it.dateIso == dateIso }.map { it.mood }
        val sleepOnDate = wellbeing.sleepHistory.firstOrNull { it.dateIso == dateIso }
        val activitiesOnDate = wellbeing.activityLogs.filter { it.dateIso == dateIso }.map { it.title }

        return DailyWellbeingSnapshot(
            dateIso = dateIso,
            waterGlasses = if (isWaterToday) wellbeing.waterGlassesToday else (existingSnapshot?.waterGlasses ?: 0),
            waterGoalGlasses = wellbeing.waterGoalGlasses,
            breathingMinutes = if (isExToday) wellbeing.breathingMinutesToday else (existingSnapshot?.breathingMinutes ?: 0),
            breathingSessions = if (isExToday) wellbeing.breathingSessionsToday else (existingSnapshot?.breathingSessions ?: 0),
            meditationMinutes = if (isExToday) wellbeing.meditationMinutesToday else (existingSnapshot?.meditationMinutes ?: 0),
            meditationSessions = if (isExToday) wellbeing.meditationSessionsToday else (existingSnapshot?.meditationSessions ?: 0),
            medicationsTaken = medsTaken,
            medicationsSkipped = medsSkipped,
            medicationsScheduled = wellbeing.medications.size,
            checkedIn = checkedInToday || (existingSnapshot?.checkedIn == true),
            checkInTime = checkInTime ?: existingSnapshot?.checkInTime,
            moodLabels = moodsOnDate.ifEmpty { existingSnapshot?.moodLabels.orEmpty() },
            sleepHours = sleepOnDate?.hoursSlept ?: existingSnapshot?.sleepHours,
            wakeUpTimeLabel = sleepOnDate?.wakeUpTimeLabel ?: existingSnapshot?.wakeUpTimeLabel,
            completedActivities = activitiesOnDate.ifEmpty { existingSnapshot?.completedActivities.orEmpty() },
            updatedAtMillis = System.currentTimeMillis()
        )
    }

    /**
     * Generates a factual Daily Report strictly respecting Grandpa's privacy permissions.
     */
    fun buildDailyReport(
        dateIso: String,
        snapshot: DailyWellbeingSnapshot,
        wellbeing: WellbeingState,
        familyMissions: List<FamilyMissionTask>,
        memories: List<SaathiMemoryItem>,
        routine: RoutineInsightSummary,
        privacy: PrivacySharingSettings
    ): FamilyDailyReport {
        val medsScheduled = wellbeing.medications.size
        val medText = when {
            !privacy.shareWellbeingSummary -> "Private (hidden by senior's preference)"
            medsScheduled == 0 -> "No medications configured"
            else -> "${snapshot.medicationsTaken} taken, ${snapshot.medicationsSkipped} skipped of $medsScheduled scheduled"
        }

        val pendingItems = mutableListOf<String>()
        if (privacy.shareWellbeingSummary) {
            wellbeing.medications.forEach { med ->
                val st = med.statusOn(dateIso)
                if (st == MedicationDoseStatus.UPCOMING || st == MedicationDoseStatus.MISSED) {
                    pendingItems += "${med.name} (${med.timeSlotLabel}) — ${st.displayLabel}"
                }
            }
        }
        if (privacy.shareDailyRoutine) {
            familyMissions.filter { it.status == FamilyTaskStatus.PENDING && it.isDueTodayOrBefore(dateIso) }
                .forEach { task -> pendingItems += "Task pending: ${task.title}" }
        }

        val completedList = mutableListOf<String>()
        if (privacy.shareDailyRoutine) {
            if (snapshot.checkedIn) {
                completedList += "Daily check-in${snapshot.checkInTime?.let { " at $it" } ?: ""}"
            }
            snapshot.completedActivities.forEach { completedList += it }
            familyMissions.filter { it.status == FamilyTaskStatus.COMPLETED && (it.scheduledDate.isBlank() || it.scheduledDate == dateIso) }
                .forEach { completedList += "Completed task: ${it.title}" }
        }

        val sharedMems = memories.filter { mem ->
            mem.shareWithFamily && privacy.allowsCategory(mem.category, mem.isEmotional)
        }.take(6).map { it.fact }

        val positives = mutableListOf<String>()
        if (privacy.shareWellbeingSummary) {
            if (snapshot.waterGlasses >= snapshot.waterGoalGlasses && snapshot.waterGoalGlasses > 0) {
                positives += "Reached daily water target (${snapshot.waterGlasses}/${snapshot.waterGoalGlasses} glasses)."
            } else if (snapshot.waterGlasses > 0) {
                positives += "Logged ${snapshot.waterGlasses}/${snapshot.waterGoalGlasses} glasses of water today."
            }
            if (medsScheduled > 0 && snapshot.medicationsTaken == medsScheduled) {
                positives += "All $medsScheduled scheduled medications marked as taken."
            }
            if (snapshot.meditationSessions > 0 || snapshot.breathingSessions > 0) {
                positives += "Completed ${snapshot.breathingSessions} breathing & ${snapshot.meditationSessions} meditation session(s)."
            }
        }

        val routineNote = when {
            !privacy.shareDailyRoutine -> "Routine details are private."
            routine.typicalWakeTime != null -> "Usual morning wake time around ${routine.typicalWakeTime}."
            snapshot.wakeUpTimeLabel != null -> "Woke up around ${snapshot.wakeUpTimeLabel} today."
            else -> ""
        }

        val hasActivity = snapshot.checkedIn ||
            snapshot.waterGlasses > 0 ||
            snapshot.breathingSessions > 0 ||
            snapshot.meditationSessions > 0 ||
            snapshot.medicationsTaken > 0 ||
            snapshot.medicationsSkipped > 0 ||
            medsScheduled > 0 ||
            pendingItems.isNotEmpty() ||
            snapshot.moodLabels.isNotEmpty() ||
            completedList.isNotEmpty() ||
            sharedMems.isNotEmpty()

        return FamilyDailyReport(
            dateIso = dateIso,
            hasRecordedActivity = hasActivity,
            medicationsTaken = if (privacy.shareWellbeingSummary) snapshot.medicationsTaken else 0,
            medicationsSkipped = if (privacy.shareWellbeingSummary) snapshot.medicationsSkipped else 0,
            medicationsScheduled = if (privacy.shareWellbeingSummary) medsScheduled else 0,
            medicationSummaryText = medText,
            waterGlasses = if (privacy.shareWellbeingSummary) snapshot.waterGlasses else 0,
            waterGoalGlasses = snapshot.waterGoalGlasses,
            breathingSessions = if (privacy.shareWellbeingSummary) snapshot.breathingSessions else 0,
            breathingMinutes = if (privacy.shareWellbeingSummary) snapshot.breathingMinutes else 0,
            meditationSessions = if (privacy.shareWellbeingSummary) snapshot.meditationSessions else 0,
            meditationMinutes = if (privacy.shareWellbeingSummary) snapshot.meditationMinutes else 0,
            recordedMoods = if (privacy.shareWellbeingSummary && privacy.shareEmotionalInsights) snapshot.moodLabels else emptyList(),
            completedActivities = completedList,
            pendingOrMissedItems = pendingItems,
            routineObservation = routineNote,
            positiveInsights = positives,
            sharedMemories = sharedMems,
            generatedAtMillis = System.currentTimeMillis()
        )
    }

    /**
     * Generates a 7-day Weekly Report strictly from genuine historical DailyWellbeingSnapshots.
     */
    fun buildWeeklyReport(
        endDateIso: String,
        snapshots: List<DailyWellbeingSnapshot>,
        wellbeing: WellbeingState,
        routine: RoutineInsightSummary,
        privacy: PrivacySharingSettings
    ): FamilyWeeklyReport {
        val endDate = runCatching { LocalDate.parse(endDateIso) }.getOrElse { LocalDate.now() }
        val startDate = endDate.minusDays(6)
        val startIso = startDate.toString()
        val weekNum = endDate.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
        val weekYear = endDate.get(IsoFields.WEEK_BASED_YEAR)
        val weekId = "$weekYear-W${weekNum.toString().padStart(2, '0')}"

        val windowSnapshots = snapshots.filter { it.dateIso in startIso..endDateIso }
            .sortedBy { it.dateIso }

        val recordedDays = windowSnapshots.count {
            it.checkedIn || it.waterGlasses > 0 || it.medicationsTaken > 0 ||
                it.medicationsSkipped > 0 || it.medicationsScheduled > 0 ||
                it.breathingSessions > 0 || it.meditationSessions > 0 || it.moodLabels.isNotEmpty()
        }

        val moodSummary = when {
            !privacy.shareWellbeingSummary || !privacy.shareEmotionalInsights ->
                "Mood details are private per senior's sharing preference."
            wellbeing.moodHistory.none { it.dateIso in startIso..endDateIso } ->
                "No mood check-ins recorded this week."
            else -> {
                val weekMoods = wellbeing.moodHistory.filter { it.dateIso in startIso..endDateIso }
                val topCounts = weekMoods.groupingBy { it.mood }.eachCount()
                    .entries.sortedByDescending { it.value }
                    .joinToString(", ") { "${it.key} (${it.value})" }
                "Recorded ${weekMoods.size} mood check-in(s): $topCounts."
            }
        }

        val medSummary = when {
            !privacy.shareWellbeingSummary -> "Medication adherence is private."
            wellbeing.medications.isEmpty() -> "No scheduled medications recorded."
            windowSnapshots.sumOf { it.medicationsScheduled } == 0 ->
                "No medication logs recorded yet this week."
            else -> {
                val taken = windowSnapshots.sumOf { it.medicationsTaken }
                val skipped = windowSnapshots.sumOf { it.medicationsSkipped }
                val totalSched = windowSnapshots.sumOf { it.medicationsScheduled }
                "Across ${windowSnapshots.size} recorded day(s): $taken taken, $skipped skipped out of $totalSched scheduled doses."
            }
        }

        val waterDays = windowSnapshots.filter { it.waterGlasses > 0 }
        val waterSummary = when {
            !privacy.shareWellbeingSummary -> "Water intake details are private."
            waterDays.isEmpty() -> "No water intake recorded this week."
            else -> {
                val avg = ((waterDays.map { it.waterGlasses }.average()) * 10.0).roundToInt() / 10.0
                val metGoal = waterDays.count { it.waterGlasses >= it.waterGoalGlasses }
                "Logged on ${waterDays.size} day(s): average $avg glasses/day ($metGoal day(s) met target)."
            }
        }

        val totalBreathSess = windowSnapshots.sumOf { it.breathingSessions }
        val totalBreathMin = windowSnapshots.sumOf { it.breathingMinutes }
        val totalMedSess = windowSnapshots.sumOf { it.meditationSessions }
        val totalMedMin = windowSnapshots.sumOf { it.meditationMinutes }
        val exerciseSummary = when {
            !privacy.shareWellbeingSummary -> "Exercise activity is private."
            totalBreathSess == 0 && totalMedSess == 0 -> "No breathing or meditation sessions logged this week."
            else -> "$totalBreathSess breathing session(s) ($totalBreathMin min) and $totalMedSess meditation session(s) ($totalMedMin min)."
        }

        val routineSummary = if (!privacy.shareDailyRoutine) {
            "Routine observations are private."
        } else {
            routine.typicalWakeTime?.let { "Consistent morning routine observed around $it." }
                ?: if (recordedDays == 0) "Not enough historical records yet to identify weekly routine changes."
                else "Tracked activity across $recordedDays day(s) this week."
        }

        val improvements = mutableListOf<String>()
        if (privacy.shareWellbeingSummary) {
            improvements.addAll(routine.positiveHighlights)
        }

        val attentionNotes = mutableListOf<String>()
        if (privacy.shareWellbeingSummary) {
            attentionNotes.addAll(routine.gentleSuggestions)
            val totalSkipped = windowSnapshots.sumOf { it.medicationsSkipped }
            if (totalSkipped >= 2) {
                attentionNotes += "$totalSkipped scheduled dose(s) marked skipped this week."
            }
        }

        return FamilyWeeklyReport(
            weekId = weekId,
            startDateIso = startIso,
            endDateIso = endDateIso,
            daysWithRecordedData = recordedDays,
            moodTrendsSummary = moodSummary,
            medicationAdherenceSummary = medSummary,
            waterConsistencySummary = waterSummary,
            exerciseSummary = exerciseSummary,
            routineChangesSummary = routineSummary,
            positiveImprovements = improvements,
            familyAttentionNotes = attentionNotes,
            generatedAtMillis = System.currentTimeMillis()
        )
    }

    /**
     * Generates intelligent, conservative, non-clinical notifications for meaningful multi-event patterns.
     */
    fun evaluateFamilyNotifications(
        dateIso: String,
        snapshots: List<DailyWellbeingSnapshot>,
        wellbeing: WellbeingState,
        prefs: FamilyNotificationPreferences,
        privacy: PrivacySharingSettings,
        existingIds: Set<String>
    ): List<SaathiFamilyNotification> {
        val alerts = mutableListOf<SaathiFamilyNotification>()
        val nowMs = System.currentTimeMillis()

        // 1. Repeated missed/skipped medication confirmations (never fires on a single isolated miss unless threshold=1)
        if (prefs.notifyRepeatedMissedMeds && privacy.shareWellbeingSummary) {
            val recent3Days = snapshots.sortedByDescending { it.dateIso }.take(3)
            val skippedOrMissedRecent = recent3Days.sumOf { it.medicationsSkipped } +
                wellbeing.medications.count { it.statusOn(dateIso) == MedicationDoseStatus.MISSED }
            val notifId = "med_pattern_$dateIso"
            if (skippedOrMissedRecent >= prefs.missedMedThresholdCount && notifId !in existingIds) {
                alerts += SaathiFamilyNotification(
                    id = notifId,
                    category = "missed_meds",
                    title = "Medication schedule reminder may help",
                    message = "$skippedOrMissedRecent scheduled medication confirmation(s) were skipped or missed recently. A gentle check-in call may be helpful.",
                    dateIso = dateIso,
                    timestampMillis = nowMs
                )
            }
        }

        // 2. Persistent low water intake streak
        if (prefs.notifyLowWaterHabit && privacy.shareWellbeingSummary) {
            val recentWaterDays = snapshots.sortedByDescending { it.dateIso }
                .take(prefs.lowWaterStreakDays)
                .filter { it.waterGlasses > 0 && it.waterGlasses <= (it.waterGoalGlasses / 2).coerceAtLeast(3) }
            val notifId = "low_water_$dateIso"
            if (recentWaterDays.size >= prefs.lowWaterStreakDays && notifId !in existingIds) {
                alerts += SaathiFamilyNotification(
                    id = notifId,
                    category = "low_water",
                    title = "Consistent low water intake noted",
                    message = "Recorded water intake has been below half the daily goal across ${recentWaterDays.size} recent logged days.",
                    dateIso = dateIso,
                    timestampMillis = nowMs
                )
            }
        }

        // 3. Persistent emotional mood pattern (only shared if emotional insights permission is enabled!)
        if (prefs.notifyPersistentMoodShift && privacy.shareWellbeingSummary && privacy.shareEmotionalInsights) {
            val recentMoods = wellbeing.moodHistory.take(prefs.moodShiftStreakCount)
            val lowMoodSet = setOf(MoodOption.LONELY.label, MoodOption.WORRIED.label, MoodOption.TIRED.label, MoodOption.UNWELL.label)
            val notifId = "mood_pattern_$dateIso"
            if (recentMoods.size >= prefs.moodShiftStreakCount &&
                recentMoods.all { it.mood in lowMoodSet } &&
                notifId !in existingIds
            ) {
                val summaryMood = recentMoods.first().mood.lowercase()
                alerts += SaathiFamilyNotification(
                    id = notifId,
                    category = "mood_shift",
                    title = "Recent mood pattern noticed",
                    message = "Recent Wellbeing mood check-ins have consistently noted feeling $summaryMood or low-energy. A warm family chat could brighten the day.",
                    dateIso = dateIso,
                    timestampMillis = nowMs
                )
            }
        }

        return alerts
    }
}
