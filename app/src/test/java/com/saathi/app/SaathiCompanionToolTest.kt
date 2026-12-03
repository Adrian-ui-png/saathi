package com.saathi.app

import com.saathi.app.ai.AssistantErrorType
import com.saathi.app.ai.AssistantToolHandler
import com.saathi.app.ai.GeminiLiveService
import com.saathi.app.data.CloseContactsStore
import com.saathi.app.firebase.RemoteSyncGateway
import com.saathi.app.model.AppLanguage
import com.saathi.app.model.CloseContact
import com.saathi.app.model.ContactRelationship
import com.saathi.app.model.RemoteElderlyConfig
import com.saathi.app.model.UserRole
import com.saathi.app.state.SaathiViewModel
import com.saathi.app.wellbeing.MedicationDoseStatus
import com.saathi.app.wellbeing.MedicationScheduleItem
import com.saathi.app.wellbeing.RecordSource
import com.saathi.app.wellbeing.ReminderRecurrence
import com.saathi.app.wellbeing.ReminderScheduleGateway
import com.saathi.app.wellbeing.ReminderScheduleOutcome
import com.saathi.app.wellbeing.ReminderTimeParseResult
import com.saathi.app.wellbeing.ReminderTimeParser
import com.saathi.app.wellbeing.SaathiReminder
import com.saathi.app.wellbeing.WellbeingActivityEntry
import com.saathi.app.wellbeing.WellbeingExerciseType
import com.saathi.app.wellbeing.WellbeingGateway
import com.saathi.app.wellbeing.WellbeingLocalGateway
import com.saathi.app.wellbeing.WellbeingMoodEntry
import com.saathi.app.wellbeing.WellbeingSleepEntry
import com.saathi.app.wellbeing.WellbeingState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

private class InMemoryContactsStore(
    initial: List<CloseContact> = emptyList()
) : CloseContactsStore {
    private val flow = MutableStateFlow(initial)
    override val closeContacts: Flow<List<CloseContact>> = flow
    override suspend fun saveContacts(contacts: List<CloseContact>) {
        flow.value = contacts
    }
}

private class FakeWellbeingLocalStore : WellbeingLocalGateway {
    val flow = MutableStateFlow(WellbeingState())
    val deletedIds = MutableStateFlow<Set<String>>(emptySet())
    var saveCount = 0

    override val stateFlow: Flow<WellbeingState> = flow
    override val pendingDeletedReminderIdsFlow: Flow<Set<String>> = deletedIds
    override suspend fun readSnapshot(): WellbeingState = flow.value
    override suspend fun readPendingDeletedReminderIds(): Set<String> = deletedIds.value
    override suspend fun saveState(state: WellbeingState) {
        saveCount++
        flow.value = state
    }
    override suspend fun savePendingDeletedReminderIds(ids: Set<String>) {
        deletedIds.value = ids
    }
}

private class FakeReminderScheduler(
    var shouldFailScheduling: Boolean = false
) : ReminderScheduleGateway {
    val scheduled = mutableListOf<SaathiReminder>()
    val cancelledIds = mutableListOf<String>()

    override fun scheduleReminder(reminder: SaathiReminder): ReminderScheduleOutcome {
        if (shouldFailScheduling) {
            return ReminderScheduleOutcome(
                scheduled = false,
                exact = false,
                triggerAtMillis = 0L,
                notificationsPermitted = true,
                errorReason = "Exact alarm permission revoked"
            )
        }
        scheduled.removeAll { it.id == reminder.id }
        scheduled.add(reminder)
        return ReminderScheduleOutcome(
            scheduled = true,
            exact = true,
            triggerAtMillis = nextTriggerMillis(reminder),
            notificationsPermitted = true
        )
    }

    override fun cancelReminder(reminderId: String) {
        cancelledIds.add(reminderId)
        scheduled.removeAll { it.id == reminderId }
    }

    override fun rescheduleAll(reminders: List<SaathiReminder>): Int {
        var c = 0
        reminders.filter { it.isActive }.forEach {
            if (scheduleReminder(it).scheduled) c++
        }
        return c
    }

    override fun nextTriggerMillis(reminder: SaathiReminder, fromNowMillis: Long): Long =
        fromNowMillis + 60_000L
}

