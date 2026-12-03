package com.saathi.app.ai

import com.saathi.app.data.models.BackendUserRole
import com.saathi.app.intelligence.CompanionIntelligenceEngine
import com.saathi.app.intelligence.MemoryCategory
import com.saathi.app.model.AppLanguage
import com.saathi.app.model.CloseContact
import com.saathi.app.state.SaathiUiState
import com.saathi.app.state.SaathiViewModel
import com.saathi.app.wellbeing.MoodOption
import com.saathi.app.wellbeing.RecordSource
import com.saathi.app.wellbeing.ReminderRecurrence
import com.saathi.app.wellbeing.ReminderTimeParseResult
import com.saathi.app.wellbeing.ReminderTimeParser
import com.saathi.app.wellbeing.WellbeingExerciseType
import java.time.LocalDate

fun interface SaathiTool {
    suspend fun execute(parameters: Map<String, Any>): SaathiToolResult
}

data class SaathiToolResult(
    val success: Boolean,
    val result: String? = null,
    val error: String? = null
) {
    companion object {
        fun success(result: String): SaathiToolResult = SaathiToolResult(success = true, result = result, error = null)
        fun failure(error: String): SaathiToolResult = SaathiToolResult(success = false, result = null, error = error)
    }
}

/**
 * Validated Tool registry & offline/text fallback dispatcher for Saathi Companion (Gemini Live API).
 * Shares the exact same repositories, persistence, and notification scheduler as Digital Wellbeing.
 */
