package com.saathi.app.ai

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.sqrt

interface ConversationListener {
    fun onConnected()
    fun onPhaseChanged(phase: AssistantPhase)
    fun onMessageReceived(isUser: Boolean, text: String, isPartial: Boolean)
    fun onAudioLevelChanged(level: Float)
    fun onError(type: AssistantErrorType, message: String)
    fun onDisconnected(wasUnexpected: Boolean, reason: String?)
}

interface SaathiConversationClient {
    suspend fun startSession(
        config: GeminiLiveSessionConfig,
        toolHandler: AssistantToolHandler,
        listener: ConversationListener
    )
    suspend fun stopSession()
    suspend fun toggleMute(): Boolean
    suspend fun sendTextMessage(text: String)
    fun isMuted(): Boolean
    fun isConnected(): Boolean
}

/**
 * Direct OkHttp WebSocket + Android PCM AudioRecord/AudioTrack implementation
 * for Google Gemini Live API (`BidiGenerateContent` / `BidiGenerateContentConstrained`).
 *
 * Reliability guarantees:
 * - Automatic server VAD (`realtimeInputConfig.automaticActivityDetection`) with configurable
 *   silence window (1400 ms default / 2000 ms extended) and turn-completion watchdog recovery.
 * - Single-session Mutex + monotonically increasing session generation preventing overlapping
 *   WebSockets, duplicate capture loops, or stale socket callbacks.
 * - Android AudioFocusRequest, MODE_IN_COMMUNICATION, AcousticEchoCanceler, NoiseSuppressor,
 *   and dynamic headset/speakerphone routing via AudioDeviceCallback.
 * - Strict outgoing realtimeInput audio gating during tool execution + `toolCallCancellation`
 *   + per-call timeout & deduplication to eliminate tool/audio race conditions.
 */