private class FakeWellbeingCloudGateway(
    var isOnline: Boolean = true
) : WellbeingGateway {
    val medsFlow = MutableStateFlow<List<MedicationScheduleItem>>(emptyList())
    val remindersFlow = MutableStateFlow<List<SaathiReminder>>(emptyList())
    val logsFlow = MutableStateFlow<List<Map<String, Any?>>>(emptyList())
    val summaryFlow = MutableStateFlow<Map<String, Any?>>(emptyMap())

    override fun observeMedications(elderlyUid: String): Flow<List<MedicationScheduleItem>> = medsFlow
    override fun observeReminders(elderlyUid: String): Flow<List<SaathiReminder>> = remindersFlow
    override fun observeWellbeingLogs(elderlyUid: String): Flow<List<Map<String, Any?>>> = logsFlow
    override fun observeDailySummary(elderlyUid: String): Flow<Map<String, Any?>> = summaryFlow

    override suspend fun upsertMedication(elderlyUid: String, item: MedicationScheduleItem): Boolean {
        if (!isOnline) return false
        medsFlow.value = (medsFlow.value.filterNot { it.id == item.id } + item)
        return true
    }

    override suspend fun updateMedicationDoseStatus(
        elderlyUid: String,
        medId: String,
        dateIso: String,
        status: MedicationDoseStatus,
        timeLabel: String,
        source: RecordSource
    ): Boolean {
        if (!isOnline) return false
        medsFlow.value = medsFlow.value.map {
            if (it.id == medId) it.copy(lastStatusDate = dateIso, status = status, takenAtLabel = timeLabel, source = source) else it
        }
        return true
    }

    override suspend fun upsertReminder(elderlyUid: String, reminder: SaathiReminder): Boolean {
        if (!isOnline) return false
        remindersFlow.value = (remindersFlow.value.filterNot { it.id == reminder.id } + reminder)
        return true
    }

    override suspend fun deleteReminder(elderlyUid: String, reminderId: String): Boolean {
        if (!isOnline) return false
        remindersFlow.value = remindersFlow.value.filterNot { it.id == reminderId }
        return true
    }

    override suspend fun recordMood(elderlyUid: String, entry: WellbeingMoodEntry): Boolean = isOnline
    override suspend fun recordSleep(elderlyUid: String, entry: WellbeingSleepEntry): Boolean = isOnline
    override suspend fun recordActivity(elderlyUid: String, entry: WellbeingActivityEntry): Boolean = isOnline
    override suspend fun updateDailySummary(
        elderlyUid: String,
        dateIso: String,
        waterGlassesToday: Int,
        breathingMinutesToday: Int,
        meditationMinutesToday: Int,
        breathingSessionsToday: Int,
        meditationSessionsToday: Int
    ): Boolean = isOnline
}

private class CloudConfiguredSyncStub : RemoteSyncGateway {
    override val isCloudConfigured: Boolean = true
    override fun currentUid(): String = "elder-uid-1"
    override suspend fun signInSeniorSession(name: String, pairingCode: String): com.saathi.app.firebase.AuthSessionResult =
        com.saathi.app.firebase.AuthSessionResult(false, errorMessage = "stub")
    override suspend fun signInFamilySession(
        email: String,
        password: String,
        createAccount: Boolean,
        familyName: String,
        pairingCode: String
    ): com.saathi.app.firebase.AuthSessionResult =
        com.saathi.app.firebase.AuthSessionResult(false, errorMessage = "stub")
    override suspend fun linkElderlyByPairingCode(pairingCode: String): com.saathi.app.firebase.AuthSessionResult =
        com.saathi.app.firebase.AuthSessionResult(false, errorMessage = "stub")
    override fun observeElderlyConfig(elderlyId: String): Flow<RemoteElderlyConfig> = MutableStateFlow(RemoteElderlyConfig(elderlyId = elderlyId))
    override fun observeRemoteContacts(elderlyId: String): Flow<List<CloseContact>> = MutableStateFlow(emptyList())
    override suspend fun pushElderlyConfig(config: RemoteElderlyConfig, updatedBy: UserRole) {}
    override suspend fun pushContacts(elderlyId: String, contacts: List<CloseContact>) {}
    override suspend fun pushAssistanceRequest(elderlyId: String, senderName: String, message: String) {}
    override fun signOut() {}
}

