package com.saathi.app

import com.saathi.app.ai.AssistantErrorType
import com.saathi.app.ai.AssistantPhase
import com.saathi.app.ai.AssistantToolHandler
import com.saathi.app.ai.AssistantViewModel
import com.saathi.app.ai.ConversationListener
import com.saathi.app.ai.GeminiLiveService
import com.saathi.app.ai.GeminiLiveSessionConfig
import com.saathi.app.ai.GeminiSessionConfigProvider
import com.saathi.app.ai.GeminiTokenFetchResult
import com.saathi.app.ai.GeminiVadConfig
import com.saathi.app.ai.SaathiConversationClient
import com.saathi.app.ai.SaathiLiveDiagnostics
import com.saathi.app.data.CloseContactsStore
import com.saathi.app.model.AppLanguage
import com.saathi.app.model.CloseContact
import com.saathi.app.model.ElderlyInterestsPreferences
import com.saathi.app.model.UserRole
import com.saathi.app.state.SaathiViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class ReliabilityContactsStore : CloseContactsStore {
    private val flow = MutableStateFlow<List<CloseContact>>(emptyList())
    override val closeContacts: Flow<List<CloseContact>> = flow
    override suspend fun saveContacts(contacts: List<CloseContact>) {
        flow.value = contacts
    }
}

private class FakeSessionConfigProvider : GeminiSessionConfigProvider {
    override val savedConfigFlow = MutableStateFlow("AIzaTestRuntimeConfig")
    override val vadSilenceDurationFlow = MutableStateFlow(GeminiVadConfig.DEFAULT_SILENCE_DURATION_MS)
    var nextError: GeminiTokenFetchResult.Error? = null

    override suspend fun saveConfiguration(rawInput: String): Result<String> {
        savedConfigFlow.value = rawInput
        return Result.success(rawInput)
    }

    override suspend fun saveVadSilenceDuration(durationMs: Int) {
        vadSilenceDurationFlow.value = durationMs
    }

    override suspend fun fetchSessionConfig(
        language: AppLanguage,
        userName: String,
        contactCount: Int,
        interestsPrefs: ElderlyInterestsPreferences,
        recentMissions: List<String>,
        familyAssignedMission: String?
    ): GeminiTokenFetchResult {
        nextError?.let { return it }
        return GeminiTokenFetchResult.Success(
            GeminiLiveSessionConfig(
                ephemeralToken = savedConfigFlow.value,
                model = GeminiLiveService.GEMINI_LIVE_MODEL,
                webSocketUrl = GeminiLiveService.buildDirectWebSocketUrl(savedConfigFlow.value),
                constraintsLocked = false,
                systemPrompt = GeminiLiveService.buildSystemPrompt(
                    language,
                    userName,
                    contactCount,
                    interestsPrefs,
                    recentMissions,
                    familyAssignedMission
                ),
                vadConfig = GeminiVadConfig(silenceDurationMs = vadSilenceDurationFlow.value)
            )
        )
    }
}

private class FakeConversationClient : SaathiConversationClient {
    var startCount = 0
    var stopCount = 0
    var connected = false
    var muted = false
    var lastListener: ConversationListener? = null
    var lastConfig: GeminiLiveSessionConfig? = null

    override suspend fun startSession(
        config: GeminiLiveSessionConfig,
        toolHandler: AssistantToolHandler,
        listener: ConversationListener
    ) {
        startCount++
        lastConfig = config
        lastListener = listener
        connected = true
        listener.onConnected()
    }

    override suspend fun stopSession() {
        stopCount++
        connected = false
    }

    override suspend fun toggleMute(): Boolean {
        muted = !muted
        return muted
    }

    override suspend fun sendTextMessage(text: String) {
        lastListener?.onMessageReceived(isUser = false, text = "Reply: $text", isPartial = false)
    }

    override fun isMuted(): Boolean = muted
    override fun isConnected(): Boolean = connected
}

class GeminiLiveReliabilityTest {

    @After
    fun tearDown() {
        SaathiLiveDiagnostics.testSink = null
    }

    private fun createVm(): SaathiViewModel =
        SaathiViewModel(
            contactsStore = ReliabilityContactsStore(),
            customScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        ).apply { selectRole(UserRole.SENIOR) }

