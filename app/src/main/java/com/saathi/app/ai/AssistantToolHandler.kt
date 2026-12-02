package com.saathi.app.ai

import com.saathi.app.data.models.BackendUserRole
import com.saathi.app.model.AppLanguage
import com.saathi.app.model.CloseContact
import com.saathi.app.model.UserRole
import com.saathi.app.state.SaathiUiState
import com.saathi.app.state.SaathiViewModel
import com.saathi.app.wellbeing.MoodOption
import com.saathi.app.wellbeing.SleepQuality
import com.saathi.app.wellbeing.WellbeingExerciseType
import io.elevenlabs.ClientTool
import io.elevenlabs.ClientToolResult
import java.time.LocalDate

/**
 * Validated Client Tool registry & offline/text fallback dispatcher for Saathi Companion.
 * Reuses existing SaathiViewModel repositories (medications, wellbeing, contacts, reminders, SOS)
 * and enforces user authentication, role checks, parameter validation, and confirmation gates.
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

    fun buildClientTools(): Map<String, ClientTool> = mapOf(
        "get_medication_schedule" to tool { _ -> handleGetMedicationSchedule() },
        "mark_medication_taken" to tool { params -> handleMarkMedicationTaken(params) },
        "record_mood_checkin" to tool { params -> handleRecordMood(params) },
        "record_sleep_log" to tool { params -> handleRecordSleep(params) },
        "record_water_intake" to tool { params -> handleRecordWater(params) },
        "start_breathing_exercise" to tool { _ -> handleStartExercise(WellbeingExerciseType.BREATHING) },
        "start_meditation_session" to tool { _ -> handleStartExercise(WellbeingExerciseType.MEDITATION) },
        "get_wellbeing_summary" to tool { _ -> handleGetWellbeingSummary() },
        "create_reminder" to tool { params -> handleCreateReminder(params) },
        "get_reminders" to tool { _ -> handleGetReminders() },
        "manage_reminder" to tool { params -> handleManageReminder(params) },
        "get_family_contacts" to tool { _ -> handleGetFamilyContacts() },
        "initiate_family_call" to tool { params -> handleInitiateFamilyCall(params) },
        "open_sos_emergency" to tool { _ -> handleOpenSosEmergency() },
        "open_app_section" to tool { params -> handleOpenAppSection(params) }
    )

    private fun tool(block: suspend (Map<String, Any>) -> ClientToolResult): ClientTool =
        object : ClientTool {
            override suspend fun execute(parameters: Map<String, Any>): ClientToolResult =
                runCatching { block(parameters) }.getOrElse { err ->
                    ClientToolResult.failure(errorJson("Tool execution failed: ${err.message ?: "unknown error"}"))
                }
        }

    private fun authorizeAccess(): Pair<Boolean, String?> {
        val state: SaathiUiState = saathiViewModel.uiState.value
        val role = state.selectedRole
        val user = state.currentUser
        // Allow local single-phone senior demo OR verified elderly/family Firebase session
        if (role == null && user == null) {
            return false to "User session is not active. Please sign in first."
        }
        if (user != null && user.role == BackendUserRole.FAMILY) {
            val linked = state.linkedElderlyProfiles.any { it.elderlyId == state.remoteConfig.elderlyId } ||
                state.remoteConfig.linkedFamilyMembers.contains(user.uid)
            if (!linked && state.remoteConfig.elderlyId == "default-appa-profile") {
                return false to "No linked senior profile authorized for this family account."
            }
        }
        return true to null
    }

    private fun handleGetMedicationSchedule(): ClientToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return ClientToolResult.failure(errorJson(err!!))

        val today = LocalDate.now().toString()
        val meds = saathiViewModel.uiState.value.wellbeing.medications
        val medsJson = meds.map { med ->
            buildMap<String, Any?> {
                put("id", med.id)
                put("name", med.name)
                put("dosage", med.dosage)
                put("time", med.timeSlotLabel)
                put("instructions", med.instructions)
                put("takenToday", med.isTakenOn(today))
                if (med.isTakenOn(today) && !med.takenAtLabel.isNullOrBlank()) {
                    put("takenAt", med.takenAtLabel)
                } else {
                    put("status", "Not recorded as taken today")
                }
            }
        }
        return ClientToolResult.success(
            jsonObject(
                "success" to true,
                "date" to today,
                "medications" to medsJson,
                "note" to "If takenToday is false, never assume the dose was taken; state clearly it is not recorded today."
            )
        )
    }

    private fun handleMarkMedicationTaken(params: Map<String, Any>): ClientToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return ClientToolResult.failure(errorJson(err!!))

        val query = (params["medication_name"] as? String
            ?: params["medication_id"] as? String)?.trim().orEmpty()
        if (query.isBlank() || query.length > 80) {
            return ClientToolResult.failure(errorJson("Missing or invalid 'medication_name'."))
        }
        val confirmed = params.booleanArg("confirmed")
        if (!confirmed) {
            return ClientToolResult.success(
                jsonObject(
                    "success" to false,
                    "requiresConfirmation" to true,
                    "message" to "Ask the user to confirm before marking '$query' as taken."
                )
            )
        }
        val updated = saathiViewModel.markMedicationTaken(query)
            ?: return ClientToolResult.failure(errorJson("No medication matching '$query' was found in the schedule."))

        onUiFeedback(false, null, "${updated.name} recorded as taken at ${updated.takenAtLabel}.")
        return ClientToolResult.success(
            jsonObject(
                "success" to true,
                "medicationName" to updated.name,
                "takenAt" to (updated.takenAtLabel ?: "just now")
            )
        )
    }

    private fun handleRecordMood(params: Map<String, Any>): ClientToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return ClientToolResult.failure(errorJson(err!!))

        val moodRaw = (params["mood"] as? String)?.trim().orEmpty()
        if (moodRaw.isBlank() || moodRaw.length > 40) {
            return ClientToolResult.failure(errorJson("Provide a valid mood such as Happy, Calm, Tired, Worried, Lonely, or Unwell."))
        }
        val note = (params["note"] as? String)?.trim()?.take(160).orEmpty()
        val entry = saathiViewModel.recordMood(moodRaw, note)
        onUiFeedback(false, null, "Mood saved: ${entry.mood}")
        return ClientToolResult.success(
            jsonObject(
                "success" to true,
                "mood" to entry.mood,
                "time" to entry.timeLabel
            )
        )
    }

    private fun handleRecordSleep(params: Map<String, Any>): ClientToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return ClientToolResult.failure(errorJson(err!!))

        val qualityRaw = (params["quality"] as? String)?.trim().orEmpty()
        if (qualityRaw.isBlank()) {
            return ClientToolResult.failure(errorJson("Provide sleep quality: Good, Okay, or Poor."))
        }
        val hours = (params["hours_slept"] as? Number)?.toDouble() ?: 7.0
        val note = (params["note"] as? String)?.trim()?.take(160).orEmpty()
        val entry = saathiViewModel.recordSleep(qualityRaw, hours, note)
        onUiFeedback(false, null, "Sleep logged: ${entry.quality}")
        return ClientToolResult.success(
            jsonObject(
                "success" to true,
                "quality" to entry.quality,
                "hoursSlept" to entry.hoursSlept,
                "date" to entry.dateIso
            )
        )
    }

    private fun handleRecordWater(params: Map<String, Any>): ClientToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return ClientToolResult.failure(errorJson(err!!))

        val glasses = ((params["glasses"] as? Number)?.toInt() ?: 1).coerceIn(1, 5)
        val total = saathiViewModel.incrementWaterIntake(glasses)
        val goal = saathiViewModel.uiState.value.wellbeing.waterGoalGlasses
        onUiFeedback(false, null, "Water intake updated: $total/$goal glasses today.")
        return ClientToolResult.success(
            jsonObject(
                "success" to true,
                "waterGlassesToday" to total,
                "goalGlasses" to goal
            )
        )
    }

    private fun handleStartExercise(type: WellbeingExerciseType): ClientToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return ClientToolResult.failure(errorJson(err!!))

        saathiViewModel.startWellbeingExercise(type)
        onNavigateToWellbeing()
        onUiFeedback(false, null, "Started guided ${type.name.lowercase()} session.")
        return ClientToolResult.success(
            jsonObject(
                "success" to true,
                "exercise" to type.name.lowercase(),
                "status" to "Guided session opened on screen."
            )
        )
    }

    private fun handleGetWellbeingSummary(): ClientToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return ClientToolResult.failure(errorJson(err!!))

        val today = LocalDate.now().toString()
        val wb = saathiViewModel.uiState.value.wellbeing
        val takenCount = wb.medications.count { it.isTakenOn(today) }
        val water = if (wb.waterDateIso == today) wb.waterGlassesToday else 0
        val breathing = if (wb.exerciseDateIso == today) wb.breathingMinutesToday else 0
        val meditation = if (wb.exerciseDateIso == today) wb.meditationMinutesToday else 0
        val latestMood = wb.moodHistory.firstOrNull()
        val latestSleep = wb.sleepHistory.firstOrNull()

        return ClientToolResult.success(
            jsonObject(
                *buildList<Pair<String, Any?>> {
                    add("success" to true)
                    add("date" to today)
                    add("checkedInToday" to saathiViewModel.uiState.value.hasCheckedInToday)
                    add("medicationsTaken" to takenCount)
                    add("medicationsTotal" to wb.medications.size)
                    add("waterGlassesToday" to water)
                    add("waterGoal" to wb.waterGoalGlasses)
                    add("breathingMinutesToday" to breathing)
                    add("meditationMinutesToday" to meditation)
                    if (latestMood != null) add("latestMood" to "${latestMood.mood} at ${latestMood.timeLabel}")
                    if (latestSleep != null) add("latestSleep" to "${latestSleep.quality} (${latestSleep.hoursSlept} hrs)")
                }.toTypedArray()
            )
        )
    }

    private fun handleCreateReminder(params: Map<String, Any>): ClientToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return ClientToolResult.failure(errorJson(err!!))

        val title = (params["title"] as? String)?.trim().orEmpty()
        val timeLabel = (params["time_label"] as? String)?.trim().orEmpty()
        if (title.length < 2 || title.length > 100 || timeLabel.isBlank()) {
            return ClientToolResult.failure(errorJson("Both 'title' and 'time_label' (e.g. '8:00 PM') are required."))
        }
        val confirmed = params.booleanArg("confirmed")
        if (!confirmed) {
            return ClientToolResult.success(
                jsonObject(
                    "success" to false,
                    "requiresConfirmation" to true,
                    "message" to "Ask the user to confirm creating reminder '$title' at '$timeLabel' before saving."
                )
            )
        }
        val category = (params["category"] as? String)?.trim()?.take(24) ?: "routine"
        val created = saathiViewModel.addReminder(title = title, timeLabel = timeLabel, category = category)
        onUiFeedback(false, null, "Reminder saved: ${created.title} at ${created.timeLabel}")
        return ClientToolResult.success(
            jsonObject(
                "success" to true,
                "reminderId" to created.id,
                "title" to created.title,
                "time" to created.timeLabel
            )
        )
    }

    private fun handleGetReminders(): ClientToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return ClientToolResult.failure(errorJson(err!!))

        val reminders = saathiViewModel.uiState.value.wellbeing.reminders.filter { it.isActive }
        val list = reminders.map { r ->
            mapOf(
                "id" to r.id,
                "title" to r.title,
                "time" to r.timeLabel,
                "category" to r.category
            )
        }
        return ClientToolResult.success(
            jsonObject(
                "success" to true,
                "count" to reminders.size,
                "reminders" to list
            )
        )
    }

    private fun handleManageReminder(params: Map<String, Any>): ClientToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return ClientToolResult.failure(errorJson(err!!))

        val target = (params["reminder_title_or_id"] as? String)?.trim().orEmpty()
        val action = (params["action"] as? String)?.trim()?.lowercase().orEmpty()
        if (target.isBlank() || action !in setOf("cancel", "update")) {
            return ClientToolResult.failure(errorJson("Provide 'reminder_title_or_id' and action ('cancel' or 'update')."))
        }
        val confirmed = params.booleanArg("confirmed")
        if (!confirmed) {
            return ClientToolResult.success(
                jsonObject(
                    "success" to false,
                    "requiresConfirmation" to true,
                    "message" to "Ask the user to confirm before ${action}ing reminder '$target'."
                )
            )
        }
        val newTime = (params["new_time_label"] as? String)?.trim()
        val newTitle = (params["new_title"] as? String)?.trim()
        val res = saathiViewModel.updateOrCancelReminder(
            reminderIdOrTitle = target,
            cancel = action == "cancel",
            newTimeLabel = newTime,
            newTitle = newTitle
        ) ?: return ClientToolResult.failure(errorJson("No reminder matching '$target' was found."))

        val summary = if (action == "cancel") {
            "Reminder '${res.title}' cancelled."
        } else {
            "Reminder updated: '${res.title}' at ${res.timeLabel}."
        }
        onUiFeedback(false, null, summary)
        return ClientToolResult.success(
            jsonObject(
                "success" to true,
                "message" to summary
            )
        )
    }

    private fun handleGetFamilyContacts(): ClientToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return ClientToolResult.failure(errorJson(err!!))

        val state = saathiViewModel.uiState.value
        val contactsList = state.closeContacts.map { contact ->
            mapOf(
                "name" to contact.name,
                "relationship" to contact.relationship.label
            )
        }
        val connectedFamilyCount = state.linkedFamilyMembers.size
            .coerceAtLeast(state.remoteConfig.linkedFamilyMembers.size)
        return ClientToolResult.success(
            jsonObject(
                "success" to true,
                "familyAccountConnected" to (connectedFamilyCount > 0),
                "connectedFamilyCount" to connectedFamilyCount,
                "contactsCount" to state.closeContacts.size,
                "contacts" to contactsList
            )
        )
    }

    private fun handleInitiateFamilyCall(params: Map<String, Any>): ClientToolResult {
        val (ok, err) = authorizeAccess()
        if (!ok) return ClientToolResult.failure(errorJson(err!!))

        val query = (params["contact_name"] as? String
            ?: params["relationship"] as? String)?.trim().orEmpty()
        if (query.isBlank()) {
            return ClientToolResult.failure(errorJson("Specify which contact name or relationship (e.g. Son, Daughter) to call."))
        }
        val contacts = saathiViewModel.uiState.value.closeContacts
        if (contacts.isEmpty()) {
            return ClientToolResult.failure(errorJson("No saved Close Contacts found. Offer to open Close Contacts screen so the user can add one."))
        }
        val matches = contacts.filter {
            it.name.contains(query, ignoreCase = true) ||
                it.relationship.label.contains(query, ignoreCase = true) ||
                it.relationship.name.equals(query, ignoreCase = true)
        }
        if (matches.isEmpty()) {
            val names = contacts.joinToString(", ") { "${it.name} (${it.relationship.label})" }
            return ClientToolResult.failure(errorJson("Could not find '$query'. Saved contacts are: $names."))
        }
        if (matches.size > 1 && matches.none { it.name.equals(query, ignoreCase = true) }) {
            val options = matches.joinToString(", ") { "${it.name} (${it.relationship.label})" }
            return ClientToolResult.success(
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
            return ClientToolResult.success(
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
        return ClientToolResult.success(
            jsonObject(
                "success" to true,
                "dialingContact" to target.name,
                "relationship" to target.relationship.label
            )
        )
    }

    private fun handleOpenSosEmergency(): ClientToolResult {
        onUiFeedback(true, null, null)
        onNavigateToSos()
        return ClientToolResult.success(
            jsonObject(
                "success" to true,
                "sosOpened" to true,
                "message" to "Opened Saathi SOS Emergency screen. Reassure the user calmly."
            )
        )
    }

    private fun handleOpenAppSection(params: Map<String, Any>): ClientToolResult {
        val section = (params["section"] as? String)?.trim()?.lowercase().orEmpty()
        when (section) {
            "contacts", "close_contacts", "emergency_contacts" -> onNavigateToContacts()
            "wellbeing", "health", "medications", "reminders" -> onNavigateToWellbeing()
            "digital_guard", "scam_check" -> onNavigateToDigitalGuard()
            "sos", "emergency" -> onNavigateToSos()
            else -> return ClientToolResult.failure(errorJson("Unsupported section '$section'."))
        }
        return ClientToolResult.success(
            jsonObject(
                "success" to true,
                "opened" to section
            )
        )
    }

    /**
     * Local offline / quota-exhausted fallback for typed messages in English, Malayalam, and Hindi.
     * Never invents data and uses the same real SaathiViewModel repositories & offline SOS route.
     */
    fun handleOfflineOrFallbackMessage(rawText: String, language: AppLanguage): String {
        val text = rawText.trim()
        val lower = text.lowercase()

        // 1. Emergency / SOS detection (always works offline)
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

        // 2. Medication lookup
        if (containsAny(lower, "tablet", "medicine", "medication", "pill", "മരുന്ന്", "ടാബ്‌ലെറ്റ്", "दवा", "गोली")) {
            val meds = state.wellbeing.medications
            val summary = meds.joinToString("\n") { med ->
                val status = if (med.isTakenOn(today)) "Taken (${med.takenAtLabel ?: "today"})" else "Not recorded today"
                "• ${med.name} (${med.timeSlotLabel}): $status"
            }
            return when (language) {
                AppLanguage.MALAYALAM -> "ഇന്നത്തെ മരുന്നുകളുടെ വിവരങ്ങൾ:\n$summary"
                AppLanguage.HINDI -> "आज की दवाइयों का विवरण:\n$summary"
                AppLanguage.ENGLISH -> "Here is your medication record for today:\n$summary"
            }
        }

        // 3. Breathing / meditation
        if (containsAny(lower, "breath", "breathe", "meditat", "ശ്വാസം", "ധ്യാനം", "सांस", "ध्यान")) {
            val type = if (containsAny(lower, "meditat", "ധ്യാനം", "ध्यान")) {
                WellbeingExerciseType.MEDITATION
            } else {
                WellbeingExerciseType.BREATHING
            }
            saathiViewModel.startWellbeingExercise(type)
            onNavigateToWellbeing()
            return when (language) {
                AppLanguage.MALAYALAM -> "ഞാൻ നിങ്ങൾക്കായി ശ്വസന/ധ്യാന സെഷൻ തുറക്കുകയാണ്."
                AppLanguage.HINDI -> "मैं आपके लिए अभ्यास सत्र खोल रहा हूँ।"
                AppLanguage.ENGLISH -> "Opening your guided calming exercise now."
            }
        }

        // 4. Water intake
        if (containsAny(lower, "water", "drink", "വെള്ളം", "पानी")) {
            val next = saathiViewModel.incrementWaterIntake(1)
            val goal = state.wellbeing.waterGoalGlasses
            return when (language) {
                AppLanguage.MALAYALAM -> "ഒരു ഗ്ലാസ് വെള്ളം രേഖപ്പെടുത്തി. ഇന്ന് ഇതുവരെ $next/$goal ഗ്ലാസ്."
                AppLanguage.HINDI -> "एक गिलास पानी दर्ज किया गया। आज अब तक $next/$goal गिलास।"
                AppLanguage.ENGLISH -> "Recorded 1 glass of water. Today's total is $next/$goal glasses."
            }
        }

        // 5. Mood / Sleep
        if (containsAny(lower, "lonely", "sad", "tired", "happy", "sleep", "ഉറക്കം", "വിഷമം", "नींद", "अकेला", "उदास")) {
            if (containsAny(lower, "sleep", "ഉറക്കം", "नींद")) {
                return when (language) {
                    AppLanguage.MALAYALAM -> "അത് കേട്ടതിൽ വിഷമമുണ്ട്. വെൽബീയിംഗ് പേജിൽ പോയി ഉറക്കത്തിന്റെ വിവരം രേഖപ്പെടുത്താമോ?"
                    AppLanguage.HINDI -> "यह सुनकर दुख हुआ। क्या आप अपनी नींद की जानकारी वेलबीइंग पेज पर दर्ज करना चाहेंगे?"
                    AppLanguage.ENGLISH -> "I'm sorry to hear that. Would you like me to open Wellbeing so you can record how you slept?"
                }
            }
            val mood = if (containsAny(lower, "lonely", "അकेला")) MoodOption.LONELY else MoodOption.TIRED
            saathiViewModel.recordMood(mood.label, text)
            return when (language) {
                AppLanguage.MALAYALAM -> "നിങ്ങളുടെ മനോഭാവം രേഖപ്പെടുത്തി. കുടുംബാംഗത്തെ വിളിക്കണോ അതോ അല്പനേരം സംസാരിക്കണോ?"
                AppLanguage.HINDI -> "मैंने आपका मूड दर्ज कर लिया है। क्या आप परिवार के किसी सदस्य को कॉल करना चाहेंगे?"
                AppLanguage.ENGLISH -> "I've noted how you're feeling. Would you like to call a family member or open Wellbeing?"
            }
        }

        // 6. Family contacts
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
            AppLanguage.MALAYALAM -> "ഞാൻ സാഥിയാണ്. ഇപ്പോൾ ടെക്സ്റ്റ് മോഡിലാണ് പ്രവർത്തിക്കുന്നത് — മരുന്നുകൾ, വെള്ളം, കോൺടാക്റ്റുകൾ, അല്ലെങ്കിൽ SOS എന്നിവ ചോദിക്കാം."
            AppLanguage.HINDI -> "मैं साथी हूँ। अभी टेक्स्ट मोड में हूँ — आप दवाइयाँ, पानी, परिवार कॉल या SOS के बारे में पूछ सकते हैं।"
            AppLanguage.ENGLISH -> "I'm Saathi in offline/text mode right now. You can check today's medicines, log water, check contacts, or open SOS anytime."
        }
    }

    private fun Map<String, Any>.booleanArg(key: String): Boolean = when (val v = this[key]) {
        is Boolean -> v
        is String -> v.equals("true", ignoreCase = true)
        is Number -> v.toInt() == 1
        else -> false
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