class AssistantToolHandler(
    private val saathiViewModel: SaathiViewModel,
    private val onDialPhone: (CloseContact) -> Unit,
    private val onNavigateToContacts: () -> Unit,
    private val onNavigateToWellbeing: () -> Unit,
    private val onNavigateToDigitalGuard: () -> Unit,
    private val onNavigateToSos: () -> Unit,
    private val onUiFeedback: (offerSos: Boolean, pendingCall: CloseContact?, banner: String?) -> Unit
) {

    private val registeredTools: Map<String, SaathiTool> by lazy { buildClientTools() }
    private val idempotencyLock = Any()
    private val recentIdempotentExecutions = LinkedHashMap<String, Pair<Long, SaathiToolResult>>()

    private val idempotentReplayTools = setOf(
        "markMedicationTaken", "mark_medication_taken",
        "skipMedicationDose", "skip_medication_dose",
        "recordMood", "record_mood_checkin",
        "recordSleep", "record_sleep_log",
        "recordActivity",
        "recordWaterIntake", "record_water_intake"
    )

    suspend fun executeFunctionCall(name: String, args: Map<String, Any>): SaathiToolResult {
        val tool = registeredTools[name]
            ?: return SaathiToolResult.failure(errorJson("Unknown application tool '$name'."))

        if (name in idempotentReplayTools) {
            val signature = "$name:${args.entries.sortedBy { it.key }.joinToString("|") { "${it.key}=${it.value}" }}"
            val nowMs = System.currentTimeMillis()
            synchronized(idempotencyLock) {
                val cached = recentIdempotentExecutions[signature]
                if (cached != null && (nowMs - cached.first) <= 30_000L) {
                    return cached.second
                }
            }
            val fresh = tool.execute(args)
            val body = fresh.result.orEmpty()
            val isRealSave = fresh.success &&
                !body.contains("\"needsClarification\":true") &&
                !body.contains("\"requiresConfirmation\":true")
            if (isRealSave) {
                synchronized(idempotencyLock) {
                    if (recentIdempotentExecutions.size >= 40) {
                        val oldestKey = recentIdempotentExecutions.keys.firstOrNull()
                        if (oldestKey != null) recentIdempotentExecutions.remove(oldestKey)
                    }
                    recentIdempotentExecutions[signature] = nowMs to fresh
                }
            }
            return fresh
        }

        return tool.execute(args)
    }

    fun buildClientTools(): Map<String, SaathiTool> {
        val getMedSchedule = tool { _ -> handleGetMedicationSchedule() }
        val getTodaysStatus = tool { _ -> handleGetTodaysMedicationStatus() }
        val markTaken = tool { params -> handleMarkMedicationTaken(params) }
        val skipDose = tool { params -> handleSkipMedicationDose(params) }
        val createMedRem = tool { params -> handleCreateMedicationReminder(params) }
        val createActivityRem = tool { params -> handleCreateScheduledReminder(params, category = "activity") }
        val createAppointmentRem = tool { params -> handleCreateScheduledReminder(params, category = "appointment") }
        val getReminders = tool { _ -> handleGetUpcomingReminders() }
        val cancelRem = tool { params -> handleCancelReminder(params) }
        val updateRem = tool { params -> handleUpdateReminder(params) }
        val recMood = tool { params -> handleRecordMood(params) }
        val recSleep = tool { params -> handleRecordSleep(params) }
        val recActivity = tool { params -> handleRecordActivity(params) }
        val recWater = tool { params -> handleRecordWater(params) }
        val startBreath = tool { params -> handleStartExercise(WellbeingExerciseType.BREATHING, params) }
        val startMed = tool { params -> handleStartExercise(WellbeingExerciseType.MEDITATION, params) }
        val summary = tool { _ -> handleGetWellbeingSummary() }
        val dailySpark = tool { params -> handleGetDailySparkMission(params) }
        val savePreference = tool { params -> handleSaveElderlyPreference(params) }
        val saveMemory = tool { params -> handleSaveCompanionMemory(params) }
        val recallMemories = tool { params -> handleRecallCompanionMemories(params) }
        val routineInsights = tool { _ -> handleGetRoutineInsights() }

        return mapOf(
            // Exact Section 4 required tool names + Daily Sparks + Persistent Memory & Routine tools
            "getDailySparkMission" to dailySpark,
            "saveElderlyPreference" to savePreference,
            "saveCompanionMemory" to saveMemory,
            "save_companion_memory" to saveMemory,
            "recallCompanionMemories" to recallMemories,
            "recall_companion_memories" to recallMemories,
            "getRoutineInsights" to routineInsights,
            "get_routine_insights" to routineInsights,
            "createMedicationReminder" to createMedRem,
            "getMedicationSchedule" to getMedSchedule,
            "getTodaysMedicationStatus" to getTodaysStatus,
            "markMedicationTaken" to markTaken,
            "skipMedicationDose" to skipDose,
            "getUpcomingReminders" to getReminders,
            "cancelReminder" to cancelRem,
            "updateReminder" to updateRem,
            "recordMood" to recMood,
            "recordSleep" to recSleep,
            "recordActivity" to recActivity,
            "recordWaterIntake" to recWater,
            "createActivityReminder" to createActivityRem,
            "createAppointmentReminder" to createAppointmentRem,
            "startMeditation" to startMed,
            "startBreathingExercise" to startBreath,
            "getWellbeingSummary" to summary,
            // Snake_case aliases + Family & Safety tools sharing identical implementations
            "get_medication_schedule" to getMedSchedule,
            "mark_medication_taken" to markTaken,
            "skip_medication_dose" to skipDose,
            "record_mood_checkin" to recMood,
            "record_sleep_log" to recSleep,
            "record_water_intake" to recWater,
            "start_breathing_exercise" to startBreath,
            "start_meditation_session" to startMed,
            "get_wellbeing_summary" to summary,
            "create_reminder" to createMedRem,
            "get_reminders" to getReminders,
            "manage_reminder" to tool { params ->
                val action = params.stringArg("action").lowercase()
                if (action == "cancel") handleCancelReminder(params) else handleUpdateReminder(params)
            },
            "get_family_contacts" to tool { _ -> handleGetFamilyContacts() },
            "initiate_family_call" to tool { params -> handleInitiateFamilyCall(params) },
            "open_sos_emergency" to tool { _ -> handleOpenSosEmergency() },
            "open_app_section" to tool { params -> handleOpenAppSection(params) }
        )
    }

    fun geminiFunctionDeclarations(): List<Map<String, Any>> = listOf(
        fnDecl(
            name = "createMedicationReminder",
            description = "Create and schedule a persistent medication reminder in Digital Wellbeing and Android AlarmManager ONLY after medicine name, AM/PM time, recurrence, and explicit user confirmation are obtained.",
            props = mapOf(
                "medicationName" to strProp("Exact medicine name."),
                "dosage" to strProp("Optional dosage for a newly named medicine only (e.g. 1 tablet)."),
                "time" to strProp("Scheduled time with explicit AM or PM (e.g. 5:30 PM or 07:30 AM)."),
                "recurrence" to strProp("Must be Daily or Once."),
                "instructions" to strProp("Optional instruction note (e.g. after food)."),
                "confirmed" to boolProp("Must be true only after the user explicitly confirmed saving this reminder.")
            ),
            required = listOf("medicationName", "time", "confirmed")
        ),
        fnDecl("getMedicationSchedule", "Read the user's configured medications and scheduled reminder times."),
        fnDecl("getTodaysMedicationStatus", "Check which medicines today are Taken, Skipped, Missed, or Upcoming."),
        fnDecl(
            name = "markMedicationTaken",
            description = "Mark a medication dose as Taken today. Never invoke unless the user explicitly confirmed taking it.",
            props = mapOf(
                "medicationName" to strProp("Medicine name."),
                "reminderId" to strProp("Optional reminder ID."),
                "confirmed" to boolProp("Must be true only after explicit user confirmation.")
            ),
            required = listOf("medicationName", "confirmed")
        ),
        fnDecl(
            name = "skipMedicationDose",
            description = "Mark a scheduled medication dose as Skipped today when explicitly requested and confirmed.",
            props = mapOf(
                "medicationName" to strProp("Medicine name."),
                "reminderId" to strProp("Optional reminder ID."),
                "reason" to strProp("Optional reason for skipping."),
                "confirmed" to boolProp("Must be true only after user confirmation.")
            ),
            required = listOf("medicationName", "confirmed")
        ),
        fnDecl("getUpcomingReminders", "List active upcoming medication, activity, and appointment reminders."),
        fnDecl(
            name = "cancelReminder",
            description = "Cancel and unschedule an existing reminder after confirmation.",
            props = mapOf(
                "reminderId" to strProp("Reminder ID if known."),
                "title" to strProp("Reminder or medicine title."),
                "confirmed" to boolProp("Must be true after explicit user confirmation.")
            ),
            required = listOf("title", "confirmed")
        ),
        fnDecl(
            name = "updateReminder",
            description = "Update scheduled time, title, or recurrence of an existing reminder after confirmation. Never changes medical dosage or instructions.",
            props = mapOf(
                "reminderId" to strProp("Reminder ID if known."),
                "title" to strProp("Existing reminder or medicine title."),
                "newTime" to strProp("New time with AM/PM (e.g. 6:30 PM)."),
                "newTitle" to strProp("Optional updated title for non-medical reminders."),
                "recurrence" to strProp("Daily or Once."),
                "confirmed" to boolProp("Must be true after explicit user confirmation.")
            ),
            required = listOf("title", "confirmed")
        ),
        fnDecl(
            name = "recordMood",
            description = "Record the elderly user's mood check-in in Digital Wellbeing after confirmation.",
            props = mapOf(
                "mood" to strProp("One of: happy, calm, neutral, sad, anxious."),
                "note" to strProp("Optional short note."),
                "confirmed" to boolProp("Must be true after user confirmation.")
            ),
            required = listOf("mood", "confirmed")
        ),
        fnDecl(
            name = "recordSleep",
            description = "Record sleep duration, bedtime, or wake-up time in Digital Wellbeing after confirmation.",
            props = mapOf(
                "hours" to numProp("Sleep duration in hours (e.g. 7.5)."),
                "wakeTime" to strProp("Wake-up time e.g. 7:00 AM."),
                "bedTime" to strProp("Bedtime."),
                "quality" to strProp("One of: Good, Okay, Poor."),
                "note" to strProp("Optional note."),
                "confirmed" to boolProp("Must be true after user confirmation.")
            ),
            required = listOf("confirmed")
        ),
        fnDecl(
            name = "recordActivity",
            description = "Record exercise activity or a daily health/family note in Digital Wellbeing after confirmation.",
            props = mapOf(
                "activity" to strProp("Activity or daily note e.g. Morning walk or Visited daughter."),
                "durationMinutes" to intProp("Optional duration in minutes."),
                "note" to strProp("Optional note."),
                "confirmed" to boolProp("Must be true after user confirmation.")
            ),
            required = listOf("activity", "confirmed")
        ),
        fnDecl(
            name = "recordWaterIntake",
            description = "Record today's water intake in glasses in Digital Wellbeing after confirmation.",
            props = mapOf(
                "glasses" to intProp("Number of glasses (integer >= 1)."),
                "mode" to strProp("Either set (total count today) or add (increment)."),
                "confirmed" to boolProp("Must be true after user confirmation.")
            ),
            required = listOf("glasses", "mode", "confirmed")
        ),
        fnDecl(
            name = "createActivityReminder",
            description = "Create and schedule an exercise or activity reminder in Digital Wellbeing and Android AlarmManager.",
            props = mapOf(
                "title" to strProp("Activity title e.g. Morning Walk."),
                "time" to strProp("Scheduled time with explicit AM or PM."),
                "recurrence" to strProp("Daily or Once."),
                "instructions" to strProp("Optional instructions."),
                "confirmed" to boolProp("Must be true after user confirmation.")
            ),
            required = listOf("title", "time", "confirmed")
        ),
        fnDecl(
            name = "createAppointmentReminder",
            description = "Create and schedule a doctor appointment reminder in Digital Wellbeing and Android AlarmManager.",
            props = mapOf(
                "title" to strProp("Appointment title."),
                "time" to strProp("Scheduled time with explicit AM or PM."),
                "date" to strProp("Optional ISO date YYYY-MM-DD."),
                "recurrence" to strProp("Once or Daily."),
                "instructions" to strProp("Doctor or clinic instructions."),
                "confirmed" to boolProp("Must be true after user confirmation.")
            ),
            required = listOf("title", "time", "confirmed")
        ),
        fnDecl(
            name = "startMeditation",
            description = "Open and start a guided meditation session on the Digital Wellbeing screen.",
            props = mapOf("durationMinutes" to intProp("Duration in minutes (1 to 30, default 5)."))
        ),
        fnDecl(
            name = "startBreathingExercise",
            description = "Open and start a guided breathing exercise on the Digital Wellbeing screen.",
            props = mapOf("durationMinutes" to intProp("Duration in minutes (1 to 30, default 5)."))
        ),
        fnDecl("getWellbeingSummary", "Read current Digital Wellbeing summary (medications, water, mood, sleep, reminders)."),
        fnDecl("get_family_contacts", "List the elderly user's permitted Close Contacts."),
        fnDecl(
            name = "initiate_family_call",
            description = "Request calling a Close Contact. Ask confirmation unless confirmed=true.",
            props = mapOf(
                "contact_name" to strProp("Name or relationship of the contact."),
                "confirmed" to boolProp("true only after the user explicitly confirmed calling.")
            ),
            required = listOf("contact_name", "confirmed")
        ),
        fnDecl(
            name = "open_sos_emergency",
            description = "Highlight and offer the SOS emergency alert screen if urgent distress is expressed.",
            props = mapOf("reason" to strProp("Urgent distress summary."))
        ),
        fnDecl(
            name = "open_app_section",
            description = "Navigate to an app section (Wellbeing, Family, Reminders, Location, Contacts).",
            props = mapOf("section" to strProp("One of: Wellbeing, Family, Reminders, Location, Contacts.")),
            required = listOf("section")
        ),
        fnDecl(
            name = "getDailySparkMission",
            description = "Get or rotate a personalized, safe Daily Spark activity mission based on saved interests, social comfort, dislikes, avoided items, and recent history.",
            props = mapOf(
                "action" to strProp("One of: get, skip, another.")
            )
        ),
        fnDecl(
            name = "saveElderlyPreference",
            description = "Save a newly discovered interest, social comfort preference, preferred time, or activity to avoid ONLY after explicitly asking permission.",
            props = mapOf(
                "preference" to strProp("Interest key/label or activity name."),
                "category" to strProp("One of: interest, social, time, dislike, avoid."),
                "confirmed" to boolProp("Must be true only after the user explicitly agreed to save it.")
            ),
            required = listOf("preference", "confirmed")
        ),
        fnDecl(
            name = "saveCompanionMemory",
            description = "Save or update a meaningful fact across conversations (personal preference, daily habit/routine, important life event, or wellbeing pattern). Skip trivial chatter.",
            props = mapOf(
                "category" to strProp("One of: PERSONAL_PREFERENCES, DAILY_ROUTINE, IMPORTANT_CONVERSATIONS, WELLBEING_PATTERNS."),
                "topicKey" to strProp("Short topic identifier for updating existing facts (e.g. favorite_music, morning_walk, family_visit)."),
                "fact" to strProp("Meaningful concise fact in plain language."),
                "isConfirmed" to boolProp("true if explicitly stated or confirmed; false if gently inferred."),
                "isEmotional" to boolProp("true if emotional insight (private by default unless Grandpa shares it).")
            ),
            required = listOf("category", "fact")
        ),
        fnDecl(
            name = "recallCompanionMemories",
            description = "Retrieve relevant persistent memories saved about Grandpa's preferences, daily routine, important past conversations, or wellbeing patterns.",
            props = mapOf(
                "query" to strProp("Topic or keyword to search memories for (leave blank for top recent relevant memories)."),
                "category" to strProp("Optional category filter.")
            )
        ),
        fnDecl(
            name = "getRoutineInsights",
            description = "Read Grandpa's learned multi-day daily routine insights (typical wake-up time, medication timings, hydration average, exercise sessions, mood trend)."
        )
    )

    private fun strProp(description: String): Map<String, Any> =
        mapOf("type" to "STRING", "description" to description)

    private fun boolProp(description: String): Map<String, Any> =
        mapOf("type" to "BOOLEAN", "description" to description)

    private fun intProp(description: String): Map<String, Any> =
        mapOf("type" to "INTEGER", "description" to description)

    private fun numProp(description: String): Map<String, Any> =
        mapOf("type" to "NUMBER", "description" to description)

    private fun fnDecl(
        name: String,
        description: String,
        props: Map<String, Map<String, Any>> = emptyMap(),
        required: List<String> = emptyList()
    ): Map<String, Any> {
        val parameters = linkedMapOf<String, Any>(
            "type" to "OBJECT",
            "properties" to props
        )
        if (required.isNotEmpty()) {
            parameters["required"] = required
        }
        return mapOf(
            "name" to name,
            "description" to description,
            "parameters" to parameters
        )
    }

    private fun tool(block: suspend (Map<String, Any>) -> SaathiToolResult): SaathiTool =
        SaathiTool { parameters ->
            runCatching { block(parameters) }.getOrElse { err ->
                SaathiToolResult.failure(errorJson("Tool execution failed: ${err.message ?: "unknown error"}"))
            }
        }

    private fun authorizeAccess(): Pair<Boolean, String?> {
        val state: SaathiUiState = saathiViewModel.uiState.value
        val role = state.selectedRole
        val user = state.currentUser
        if (role == null && user == null) {
            return false to "User session is not active. Please sign in first."
        }
        if (user != null && user.role == BackendUserRole.FAMILY) {
            val linked = state.linkedElderlyProfiles.any { it.elderlyId == state.remoteConfig.elderlyId } ||
                state.remoteConfig.linkedFamilyMembers.contains(user.uid)
            if (!linked && (state.remoteConfig.elderlyId.isBlank() || state.remoteConfig.elderlyId == "default-appa-profile")) {
                return false to "No linked senior profile authorized for this family account."
            }
        }
        return true to null
    }

    private fun handleCreateMedicationReminder(params: Map<String, Any>): SaathiToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return SaathiToolResult.failure(errorJson(err!!))

        val rawTime = params.stringArg("scheduled_time", "time_label", "time")
        if (rawTime.isBlank()) {
            return SaathiToolResult.success(
                jsonObject(
                    "success" to false,
                    "needsClarification" to true,
                    "clarificationType" to "time",
                    "message" to "What time should I set the medicine reminder for (with AM or PM)?"
                )
            )
        }

        val rawDate = params.stringArg("date", "date_iso").takeIf { it.isNotBlank() }
        val parsed = when (val res = ReminderTimeParser.parse(rawTime, rawDate)) {
            is ReminderTimeParseResult.AmbiguousAmPm -> {
                return SaathiToolResult.success(
                    jsonObject(
                        "success" to false,
                        "needsClarification" to true,
                        "clarificationType" to "am_pm",
                        "amOption" to res.amOption,
                        "pmOption" to res.pmOption,
                        "message" to "Would you like that at ${res.amOption} or ${res.pmOption}?"
                    )
                )
            }
            is ReminderTimeParseResult.Invalid -> {
                return SaathiToolResult.failure(errorJson(res.reason))
            }
            is ReminderTimeParseResult.Resolved -> res
        }

        val meds = saathiViewModel.uiState.value.wellbeing.medications
        val medQuery = params.stringArg("medicationName", "medication_name", "medicationId", "medication_id", "title")
        val matchedMed = if (medQuery.isNotBlank()) {
            meds.firstOrNull {
                it.id == medQuery ||
                    it.name.equals(medQuery, ignoreCase = true) ||
                    it.name.contains(medQuery, ignoreCase = true)
            }
        } else {
            null
        }

        val resolvedMedName: String
        val resolvedDosage: String
        val resolvedInstructions: String
        val resolvedMedId: String?

        if (matchedMed != null) {
            resolvedMedId = matchedMed.id
            resolvedMedName = matchedMed.name
            resolvedDosage = params.stringArg("dosage").ifBlank { matchedMed.dosage }
            resolvedInstructions = params.stringArg("instructions").ifBlank { matchedMed.instructions }
        } else if (medQuery.isBlank() || medQuery.equals("medicine", ignoreCase = true) || medQuery.equals("tablet", ignoreCase = true)) {
            if (meds.isEmpty()) {
                return SaathiToolResult.success(
                    jsonObject(
                        "success" to false,
                        "needsClarification" to true,
                        "clarificationType" to "medication_details",
                        "message" to "No medicines are configured yet. Please tell me the medicine name and dosage."
                    )
                )
            }
            if (meds.size > 1) {
                return SaathiToolResult.success(
                    jsonObject(
                        "success" to false,
                        "needsClarification" to true,
                        "clarificationType" to "medication_selection",
                        "medications" to meds.map { mapOf("id" to it.id, "name" to it.name, "time" to it.timeSlotLabel) },
                        "message" to "Which medicine should I remind you about at ${parsed.formattedTime}?"
                    )
                )
            }
            val single = meds.first()
            resolvedMedId = single.id
            resolvedMedName = single.name
            resolvedDosage = single.dosage
            resolvedInstructions = single.instructions
        } else {
            resolvedMedId = null
            resolvedMedName = medQuery
            resolvedDosage = params.stringArg("dosage")
            resolvedInstructions = params.stringArg("instructions")
        }

        val recurrenceRaw = params.stringArg("recurrence")
        val recurrence = if (recurrenceRaw.isBlank()) ReminderRecurrence.DAILY else ReminderRecurrence.fromRaw(recurrenceRaw)
        val confirmed = params.booleanArg("confirmed")
        if (!confirmed) {
            val freqPrompt = if (recurrenceRaw.isBlank()) {
                "Would you like this reminder every day or just today?"
            } else {
                "Should I save this ${recurrence.displayLabel.lowercase()} reminder for $resolvedMedName at ${parsed.formattedTime}?"
            }
            return SaathiToolResult.success(
                jsonObject(
                    "success" to false,
                    "requiresConfirmation" to true,
                    "medicationName" to resolvedMedName,
                    "formattedTime" to parsed.formattedTime,
                    "recurrence" to recurrence.name,
                    "message" to freqPrompt
                )
            )
        }

        val op = saathiViewModel.createStructuredReminder(
            title = "Take $resolvedMedName",
            timeLabel = parsed.formattedTime,
            hour24 = parsed.hour24,
            minute = parsed.minute,
            dateIso = parsed.dateIso,
            scheduledTriggerMillis = parsed.triggerAtMillis,
            timeZoneId = parsed.timeZoneId,
            category = "medication",
            medicationId = resolvedMedId,
            medicationName = resolvedMedName,
            dosage = resolvedDosage.takeIf { it.isNotBlank() },
            recurrence = recurrence,
            instructions = resolvedInstructions,
            source = RecordSource.AI_COMPANION,
            createdBy = "saathi_companion"
        )

        if (!op.success) {
            return if (op.isDuplicate) {
                SaathiToolResult.success(
                    jsonObject(
                        "success" to false,
                        "duplicate" to true,
                        "message" to op.message
                    )
                )
            } else {
                SaathiToolResult.failure(errorJson(op.message))
            }
        }

        onUiFeedback(false, null, op.message)
        val rem = op.reminder!!
        return SaathiToolResult.success(
            jsonObject(
                "success" to true,
                "reminderId" to rem.id,
                "medicationName" to resolvedMedName,
                "dosage" to (rem.dosage ?: ""),
                "scheduledTime" to rem.timeLabel,
                "timeZone" to rem.timeZoneId,
                "recurrence" to rem.recurrence.displayLabel,
                "source" to rem.source.displayLabel,
                "status" to rem.status.displayLabel,
                "notificationScheduled" to op.notificationScheduled,
                "notificationsPermitted" to op.notificationsPermitted,
                "message" to "Done! Saved reminder for $resolvedMedName at ${rem.timeLabel}."
            )
        )
    }

    private fun handleCreateScheduledReminder(params: Map<String, Any>, category: String): SaathiToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return SaathiToolResult.failure(errorJson(err!!))

        val title = params.stringArg("title", "activity", "appointment_name", "reason")
        val rawTime = params.stringArg("scheduled_time", "time_label", "time")
        if (title.length < 2 || rawTime.isBlank()) {
            return SaathiToolResult.success(
                jsonObject(
                    "success" to false,
                    "needsClarification" to true,
                    "message" to "Please tell me what the $category reminder is for and what time (AM or PM)."
                )
            )
        }
        val rawDate = params.stringArg("date", "date_iso").takeIf { it.isNotBlank() }
        val parsed = when (val res = ReminderTimeParser.parse(rawTime, rawDate)) {
            is ReminderTimeParseResult.AmbiguousAmPm -> {
                return SaathiToolResult.success(
                    jsonObject(
                        "success" to false,
                        "needsClarification" to true,
                        "clarificationType" to "am_pm",
                        "amOption" to res.amOption,
                        "pmOption" to res.pmOption,
                        "message" to "Would you like that at ${res.amOption} or ${res.pmOption}?"
                    )
                )
            }
            is ReminderTimeParseResult.Invalid -> return SaathiToolResult.failure(errorJson(res.reason))
            is ReminderTimeParseResult.Resolved -> res
        }

        val recurrenceRaw = params.stringArg("recurrence")
        val recurrence = if (recurrenceRaw.isBlank()) ReminderRecurrence.ONCE else ReminderRecurrence.fromRaw(recurrenceRaw)
        val confirmed = params.booleanArg("confirmed")
        if (!confirmed) {
            return SaathiToolResult.success(
                jsonObject(
                    "success" to false,
                    "requiresConfirmation" to true,
                    "title" to title,
                    "formattedTime" to parsed.formattedTime,
                    "date" to parsed.dateIso,
                    "message" to "Should I save the $category reminder '$title' for ${parsed.dateIso} at ${parsed.formattedTime}?"
                )
            )
        }

        val op = saathiViewModel.createStructuredReminder(
            title = title,
            timeLabel = parsed.formattedTime,
            hour24 = parsed.hour24,
            minute = parsed.minute,
            dateIso = parsed.dateIso,
            scheduledTriggerMillis = parsed.triggerAtMillis,
            timeZoneId = parsed.timeZoneId,
            category = category,
            recurrence = recurrence,
            instructions = params.stringArg("instructions", "notes"),
            source = RecordSource.AI_COMPANION,
            createdBy = "saathi_companion"
        )
        if (!op.success) {
            return if (op.isDuplicate) {
                SaathiToolResult.success(jsonObject("success" to false, "duplicate" to true, "message" to op.message))
            } else {
                SaathiToolResult.failure(errorJson(op.message))
            }
        }
        onUiFeedback(false, null, op.message)
        val rem = op.reminder!!
        return SaathiToolResult.success(
            jsonObject(
                "success" to true,
                "reminderId" to rem.id,
                "title" to rem.title,
                "category" to rem.category,
                "scheduledTime" to rem.timeLabel,
                "date" to rem.dateIso,
                "source" to rem.source.displayLabel,
                "notificationScheduled" to op.notificationScheduled
            )
        )
    }

    private fun handleGetMedicationSchedule(): SaathiToolResult = handleGetTodaysMedicationStatus()

    private fun handleGetTodaysMedicationStatus(): SaathiToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return SaathiToolResult.failure(errorJson(err!!))

        val today = LocalDate.now().toString()
        val meds = saathiViewModel.uiState.value.wellbeing.medications
        val medsJson = meds.map { med ->
            val st = med.statusOn(today)
            buildMap<String, Any?> {
                put("id", med.id)
                put("name", med.name)
                put("dosage", med.dosage)
                put("time", med.timeSlotLabel)
                put("instructions", med.instructions)
                put("status", st.displayLabel)
                put("takenToday", st.name == "TAKEN")
                if (!med.takenAtLabel.isNullOrBlank() && med.lastStatusDate == today) {
                    put("statusUpdatedAt", med.takenAtLabel)
                }
            }
        }
        return SaathiToolResult.success(
            jsonObject(
                "success" to true,
                "date" to today,
                "medications" to medsJson,
                "note" to "Never mark or state a medication as Taken unless status is Taken."
            )
        )
    }

    private fun handleMarkMedicationTaken(params: Map<String, Any>): SaathiToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return SaathiToolResult.failure(errorJson(err!!))

        val query = params.stringArg("medicationName", "medication_name", "reminderId", "reminder_id", "medicationId", "medication_id", "title")
        if (query.isBlank() || query.length > 80) {
            val meds = saathiViewModel.uiState.value.wellbeing.medications
            return SaathiToolResult.success(
                jsonObject(
                    "success" to false,
                    "needsClarification" to true,
                    "medications" to meds.map { it.name },
                    "message" to "Which medicine did you take?"
                )
            )
        }
        val confirmed = params.booleanArg("confirmed")
        if (!confirmed) {
            return SaathiToolResult.success(
                jsonObject(
                    "success" to false,
                    "requiresConfirmation" to true,
                    "message" to "Please confirm before I mark '$query' as taken today."
                )
            )
        }
        val updated = saathiViewModel.markMedicationTaken(query, source = RecordSource.AI_COMPANION)
            ?: return SaathiToolResult.failure(errorJson("No medication matching '$query' was found."))

        onUiFeedback(false, null, "${updated.name} marked as taken (${updated.takenAtLabel}).")
        return SaathiToolResult.success(
            jsonObject(
                "success" to true,
                "medicationName" to updated.name,
                "status" to updated.status.displayLabel,
                "takenAt" to (updated.takenAtLabel ?: "just now"),
                "source" to updated.source.displayLabel
            )
        )
    }

    private fun handleSkipMedicationDose(params: Map<String, Any>): SaathiToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return SaathiToolResult.failure(errorJson(err!!))

        val query = params.stringArg("medicationName", "medication_name", "reminderId", "reminder_id", "medicationId", "medication_id", "title")
        if (query.isBlank()) {
            return SaathiToolResult.failure(errorJson("Specify which medicine dose to skip."))
        }
        val confirmed = params.booleanArg("confirmed")
        if (!confirmed) {
            return SaathiToolResult.success(
                jsonObject(
                    "success" to false,
                    "requiresConfirmation" to true,
                    "message" to "Please confirm if you want to mark '$query' as skipped for today."
                )
            )
        }
        val updated = saathiViewModel.skipMedicationDose(query, source = RecordSource.AI_COMPANION)
            ?: return SaathiToolResult.failure(errorJson("No medication matching '$query' was found."))

        onUiFeedback(false, null, "${updated.name} marked as skipped.")
        return SaathiToolResult.success(
            jsonObject(
                "success" to true,
                "medicationName" to updated.name,
                "status" to updated.status.displayLabel
            )
        )
    }

    private fun handleGetUpcomingReminders(): SaathiToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return SaathiToolResult.failure(errorJson(err!!))

        val reminders = saathiViewModel.uiState.value.wellbeing.reminders.filter { it.isActive }
        val list = reminders.map { r ->
            buildMap<String, Any?> {
                put("id", r.id)
                put("title", r.title)
                put("medicationName", r.medicationName ?: "")
                put("dosage", r.dosage ?: "")
                put("scheduledTime", r.timeLabel)
                put("date", r.dateIso)
                put("category", r.category)
                put("recurrence", r.recurrence.displayLabel)
                put("status", r.status.displayLabel)
                put("source", r.source.displayLabel)
                put("notificationScheduled", r.notificationScheduled)
            }
        }
        return SaathiToolResult.success(
            jsonObject(
                "success" to true,
                "count" to reminders.size,
                "reminders" to list
            )
        )
    }

    private fun handleCancelReminder(params: Map<String, Any>): SaathiToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return SaathiToolResult.failure(errorJson(err!!))

        val target = params.stringArg("reminderId", "reminder_id", "reminder_title_or_id", "title", "medicationName", "medication_name")
        if (target.isBlank()) {
            return SaathiToolResult.failure(errorJson("Specify which reminder to cancel."))
        }
        val confirmed = params.booleanArg("confirmed")
        if (!confirmed) {
            return SaathiToolResult.success(
                jsonObject(
                    "success" to false,
                    "requiresConfirmation" to true,
                    "message" to "Are you sure you want to cancel reminder '$target'?"
                )
            )
        }
        val res = saathiViewModel.updateOrCancelReminder(target, cancel = true)
            ?: return SaathiToolResult.failure(errorJson("No reminder matching '$target' was found."))

        val msg = "Reminder '${res.title}' cancelled."
        onUiFeedback(false, null, msg)
        return SaathiToolResult.success(jsonObject("success" to true, "message" to msg))
    }

    private fun handleUpdateReminder(params: Map<String, Any>): SaathiToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return SaathiToolResult.failure(errorJson(err!!))

        val target = params.stringArg("reminderId", "reminder_id", "reminder_title_or_id", "title", "medicationName", "medication_name")
        val rawNewTime = params.stringArg("newTime", "new_time_label", "new_time", "scheduled_time", "time")
        val newTitle = params.stringArg("newTitle", "new_title").takeIf { it.isNotBlank() }
        val requestedDosage = params.stringArg("dosage")
        val requestedInstructions = params.stringArg("instructions")
        if (requestedDosage.isNotBlank() || requestedInstructions.isNotBlank()) {
            return SaathiToolResult.failure(
                errorJson(
                    "For medical safety, AI Companion cannot change medication dosage or medical instructions. Only reminder time can be updated."
                )
            )
        }
        if (target.isBlank()) {
            return SaathiToolResult.failure(errorJson("Specify which reminder to update."))
        }

        var parsedTime: ReminderTimeParseResult.Resolved? = null
        if (rawNewTime.isNotBlank()) {
            when (val res = ReminderTimeParser.parse(rawNewTime)) {
                is ReminderTimeParseResult.AmbiguousAmPm -> {
                    return SaathiToolResult.success(
                        jsonObject(
                            "success" to false,
                            "needsClarification" to true,
                            "clarificationType" to "am_pm",
                            "message" to "Would you like the updated time at ${res.amOption} or ${res.pmOption}?"
                        )
                    )
                }
                is ReminderTimeParseResult.Invalid -> return SaathiToolResult.failure(errorJson(res.reason))
                is ReminderTimeParseResult.Resolved -> parsedTime = res
            }
        }

        val confirmed = params.booleanArg("confirmed")
        if (!confirmed) {
            return SaathiToolResult.success(
                jsonObject(
                    "success" to false,
                    "requiresConfirmation" to true,
                    "message" to "Should I update reminder '$target'?"
                )
            )
        }

        val op = saathiViewModel.updateStructuredReminder(
            reminderIdOrTitle = target,
            newTitle = newTitle,
            newTimeLabel = parsedTime?.formattedTime,
            newHour24 = parsedTime?.hour24,
            newMinute = parsedTime?.minute,
            newDateIso = parsedTime?.dateIso,
            newTriggerMillis = parsedTime?.triggerAtMillis,
            source = RecordSource.AI_COMPANION
        )
        if (!op.success) return SaathiToolResult.failure(errorJson(op.message))
        onUiFeedback(false, null, op.message)
        return SaathiToolResult.success(
            jsonObject(
                "success" to true,
                "message" to op.message,
                "notificationScheduled" to op.notificationScheduled
            )
        )
    }

    private fun handleRecordMood(params: Map<String, Any>): SaathiToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return SaathiToolResult.failure(errorJson(err!!))

        val moodRaw = params.stringArg("mood", "feeling")
        if (moodRaw.isBlank() || moodRaw.length > 40) {
            return SaathiToolResult.failure(errorJson("Provide how you're feeling (e.g., Happy, Calm, Tired, Sad/Lonely, Worried)."))
        }
        val confirmed = params.booleanArg("confirmed", defaultIfMissing = false)
        if (!confirmed) {
            return SaathiToolResult.success(
                jsonObject(
                    "success" to false,
                    "requiresConfirmation" to true,
                    "message" to "Before saving a formal mood check-in ($moodRaw), gently ask if Grandpa would like you to record it."
                )
            )
        }
        val note = params.stringArg("note").take(160)
        val entry = saathiViewModel.recordMood(moodRaw, note, source = RecordSource.AI_COMPANION)
        onUiFeedback(false, null, "Mood saved: ${entry.mood}")
        return SaathiToolResult.success(
            jsonObject(
                "success" to true,
                "mood" to entry.mood,
                "time" to entry.timeLabel,
                "source" to entry.source.displayLabel
            )
        )
    }

    private fun handleRecordSleep(params: Map<String, Any>): SaathiToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return SaathiToolResult.failure(errorJson(err!!))

        val qualityRaw = params.stringArg("quality").ifBlank { "Okay" }
        val wakeTime = params.stringArg("wakeTime", "wake_time", "wake_up_time")
        val hours = params.doubleArg("hours_slept", "hours") ?: 7.0
        val note = params.stringArg("note").take(160)
        val confirmed = params.booleanArg("confirmed", defaultIfMissing = true)
        if (!confirmed) {
            val detail = if (wakeTime.isNotBlank()) "woke up at $wakeTime" else "$qualityRaw sleep ($hours hrs)"
            return SaathiToolResult.success(
                jsonObject(
                    "success" to false,
                    "requiresConfirmation" to true,
                    "message" to "Would you like me to record in your sleep log: $detail?"
                )
            )
        }
        val entry = saathiViewModel.recordSleep(
            qualityRaw = qualityRaw,
            hoursSlept = hours,
            wakeUpTimeLabel = wakeTime.ifBlank { null },
            note = note,
            source = RecordSource.AI_COMPANION
        )
        onUiFeedback(false, null, "Sleep logged: ${entry.quality}")
        return SaathiToolResult.success(
            jsonObject(
                "success" to true,
                "quality" to entry.quality,
                "hoursSlept" to entry.hoursSlept,
                "wakeUpTime" to (entry.wakeUpTimeLabel ?: ""),
                "date" to entry.dateIso,
                "source" to entry.source.displayLabel
            )
        )
    }

    private fun handleRecordActivity(params: Map<String, Any>): SaathiToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return SaathiToolResult.failure(errorJson(err!!))

        val title = params.stringArg("title", "activity", "note")
        if (title.length < 2) {
            return SaathiToolResult.failure(errorJson("Describe the activity or daily note to record."))
        }
        val confirmed = params.booleanArg("confirmed")
        if (!confirmed) {
            return SaathiToolResult.success(
                jsonObject(
                    "success" to false,
                    "requiresConfirmation" to true,
                    "message" to "Would you like me to save '$title' in your daily health and activity log?"
                )
            )
        }
        val note = params.stringArg("note")
        val category = params.stringArg("category").ifBlank { "daily_note" }
        val entry = saathiViewModel.recordActivity(
            title = title,
            note = note,
            category = category,
            source = RecordSource.AI_COMPANION
        )
        onUiFeedback(false, null, "Recorded note: ${entry.title}")
        return SaathiToolResult.success(
            jsonObject(
                "success" to true,
                "title" to entry.title,
                "time" to entry.timeLabel,
                "source" to entry.source.displayLabel
            )
        )
    }

    private fun handleRecordWater(params: Map<String, Any>): SaathiToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return SaathiToolResult.failure(errorJson(err!!))

        val explicitTotal = params.intArg("glasses_total", "totalGlasses")
        val rawGlasses = params.intArg("glasses", "glasses_delta")
        val mode = params.stringArg("mode").lowercase()
        val totalArg = explicitTotal ?: if (mode == "set") rawGlasses else null
        val deltaArg = if (totalArg == null) rawGlasses else null
        val confirmed = params.booleanArg("confirmed", defaultIfMissing = true)
        if (!confirmed) {
            val targetDesc = totalArg?.let { "$it glasses total today" } ?: "${deltaArg ?: 1} glass(es)"
            return SaathiToolResult.success(
                jsonObject(
                    "success" to false,
                    "requiresConfirmation" to true,
                    "message" to "Should I update your daily water intake to $targetDesc?"
                )
            )
        }
        val total = saathiViewModel.setOrIncrementWaterIntake(
            totalGlasses = totalArg,
            deltaGlasses = deltaArg ?: 1
        )
        val goal = saathiViewModel.uiState.value.wellbeing.waterGoalGlasses
        onUiFeedback(false, null, "Water intake updated: $total/$goal glasses today.")
        return SaathiToolResult.success(
            jsonObject(
                "success" to true,
                "waterGlassesToday" to total,
                "goalGlasses" to goal
            )
        )
    }

    private fun handleStartExercise(type: WellbeingExerciseType, params: Map<String, Any>): SaathiToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return SaathiToolResult.failure(errorJson(err!!))

        val mins = (params.intArg("durationMinutes", "duration_minutes") ?: 5).coerceIn(1, 30)
        saathiViewModel.startWellbeingExercise(type, targetMinutes = mins)
        onNavigateToWellbeing()
        onUiFeedback(false, null, "Started $mins-minute guided ${type.name.lowercase()} session.")
        return SaathiToolResult.success(
            jsonObject(
                "success" to true,
                "exercise" to type.name.lowercase(),
                "durationMinutes" to mins,
                "status" to "Guided session started on Digital Wellbeing screen."
            )
        )
    }

    private fun handleGetWellbeingSummary(): SaathiToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return SaathiToolResult.failure(errorJson(err!!))

        val today = LocalDate.now().toString()
        val wb = saathiViewModel.uiState.value.wellbeing
        val takenCount = wb.medications.count { it.isTakenOn(today) }
        val skippedCount = wb.medications.count { it.isSkippedOn(today) }
        val water = if (wb.waterDateIso == today) wb.waterGlassesToday else 0
        val breathing = if (wb.exerciseDateIso == today) wb.breathingMinutesToday else 0
        val breathingSessions = if (wb.exerciseDateIso == today) wb.breathingSessionsToday else 0
        val meditation = if (wb.exerciseDateIso == today) wb.meditationMinutesToday else 0
        val meditationSessions = if (wb.exerciseDateIso == today) wb.meditationSessionsToday else 0
        val latestMood = wb.moodHistory.firstOrNull()
        val latestSleep = wb.sleepHistory.firstOrNull()
        val latestNote = wb.activityLogs.firstOrNull()
        val routine = saathiViewModel.uiState.value.routineInsightSummary
        val medDetails = wb.medications.map { med ->
            jsonObject(
                "name" to med.name,
                "dosage" to med.dosage,
                "time" to med.timeSlotLabel,
                "instructions" to med.instructions,
                "statusToday" to med.statusOn(today).displayLabel,
                "takenAtLabel" to (med.takenAtLabel ?: "")
            )
        }

        return SaathiToolResult.success(
            jsonObject(
                *buildList<Pair<String, Any?>> {
                    add("success" to true)
                    add("date" to today)
                    add("checkedInToday" to saathiViewModel.uiState.value.hasCheckedInToday)
                    add("medicationsTaken" to takenCount)
                    add("medicationsSkipped" to skippedCount)
                    add("medicationsTotal" to wb.medications.size)
                    add("medicationsList" to "[${medDetails.joinToString(",")}]")
                    add("upcomingRemindersCount" to wb.reminders.count { it.isActive })
                    add("waterGlassesToday" to water)
                    add("waterGoal" to wb.waterGoalGlasses)
                    add("breathingSessionsToday" to breathingSessions)
                    add("breathingMinutesToday" to breathing)
                    add("meditationSessionsToday" to meditationSessions)
                    add("meditationMinutesToday" to meditation)
                    add("routineObservedDays" to routine.observedDaysCount)
                    if (latestMood != null) add("latestMood" to "${latestMood.mood} at ${latestMood.timeLabel}")
                    if (latestSleep != null) add("latestSleep" to "${latestSleep.quality} (${latestSleep.hoursSlept} hrs)")
                    if (latestNote != null) add("latestActivityNote" to latestNote.title)
                }.toTypedArray()
            )
        )
    }

    private fun handleSaveCompanionMemory(params: Map<String, Any>): SaathiToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return SaathiToolResult.failure(errorJson(err!!))

        val fact = params.stringArg("fact", "memory", "value")
        if (fact.isBlank()) {
            return SaathiToolResult.failure(errorJson("Provide a concise meaningful fact to remember."))
        }
        val category = MemoryCategory.fromRaw(params.stringArg("category"))
        val topicKey = params.stringArg("topicKey", "topic_key", "topic")
        val isConfirmed = params.booleanArg("isConfirmed", defaultIfMissing = true)
        val isEmotional = params.booleanArg("isEmotional", defaultIfMissing = false)
        val saved = saathiViewModel.saveCompanionMemory(
            category = category,
            topicKey = topicKey,
            fact = fact,
            isConfirmed = isConfirmed,
            isEmotional = isEmotional,
            source = RecordSource.AI_COMPANION
        ) ?: return SaathiToolResult.failure(errorJson("Could not save empty memory."))

        return SaathiToolResult.success(
            jsonObject(
                "success" to true,
                "memoryId" to saved.id,
                "category" to saved.category.displayLabel,
                "topicKey" to saved.topicKey,
                "fact" to saved.fact,
                "sharedWithFamily" to saved.shareWithFamily
            )
        )
    }

    private fun handleRecallCompanionMemories(params: Map<String, Any>): SaathiToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return SaathiToolResult.failure(errorJson(err!!))

        val query = params.stringArg("query", "topic")
        val categoryRaw = params.stringArg("category")
        val categoryFilter = if (categoryRaw.isNotBlank()) MemoryCategory.fromRaw(categoryRaw) else null
        val memories = CompanionIntelligenceEngine.retrieveRelevantMemories(
            query = query,
            memories = saathiViewModel.uiState.value.companionMemories,
            categoryFilter = categoryFilter,
            maxItems = 8
        )
        val summary = if (memories.isEmpty()) {
            "No matching personal memories saved yet."
        } else {
            memories.joinToString(" | ") { "[${it.category.displayLabel}] ${it.fact}" }
        }
        return SaathiToolResult.success(
            jsonObject(
                "success" to true,
                "count" to memories.size,
                "memoriesSummary" to summary
            )
        )
    }

    private fun handleGetRoutineInsights(): SaathiToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return SaathiToolResult.failure(errorJson(err!!))

        val routine = saathiViewModel.uiState.value.routineInsightSummary
        return SaathiToolResult.success(
            jsonObject(
                "success" to true,
                "observedDays" to routine.observedDaysCount,
                "typicalWakeTime" to (routine.typicalWakeTime ?: "Not enough multi-day data yet"),
                "usualMedicationTimings" to routine.usualMedicationTimings.joinToString("; "),
                "averageWaterGlasses" to (routine.averageWaterGlasses?.let { "%.1f".format(it) } ?: "Not recorded"),
                "daysMeetingWaterGoal" to routine.daysMeetingWaterGoal,
                "meditationSessionsLast7Days" to routine.meditationSessionsLast7Days,
                "breathingSessionsLast7Days" to routine.breathingSessionsLast7Days,
                "moodPatternNote" to (routine.moodPatternNote ?: "No mood pattern observed yet"),
                "positiveHighlights" to routine.positiveHighlights.joinToString("; "),
                "gentleSuggestions" to routine.gentleSuggestions.joinToString("; ")
            )
        )
    }

    private fun handleGetFamilyContacts(): SaathiToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return SaathiToolResult.failure(errorJson(err!!))

        val state = saathiViewModel.uiState.value
        val contactsList = state.closeContacts.map { contact ->
            mapOf("name" to contact.name, "relationship" to contact.relationship.label)
        }
        val connectedFamilyCount = state.linkedFamilyMembers.size
            .coerceAtLeast(state.remoteConfig.linkedFamilyMembers.size)
        return SaathiToolResult.success(
            jsonObject(
                "success" to true,
                "familyAccountConnected" to (connectedFamilyCount > 0),
                "connectedFamilyCount" to connectedFamilyCount,
                "contactsCount" to state.closeContacts.size,
                "contacts" to contactsList
            )
        )
    }

    private fun handleInitiateFamilyCall(params: Map<String, Any>): SaathiToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return SaathiToolResult.failure(errorJson(err!!))

        val query = params.stringArg("contact_name", "relationship")
        if (query.isBlank()) {
            return SaathiToolResult.failure(errorJson("Specify which contact name or relationship (e.g. Son, Daughter) to call."))
        }
        val contacts = saathiViewModel.uiState.value.closeContacts
        if (contacts.isEmpty()) {
            return SaathiToolResult.failure(errorJson("No saved Close Contacts found. Offer to open Close Contacts screen so the user can add one."))
        }
        val matches = contacts.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.relationship.label.contains(query, ignoreCase = true) ||
                it.relationship.name.equals(query, ignoreCase = true)
        }
        if (matches.isEmpty()) {
            val names = contacts.joinToString(", ") { "${it.name} (${it.relationship.label})" }
            return SaathiToolResult.failure(errorJson("Could not find '$query'. Saved contacts are: $names."))
        }
        if (matches.size > 1 && matches.none { it.name.equals(query, ignoreCase = true) }) {
            val options = matches.joinToString(", ") { "${it.name} (${it.relationship.label})" }
            return SaathiToolResult.success(
                jsonObject(
                    "success" to false,
                    "ambiguous" to true,
                    "options" to options,
                    "message" to "Multiple contacts match '$query': $options. Ask the user which one to call."
                )
            )
        }
        val target = matches.firstOrNull { it.name.equals(query, ignoreCase = true) } ?: matches.first()
        val confirmed = params.booleanArg("confirmed")
        if (!confirmed) {
            onUiFeedback(false, target, null)
            return SaathiToolResult.success(
                jsonObject(
                    "success" to false,
                    "requiresConfirmation" to true,
                    "contactName" to target.name,
                    "relationship" to target.relationship.label,
                    "message" to "Ask the user to confirm calling ${target.name} (${target.relationship.label}) before calling."
                )
            )
        }
        onUiFeedback(false, null, "Opening phone dialer for ${target.name}...")
        onDialPhone(target)
        return SaathiToolResult.success(
            jsonObject(
                "success" to true,
                "dialingContact" to target.name,
                "relationship" to target.relationship.label
            )
        )
    }

    private fun handleOpenSosEmergency(): SaathiToolResult {
        onUiFeedback(true, null, null)
        onNavigateToSos()
        return SaathiToolResult.success(
            jsonObject(
                "success" to true,
                "sosOpened" to true,
                "message" to "Opened Saathi SOS Emergency screen. Reassure the user calmly."
            )
        )
    }

    private fun handleGetDailySparkMission(params: Map<String, Any>): SaathiToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return SaathiToolResult.failure(errorJson(err!!))

        val action = params.stringArg("action").lowercase()
        val skipCurrent = action == "skip" || action == "another"
        val mission = saathiViewModel.generateOrRefreshDailySpark(skipCurrent = skipCurrent)
        val prefs = saathiViewModel.uiState.value.remoteConfig.toInterestsPreferences()
        return SaathiToolResult.success(
            jsonObject(
                "success" to true,
                "missionId" to mission.id,
                "suggestion" to mission.description,
                "matchedInterest" to (mission.matchedInterestKey ?: ""),
                "fromFamilyMission" to mission.fromFamilyMission,
                "isGenericFallback" to mission.isGenericFallback,
                "hasConfiguredPreferences" to prefs.hasAnyContent,
                "dislikedActivities" to prefs.dislikedActivities,
                "activitiesToAvoid" to prefs.activitiesToAvoid,
                "canSkipOrSwap" to true
            )
        )
    }

    private fun handleSaveElderlyPreference(params: Map<String, Any>): SaathiToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return SaathiToolResult.failure(errorJson(err!!))

        val pref = params.stringArg("preference")
        val category = params.stringArg("category").ifBlank { "interest" }
        if (pref.isBlank()) {
            return SaathiToolResult.failure(errorJson("Specify which preference or interest to save."))
        }
        val confirmed = params.booleanArg("confirmed")
        if (!confirmed) {
            return SaathiToolResult.success(
                jsonObject(
                    "success" to false,
                    "requiresConfirmation" to true,
                    "message" to "Would you like me to save '$pref' to your interests and preferences?"
                )
            )
        }
        val saved = saathiViewModel.saveDiscoveredPreferenceFromCompanion(pref, category)
        if (!saved) {
            return SaathiToolResult.failure(errorJson("Could not save preference '$pref'."))
        }
        onUiFeedback(false, null, "Preference saved: $pref")
        return SaathiToolResult.success(
            jsonObject(
                "success" to true,
                "savedPreference" to pref,
                "category" to category
            )
        )
    }

    private fun handleOpenAppSection(params: Map<String, Any>): SaathiToolResult {
        val section = params.stringArg("section").lowercase()
        when (section) {
            "contacts", "close_contacts", "emergency_contacts" -> onNavigateToContacts()
            "wellbeing", "health", "medications", "reminders" -> onNavigateToWellbeing()
            "digital_guard", "scam_check" -> onNavigateToDigitalGuard()
            "sos", "emergency" -> onNavigateToSos()
            else -> return SaathiToolResult.failure(errorJson("Unsupported section '$section'."))
        }
        return SaathiToolResult.success(jsonObject("success" to true, "opened" to section))
    }

    /**
     * Local offline / quota-exhausted fallback for typed messages in English, Malayalam, and Hindi.
     * Uses the shared ReminderTimeParser & SaathiViewModel repositories without inventing data.
     */
    fun handleOfflineOrFallbackMessage(rawText: String, language: AppLanguage): String {
        val text = rawText.trim()
        val lower = text.lowercase()

        if (containsAny(lower, "sos", "emergency", "danger", "help me urgently", "അടിയന്തരം", "സഹായം", "आपात", "बचाओ", "खतरे")) {
            onUiFeedback(true, null, null)
            onNavigateToSos()
            return when (language) {
                AppLanguage.MALAYALAM -> "ഞാൻ ഇപ്പോൾ തന്നെ SOS അടിയന്തര സ്ക്രീൻ തുറക്കുകയാണ്. ദയവായി പരിഭ്രമിക്കരുത്."
                AppLanguage.HINDI -> "मैं अभी SOS आपातकालीन स्क्रीन खोल रहा हूँ। कृपया शांत रहें।"
                AppLanguage.ENGLISH -> "I am opening the SOS emergency screen right away. Please tap SOS if you need immediate help."
            }
        }

        val today = LocalDate.now().toString()
        val state = saathiViewModel.uiState.value

        // Reminder creation in offline/text fallback
        if (containsAny(lower, "remind", "reminder", "ഓർമ്മിപ്പിക്കുക", "ഓർമ്മപ്പെടുത്തൽ", "याद दिला", "रिमाइंडर")) {
            return when (val parsed = ReminderTimeParser.parse(text)) {
                is ReminderTimeParseResult.AmbiguousAmPm -> when (language) {
                    AppLanguage.MALAYALAM -> "അത് ${parsed.amOption} ആണോ അതോ ${parsed.pmOption} ആണോ വേണ്ടത്?"
                    AppLanguage.HINDI -> "क्या आपको यह रिमाइंडर ${parsed.amOption} या ${parsed.pmOption} के लिए चाहिए?"
                    AppLanguage.ENGLISH -> "Would you like that at ${parsed.amOption} or ${parsed.pmOption}?"
                }
                is ReminderTimeParseResult.Resolved -> {
                    val isWalk = containsAny(lower, "walk", "exercise", "നടത്തം", "വ്യായാമം", "सैर", "टहलने")
                    val category = if (isWalk) "activity" else "medication"
                    val title = if (isWalk) "Morning walk" else state.wellbeing.medications.firstOrNull()?.let { "Take ${it.name}" } ?: "Take medicine"
                    val op = saathiViewModel.createStructuredReminder(
                        title = title,
                        timeLabel = parsed.formattedTime,
                        hour24 = parsed.hour24,
                        minute = parsed.minute,
                        dateIso = parsed.dateIso,
                        scheduledTriggerMillis = parsed.triggerAtMillis,
                        timeZoneId = parsed.timeZoneId,
                        category = category,
                        source = RecordSource.AI_COMPANION
                    )
                    if (op.success || op.isDuplicate) op.message else op.message
                }
                is ReminderTimeParseResult.Invalid -> when (language) {
                    AppLanguage.MALAYALAM -> "ഏത് സമയത്തേക്കാണ് ഓർമ്മപ്പെടുത്തൽ വേണ്ടതെന്ന് (AM/PM ഉൾപ്പെടെ) പറയുക."
                    AppLanguage.HINDI -> "कृपया बताएं कि आपको किस समय (AM या PM) रिमाइंडर चाहिए।"
                    AppLanguage.ENGLISH -> "Please tell me what time (including AM or PM) you want the reminder."
                }
            }
        }

        // Daily Sparks mission / suggestion fallback
        if (containsAny(lower, "spark", "mission", "suggest", "bored", "activity", "പ്രവർത്തനം", "ബോറടി", "मिशन", "सुझाव")) {
            val skip = containsAny(lower, "another", "skip", "different", "മാറ്റ", "दूसरा", "बदल")
            val spark = saathiViewModel.generateOrRefreshDailySpark(skipCurrent = skip)
            return spark.description
        }

        // Medication lookup
        if (containsAny(lower, "tablet", "medicine", "medication", "pill", "മരുന്ന്", "ടാബ്‌ലെറ്റ്", "दवा", "गोली")) {
            val meds = state.wellbeing.medications
            if (meds.isEmpty()) {
                return when (language) {
                    AppLanguage.MALAYALAM -> "ഇതുവരെ മരുന്നുകളൊന്നും ചേർത്തിട്ടില്ല. വെൽബീയിംഗ് സ്ക്രീനിൽ '+' അമർത്തി ചേർക്കാം."
                    AppLanguage.HINDI -> "अभी तक कोई दवाई दर्ज नहीं की गई है। वेलबीइंग स्क्रीन पर '+' दबाकर जोड़ सकते हैं।"
                    AppLanguage.ENGLISH -> "You don't have any medications registered yet. Tap '+' in Digital Wellbeing anytime to add your schedule."
                }
            }
            val summary = meds.joinToString("\n") { med ->
                val st = med.statusOn(today)
                val statusLabel = if (st.name == "TAKEN" && !med.takenAtLabel.isNullOrBlank()) {
                    "Taken (${med.takenAtLabel})"
                } else {
                    st.displayLabel
                }
                "• ${med.name} (${med.timeSlotLabel}): $statusLabel"
            }
            return when (language) {
                AppLanguage.MALAYALAM -> "ഇന്നത്തെ മരുന്നുകളുടെ വിവരങ്ങൾ:\n$summary"
                AppLanguage.HINDI -> "आज की दवाइयों का विवरण:\n$summary"
                AppLanguage.ENGLISH -> "Here is your medication schedule for today:\n$summary"
            }
        }

        // Breathing / meditation
        if (containsAny(lower, "breath", "breathe", "meditat", "ശ്വാസം", "ധ്യാനം", "सांस", "ध्यान")) {
            val type = if (containsAny(lower, "meditat", "ധ്യാനം", "ध्यान")) {
                WellbeingExerciseType.MEDITATION
            } else {
                WellbeingExerciseType.BREATHING
            }
            saathiViewModel.startWellbeingExercise(type, targetMinutes = 5)
            onNavigateToWellbeing()
            return when (language) {
                AppLanguage.MALAYALAM -> "ഞാൻ നിങ്ങൾക്കായി 5 മിനിറ്റ് ശ്വസന/ധ്യാന സെഷൻ തുറക്കുകയാണ്."
                AppLanguage.HINDI -> "मैं आपके लिए 5 मिनट का अभ्यास सत्र खोल रहा हूँ।"
                AppLanguage.ENGLISH -> "Opening your 5-minute guided calming exercise now."
            }
        }

        // Water intake (distinguish checking vs recording)
        if (containsAny(lower, "water", "drink", "വെള്ളം", "पानी")) {
            val goal = state.wellbeing.waterGoalGlasses
            val isQuery = containsAny(lower, "how much", "how many", "check", "status", "have i", "did i", "എത്ര", "कितना", "कितने") &&
                !containsAny(lower, "add", "log", "just drank", "drank ", "പिया", "कुടിച്ചു", "ചേർക്കുക")
            val explicitCount = Regex("\\b([1-9]|1[0-9]|20)\\b").find(lower)?.groupValues?.get(1)?.toIntOrNull()
            if (isQuery && explicitCount == null) {
                val current = if (state.wellbeing.waterDateIso == today) state.wellbeing.waterGlassesToday else 0
                return when (language) {
                    AppLanguage.MALAYALAM -> "ഇന്ന് ഇതുവരെ $current/$goal ഗ്ലാസ് വെള്ളമാണ് നിങ്ങൾ കുടിച്ചത്."
                    AppLanguage.HINDI -> "आज अब तक आपने $current/$goal गिलास पानी पिया है।"
                    AppLanguage.ENGLISH -> "So far today, you have had $current out of $goal glasses of water."
                }
            }
            val next = if (explicitCount != null && containsAny(lower, "had", "drank", "today", "കുടിച്ചു", "पिया", "पी")) {
                saathiViewModel.setOrIncrementWaterIntake(totalGlasses = explicitCount)
            } else {
                saathiViewModel.incrementWaterIntake(1)
            }
            return when (language) {
                AppLanguage.MALAYALAM -> "വെള്ളം കുടിച്ച കണക്ക് രേഖപ്പെടുത്തി. ഇന്ന് ഇതുവരെ $next/$goal ഗ്ലാസ്."
                AppLanguage.HINDI -> "पानी की मात्रा दर्ज की गई। आज अब तक $next/$goal गिलास।"
                AppLanguage.ENGLISH -> "Updated water intake. Today's total is $next/$goal glasses."
            }
        }

        // Memory / routine recall in fallback mode
        if (containsAny(lower, "remember", "memory", "routine", "habit", "ഓർമ്മ", "ദിനചര്യ", "याद", "दिनचर्या")) {
            val memCtx = saathiViewModel.buildPromptMemoryContext(text)
            val routineCtx = saathiViewModel.buildPromptRoutineContext()
            val combined = listOf(memCtx, routineCtx).filter { it.isNotBlank() }.joinToString("\n")
            return if (combined.isNotBlank()) {
                when (language) {
                    AppLanguage.MALAYALAM -> "നിങ്ങളെക്കുറിച്ച് ഞാൻ ഓർക്കുന്നത്:\n$combined"
                    AppLanguage.HINDI -> "आपके बारे में जो मुझे याद है:\n$combined"
                    AppLanguage.ENGLISH -> "Here is what I remember from your routine and notes:\n$combined"
                }
            } else {
                when (language) {
                    AppLanguage.MALAYALAM -> "ഇതുവരെ പ്രത്യേക ഓർമ്മകളൊന്നും രേഖപ്പെടുത്തിയിട്ടില്ല. സംസാരിക്കുമ്പോൾ നിങ്ങൾ പങ്കിടുന്ന കാര്യങ്ങൾ ഞാൻ ഓർത്തുവെക്കാം."
                    AppLanguage.HINDI -> "अभी तक कोई विशेष याद सहेजी नहीं गई है। बातचीत में आप जो साझा करेंगे, मैं उसे ध्यान रखूँगा।"
                    AppLanguage.ENGLISH -> "I haven't saved any personal memories or multi-day routine notes yet, and I will learn them as we chat and track your day."
                }
            }
        }

        // Mood / Sleep / Daily note
        if (containsAny(lower, "lonely", "sad", "tired", "happy", "sleep", "woke", "visited", "ഉറക്കം", "വിഷമം", "नींद", "अकेला", "उदास")) {
            if (containsAny(lower, "visited", "daughter", "son", "walked")) {
                saathiViewModel.recordActivity(title = text, source = RecordSource.AI_COMPANION)
                return when (language) {
                    AppLanguage.MALAYALAM -> "ഈ കുറിപ്പ് നിങ്ങളുടെ ആരോഗ്യ ഡയറിയിൽ രേഖപ്പെടുത്തി."
                    AppLanguage.HINDI -> "यह नोट आपकी दैनिक स्वास्थ्य डायरी में सहेज लिया गया है।"
                    AppLanguage.ENGLISH -> "Saved '$text' to your daily health and activity log."
                }
            }
            if (containsAny(lower, "sleep", "woke", "ഉറക്കം", "नींद")) {
                val wake = Regex("(\\d{1,2}(?::\\d{2})?\\s*(?:am|pm)?)", RegexOption.IGNORE_CASE).find(lower)?.value
                saathiViewModel.recordSleep("Okay", 7.0, wakeUpTimeLabel = wake, note = text, source = RecordSource.AI_COMPANION)
                return when (language) {
                    AppLanguage.MALAYALAM -> "ഉറക്കത്തിന്റെ വിവരം വെൽബീയിംഗിൽ രേഖപ്പെടുത്തി."
                    AppLanguage.HINDI -> "नींद का विवरण वेलबीइंग में दर्ज किया गया।"
                    AppLanguage.ENGLISH -> "Recorded your sleep update in Digital Wellbeing."
                }
            }
            val mood = MoodOption.fromRaw(lower)
            saathiViewModel.recordMood(mood.label, text, source = RecordSource.AI_COMPANION)
            return when (language) {
                AppLanguage.MALAYALAM -> "നിങ്ങളുടെ മനോഭാവം (${mood.label}) രേഖപ്പെടുത്തി."
                AppLanguage.HINDI -> "आपका मूड (${mood.label}) दर्ज कर लिया गया है।"
                AppLanguage.ENGLISH -> "Recorded mood check-in: ${mood.label}."
            }
        }

        // Family contacts
        if (containsAny(lower, "call", "contact", "family", "son", "daughter", "വിളിക്കുക", "മകൻ", "കോള", "कॉल", "बेटा", "परिवार")) {
            val first = state.closeContacts.firstOrNull()
            return if (first != null) {
                onUiFeedback(false, first, null)
                when (language) {
                    AppLanguage.MALAYALAM -> "നിങ്ങളുടെ കോൺടാക്റ്റിൽ ${first.name} (${first.relationship.label}) ഉണ്ട്. വിളിക്കാൻ താഴെയുള്ള ബട്ടൺ അമർത്തുക."
                    AppLanguage.HINDI -> "आपके संपर्क में ${first.name} (${first.relationship.label}) हैं। कॉल करने के लिए नीचे बटन दबाएं।"
                    AppLanguage.ENGLISH -> "I found ${first.name} (${first.relationship.label}). Tap the confirmation card below if you'd like to call now."
                }
            } else {
                onNavigateToContacts()
                when (language) {
                    AppLanguage.MALAYALAM -> "ഇതുവരെ അടിയന്തര കോൺടാക്റ്റുകൾ ചേർത്തിട്ടില്ല. ഞാൻ കോൺടാക്റ്റ് സ്ക്രീൻ തുറക്കാം."
                    AppLanguage.HINDI -> "अभी कोई संपर्क सहेजा नहीं गया है। मैं संपर्क स्क्रीन खोल रहा हूँ।"
                    AppLanguage.ENGLISH -> "No close contacts are saved yet. I'll open Close Contacts for you."
                }
            }
        }

        return when (language) {
            AppLanguage.MALAYALAM -> "ഞാൻ സാഥിയാണ്. ഇപ്പോൾ ടെക്സ്റ്റ് മോഡിലാണ് പ്രവർത്തിക്കുന്നത് — മരുന്നുകൾ, ഓർമ്മപ്പെടുത്തലുകൾ, വെള്ളം, കോൺടാക്റ്റുകൾ, അല്ലെങ്കിൽ SOS എന്നിവ ചോദിക്കാം."
            AppLanguage.HINDI -> "मैं साथी हूँ। अभी टेक्स्ट मोड में हूँ — आप दवाइयाँ, रिमाइंडर, पानी, परिवार कॉल या SOS के बारे में पूछ सकते हैं।"
            AppLanguage.ENGLISH -> "I'm Saathi in text fallback mode right now. You can check medicines, set reminders, log water or mood, call family, or open SOS anytime."
        }
    }

    private fun Map<String, Any>.stringArg(vararg keys: String): String {
        for (k in keys) {
            val v = this[k]?.toString()?.trim()
            if (!v.isNullOrBlank() && v != "null") return v
        }
        return ""
    }

    private fun Map<String, Any>.booleanArg(key: String, defaultIfMissing: Boolean = false): Boolean {
        val v = this[key] ?: return defaultIfMissing
        return when (v) {
            is Boolean -> v
            is String -> v.equals("true", ignoreCase = true)
            is Number -> v.toInt() == 1
            else -> defaultIfMissing
        }
    }

    private fun Map<String, Any>.intArg(vararg keys: String): Int? {
        for (k in keys) {
            when (val v = this[k]) {
                is Number -> return v.toInt()
                is String -> v.trim().toDoubleOrNull()?.toInt()?.let { return it }
            }
        }
        return null
    }

    private fun Map<String, Any>.doubleArg(vararg keys: String): Double? {
        for (k in keys) {
            when (val v = this[k]) {
                is Number -> return v.toDouble()
                is String -> v.trim().toDoubleOrNull()?.let { return it }
            }
        }
        return null
    }

    private fun containsAny(haystack: String, vararg needles: String): Boolean =
        needles.any { haystack.contains(it) }

    private fun errorJson(msg: String): String =
        jsonObject("success" to false, "error" to msg)

    private fun jsonObject(vararg entries: Pair<String, Any?>): String =
        entries.joinToString(prefix = "{", postfix = "}", separator = ",") { (k, v) ->
            "${jsonString(k)}:${jsonValue(v)}"
        }

    private fun jsonValue(value: Any?): String = when (value) {
        null -> "null"
        is Boolean, is Int, is Long, is Double, is Float -> value.toString()
        is Map<*, *> -> value.entries.joinToString(prefix = "{", postfix = "}", separator = ",") { (k, v) ->
            "${jsonString(k.toString())}:${jsonValue(v)}"
        }
        is Iterable<*> -> value.joinToString(prefix = "[", postfix = "]", separator = ",") { jsonValue(it) }
        else -> jsonString(value.toString())
    }

    private fun jsonString(raw: String): String = buildString {
        append('"')
        raw.forEach { ch ->
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
        append('"')
    }
}