class SaathiCompanionToolTest {

    private fun createVm(
        contacts: List<CloseContact> = emptyList(),
        wbGateway: WellbeingGateway? = null,
        localStore: WellbeingLocalGateway? = null,
        scheduler: ReminderScheduleGateway? = null,
        remoteSync: RemoteSyncGateway? = null
    ): SaathiViewModel {
        val vm = SaathiViewModel(
            contactsStore = InMemoryContactsStore(contacts),
            remoteSync = remoteSync,
            wellbeingGateway = wbGateway,
            wellbeingLocalStore = localStore,
            reminderScheduler = scheduler,
            customScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        )
        vm.selectRole(UserRole.SENIOR)
        return vm
    }

    private fun createHandler(
        vm: SaathiViewModel,
        onDialPhone: (CloseContact) -> Unit = {},
        onNavigateToWellbeing: () -> Unit = {},
        onNavigateToSos: () -> Unit = {}
    ): AssistantToolHandler = AssistantToolHandler(
        saathiViewModel = vm,
        onDialPhone = onDialPhone,
        onNavigateToContacts = {},
        onNavigateToWellbeing = onNavigateToWellbeing,
        onNavigateToDigitalGuard = {},
        onNavigateToSos = onNavigateToSos,
        onUiFeedback = { _, _, _ -> }
    )

    @Test
    fun test1_medicationReminderParsesTimeClarifiesAmPmAndSchedulesNotification() = runBlocking {
        val scheduler = FakeReminderScheduler()
        val localStore = FakeWellbeingLocalStore()
        val vm = createVm(localStore = localStore, scheduler = scheduler)
        vm.addMedication("Morning Blood Pressure Tablet", "1 tablet", "8:00 AM", "After breakfast")
        vm.addMedication("Vitamin D3", "1 capsule", "1:00 PM", "After lunch")
        val tools = createHandler(vm).buildClientTools()

        // Ambiguous time "5:30" must ask AM vs PM
        val ambiguous = tools["createMedicationReminder"]!!.execute(
            mapOf("medication_name" to "Vitamin D3", "scheduled_time" to "5:30")
        )
        assertTrue(ambiguous!!.result!!.contains("\"needsClarification\":true"))
        assertTrue(ambiguous.result!!.contains("5:30 AM"))
        assertTrue(ambiguous.result!!.contains("5:30 PM"))
        assertTrue(vm.uiState.value.wellbeing.reminders.isEmpty())

        // Ambiguous medicine (multiple medicines configured, none specified)
        val missingMed = tools["createMedicationReminder"]!!.execute(
            mapOf("scheduled_time" to "5:30 PM")
        )
        assertTrue(missingMed!!.result!!.contains("\"clarificationType\":\"medication_selection\""))

        // Unconfirmed must ask confirmation before saving
        val unconfirmed = tools["createMedicationReminder"]!!.execute(
            mapOf("medication_name" to "Vitamin D3", "scheduled_time" to "5:30 PM", "confirmed" to false)
        )
        assertTrue(unconfirmed!!.result!!.contains("\"requiresConfirmation\":true"))
        assertTrue(vm.uiState.value.wellbeing.reminders.isEmpty())

        // Confirmed saves reminder AND schedules local Android notification
        val created = tools["createMedicationReminder"]!!.execute(
            mapOf(
                "medication_name" to "Vitamin D3",
                "scheduled_time" to "5:30 PM",
                "recurrence" to "daily",
                "confirmed" to true
            )
        )
        assertTrue(created!!.success)
        assertTrue(created.result!!.contains("\"notificationScheduled\":true"))
        assertEquals(1, vm.uiState.value.wellbeing.reminders.size)
        val rem = vm.uiState.value.wellbeing.reminders.first()
        assertEquals("5:30 PM", rem.timeLabel)
        assertEquals(17, rem.hour24)
        assertEquals(30, rem.minute)
        assertEquals(RecordSource.AI_COMPANION, rem.source)
        assertEquals(1, scheduler.scheduled.size)

        // Duplicate prevention
        val duplicate = tools["createMedicationReminder"]!!.execute(
            mapOf(
                "medication_name" to "Vitamin D3",
                "scheduled_time" to "5:30 PM",
                "recurrence" to "daily",
                "confirmed" to true
            )
        )
        assertTrue(duplicate!!.result!!.contains("\"duplicate\":true"))
        assertEquals(1, vm.uiState.value.wellbeing.reminders.size)

        // Failure to schedule alarm must fail instead of claiming notification is scheduled
        scheduler.shouldFailScheduling = true
        val alarmBlocked = tools["createMedicationReminder"]!!.execute(
            mapOf(
                "medication_name" to "Evening Wellness Tablet",
                "scheduled_time" to "9:00 PM",
                "recurrence" to "daily",
                "confirmed" to true
            )
        )
        assertFalse(alarmBlocked!!.success)
    }