class GeminiLiveConversationManager(
    private val appContext: Context? = null
) : SaathiConversationClient {

    companion object {
        private const val INPUT_SAMPLE_RATE = 16000
        private const val OUTPUT_SAMPLE_RATE = 24000
        private const val INPUT_CHUNK_BYTES = 640 // 20 ms at 16 kHz mono 16-bit PCM
        private const val SETUP_TIMEOUT_MS = 10_000L
        private const val SPEECH_RMS_THRESHOLD = 0.025f
        private const val NO_AEC_ECHO_GATE_RMS = 0.045f
    }

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private val sessionMutex = Mutex()
    private val sessionGeneration = AtomicLong(0L)

    private var sessionScope: CoroutineScope? = null
    private var webSocket: WebSocket? = null
    private var activeToolHandler: AssistantToolHandler? = null
    private var activeListener: ConversationListener? = null
    private var activeConfig: GeminiLiveSessionConfig? = null

    private var audioRecord: AudioRecord? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null
    private var audioTrack: AudioTrack? = null
    private var playbackChannel: Channel<ByteArray>? = null
    private var captureJob: Job? = null
    private var playbackJob: Job? = null
    private var setupWatchdogJob: Job? = null
    private var turnWatchdogJob: Job? = null
    private var audioSessionController: AndroidAudioSessionController? = null

    private val isMutedFlag = AtomicBoolean(false)
    private val isSetupComplete = AtomicBoolean(false)
    private val isClosingVoluntarily = AtomicBoolean(false)
    private val isSpeakingFlag = AtomicBoolean(false)
    private val isModelTurnComplete = AtomicBoolean(true)
    private val isGatingOutgoingAudioForTool = AtomicBoolean(false)
    private val aecHardwareActive = AtomicBoolean(false)
    private val inputFrameCounter = AtomicLong(0L)

    private val pendingToolJobs = ConcurrentHashMap<String, Job>()
    private val cancelledToolCallIds = ConcurrentHashMap.newKeySet<String>()
    private val inFlightToolSignatures = ConcurrentHashMap.newKeySet<String>()

    private val userTranscriptBuffer = StringBuilder()
    private val assistantTranscriptBuffer = StringBuilder()

    @Volatile
    private var hasUserSpeechInCurrentTurn = false
    @Volatile
    private var lastSpeechActiveAtMs = 0L

    override suspend fun startSession(
        config: GeminiLiveSessionConfig,
        toolHandler: AssistantToolHandler,
        listener: ConversationListener
    ) {
        sessionMutex.withLock {
            stopSessionLocked()

            val genId = sessionGeneration.incrementAndGet()
            isClosingVoluntarily.set(false)
            isSetupComplete.set(false)
            isMutedFlag.set(false)
            isSpeakingFlag.set(false)
            isModelTurnComplete.set(true)
            isGatingOutgoingAudioForTool.set(false)
            aecHardwareActive.set(false)
            inputFrameCounter.set(0L)
            hasUserSpeechInCurrentTurn = false
            lastSpeechActiveAtMs = 0L
            pendingToolJobs.clear()
            cancelledToolCallIds.clear()
            inFlightToolSignatures.clear()
            userTranscriptBuffer.clear()
            assistantTranscriptBuffer.clear()

            activeToolHandler = toolHandler
            activeListener = listener
            activeConfig = config

            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            sessionScope = scope

            SaathiLiveDiagnostics.logEvent(
                "SESSION_CONNECTING",
                "gen=$genId model=${config.model} silenceMs=${config.vadConfig.silenceDurationMs}"
            )
            listener.onPhaseChanged(AssistantPhase.CONNECTING)

            setupWatchdogJob = scope.launch {
                delay(SETUP_TIMEOUT_MS)
                if (genId == sessionGeneration.get() && !isSetupComplete.get() && !isClosingVoluntarily.get()) {
                    SaathiLiveDiagnostics.logEvent("SETUP_TIMEOUT", "gen=$genId")
                    handleUnexpectedDisconnectLocked(
                        genId = genId,
                        errorType = AssistantErrorType.NETWORK_UNAVAILABLE,
                        reason = "Connection timed out before setup completed."
                    )
                }
            }

            val request = Request.Builder()
                .url(config.webSocketUrl)
                .build()

            webSocket = okHttpClient.newWebSocket(
                request,
                object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        if (genId != sessionGeneration.get()) {
                            runCatching { webSocket.close(1000, "Stale session") }
                            return
                        }
                        SaathiLiveDiagnostics.logEvent("WS_OPEN", "gen=$genId")
                        sendSetupMessage(webSocket, config)
                    }

                    override fun onMessage(webSocket: WebSocket, text: String) {
                        if (genId != sessionGeneration.get()) return
                        handleServerJson(genId, text)
                    }

                    override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                        if (genId != sessionGeneration.get()) return
                        handleServerJson(genId, bytes.utf8())
                    }

                    override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                        runCatching { webSocket.close(code, reason) }
                    }

                    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                        if (genId != sessionGeneration.get()) return
                        val manual = isClosingVoluntarily.getAndSet(true)
                        SaathiLiveDiagnostics.logEvent("WS_CLOSED", "gen=$genId code=$code manual=$manual")
                        cleanupResourcesLocked()
                        activeListener?.onDisconnected(
                            wasUnexpected = !manual && code != 1000,
                            reason = reason.takeIf { it.isNotBlank() }
                        )
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        if (genId != sessionGeneration.get()) return
                        val rawDetail = listOfNotNull(
                            response?.code?.let { "HTTP $it" },
                            t.message
                        ).joinToString(": ")
                        SaathiLiveDiagnostics.logEvent("WS_FAILURE", "gen=$genId code=${response?.code ?: -1}")
                        val manual = isClosingVoluntarily.get()
                        if (!manual) {
                            val (type, friendly) = GeminiLiveService.classifyGeminiError(rawDetail)
                            handleUnexpectedDisconnectLocked(genId, type, friendly)
                        } else {
                            cleanupResourcesLocked()
                        }
                    }
                }
            )
        }
    }

    override suspend fun stopSession() {
        sessionMutex.withLock {
            stopSessionLocked()
        }
    }

    private fun stopSessionLocked() {
        val currentGen = sessionGeneration.incrementAndGet()
        isClosingVoluntarily.set(true)
        isSetupComplete.set(false)
        SaathiLiveDiagnostics.logEvent("SESSION_STOP", "gen=$currentGen")
        runCatching { webSocket?.close(1000, "User ended session") }
        webSocket = null
        cleanupResourcesLocked()
        activeListener = null
        activeToolHandler = null
        activeConfig = null
    }

    private fun handleUnexpectedDisconnectLocked(
        genId: Long,
        errorType: AssistantErrorType,
        reason: String
    ) {
        if (genId != sessionGeneration.get()) return
        isClosingVoluntarily.set(true)
        runCatching { webSocket?.close(1000, "Recovering") }
        webSocket = null
        val listener = activeListener
        cleanupResourcesLocked()
        listener?.onError(errorType, reason)
        listener?.onDisconnected(wasUnexpected = true, reason = reason)
    }

    override suspend fun toggleMute(): Boolean {
        val next = !isMutedFlag.get()
        isMutedFlag.set(next)
        if (next) {
            hasUserSpeechInCurrentTurn = false
            activeListener?.onAudioLevelChanged(0f)
        }
        SaathiLiveDiagnostics.logEvent("MIC_MUTE", "muted=$next")
        return next
    }

    override suspend fun sendTextMessage(text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return
        val ws = webSocket ?: return
        if (!isSetupComplete.get() || isGatingOutgoingAudioForTool.get()) return

        val genId = sessionGeneration.get()
        val turn = JSONObject().apply {
            put(
                "clientContent",
                JSONObject().apply {
                    put(
                        "turns",
                        JSONArray().put(
                            JSONObject().apply {
                                put("role", "user")
                                put("parts", JSONArray().put(JSONObject().put("text", trimmed)))
                            }
                        )
                    )
                    put("turnComplete", true)
                }
            )
        }
        ws.send(turn.toString())
        activeListener?.onPhaseChanged(AssistantPhase.PROCESSING)
        armTurnWatchdog(genId)
    }

    override fun isMuted(): Boolean = isMutedFlag.get()

    override fun isConnected(): Boolean = webSocket != null && isSetupComplete.get()

    private fun sendSetupMessage(ws: WebSocket, config: GeminiLiveSessionConfig) {
        val declarations = activeToolHandler?.geminiFunctionDeclarations().orEmpty()
        val payloadMap = GeminiLiveService.buildSetupPayloadMap(config, declarations)
        val json = mapToJsonObject(payloadMap)
        SaathiLiveDiagnostics.logEvent(
            "SETUP_SENT",
            "constraintsLocked=${config.constraintsLocked} tools=${declarations.size} silenceMs=${config.vadConfig.silenceDurationMs}"
        )
        ws.send(json.toString())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun handleServerJson(genId: Long, raw: String) {
        if (raw.isBlank() || genId != sessionGeneration.get()) return
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return

        if (root.has("setupComplete")) {
            if (isSetupComplete.compareAndSet(false, true)) {
                setupWatchdogJob?.cancel()
                setupWatchdogJob = null
                SaathiLiveDiagnostics.logEvent("SETUP_COMPLETE", "gen=$genId")
                startAudioPipeline(genId)
                activeListener?.onConnected()
                activeListener?.onPhaseChanged(AssistantPhase.LISTENING)
            }
            return
        }

        if (root.has("toolCallCancellation")) {
            val ids = root.optJSONObject("toolCallCancellation")?.optJSONArray("ids")
            handleToolCallCancellation(genId, ids)
            return
        }

        if (root.has("toolCall")) {
            turnWatchdogJob?.cancel()
            hasUserSpeechInCurrentTurn = false
            val calls = root.optJSONObject("toolCall")?.optJSONArray("functionCalls")
            if (calls != null && calls.length() > 0) {
                dispatchFunctionCalls(genId, calls)
            }
            return
        }

        if (root.has("goAway")) {
            val timeLeft = root.optJSONObject("goAway")?.optString("timeLeft").orEmpty()
            SaathiLiveDiagnostics.logEvent("SERVER_GO_AWAY", "gen=$genId timeLeft=$timeLeft")
            activeListener?.onDisconnected(
                wasUnexpected = true,
                reason = "Session refreshing..."
            )
            return
        }

        val serverContent = root.optJSONObject("serverContent") ?: return

        // Any valid server content cancels the stalled-turn watchdog.
        turnWatchdogJob?.cancel()

        if (serverContent.optBoolean("interrupted", false)) {
            SaathiLiveDiagnostics.logEvent("BARGE_IN_INTERRUPTED", "gen=$genId")
            interruptPlayback()
            commitBufferedTranscripts(discardAssistantPartial = true)
            activeListener?.onPhaseChanged(AssistantPhase.LISTENING)
            return
        }

        serverContent.optJSONObject("inputTranscription")?.optString("text")?.let { fragment ->
            if (fragment.isNotEmpty()) {
                userTranscriptBuffer.append(fragment)
                lastSpeechActiveAtMs = System.currentTimeMillis()
                activeListener?.onMessageReceived(
                    isUser = true,
                    text = userTranscriptBuffer.toString(),
                    isPartial = true
                )
            }
        }

        serverContent.optJSONObject("outputTranscription")?.optString("text")?.let { fragment ->
            if (fragment.isNotEmpty()) {
                assistantTranscriptBuffer.append(fragment)
                activeListener?.onMessageReceived(
                    isUser = false,
                    text = assistantTranscriptBuffer.toString(),
                    isPartial = true
                )
            }
        }

        val modelTurn = serverContent.optJSONObject("modelTurn")
        val parts = modelTurn?.optJSONArray("parts")
        if (parts != null) {
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                val inlineData = part.optJSONObject("inlineData")
                if (inlineData != null) {
                    val mimeType = inlineData.optString("mimeType").lowercase()
                    val dataB64 = inlineData.optString("data")
                    if (mimeType.contains("audio/pcm") && dataB64.isNotBlank()) {
                        val pcmBytes = runCatching { Base64.decode(dataB64, Base64.DEFAULT) }.getOrNull()
                        if (pcmBytes != null && pcmBytes.isNotEmpty()) {
                            isModelTurnComplete.set(false)
                            enqueuePlaybackAudio(pcmBytes)
                        }
                    }
                } else if (part.has("text") && !part.optBoolean("thought", false)) {
                    val text = part.optString("text")
                    if (text.isNotBlank() && assistantTranscriptBuffer.isEmpty()) {
                        assistantTranscriptBuffer.append(text)
                        activeListener?.onMessageReceived(
                            isUser = false,
                            text = assistantTranscriptBuffer.toString(),
                            isPartial = true
                        )
                    }
                }
            }
        }

        if (serverContent.optBoolean("turnComplete", false)) {
            SaathiLiveDiagnostics.logEvent("TURN_COMPLETE", "gen=$genId")
            isModelTurnComplete.set(true)
            hasUserSpeechInCurrentTurn = false
            commitBufferedTranscripts(discardAssistantPartial = false)
            if (pendingToolJobs.isEmpty() && !isSpeakingFlag.get() && (playbackChannel?.isEmpty != false)) {
                activeListener?.onPhaseChanged(AssistantPhase.LISTENING)
            }
        }
    }

    private fun commitBufferedTranscripts(discardAssistantPartial: Boolean) {
        val userText = userTranscriptBuffer.toString().trim()
        if (userText.isNotBlank()) {
            activeListener?.onMessageReceived(isUser = true, text = userText, isPartial = false)
            userTranscriptBuffer.clear()
        }
        val assistantText = assistantTranscriptBuffer.toString().trim()
        if (!discardAssistantPartial && assistantText.isNotBlank()) {
            activeListener?.onMessageReceived(isUser = false, text = assistantText, isPartial = false)
        }
        assistantTranscriptBuffer.clear()
    }

    private fun handleToolCallCancellation(genId: Long, ids: JSONArray?) {
        if (ids == null) return
        val cancelledList = mutableListOf<String>()
        for (i in 0 until ids.length()) {
            val id = ids.optString(i)
            if (id.isNotBlank()) {
                cancelledToolCallIds.add(id)
                pendingToolJobs.remove(id)?.cancel()
                cancelledList.add(id)
            }
        }
        SaathiLiveDiagnostics.logEvent(
            "TOOL_CANCELLED",
            "gen=$genId count=${cancelledList.size} remaining=${pendingToolJobs.size}"
        )
        if (pendingToolJobs.isEmpty()) {
            isGatingOutgoingAudioForTool.set(false)
            inFlightToolSignatures.clear()
            SaathiLiveDiagnostics.logEvent("TOOL_AUDIO_GATE", "gen=$genId paused=false reason=cancelled")
            if (!isSpeakingFlag.get()) {
                activeListener?.onPhaseChanged(AssistantPhase.LISTENING)
            }
        }
    }

    private fun dispatchFunctionCalls(genId: Long, calls: JSONArray) {
        val scope = sessionScope ?: return
        val ws = webSocket ?: return
        val handler = activeToolHandler
        val timeoutMs = activeConfig?.vadConfig?.toolExecutionTimeoutMs ?: 8_000L

        // Gate outgoing realtime audio frames immediately before executing any tool side effects.
        isGatingOutgoingAudioForTool.set(true)
        activeListener?.onPhaseChanged(AssistantPhase.EXECUTING_TOOL)
        SaathiLiveDiagnostics.logEvent(
            "TOOL_AUDIO_GATE",
            "gen=$genId paused=true batchSize=${calls.length()}"
        )

        val batchJob = scope.launch {
            val batchIds = mutableListOf<String>()
            val responses = JSONArray()
            try {
                for (i in 0 until calls.length()) {
                    if (genId != sessionGeneration.get()) return@launch
                    val call = calls.optJSONObject(i) ?: continue
                    val id = call.optString("id").ifBlank { "call-$i-${System.nanoTime()}" }
                    val name = call.optString("name")
                    val argsMap = jsonObjectToMap(call.optJSONObject("args"))
                    val signature = "$name:${argsMap.entries.sortedBy { it.key }.joinToString(",") { "${it.key}=${it.value}" }}"

                    if (cancelledToolCallIds.contains(id)) {
                        SaathiLiveDiagnostics.logEvent("TOOL_SKIPPED_CANCELLED", "gen=$genId tool=$name id=$id")
                        continue
                    }

                    batchIds.add(id)

                    if (!inFlightToolSignatures.add(signature)) {
                        SaathiLiveDiagnostics.logEvent("TOOL_DEDUP_SKIP", "gen=$genId tool=$name id=$id")
                        responses.put(
                            JSONObject().apply {
                                put("id", id)
                                put("name", name)
                                put(
                                    "response",
                                    JSONObject()
                                        .put("success", false)
                                        .put("duplicateInFlight", true)
                                        .put("message", "Duplicate in-flight tool request ignored cleanly.")
                                )
                            }
                        )
                        continue
                    }

                    val startMs = System.currentTimeMillis()
                    SaathiLiveDiagnostics.logEvent("TOOL_EXEC_START", "gen=$genId tool=$name id=$id")

                    val result = try {
                        if (handler == null) {
                            SaathiToolResult.failure("Assistant tool handler is unavailable.")
                        } else {
                            withTimeout(timeoutMs) {
                                withContext(Dispatchers.Main.immediate) {
                                    handler.executeFunctionCall(name, argsMap)
                                }
                            }
                        }
                    } catch (_: TimeoutCancellationException) {
                        SaathiLiveDiagnostics.logEvent("TOOL_TIMEOUT", "gen=$genId tool=$name id=$id")
                        SaathiToolResult.failure("Tool execution timed out after ${timeoutMs}ms; no record was saved.")
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (err: Throwable) {
                        SaathiLiveDiagnostics.logEvent("TOOL_ERROR", "gen=$genId tool=$name id=$id")
                        SaathiToolResult.failure("Tool execution failed safely: ${err.message ?: "unknown error"}")
                    } finally {
                        inFlightToolSignatures.remove(signature)
                    }

                    if (cancelledToolCallIds.contains(id) || genId != sessionGeneration.get()) {
                        SaathiLiveDiagnostics.logEvent("TOOL_DISCARDED_CANCELLED", "gen=$genId tool=$name id=$id")
                        continue
                    }

                    val elapsed = System.currentTimeMillis() - startMs
                    SaathiLiveDiagnostics.logEvent(
                        "TOOL_EXEC_DONE",
                        "gen=$genId tool=$name id=$id success=${result.success} ms=$elapsed"
                    )

                    responses.put(
                        JSONObject().apply {
                            put("id", id)
                            put("name", name)
                            put("response", buildToolResponsePayload(result))
                        }
                    )
                }

                if (genId == sessionGeneration.get() && responses.length() > 0 && !isClosingVoluntarily.get()) {
                    val payload = JSONObject().put(
                        "toolResponse",
                        JSONObject().put("functionResponses", responses)
                    )
                    ws.send(payload.toString())
                    SaathiLiveDiagnostics.logEvent("TOOL_RESPONSE_SENT", "gen=$genId count=${responses.length()}")
                }
            } finally {
                batchIds.forEach { pendingToolJobs.remove(it) }
                if (pendingToolJobs.isEmpty() && genId == sessionGeneration.get()) {
                    isGatingOutgoingAudioForTool.set(false)
                    SaathiLiveDiagnostics.logEvent("TOOL_AUDIO_GATE", "gen=$genId paused=false")
                    if (responses.length() > 0 && !isClosingVoluntarily.get()) {
                        activeListener?.onPhaseChanged(AssistantPhase.PROCESSING)
                        armTurnWatchdog(genId)
                    } else if (!isSpeakingFlag.get() && !isClosingVoluntarily.get()) {
                        activeListener?.onPhaseChanged(AssistantPhase.LISTENING)
                    }
                }
            }
        }

        for (i in 0 until calls.length()) {
            val id = calls.optJSONObject(i)?.optString("id").orEmpty()
            if (id.isNotBlank()) {
                pendingToolJobs[id] = batchJob
            }
        }
    }

    private fun armTurnWatchdog(genId: Long) {
        val scope = sessionScope ?: return
        val timeoutMs = activeConfig?.vadConfig?.turnResponseTimeoutMs ?: 10_000L
        turnWatchdogJob?.cancel()
        turnWatchdogJob = scope.launch {
            delay(timeoutMs)
            if (genId == sessionGeneration.get() &&
                isSetupComplete.get() &&
                !isClosingVoluntarily.get() &&
                !isSpeakingFlag.get() &&
                pendingToolJobs.isEmpty()
            ) {
                SaathiLiveDiagnostics.logEvent("TURN_RESPONSE_TIMEOUT", "gen=$genId timeoutMs=$timeoutMs")
                hasUserSpeechInCurrentTurn = false
                commitBufferedTranscripts(discardAssistantPartial = true)
                activeListener?.onPhaseChanged(AssistantPhase.LISTENING)
            }
        }
    }

    private fun buildToolResponsePayload(result: SaathiToolResult): JSONObject {
        val raw = (if (result.success) result.result else result.error).orEmpty()
        val parsed = runCatching { JSONObject(raw) }.getOrNull()
        if (parsed != null) return parsed
        return JSONObject().apply {
            put("success", result.success)
            if (result.success) {
                put("result", raw)
            } else {
                put("error", raw.ifBlank { "Tool execution failed" })
            }
        }
    }

    @SuppressLint("MissingPermission")
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun startAudioPipeline(genId: Long) {
        val scope = sessionScope ?: return
        if (genId != sessionGeneration.get()) return

        val focusController = AndroidAudioSessionController(appContext) {
            // If another phone call/audio takes transient focus, mute mic cleanly rather than fighting Android audio.
            if (isMutedFlag.compareAndSet(false, true)) {
                SaathiLiveDiagnostics.logEvent("AUDIO_FOCUS_LOST_MUTE", "gen=$genId")
                activeListener?.onAudioLevelChanged(0f)
            }
        }
        audioSessionController = focusController
        focusController.acquire()

        val channel = Channel<ByteArray>(Channel.UNLIMITED)
        playbackChannel = channel

        val outMinBuf = AudioTrack.getMinBufferSize(
            OUTPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4800)

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(OUTPUT_SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(outMinBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull()

        if (track == null || track.state != AudioTrack.STATE_INITIALIZED) {
            track?.release()
            SaathiLiveDiagnostics.logEvent("AUDIO_TRACK_INIT_FAIL", "gen=$genId")
            activeListener?.onError(
                AssistantErrorType.NETWORK_UNAVAILABLE,
                "Could not initialize speaker audio playback."
            )
            return
        }
        audioTrack = track
        track.play()

        playbackJob = scope.launch {
            try {
                for (chunk in channel) {
                    if (!isActive || genId != sessionGeneration.get()) break
                    if (isSpeakingFlag.compareAndSet(false, true)) {
                        SaathiLiveDiagnostics.logEvent("PLAYBACK_START", "gen=$genId")
                        activeListener?.onPhaseChanged(AssistantPhase.ASSISTANT_SPEAKING)
                    }
                    track.write(chunk, 0, chunk.size)
                    activeListener?.onAudioLevelChanged(computePcmRms(chunk, chunk.size))

                    if (channel.isEmpty) {
                        // Wait briefly so AudioTrack finishes draining its last short frame cleanly.
                        delay(160)
                        if (channel.isEmpty && isModelTurnComplete.get() && isSpeakingFlag.compareAndSet(true, false)) {
                            SaathiLiveDiagnostics.logEvent("PLAYBACK_END", "gen=$genId reason=drainComplete")
                            activeListener?.onAudioLevelChanged(0f)
                            if (pendingToolJobs.isEmpty() && !isClosingVoluntarily.get()) {
                                activeListener?.onPhaseChanged(AssistantPhase.LISTENING)
                            }
                        }
                    }
                }
            } catch (_: CancellationException) {
            } catch (_: Throwable) {
            }
        }

        val inMinBuf = AudioRecord.getMinBufferSize(
            INPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(INPUT_CHUNK_BYTES * 4)

        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                INPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                inMinBuf * 2
            )
        } catch (_: SecurityException) {
            SaathiLiveDiagnostics.logEvent("MIC_SECURITY_DENIED", "gen=$genId")
            activeListener?.onError(
                AssistantErrorType.MIC_PERMISSION_DENIED,
                "Microphone access is needed for voice chat."
            )
            null
        } catch (_: Throwable) {
            null
        }

        if (record == null || record.state != AudioRecord.STATE_INITIALIZED) {
            record?.release()
            SaathiLiveDiagnostics.logEvent("MIC_INIT_FAIL", "gen=$genId")
            activeListener?.onError(
                AssistantErrorType.MIC_PERMISSION_DENIED,
                "Microphone could not be started. Check permissions or use text mode."
            )
            return
        }

        audioRecord = record
        if (AcousticEchoCanceler.isAvailable()) {
            echoCanceler = runCatching {
                AcousticEchoCanceler.create(record.audioSessionId)?.apply {
                    enabled = true
                    aecHardwareActive.set(enabled)
                }
            }.getOrNull()
        }
        if (NoiseSuppressor.isAvailable()) {
            noiseSuppressor = runCatching {
                NoiseSuppressor.create(record.audioSessionId)?.apply { enabled = true }
            }.getOrNull()
        }

        SaathiLiveDiagnostics.logEvent(
            "AUDIO_PIPELINE_READY",
            "gen=$genId inHz=$INPUT_SAMPLE_RATE outHz=$OUTPUT_SAMPLE_RATE aec=${aecHardwareActive.get()} ns=${noiseSuppressor?.enabled ?: false}"
        )

        runCatching { record.startRecording() }.onFailure {
            SaathiLiveDiagnostics.logEvent("MIC_START_FAIL", "gen=$genId")
            activeListener?.onError(
                AssistantErrorType.MIC_PERMISSION_DENIED,
                "Could not start microphone recording."
            )
            return
        }

        captureJob = scope.launch {
            val buffer = ByteArray(INPUT_CHUNK_BYTES)
            val silentFrame = ByteArray(INPUT_CHUNK_BYTES)
            val silenceWindowMs = activeConfig?.vadConfig?.silenceDurationMs?.toLong() ?: 1400L

            while (isActive && genId == sessionGeneration.get() && !isClosingVoluntarily.get()) {
                val bytesRead = runCatching { record.read(buffer, 0, buffer.size) }.getOrElse { -1 }
                if (bytesRead <= 0) {
                    delay(10)
                    continue
                }
                if (isMutedFlag.get() || !isSetupComplete.get() || isGatingOutgoingAudioForTool.get()) {
                    // Drain local mic buffer safely without emitting realtimeInput frames during mute/tool execution.
                    continue
                }

                val rms = computePcmRms(buffer, bytesRead)
                val nowMs = System.currentTimeMillis()

                if (!isSpeakingFlag.get()) {
                    activeListener?.onAudioLevelChanged(rms)
                }

                // Track local VAD onset/offset strictly for UI transitions, watchdog arming, and diagnostics.
                if (rms >= SPEECH_RMS_THRESHOLD && !isSpeakingFlag.get()) {
                    if (!hasUserSpeechInCurrentTurn) {
                        hasUserSpeechInCurrentTurn = true
                        SaathiLiveDiagnostics.logEvent("VAD_SPEECH_START", "gen=$genId")
                        turnWatchdogJob?.cancel()
                    }
                    lastSpeechActiveAtMs = nowMs
                } else if (hasUserSpeechInCurrentTurn && !isSpeakingFlag.get() &&
                    lastSpeechActiveAtMs > 0L &&
                    (nowMs - lastSpeechActiveAtMs) >= silenceWindowMs
                ) {
                    hasUserSpeechInCurrentTurn = false
                    SaathiLiveDiagnostics.logEvent(
                        "VAD_SILENCE_COMMIT",
                        "gen=$genId silenceMs=${nowMs - lastSpeechActiveAtMs}"
                    )
                    if (pendingToolJobs.isEmpty()) {
                        activeListener?.onPhaseChanged(AssistantPhase.PROCESSING)
                        armTurnWatchdog(genId)
                    }
                }

                // When hardware AEC isn't active during assistant playback, suppress low-level speaker bleed
                // while allowing genuine loud user barge-in speech through.
                val sendBytes = if (isSpeakingFlag.get() && !aecHardwareActive.get() && rms < NO_AEC_ECHO_GATE_RMS) {
                    silentFrame
                } else {
                    buffer
                }
                val sendLen = if (sendBytes === silentFrame) INPUT_CHUNK_BYTES else bytesRead

                val frameIdx = inputFrameCounter.incrementAndGet()
                if (frameIdx % 50L == 0L) {
                    SaathiLiveDiagnostics.logEvent(
                        "AUDIO_UPSTREAM",
                        "gen=$genId frames=$frameIdx speaking=${isSpeakingFlag.get()} gated=${isGatingOutgoingAudioForTool.get()}"
                    )
                }

                val b64 = Base64.encodeToString(sendBytes, 0, sendLen, Base64.NO_WRAP)
                val frame = JSONObject().put(
                    "realtimeInput",
                    JSONObject().put(
                        "audio",
                        JSONObject()
                            .put("mimeType", "audio/pcm;rate=$INPUT_SAMPLE_RATE")
                            .put("data", b64)
                    )
                )
                val sent = webSocket?.send(frame.toString()) ?: false
                if (!sent) {
                    SaathiLiveDiagnostics.logEvent("AUDIO_WS_SEND_STOP", "gen=$genId")
                    break
                }
            }
        }
    }

    private fun enqueuePlaybackAudio(pcmBytes: ByteArray) {
        playbackChannel?.trySend(pcmBytes)
    }

    private fun interruptPlayback() {
        isModelTurnComplete.set(true)
        val channel = playbackChannel
        var droppedChunks = 0
        while (channel != null && channel.tryReceive().isSuccess) {
            droppedChunks++
        }
        audioTrack?.let { track ->
            runCatching {
                track.pause()
                track.flush()
                track.play()
            }
        }
        isSpeakingFlag.set(false)
        activeListener?.onAudioLevelChanged(0f)
        SaathiLiveDiagnostics.logEvent("PLAYBACK_END", "reason=interrupted droppedChunks=$droppedChunks")
    }

    private fun cleanupResourcesLocked() {
        setupWatchdogJob?.cancel()
        setupWatchdogJob = null
        turnWatchdogJob?.cancel()
        turnWatchdogJob = null
        captureJob?.cancel()
        captureJob = null
        playbackJob?.cancel()
        playbackJob = null

        pendingToolJobs.values.forEach { runCatching { it.cancel() } }
        pendingToolJobs.clear()
        cancelledToolCallIds.clear()
        inFlightToolSignatures.clear()
        isGatingOutgoingAudioForTool.set(false)

        playbackChannel?.close()
        playbackChannel = null

        runCatching {
            audioRecord?.stop()
            audioRecord?.release()
        }
        audioRecord = null

        runCatching { echoCanceler?.release() }
        echoCanceler = null
        aecHardwareActive.set(false)

        runCatching { noiseSuppressor?.release() }
        noiseSuppressor = null

        runCatching {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        }
        audioTrack = null

        audioSessionController?.release()
        audioSessionController = null

        sessionScope?.cancel()
        sessionScope = null
        isSpeakingFlag.set(false)
        hasUserSpeechInCurrentTurn = false
    }

    private fun computePcmRms(bytes: ByteArray, length: Int): Float {
        if (length < 2) return 0f
        var sum = 0.0
        var samples = 0
        var i = 0
        while (i + 1 < length) {
            val sample = ((bytes[i + 1].toInt() shl 8) or (bytes[i].toInt() and 0xFF)).toShort()
            sum += sample.toDouble() * sample.toDouble()
            samples++
            i += 2
        }
        if (samples == 0) return 0f
        val rms = sqrt(sum / samples) / 10000.0
        return rms.toFloat().coerceIn(0f, 1f)
    }

    private fun jsonObjectToMap(obj: JSONObject?): Map<String, Any> {
        if (obj == null) return emptyMap()
        val result = linkedMapOf<String, Any>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = obj.opt(key)
            if (value != null && value != JSONObject.NULL) {
                result[key] = jsonValueToKotlin(value)
            }
        }
        return result
    }

    private fun jsonValueToKotlin(value: Any): Any = when (value) {
        is JSONObject -> jsonObjectToMap(value)
        is JSONArray -> buildList {
            for (i in 0 until value.length()) {
                val item = value.opt(i)
                if (item != null && item != JSONObject.NULL) {
                    add(jsonValueToKotlin(item))
                }
            }
        }
        else -> value
    }

    private fun mapToJsonObject(map: Map<*, *>): JSONObject = JSONObject().apply {
        map.forEach { (k, v) ->
            if (k != null && v != null) {
                put(k.toString(), kotlinToJsonValue(v))
            }
        }
    }

    private fun listToJsonArray(list: Iterable<*>): JSONArray = JSONArray().apply {
        list.forEach { item ->
            if (item != null) {
                put(kotlinToJsonValue(item))
            }
        }
    }

    private fun kotlinToJsonValue(value: Any): Any = when (value) {
        is Map<*, *> -> mapToJsonObject(value)
        is Iterable<*> -> listToJsonArray(value)
        else -> value
    }
}