    @Test
    fun vadSetupPayload_configuresAutomaticVadFor1400MsAnd2000Ms() {
        val vm = createVm()
        val handler = AssistantToolHandler(vm, {}, {}, {}, {}, {}, { _, _, _ -> })
        val declarations = handler.geminiFunctionDeclarations()

        val config1400 = GeminiLiveSessionConfig(
            ephemeralToken = "AIzaTest",
            model = GeminiLiveService.GEMINI_LIVE_MODEL,
            webSocketUrl = GeminiLiveService.buildDirectWebSocketUrl("AIzaTest"),
            constraintsLocked = false,
            systemPrompt = "Prompt",
            vadConfig = GeminiVadConfig(silenceDurationMs = 1400)
        )
        val payload1400 = GeminiLiveService.buildSetupPayloadMap(config1400, declarations)
        @Suppress("UNCHECKED_CAST")
        val setup = payload1400["setup"] as Map<String, Any>
        @Suppress("UNCHECKED_CAST")
        val vad = (setup["realtimeInputConfig"] as Map<String, Any>)["automaticActivityDetection"] as Map<String, Any>

        assertEquals(false, vad["disabled"])
        assertEquals("START_SENSITIVITY_LOW", vad["startOfSpeechSensitivity"])
        assertEquals("END_SENSITIVITY_LOW", vad["endOfSpeechSensitivity"])
        assertEquals(200, vad["prefixPaddingMs"])
        assertEquals(1400, vad["silenceDurationMs"])

        val config2000 = config1400.copy(vadConfig = GeminiVadConfig(silenceDurationMs = 2000))
        val payload2000 = GeminiLiveService.buildSetupPayloadMap(config2000, declarations)
        @Suppress("UNCHECKED_CAST")
        val vad2000 = ((payload2000["setup"] as Map<String, Any>)["realtimeInputConfig"] as Map<String, Any>)["automaticActivityDetection"] as Map<String, Any>
        assertEquals(2000, vad2000["silenceDurationMs"])
    }

    @Test
    fun toolSchemas_enforceStrictTypesAndMedicalDosageSafetyAndIdempotency() = runBlocking {
        val vm = createVm()
        val handler = AssistantToolHandler(vm, {}, {}, {}, {}, {}, { _, _, _ -> })
        val declarations = handler.geminiFunctionDeclarations().associateBy { it["name"] as String }

        @Suppress("UNCHECKED_CAST")
        val createMedProps = ((declarations["createMedicationReminder"]!!["parameters"] as Map<String, Any>)["properties"] as Map<String, Map<String, Any>>)
        assertEquals("BOOLEAN", createMedProps["confirmed"]!!["type"])

        @Suppress("UNCHECKED_CAST")
        val waterProps = ((declarations["recordWaterIntake"]!!["parameters"] as Map<String, Any>)["properties"] as Map<String, Map<String, Any>>)
        assertEquals("INTEGER", waterProps["glasses"]!!["type"])

        @Suppress("UNCHECKED_CAST")
        val sleepProps = ((declarations["recordSleep"]!!["parameters"] as Map<String, Any>)["properties"] as Map<String, Map<String, Any>>)
        assertEquals("NUMBER", sleepProps["hours"]!!["type"])

        // Medical safety: updateReminder must refuse attempts to alter medication dosage or instructions
        vm.createStructuredReminder(
            title = "Take BP Tablet",
            timeLabel = "8:00 AM",
            hour24 = 8,
            minute = 0,
            dateIso = "2026-12-03",
            scheduledTriggerMillis = System.currentTimeMillis() + 60_000L,
            category = "medication",
            medicationName = "BP Tablet",
            dosage = "1 tablet"
        )
        val unsafeUpdate = handler.executeFunctionCall(
            "updateReminder",
            mapOf("title" to "BP Tablet", "dosage" to "2 tablets", "confirmed" to true)
        )
        assertFalse(unsafeUpdate.success)
        assertTrue(unsafeUpdate.error.orEmpty().contains("medical safety", ignoreCase = true))

        // Idempotency: repeated rapid recordWaterIntake (add 1 glass) must not double-increment
        val firstWater = handler.executeFunctionCall(
            "recordWaterIntake",
            mapOf("glasses" to 1, "mode" to "add", "confirmed" to true)
        )
        val secondWater = handler.executeFunctionCall(
            "recordWaterIntake",
            mapOf("glasses" to 1, "mode" to "add", "confirmed" to true)
        )
        assertTrue(firstWater.success && secondWater.success)
        assertEquals(1, vm.uiState.value.wellbeing.waterGlassesToday)
    }