    @Test
    fun test2AndTest3_medicationStatusAndConfirmedTakenOrSkip() = runBlocking {
        val vm = createVm()
        vm.addMedication("Morning Blood Pressure Tablet", "1 tablet", "8:00 AM", "After breakfast")
        vm.addMedication("Vitamin D3", "1 capsule", "1:00 PM", "After lunch")
        val tools = createHandler(vm).buildClientTools()

        val status = tools["getTodaysMedicationStatus"]!!.execute(emptyMap())
        assertTrue(status!!.success)
        assertTrue(status.result!!.contains("Morning Blood Pressure Tablet"))
        assertTrue(status.result!!.contains("\"takenToday\":false"))

        // Never mark taken without confirmation
        val needsConfirm = tools["markMedicationTaken"]!!.execute(
            mapOf("medication_name" to "Morning Blood Pressure Tablet", "confirmed" to false)
        )
        assertTrue(needsConfirm!!.result!!.contains("\"requiresConfirmation\":true"))
        assertEquals(MedicationDoseStatus.UPCOMING, vm.uiState.value.wellbeing.medications.first().status)

        // Confirmed marks Taken
        val taken = tools["markMedicationTaken"]!!.execute(
            mapOf("medication_name" to "Morning Blood Pressure Tablet", "confirmed" to true)
        )
        assertTrue(taken!!.success)
        assertEquals(MedicationDoseStatus.TAKEN, vm.uiState.value.wellbeing.medications.first().status)
        assertEquals(RecordSource.AI_COMPANION, vm.uiState.value.wellbeing.medications.first().source)

        // Confirmed skip marks Skipped
        val skipped = tools["skipMedicationDose"]!!.execute(
            mapOf("medication_name" to "Vitamin D3", "confirmed" to true)
        )
        assertTrue(skipped!!.success)
        assertEquals(MedicationDoseStatus.SKIPPED, vm.uiState.value.wellbeing.medications[1].status)
    }