/**
 * Manages Android voice-communication audio focus, MODE_IN_COMMUNICATION,
 * and automatic headset / Bluetooth / speakerphone routing across live calls.
 */
private class AndroidAudioSessionController(
    context: Context?,
    private val onAudioFocusLost: () -> Unit
) {
    private val audioManager = context?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var previousMode: Int = AudioManager.MODE_NORMAL
    private var previousSpeakerphone: Boolean = false
    private var focusRequest: AudioFocusRequest? = null
    private var deviceCallback: AudioDeviceCallback? = null

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            onAudioFocusLost()
        }
    }

    fun acquire() {
        val am = audioManager ?: return
        previousMode = am.mode
        @Suppress("DEPRECATION")
        previousSpeakerphone = am.isSpeakerphoneOn

        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setOnAudioFocusChangeListener(focusChangeListener)
            .build()
        focusRequest = req
        val granted = runCatching { am.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED }.getOrDefault(false)
        SaathiLiveDiagnostics.logEvent("AUDIO_FOCUS", "granted=$granted")

        runCatching { am.mode = AudioManager.MODE_IN_COMMUNICATION }
        applyOptimalCommunicationRoute(am)

        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                applyOptimalCommunicationRoute(am)
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                applyOptimalCommunicationRoute(am)
            }
        }
        deviceCallback = callback
        runCatching {
            am.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
        }
    }

    private fun applyOptimalCommunicationRoute(am: AudioManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val devices = runCatching { am.availableCommunicationDevices }.getOrNull().orEmpty()
            val preferred = devices.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_USB_HEADSET
            } ?: devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
            if (preferred != null) {
                runCatching { am.setCommunicationDevice(preferred) }
                SaathiLiveDiagnostics.logEvent("AUDIO_ROUTE", "deviceType=${preferred.type}")
            }
        } else {
            val outputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            val hasExternal = outputs.any {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    it.type == AudioDeviceInfo.TYPE_USB_HEADSET
            }
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = !hasExternal
            SaathiLiveDiagnostics.logEvent("AUDIO_ROUTE", "speakerphone=${!hasExternal}")
        }
    }

    fun release() {
        val am = audioManager ?: return
        deviceCallback?.let { cb ->
            runCatching { am.unregisterAudioDeviceCallback(cb) }
        }
        deviceCallback = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { am.clearCommunicationDevice() }
        } else {
            @Suppress("DEPRECATION")
            runCatching { am.isSpeakerphoneOn = previousSpeakerphone }
        }
        runCatching { am.mode = previousMode }
        focusRequest?.let { req ->
            runCatching { am.abandonAudioFocusRequest(req) }
        }
        focusRequest = null
    }
}