    @Test
    fun stateMachine_handlesVoiceTurnsInterruptionsToolsReconnectsAndMicDenial() = runBlocking {
        val vm = createVm()
        val configProvider = FakeSessionConfigProvider()
        val client = FakeConversationClient()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        val assistantVm = AssistantViewModel(
            appContext = null,
            saathiViewModel = vm,
            geminiLiveService = configProvider,
            conversationManager = client,
            customScope = scope
        )

        // With appContext=null, hasMicPermission is false -> voice start enters ERROR (MIC_PERMISSION_DENIED) cleanly
        assistantVm.startVoiceConversation(textOnly = false)
        assertEquals(AssistantPhase.ERROR, assistantVm.uiState.value.phase)
        assertEquals(AssistantErrorType.MIC_PERMISSION_DENIED, assistantVm.uiState.value.errorType)

        // Grant mic permission -> connects & enters LISTENING cleanly without duplicate starts
        assistantVm.onMicPermissionResult(true)
        assertEquals(1, client.startCount)
        assertEquals(AssistantPhase.LISTENING, assistantVm.uiState.value.phase)
        assertTrue(assistantVm.uiState.value.isSessionActive)

        // Explicit state machine progression including tool execution and assistant speaking & barge-in
        client.lastListener!!.onPhaseChanged(AssistantPhase.PROCESSING)
        assertEquals(AssistantPhase.PROCESSING, assistantVm.uiState.value.phase)

        client.lastListener!!.onPhaseChanged(AssistantPhase.EXECUTING_TOOL)
        assertEquals(AssistantPhase.EXECUTING_TOOL, assistantVm.uiState.value.phase)

        client.lastListener!!.onPhaseChanged(AssistantPhase.ASSISTANT_SPEAKING)
        assertEquals(AssistantPhase.ASSISTANT_SPEAKING, assistantVm.uiState.value.phase)

        // User interrupts assistant -> returns cleanly to LISTENING
        client.lastListener!!.onPhaseChanged(AssistantPhase.LISTENING)
        assertEquals(AssistantPhase.LISTENING, assistantVm.uiState.value.phase)

        // Guarded reconnect when socket drops unexpectedly
        client.lastListener!!.onDisconnected(wasUnexpected = true, reason = "Socket dropped")
        assertEquals(AssistantPhase.RECONNECTING, assistantVm.uiState.value.phase)
        assertFalse(assistantVm.uiState.value.isSessionActive)

        // Manual stop returns to IDLE cleanly
        assistantVm.stopConversation()
        assertEquals(AssistantPhase.IDLE, assistantVm.uiState.value.phase)
        assertFalse(assistantVm.uiState.value.isSessionActive)

        // Offline text fallback remains operational in EN / ML / HI
        assistantVm.sendTextFallbackMessage("എന്റെ മരുന്ന് കഴിച്ചോ?")
        assertTrue(assistantVm.uiState.value.messages.size >= 2)
    }

    @Test
    fun diagnosticsSanitizer_redactsKeysAndTokensNeverLeakingSecrets() {
        val logged = mutableListOf<String>()
        SaathiLiveDiagnostics.testSink = { logged.add(it) }

        SaathiLiveDiagnostics.logEvent(
            "WS_TEST",
            "url=wss://example?key=AIzaSecret12345&access_token=auth_tokens/xyz789 aq=AQ.Ab8SecretKey"
        )

        val line = logged.single()
        assertFalse(line.contains("AIzaSecret12345"))
        assertFalse(line.contains("auth_tokens/xyz789"))
        assertFalse(line.contains("AQ.Ab8SecretKey"))
        assertTrue(line.contains("[REDACTED"))
    }
}
