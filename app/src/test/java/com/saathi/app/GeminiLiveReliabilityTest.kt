package com.saathi.app

import com.saathi.app.ai.AssistantErrorType
import com.saathi.app.ai.AssistantPhase
import com.saathi.app.ai.AssistantToolHandler
import com.saathi.app.ai.AssistantViewModel
import com.saathi.app.ai.ClientAudioVadGate
import com.saathi.app.ai.ConversationListener
import com.saathi.app.ai.GeminiLiveConversationManager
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64
import java.util.concurrent.CopyOnWriteArrayList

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
        familyAssignedMission: String?,
        memoryContext: String,
        routineContext: String,
        wellbeingContext: String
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
    var pttModeEnabled = false
    var pttBeginCount = 0
    var pttEndCount = 0
    var lastListener: ConversationListener? = null
    var lastConfig: GeminiLiveSessionConfig? = null

    override suspend fun startSession(
        config: GeminiLiveSessionConfig,
        toolHandler: AssistantToolHandler,
        listener: ConversationListener
    ) {
        startCount++
        pttModeEnabled = config.isPushToTalkMode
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

    override suspend fun setPushToTalkMode(enabled: Boolean) {
        pttModeEnabled = enabled
        lastListener?.onPhaseChanged(if (enabled) AssistantPhase.IDLE else AssistantPhase.LISTENING)
    }

    override suspend fun beginPushToTalk() {
        pttBeginCount++
        lastListener?.onPhaseChanged(AssistantPhase.LISTENING)
    }

    override suspend fun endPushToTalk() {
        pttEndCount++
        lastListener?.onPhaseChanged(AssistantPhase.PROCESSING)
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

    @Test
    fun clientVadGate_rejectsSilenceNoiseClicksAndBreathing_whilePreservingSpeechOnsetAndPauses() {
        val gate = ClientAudioVadGate(
            config = GeminiVadConfig(
                silenceDurationMs = 1400,
                minSpeechDurationMs = 220L,
                preRollDurationMs = 320,
                minSpeechRmsThreshold = 0.022f,
                noiseFloorMultiplier = 2.4f,
                noAecEchoGateRms = 0.055f,
                bargeInMinDurationMs = 180L
            )
        )

        fun makePcmFrame(amplitude: Short): ByteArray {
            val out = ByteArray(640)
            for (i in 0 until 320) {
                val s = amplitude.toInt()
                out[i * 2] = (s and 0xFF).toByte()
                out[i * 2 + 1] = ((s ushr 8) and 0xFF).toByte()
            }
            return out
        }

        val silenceFrame = makePcmFrame(10)
        val steadyFanFrame = makePcmFrame(120) // low steady noise ~0.012 RMS
        val keyboardClickFrame = makePcmFrame(900) // loud short spike
        val speechFrame = makePcmFrame(1100) // genuine speech ~0.11 RMS

        var t = 1000L
        // 1. Steady background fan noise for 600ms -> adaptive noise floor adjusts, zero speech triggered
        repeat(30) {
            val dec = gate.processFrame(steadyFanFrame, 640, t, isAssistantSpeaking = false, aecHardwareActive = true)
            assertFalse(dec.speechActive)
            assertFalse(dec.speechActivated)
            assertTrue(dec.framesToSend.single().all { it == 0.toByte() })
            t += 20L
        }

        // 2. Short 80ms keyboard click / breath spike -> must be rejected as non-speech
        repeat(4) {
            val dec = gate.processFrame(keyboardClickFrame, 640, t, isAssistantSpeaking = false, aecHardwareActive = true)
            assertFalse(dec.speechActivated)
            t += 20L
        }
        val dropAfterClick = gate.processFrame(silenceFrame, 640, t, isAssistantSpeaking = false, aecHardwareActive = true)
        t += 20L
        val confirmClickReject = gate.processFrame(silenceFrame, 640, t, isAssistantSpeaking = false, aecHardwareActive = true)
        assertTrue(dropAfterClick.noiseRejected || confirmClickReject.noiseRejected)
        assertFalse(gate.isSpeechCurrentlyActive())
        t += 20L

        // 3. Genuine speech >= 220ms -> activates and flushes pre-roll frames so onset isn't clipped
        var activatedDecisionFrames = 0
        repeat(15) {
            val dec = gate.processFrame(speechFrame, 640, t, isAssistantSpeaking = false, aecHardwareActive = true)
            if (dec.speechActivated) {
                activatedDecisionFrames = dec.framesToSend.size
            }
            t += 20L
        }
        assertTrue(gate.isSpeechCurrentlyActive())
        assertTrue("Pre-roll should flush multiple frames on onset", activatedDecisionFrames >= 10)

        // 4. Mid-sentence thinking pause of 700ms (< 1400ms) -> stays active, does NOT cut sentence short
        repeat(35) {
            val dec = gate.processFrame(silenceFrame, 640, t, isAssistantSpeaking = false, aecHardwareActive = true)
            assertFalse(dec.speechCommitted)
            assertTrue(dec.speechActive)
            t += 20L
        }

        // User resumes speaking for 200ms -> extends sentence cleanly
        repeat(10) {
            val dec = gate.processFrame(speechFrame, 640, t, isAssistantSpeaking = false, aecHardwareActive = true)
            assertTrue(dec.speechActive)
            t += 20L
        }

        // 5. Trailing 1400ms silence commits the turn cleanly and returns to silence-gating
        var committed = false
        repeat(75) {
            val dec = gate.processFrame(silenceFrame, 640, t, isAssistantSpeaking = false, aecHardwareActive = true)
            if (dec.speechCommitted) committed = true
            t += 20L
        }
        assertTrue(committed)
        assertFalse(gate.isSpeechCurrentlyActive())

        // 6. Without hardware AEC during assistant speech, low speaker bleed is muted while loud barge-in activates
        val lowSpeakerBleed = makePcmFrame(300) // ~0.03 RMS < 0.055 no-AEC gate
        repeat(15) {
            val dec = gate.processFrame(lowSpeakerBleed, 640, t, isAssistantSpeaking = true, aecHardwareActive = false)
            assertFalse(dec.bargeInActivated)
            assertTrue(dec.framesToSend.single().all { it == 0.toByte() })
            t += 20L
        }
        val strongUserBargeIn = makePcmFrame(1400)
        var bargeInTriggered = false
        repeat(12) {
            val dec = gate.processFrame(strongUserBargeIn, 640, t, isAssistantSpeaking = true, aecHardwareActive = false)
            if (dec.bargeInActivated) bargeInTriggered = true
            t += 20L
        }
        assertTrue(bargeInTriggered)
    }

    @Test
    fun conversationManager_handles12ConsecutiveMultiTurnResponses_andAudioDrainBeforeTurnComplete() = runBlocking {
        var wsCreateCount = 0
        var activeListener: WebSocketListener? = null
        lateinit var fakeSocket: WebSocket

        fakeSocket = object : WebSocket {
            override fun request(): Request = Request.Builder().url("https://localhost").build()
            override fun queueSize(): Long = 0L
            override fun send(text: String): Boolean {
                // Immediately respond to setup with setupComplete
                if (text.contains("\"setup\"")) {
                    activeListener?.onMessage(fakeSocket, """{"setupComplete":{}}""")
                }
                return true
            }
            override fun send(bytes: ByteString): Boolean = true
            override fun close(code: Int, reason: String?): Boolean = true
            override fun cancel() {}
        }

        val manager = GeminiLiveConversationManager(
            appContext = null,
            webSocketFactory = { req, listener ->
                wsCreateCount++
                activeListener = listener
                val resp = Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(101)
                    .message("Switching Protocols")
                    .build()
                listener.onOpen(fakeSocket, resp)
                fakeSocket
            },
            enableAndroidAudioPipeline = false
        )

        val phases = CopyOnWriteArrayList<AssistantPhase>()
        val committedAssistantMessages = CopyOnWriteArrayList<String>()
        val errors = CopyOnWriteArrayList<String>()

        val vm = createVm()
        val handler = AssistantToolHandler(vm, {}, {}, {}, {}, {}, { _, _, _ -> })
        val config = GeminiLiveSessionConfig(
            ephemeralToken = "AIzaTest",
            model = GeminiLiveService.GEMINI_LIVE_MODEL,
            webSocketUrl = "wss://example.com",
            constraintsLocked = false,
            systemPrompt = "Prompt"
        )

        manager.startSession(
            config = config,
            toolHandler = handler,
            listener = object : ConversationListener {
                override fun onConnected() {}
                override fun onPhaseChanged(phase: AssistantPhase) {
                    phases.add(phase)
                }
                override fun onMessageReceived(isUser: Boolean, text: String, isPartial: Boolean) {
                    if (!isUser && !isPartial) committedAssistantMessages.add(text)
                }
                override fun onAudioLevelChanged(level: Float) {}
                override fun onError(type: AssistantErrorType, message: String) {
                    errors.add(message)
                }
                override fun onDisconnected(wasUnexpected: Boolean, reason: String?) {}
            }
        )

        delay(40)
        assertEquals(1, wsCreateCount)
        assertTrue(manager.isConnected())

        val fakePcmB64 = Base64.getEncoder().encodeToString(ByteArray(320))

        // Execute 12 consecutive turns on the SAME persistent WebSocket session
        for (turn in 1..12) {
            phases.clear()
            activeListener!!.onMessage(
                fakeSocket,
                """{"serverContent":{"inputTranscription":{"text":"Question $turn"}}}"""
            )
            activeListener!!.onMessage(
                fakeSocket,
                """{"serverContent":{"modelTurn":{"parts":[{"inlineData":{"mimeType":"audio/pcm;rate=24000","data":"$fakePcmB64"}}]},"outputTranscription":{"text":"Reply $turn"}}}"""
            )
            // Reproduce the prior Turn-1/Turn-2 race: chunks finish processing slightly BEFORE turnComplete arrives
            delay(50)
            activeListener!!.onMessage(
                fakeSocket,
                """{"serverContent":{"turnComplete":true}}"""
            )
            // Wait past COMPLETED grace window -> must settle back to LISTENING cleanly for the next turn
            delay(260)

            assertTrue("Turn $turn must reach ASSISTANT_SPEAKING", phases.contains(AssistantPhase.ASSISTANT_SPEAKING))
            assertTrue("Turn $turn must reach COMPLETED", phases.contains(AssistantPhase.COMPLETED))
            assertEquals("Turn $turn must return to LISTENING ready for next turn", AssistantPhase.LISTENING, phases.last())
        }

        assertEquals(1, wsCreateCount)
        assertEquals(12, committedAssistantMessages.size)
        assertTrue(errors.isEmpty())
        manager.stopSession()
    }

    @Test
    fun conversationManager_handlesErrorJson_turnTimeoutAfterInputTranscription_andBargeIn() = runBlocking {
        var activeListener: WebSocketListener? = null
        lateinit var fakeSocket: WebSocket
        fakeSocket = object : WebSocket {
            override fun request(): Request = Request.Builder().url("https://localhost").build()
            override fun queueSize(): Long = 0L
            override fun send(text: String): Boolean {
                if (text.contains("\"setup\"")) {
                    activeListener?.onMessage(fakeSocket, """{"setupComplete":{}}""")
                }
                return true
            }
            override fun send(bytes: ByteString): Boolean = true
            override fun close(code: Int, reason: String?): Boolean = true
            override fun cancel() {}
        }

        val manager = GeminiLiveConversationManager(
            appContext = null,
            webSocketFactory = { req, listener ->
                activeListener = listener
                listener.onOpen(
                    fakeSocket,
                    Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(101).message("OK").build()
                )
                fakeSocket
            },
            enableAndroidAudioPipeline = false
        )

        val phases = CopyOnWriteArrayList<AssistantPhase>()
        val errorTypes = CopyOnWriteArrayList<AssistantErrorType>()
        var disconnectedCount = 0

        val vm = createVm()
        val handler = AssistantToolHandler(vm, {}, {}, {}, {}, {}, { _, _, _ -> })
        val config = GeminiLiveSessionConfig(
            ephemeralToken = "AIzaTest",
            model = GeminiLiveService.GEMINI_LIVE_MODEL,
            webSocketUrl = "wss://example.com",
            constraintsLocked = false,
            systemPrompt = "Prompt",
            vadConfig = GeminiVadConfig(turnResponseTimeoutMs = 250L)
        )

        manager.startSession(
            config = config,
            toolHandler = handler,
            listener = object : ConversationListener {
                override fun onConnected() {}
                override fun onPhaseChanged(phase: AssistantPhase) { phases.add(phase) }
                override fun onMessageReceived(isUser: Boolean, text: String, isPartial: Boolean) {}
                override fun onAudioLevelChanged(level: Float) {}
                override fun onError(type: AssistantErrorType, message: String) { errorTypes.add(type) }
                override fun onDisconnected(wasUnexpected: Boolean, reason: String?) { disconnectedCount++ }
            }
        )
        delay(30)

        // 1. Send text message; stray inputTranscription must NOT cancel turnWatchdogJob -> times out cleanly
        manager.sendTextMessage("Remind me at 5 PM")
        activeListener!!.onMessage(
            fakeSocket,
            """{"serverContent":{"inputTranscription":{"text":"Remind me"}}}"""
        )
        delay(350)
        assertTrue("Stalled turn must time out into error callback rather than staying in PROCESSING", errorTypes.isNotEmpty())

        // 2. Barge-in interrupted discards speaking and resumes LISTENING
        phases.clear()
        val fakePcmB64 = Base64.getEncoder().encodeToString(ByteArray(320))
        activeListener!!.onMessage(
            fakeSocket,
            """{"serverContent":{"modelTurn":{"parts":[{"inlineData":{"mimeType":"audio/pcm;rate=24000","data":"$fakePcmB64"}}]}}}"""
        )
        delay(30)
        activeListener!!.onMessage(fakeSocket, """{"serverContent":{"interrupted":true}}""")
        delay(30)
        assertEquals(AssistantPhase.LISTENING, phases.last())

        // 3. Server JSON error stops session and surfaces QUOTA_EXHAUSTED
        errorTypes.clear()
        activeListener!!.onMessage(
            fakeSocket,
            """{"error":{"code":429,"status":"RESOURCE_EXHAUSTED","message":"Quota exceeded"}}"""
        )
        delay(30)
        assertEquals(AssistantErrorType.QUOTA_EXHAUSTED, errorTypes.single())
        assertEquals(1, disconnectedCount)
        assertFalse(manager.isConnected())
    }

    @Test
    fun assistantViewModel_handlesBackgroundForegroundExitRetryAndDuplicateTapGuards() = runBlocking {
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

        // Enable mic permission and start
        assistantVm.onMicPermissionResult(true)
        assertEquals(1, client.startCount)
        assertTrue(assistantVm.uiState.value.isSessionActive)

        // Duplicate start call while already active must NOT spawn a second session
        assistantVm.startVoiceConversation(textOnly = false)
        assertEquals(1, client.startCount)

        // Backgrounding stops active voice session cleanly; foregrounding resumes cleanly
        assistantVm.onAppBackgrounded()
        assertEquals(1, client.stopCount)
        assertFalse(assistantVm.uiState.value.isSessionActive)
        assertEquals(AssistantPhase.IDLE, assistantVm.uiState.value.phase)

        assistantVm.onAppForegrounded()
        assertEquals(2, client.startCount)
        assertTrue(assistantVm.uiState.value.isSessionActive)

        // Screen exit stops permanently and does NOT resume on foreground
        assistantVm.onScreenExited()
        assertEquals(2, client.stopCount)
        assistantVm.onAppForegrounded()
        assertEquals(2, client.startCount)

        // Error state + Retry button recovers cleanly
        assistantVm.startVoiceConversation(textOnly = false)
        assertEquals(3, client.startCount)
        client.lastListener!!.onError(AssistantErrorType.NETWORK_UNAVAILABLE, "Timeout")
        assertEquals(AssistantPhase.ERROR, assistantVm.uiState.value.phase)

        assistantVm.retryLastSession()
        assertEquals(4, client.startCount)
        assertEquals(AssistantPhase.LISTENING, assistantVm.uiState.value.phase)
    }

    @Test
    fun conversationManager_pushToTalkMode_ignoresShortTaps_sendsAudioStreamEndOnRelease_andReturnsToIdle() = runBlocking {
        var activeListener: WebSocketListener? = null
        val sentFrames = CopyOnWriteArrayList<String>()
        lateinit var fakeSocket: WebSocket

        fakeSocket = object : WebSocket {
            override fun request(): Request = Request.Builder().url("https://localhost").build()
            override fun queueSize(): Long = 0L
            override fun send(text: String): Boolean {
                sentFrames.add(text)
                if (text.contains("\"setup\"")) {
                    activeListener?.onMessage(fakeSocket, """{"setupComplete":{}}""")
                }
                return true
            }
            override fun send(bytes: ByteString): Boolean = true
            override fun close(code: Int, reason: String?): Boolean = true
            override fun cancel() {}
        }

        val manager = GeminiLiveConversationManager(
            appContext = null,
            webSocketFactory = { req, listener ->
                activeListener = listener
                listener.onOpen(
                    fakeSocket,
                    Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(101).message("OK").build()
                )
                fakeSocket
            },
            enableAndroidAudioPipeline = false
        )

        val phases = CopyOnWriteArrayList<AssistantPhase>()
        val vm = createVm()
        val handler = AssistantToolHandler(vm, {}, {}, {}, {}, {}, { _, _, _ -> })
        val config = GeminiLiveSessionConfig(
            ephemeralToken = "AIzaTest",
            model = GeminiLiveService.GEMINI_LIVE_MODEL,
            webSocketUrl = "wss://example.com",
            constraintsLocked = false,
            systemPrompt = "Prompt",
            isPushToTalkMode = true
        )

        manager.startSession(
            config = config,
            toolHandler = handler,
            listener = object : ConversationListener {
                override fun onConnected() {}
                override fun onPhaseChanged(phase: AssistantPhase) { phases.add(phase) }
                override fun onMessageReceived(isUser: Boolean, text: String, isPartial: Boolean) {}
                override fun onAudioLevelChanged(level: Float) {}
                override fun onError(type: AssistantErrorType, message: String) {}
                override fun onDisconnected(wasUnexpected: Boolean, reason: String?) {}
            }
        )
        delay(30)
        assertEquals(AssistantPhase.IDLE, phases.last())

        // 1. Accidental ultra-short tap (< 220 ms) returns cleanly to IDLE without sending audioStreamEnd
        phases.clear()
        manager.beginPushToTalk()
        assertEquals(AssistantPhase.LISTENING, phases.last())
        delay(60)
        manager.endPushToTalk()
        assertEquals(AssistantPhase.IDLE, phases.last())
        assertFalse(sentFrames.any { it.contains("audioStreamEnd") })

        // 2. Real hold (>= 220 ms) sends audioStreamEnd -> PROCESSING -> model reply -> COMPLETED -> IDLE
        phases.clear()
        manager.beginPushToTalk()
        assertEquals(AssistantPhase.LISTENING, phases.last())
        delay(260)
        manager.endPushToTalk()
        assertEquals(AssistantPhase.PROCESSING, phases.last())
        assertTrue(sentFrames.any { it.contains("\"audioStreamEnd\":true") })

        val fakePcmB64 = Base64.getEncoder().encodeToString(ByteArray(320))
        activeListener!!.onMessage(
            fakeSocket,
            """{"serverContent":{"modelTurn":{"parts":[{"inlineData":{"mimeType":"audio/pcm;rate=24000","data":"$fakePcmB64"}}]},"outputTranscription":{"text":"Done!"}}}"""
        )
        delay(40)
        activeListener!!.onMessage(fakeSocket, """{"serverContent":{"turnComplete":true}}""")
        delay(260)

        assertTrue(phases.contains(AssistantPhase.ASSISTANT_SPEAKING))
        assertTrue(phases.contains(AssistantPhase.COMPLETED))
        assertEquals(AssistantPhase.IDLE, phases.last())
        manager.stopSession()
    }

    @Test
    fun assistantViewModel_pushToTalkMode_supportsHoldToConnectModeSwitchAndRelease() = runBlocking {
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

        // Grant mic permission (FakeConversationClient starts session cleanly)
        assistantVm.onMicPermissionResult(true)
        assertEquals(1, client.startCount)
        assertEquals(AssistantPhase.LISTENING, assistantVm.uiState.value.phase)

        // Toggle Push-to-Talk while already connected -> switches seamlessly to IDLE without restarting socket
        assistantVm.setPushToTalkMode(true)
        assertEquals(1, client.startCount)
        assertTrue(client.pttModeEnabled)
        assertTrue(assistantVm.uiState.value.isPushToTalkMode)
        assertEquals(AssistantPhase.IDLE, assistantVm.uiState.value.phase)

        // Hold & release triggers beginPushToTalk / endPushToTalk
        assistantVm.onPushToTalkPress()
        assertTrue(assistantVm.uiState.value.isPushToTalkPressed)
        assertEquals(1, client.pttBeginCount)
        assertEquals(AssistantPhase.LISTENING, assistantVm.uiState.value.phase)

        assistantVm.onPushToTalkRelease()
        assertFalse(assistantVm.uiState.value.isPushToTalkPressed)
        assertEquals(1, client.pttEndCount)
        assertEquals(AssistantPhase.PROCESSING, assistantVm.uiState.value.phase)

        // Switch back to Hands-Free -> returns cleanly to continuous LISTENING
        assistantVm.setPushToTalkMode(false)
        assertFalse(client.pttModeEnabled)
        assertFalse(assistantVm.uiState.value.isPushToTalkMode)
        assertEquals(AssistantPhase.LISTENING, assistantVm.uiState.value.phase)
    }
}