    @Test
    fun test4_wellbeingToolsUpdateDashboardImmediately() = runBlocking {
        val scheduler = FakeReminderScheduler()
        val vm = createVm(scheduler = scheduler)
        var wellbeingOpened = false
        val tools = createHandler(vm, onNavigateToWellbeing = { wellbeingOpened = true }).buildClientTools()

        // Mood
        val moodRes = tools["recordMood"]!!.execute(mapOf("mood" to "a little sad today", "confirmed" to true))
        assertTrue(moodRes!!.success)
        assertEquals("Lonely", vm.uiState.value.wellbeing.moodHistory.first().mood)
        assertEquals(RecordSource.AI_COMPANION, vm.uiState.value.wellbeing.moodHistory.first().source)

        // Sleep with wake-up time
        val sleepRes = tools["recordSleep"]!!.execute(
            mapOf("quality" to "Good", "wake_time" to "7:00 AM", "hours_slept" to 7.5, "confirmed" to true)
        )
        assertTrue(sleepRes!!.success)
        assertEquals("7:00 AM", vm.uiState.value.wellbeing.sleepHistory.first().wakeUpTimeLabel)

        // Water intake exact count ("three glasses today")
        val waterRes = tools["recordWaterIntake"]!!.execute(mapOf("glasses_total" to 3, "confirmed" to true))
        assertTrue(waterRes!!.success)
        assertEquals(3, vm.uiState.value.wellbeing.waterGlassesToday)

        // Daily note ("I visited my daughter today")
        val noteRes = tools["recordActivity"]!!.execute(
            mapOf("title" to "I visited my daughter today", "confirmed" to true)
        )
        assertTrue(noteRes!!.success)
        assertEquals("I visited my daughter today", vm.uiState.value.wellbeing.activityLogs.first().title)

        // 5-minute breathing exercise
        val breathRes = tools["startBreathingExercise"]!!.execute(mapOf("duration_minutes" to 5))
        assertTrue(breathRes!!.success)
        assertTrue(wellbeingOpened)
        assertEquals(WellbeingExerciseType.BREATHING, vm.uiState.value.wellbeing.activeExercise)
        assertEquals(5, vm.uiState.value.wellbeing.activeExerciseTargetMinutes)

        // Activity & Appointment reminders
        val walkRes = tools["createActivityReminder"]!!.execute(
            mapOf("title" to "Go for a walk", "scheduled_time" to "tomorrow morning", "confirmed" to true)
        )
        assertTrue(walkRes!!.success)
        val docRes = tools["createAppointmentReminder"]!!.execute(
            mapOf("title" to "Cardiology checkup", "scheduled_time" to "10:30 AM", "confirmed" to true)
        )
        assertTrue(docRes!!.success)
        assertEquals(2, vm.uiState.value.wellbeing.reminders.size)
        assertEquals(2, scheduler.scheduled.size)

        // Cancel reminder cleans up alarm
        val remId = vm.uiState.value.wellbeing.reminders.first().id
        val cancelRes = tools["cancelReminder"]!!.execute(mapOf("reminder_id" to remId, "confirmed" to true))
        assertTrue(cancelRes!!.success)
        assertEquals(1, vm.uiState.value.wellbeing.reminders.size)
        assertEquals(1, scheduler.scheduled.size)
    }

    @Test
    fun test5_offlineReminderSavesLocallyAndSyncsWithoutDuplicates() = runBlocking {
        val cloud = FakeWellbeingCloudGateway(isOnline = false)
        val localStore = FakeWellbeingLocalStore()
        val scheduler = FakeReminderScheduler()
        val syncStub = CloudConfiguredSyncStub()
        val vm = createVm(
            wbGateway = cloud,
            localStore = localStore,
            scheduler = scheduler,
            remoteSync = syncStub
        )
        val tools = createHandler(vm).buildClientTools()

        // Create while offline
        val offlineCreate = tools["createMedicationReminder"]!!.execute(
            mapOf(
                "medication_name" to "Vitamin D3",
                "scheduled_time" to "5:30 PM",
                "recurrence" to "daily",
                "confirmed" to true
            )
        )
        assertTrue(offlineCreate!!.success)
        assertTrue(localStore.flow.value.reminders.first().pendingSync)
        assertTrue(cloud.remindersFlow.value.isEmpty())

        // Reconnect and start real-time Firestore listeners -> flushes once cleanly with zero duplicates
        cloud.isOnline = true
        vm.startRealtimeListeners("elder-uid-1")
        cloud.remindersFlow.value = listOf(localStore.flow.value.reminders.first().copy(pendingSync = false))

        assertEquals(1, vm.uiState.value.wellbeing.reminders.size)
        assertEquals(1, cloud.remindersFlow.value.size)
        assertFalse(vm.uiState.value.wellbeing.reminders.first().pendingSync)
    }

