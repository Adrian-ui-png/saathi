package com.saathi.app

import com.saathi.app.ai.AssistantToolHandler
import com.saathi.app.ai.GeminiLiveService
import com.saathi.app.data.CloseContactsStore
import com.saathi.app.intelligence.CompanionIntelligenceEngine
import com.saathi.app.intelligence.CompanionIntelligenceLocalGateway
import com.saathi.app.intelligence.CompanionIntelligenceLocalState
import com.saathi.app.intelligence.DailyWellbeingSnapshot
import com.saathi.app.intelligence.FamilyDailyReport
import com.saathi.app.intelligence.FamilyNotificationPreferences
import com.saathi.app.intelligence.FamilyWeeklyReport
import com.saathi.app.intelligence.MemoryCategory
import com.saathi.app.intelligence.PrivacySharingSettings
import com.saathi.app.intelligence.SaathiFamilyNotification
import com.saathi.app.intelligence.SaathiMemoryItem
import com.saathi.app.model.AppLanguage
import com.saathi.app.model.CloseContact
import com.saathi.app.model.UserRole
import com.saathi.app.state.SaathiViewModel
import com.saathi.app.wellbeing.MedicationDoseStatus
import com.saathi.app.wellbeing.WellbeingExerciseType
import com.saathi.app.wellbeing.WellbeingState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CompanionIntelligenceTest {

    private class FakeContactsRepo : CloseContactsStore {
        private val flow = MutableStateFlow<List<CloseContact>>(emptyList())
        override val closeContacts: Flow<List<CloseContact>> = flow
        override suspend fun saveContacts(contacts: List<CloseContact>) {
            flow.value = contacts
        }
    }

    private class FakeIntelligenceLocalStore(
        initial: CompanionIntelligenceLocalState = CompanionIntelligenceLocalState()
    ) : CompanionIntelligenceLocalGateway {
        private val backing = MutableStateFlow(initial)
        override val stateFlow: Flow<CompanionIntelligenceLocalState> = backing
        override suspend fun readSnapshot(): CompanionIntelligenceLocalState = backing.value
        override suspend fun saveMemories(memories: List<SaathiMemoryItem>) {
            backing.value = backing.value.copy(memories = memories)
        }
        override suspend fun savePrivacySettings(settings: PrivacySharingSettings) {
            backing.value = backing.value.copy(privacySettings = settings)
        }
        override suspend fun saveDailySnapshots(snapshots: List<DailyWellbeingSnapshot>) {
            backing.value = backing.value.copy(dailySnapshots = snapshots)
        }
        override suspend fun saveDailyReports(reports: List<FamilyDailyReport>) {
            backing.value = backing.value.copy(dailyReports = reports)
        }
        override suspend fun saveWeeklyReports(reports: List<FamilyWeeklyReport>) {
            backing.value = backing.value.copy(weeklyReports = reports)
        }
        override suspend fun saveFamilyNotifications(notifications: List<SaathiFamilyNotification>) {
            backing.value = backing.value.copy(familyNotifications = notifications)
        }
        override suspend fun saveNotificationPrefs(prefs: FamilyNotificationPreferences) {
            backing.value = backing.value.copy(notificationPrefs = prefs)
        }
    }

    private fun createVm(
        intelStore: FakeIntelligenceLocalStore = FakeIntelligenceLocalStore(),
        selectSeniorRole: Boolean = true
    ): SaathiViewModel = SaathiViewModel(
        contactsStore = FakeContactsRepo(),
        intelligenceLocalStore = intelStore,
        customScope = kotlinx.coroutines.CoroutineScope(Dispatchers.Unconfined),
        ioDispatcher = Dispatchers.Unconfined
    ).also {
        if (selectSeniorRole) {
            it.selectRole(UserRole.SENIOR)
        }
    }

    private fun createHandler(vm: SaathiViewModel) = AssistantToolHandler(
        saathiViewModel = vm,
        onDialPhone = {},
        onNavigateToContacts = {},
        onNavigateToWellbeing = {},
        onNavigateToDigitalGuard = {},
        onNavigateToSos = {},
        onUiFeedback = { _, _, _ -> }
    )

    @Test
    fun freshAccountState_hasZeroDemoOrSampleData() {
        val vm = createVm()
        val state = vm.uiState.value
        assertEquals("", state.seniorName)
        assertEquals("", state.familyNameInput)
        assertEquals("", state.remoteConfig.elderlyId)
        assertTrue(state.wellbeing.medications.isEmpty())
        assertTrue(state.emergencyAlerts.isEmpty())
        assertTrue(state.dailyPulseHistory.isEmpty())
        assertEquals(0, state.deviceBatteryPercent)
        assertTrue(state.companionMemories.isEmpty())
    }

    @Test
    fun wellbeingAwareness_readsRealWaterMedExerciseAndEnforcesMoodConfirmation() = runBlocking {
        val vm = createVm()
        vm.addMedication("Amlodipine", "5mg", "8:00 AM", "After breakfast")
        vm.setOrIncrementWaterIntake(totalGlasses = 3)
        vm.completeWellbeingExercise(WellbeingExerciseType.BREATHING, minutes = 4)
        vm.completeWellbeingExercise(WellbeingExerciseType.MEDITATION, minutes = 6)

        val handler = createHandler(vm)
        val tools = handler.buildClientTools()

        // Water status query must read actual amount (3) without incrementing
        val waterAnswer = handler.handleOfflineOrFallbackMessage("How much water have I had today?", AppLanguage.ENGLISH)
        assertTrue(waterAnswer.contains("3") && waterAnswer.contains("8"))
        assertEquals(3, vm.uiState.value.wellbeing.waterGlassesToday)

        // Breathing & meditation sessions + minutes are included in summary
        val summaryRes = tools["getWellbeingSummary"]!!.execute(emptyMap())
        assertTrue(summaryRes.success)
        assertTrue(summaryRes.result!!.contains("\"breathingSessionsToday\":1"))
        assertTrue(summaryRes.result!!.contains("\"meditationSessionsToday\":1"))
        assertTrue(summaryRes.result!!.contains("Amlodipine"))

        // Mood check-in must NOT auto-create a formal mood entry without confirmed=true
        val moodNeedsConfirm = tools["recordMood"]!!.execute(mapOf("mood" to "sad"))
        assertTrue(moodNeedsConfirm.result!!.contains("\"requiresConfirmation\":true"))
        assertTrue(vm.uiState.value.wellbeing.moodHistory.isEmpty())

        // Confirmed mood saves entry
        val moodSaved = tools["recordMood"]!!.execute(mapOf("mood" to "Calm", "confirmed" to true))
        assertTrue(moodSaved.success)
        assertEquals(1, vm.uiState.value.wellbeing.moodHistory.size)
    }

    @Test
    fun persistentMemory_savesDeduplicatesEditsDeletesAndSurvivesRestart() = runBlocking {
        val store = FakeIntelligenceLocalStore()
        val vm1 = createVm(store)
        val handler1 = createHandler(vm1)

        // Save preference via companion tool
        val firstSave = handler1.executeFunctionCall(
            "saveCompanionMemory",
            mapOf(
                "category" to "PERSONAL_PREFERENCES",
                "topicKey" to "favorite_music",
                "fact" to "Enjoys classical Carnatic flute music in the evening",
                "isConfirmed" to true
            )
        )
        assertTrue(firstSave.success)
        assertEquals(1, vm1.uiState.value.companionMemories.size)

        // Saving same (category, topicKey) updates existing item rather than duplicating
        val dedupSave = handler1.executeFunctionCall(
            "saveCompanionMemory",
            mapOf(
                "category" to "PERSONAL_PREFERENCES",
                "topicKey" to "favorite_music",
                "fact" to "Enjoys old Malayalam songs and Carnatic flute in the evening",
                "isConfirmed" to true
            )
        )
        assertTrue(dedupSave.success)
        assertEquals(1, vm1.uiState.value.companionMemories.size)

        // Edit & confirm persistence across new ViewModel instance
        val memId = vm1.uiState.value.companionMemories.first().id
        vm1.updateCompanionMemory(memId, "Loves morning devotional melodies and gardening", shareWithFamily = true)

        val vm2 = createVm(store)
        assertEquals(1, vm2.uiState.value.companionMemories.size)
        assertTrue(vm2.uiState.value.companionMemories.first().fact.contains("gardening"))

        // Prompt injection stays compact and carries relevant memory + wellbeing context
        val prompt = GeminiLiveService.buildSystemPrompt(
            language = AppLanguage.ENGLISH,
            userName = "Appa",
            contactCount = 1,
            memoryContext = vm2.buildPromptMemoryContext("music gardening")
        )
        assertTrue(prompt.contains("gardening"))

        // Delete removes item cleanly from both memory & local persistence
        vm2.deleteCompanionMemory(memId)
        assertTrue(vm2.uiState.value.companionMemories.isEmpty())
        assertTrue(store.readSnapshot().memories.isEmpty())
    }

    @Test
    fun routineIntelligence_requiresMultipleDaysBeforeReportingWakePatterns() {
        val singleDay = listOf(
            DailyWellbeingSnapshot(
                dateIso = "2026-12-03",
                waterGlasses = 5,
                wakeUpTimeLabel = "6:45 AM",
                meditationSessions = 1
            )
        )
        val oneDayRoutine = CompanionIntelligenceEngine.analyzeRoutine(singleDay, WellbeingState(), "2026-12-03")
        assertNull(oneDayRoutine.typicalWakeTime)

        val multiDay = listOf(
            DailyWellbeingSnapshot(dateIso = "2026-12-03", waterGlasses = 8, wakeUpTimeLabel = "6:30 AM", meditationSessions = 1),
            DailyWellbeingSnapshot(dateIso = "2026-12-02", waterGlasses = 8, wakeUpTimeLabel = "6:35 AM", breathingSessions = 1),
            DailyWellbeingSnapshot(dateIso = "2026-12-01", waterGlasses = 7, wakeUpTimeLabel = "6:40 AM")
        )
        val multiDayRoutine = CompanionIntelligenceEngine.analyzeRoutine(multiDay, WellbeingState(), "2026-12-03")
        assertEquals("6:30 AM", multiDayRoutine.typicalWakeTime)
        assertEquals(3, multiDayRoutine.observedDaysCount)
        assertEquals(2, multiDayRoutine.daysMeetingWaterGoal)
    }

    @Test
    fun privacyPermissionsAndSmartFamilyNotifications_respectGrandpaControls() = runBlocking {
        val store = FakeIntelligenceLocalStore()
        val vm = createVm(store)

        // Default privacy must keep conversations & emotional insights OFF
        val defaultPrivacy = vm.uiState.value.privacySharingSettings
        assertFalse(defaultPrivacy.shareImportantConversations)
        assertFalse(defaultPrivacy.shareEmotionalInsights)

        // Save a private emotional memory -> shareWithFamily stays false even when requested
        val emotionalMem = vm.saveCompanionMemory(
            category = MemoryCategory.IMPORTANT_CONVERSATIONS,
            topicKey = "feeling_missed_kids",
            fact = "Mentioned missing grandchildren earlier",
            isEmotional = true,
            shareWithFamily = true
        )
        assertFalse(emotionalMem!!.shareWithFamily)

        // Daily report must exclude private conversation & emotional items
        vm.setOrIncrementWaterIntake(totalGlasses = 4)
        vm.recordMood("Lonely", "Missed family", com.saathi.app.wellbeing.RecordSource.MANUAL)
        val daily = vm.uiState.value.familyDailyReports.first()
        assertTrue(daily.sharedMemories.none { it.contains("grandchildren") })
        assertTrue(daily.recordedMoods.isEmpty())

        // Toggling emotional & conversation sharing on allows sharing
        vm.updatePrivacySharingSettings(
            defaultPrivacy.copy(
                shareImportantConversations = true,
                shareEmotionalInsights = true
            )
        )
        vm.updateCompanionMemory(emotionalMem.id, emotionalMem.fact, shareWithFamily = true)
        val sharedDaily = vm.uiState.value.familyDailyReports.first()
        assertTrue(sharedDaily.sharedMemories.any { it.contains("grandchildren") })
        assertTrue(sharedDaily.recordedMoods.contains("Lonely"))

        // Multi-day pattern alerts fire conservatively when enabled & respect preferences
        vm.addMedication("Tablet A", "1", "8:00 AM", "")
        vm.addMedication("Tablet B", "1", "8:00 PM", "")
        vm.skipMedicationDose("Tablet A")
        vm.skipMedicationDose("Tablet B")
        val notif = vm.uiState.value.familyNotifications.firstOrNull { it.category == "missed_meds" }
        assertTrue(notif != null)

        // Mark read updates state
        vm.markFamilyNotificationRead(notif!!.id)
        assertTrue(vm.uiState.value.familyNotifications.first { it.id == notif.id }.isRead)
    }
}