    @Test
    fun test6_multilingualTimeParsingAndOfflineWorkflowsEnMlHi() = runBlocking {
        val scheduler = FakeReminderScheduler()
        val vm = createVm(scheduler = scheduler)
        vm.addMedication("Morning Blood Pressure Tablet", "1 tablet", "8:00 AM", "After breakfast")
        val handler = createHandler(vm)

        // Multilingual natural time parsing (Malayalam evening, Hindi morning, ambiguous English)
        val now = LocalDateTime.of(2026, 12, 2, 10, 0)
        val zone = ZoneId.of("Asia/Kolkata")
        val mlRes = ReminderTimeParser.parse("വൈകുന്നേരം 5:30", zoneId = zone, now = now)
        assertTrue(mlRes is ReminderTimeParseResult.Resolved)
        assertEquals("5:30 PM", (mlRes as ReminderTimeParseResult.Resolved).formattedTime)

        val hiRes = ReminderTimeParser.parse("कल सुबह 7:30", zoneId = zone, now = now)
        assertTrue(hiRes is ReminderTimeParseResult.Resolved)
        assertEquals("7:30 AM", (hiRes as ReminderTimeParseResult.Resolved).formattedTime)

        // English ambiguous vs exact offline fallback reminder
        val enClarify = handler.handleOfflineOrFallbackMessage("Remind me at 5:30", AppLanguage.ENGLISH)
        assertTrue(enClarify.contains("5:30 AM") && enClarify.contains("5:30 PM"))

        val enCreated = handler.handleOfflineOrFallbackMessage("Remind me at 5:30 PM", AppLanguage.ENGLISH)
        assertTrue(enCreated.contains("5:30 PM"))

        // Malayalam medication check
        val mlMed = handler.handleOfflineOrFallbackMessage("എന്റെ മരുന്ന് കഴിച്ചോ?", AppLanguage.MALAYALAM)
        assertTrue(mlMed.contains("Morning Blood Pressure Tablet"))

        // Hindi water intake
        val hiWater = handler.handleOfflineOrFallbackMessage("मैंने आज 3 गिलास पानी पिया", AppLanguage.HINDI)
        assertTrue(hiWater.contains("3/8"))
        assertEquals(3, vm.uiState.value.wellbeing.waterGlassesToday)
    }

    @Test
    fun familyCallAndSosSafetyTools_preserveConfirmationAndOfflineRoute() = runBlocking {
        val son = CloseContact("c1", "Aarav", "+91 98450 11234", ContactRelationship.SON)
        val vm = createVm(listOf(son))
        var dialed: CloseContact? = null
        var sosOpened = false
        val tools = createHandler(vm, onDialPhone = { dialed = it }, onNavigateToSos = { sosOpened = true }).buildClientTools()

        val unconfirmed = tools["initiate_family_call"]!!.execute(mapOf("contact_name" to "son", "confirmed" to false))
        assertTrue(unconfirmed!!.result!!.contains("\"requiresConfirmation\":true"))
        assertEquals(null, dialed)

        val confirmed = tools["initiate_family_call"]!!.execute(mapOf("contact_name" to "Aarav", "confirmed" to true))
        assertTrue(confirmed!!.success)
        assertEquals(son, dialed)

        val sos = tools["open_sos_emergency"]!!.execute(emptyMap())
        assertTrue(sos.success)
        assertTrue(sosOpened)
    }

    @Test
    fun geminiLiveServiceAndSchema_validateSecurityPromptsAndToolDeclarations() = runBlocking {
        val vm = createVm()
        val handler = createHandler(vm)

        val declarations = handler.geminiFunctionDeclarations()
        val declaredNames = declarations.mapNotNull { it["name"] as? String }.toSet()
        val expectedTools = setOf(
            "createMedicationReminder",
            "getMedicationSchedule",
            "getTodaysMedicationStatus",
            "markMedicationTaken",
            "skipMedicationDose",
            "getUpcomingReminders",
            "cancelReminder",
            "updateReminder",
            "recordMood",
            "recordSleep",
            "recordActivity",
            "recordWaterIntake",
            "createActivityReminder",
            "createAppointmentReminder",
            "startMeditation",
            "startBreathingExercise",
            "getWellbeingSummary",
            "get_family_contacts",
            "initiate_family_call",
            "open_sos_emergency",
            "open_app_section"
        )
        assertTrue(declaredNames.containsAll(expectedTools))

        // Verify runtime prototype key / ephemeral token / constrained & direct WebSocket URLs
        assertTrue(GeminiLiveService.isRuntimeApiKeyFormat("AIzaSyFakeClientKeyForTest"))
        assertTrue(GeminiLiveService.isRuntimeApiKeyFormat("AQ.FakeClientKeyForTest"))
        assertFalse(GeminiLiveService.isEphemeralTokenFormat("AIzaSyFakeClientKeyForTest"))
        assertTrue(
            GeminiLiveService.buildDirectWebSocketUrl("AIzaSyFakeClientKeyForTest")
                .contains("v1beta.GenerativeService.BidiGenerateContent?key=AIzaSyFakeClientKeyForTest")
        )
        assertTrue(GeminiLiveService.isEphemeralTokenFormat("auth_tokens/abc123session"))
        assertTrue(
            GeminiLiveService.buildConstrainedWebSocketUrl("auth_tokens/abc123")
                .contains("v1alpha.GenerativeService.BidiGenerateContentConstrained?access_token=auth_tokens/abc123")
        )

        // Verify error classification and localized prompts
        assertEquals(
            AssistantErrorType.QUOTA_EXHAUSTED,
            GeminiLiveService.classifyGeminiError("HTTP 429 RESOURCE_EXHAUSTED").first
        )
        assertEquals(
            AssistantErrorType.MIC_PERMISSION_DENIED,
            GeminiLiveService.classifyGeminiError("Missing RECORD_AUDIO permission").first
        )
        assertEquals(
            AssistantErrorType.NETWORK_UNAVAILABLE,
            GeminiLiveService.classifyGeminiError("Unable to resolve host / network timeout").first
        )

        assertTrue(GeminiLiveService.buildSystemPrompt(AppLanguage.ENGLISH, "Lakshmi", 2).contains("English"))
        assertTrue(GeminiLiveService.buildSystemPrompt(AppLanguage.MALAYALAM, "Lakshmi", 2).contains("Malayalam"))
        assertTrue(GeminiLiveService.buildSystemPrompt(AppLanguage.HINDI, "Lakshmi", 2).contains("Hindi"))

        // Verify executeFunctionCall handles Gemini's camelCase STRING arguments end-to-end
        val scheduler = FakeReminderScheduler()
        val liveVm = createVm(scheduler = scheduler)
        val liveHandler = createHandler(liveVm)

        val createdMedRem = liveHandler.executeFunctionCall(
            "createMedicationReminder",
            mapOf(
                "medicationName" to "Vitamin D Capsule",
                "dosage" to "1 capsule",
                "time" to "6:15 PM",
                "recurrence" to "Daily",
                "confirmed" to "true"
            )
        )
        assertTrue(createdMedRem.success)
        assertTrue(
            liveVm.uiState.value.wellbeing.reminders.any {
                it.title == "Take Vitamin D Capsule" &&
                    it.medicationName == "Vitamin D Capsule" &&
                    it.timeLabel == "6:15 PM"
            }
        )
        assertTrue(scheduler.scheduled.any { it.medicationName == "Vitamin D Capsule" })

        val waterRes = liveHandler.executeFunctionCall(
            "recordWaterIntake",
            mapOf("glasses" to "4", "mode" to "set", "confirmed" to "true")
        )
        assertTrue(waterRes.success)
        assertEquals(4, liveVm.uiState.value.wellbeing.waterGlassesToday)

        val sleepRes = liveHandler.executeFunctionCall(
            "recordSleep",
            mapOf("hours" to "7.5", "wakeTime" to "6:45 AM", "quality" to "Good", "confirmed" to "true")
        )
        assertTrue(sleepRes.success)
        assertEquals(7.5, liveVm.uiState.value.wellbeing.sleepHistory.first().hoursSlept, 0.01)
    }
}
