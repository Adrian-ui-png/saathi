package com.saathi.app.ai

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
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
import androidx.core.content.ContextCompat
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
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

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
    suspend fun setPushToTalkMode(enabled: Boolean) {}
    suspend fun beginPushToTalk() {}
    suspend fun endPushToTalk() {}
    fun isMuted(): Boolean
    fun isConnected(): Boolean
}

/**
 * Direct OkHttp WebSocket + Android PCM AudioRecord/AudioTrack implementation
 * for Google Gemini Live API (`BidiGenerateContent` / `BidiGenerateContentConstrained`).
 *
 * Key reliability guarantees:
 * - Persistent single WebSocket session across multi-turn conversations (never re-opened per turn).
 * - Client-side adaptive noise-floor VAD pre-gate (`ClientAudioVadGate`) + Gemini automatic VAD
 *   (`realtimeInputConfig.automaticActivityDetection`) to reject transient noise/breathing/clicks
 *   without clipping speech onset or disrupting mid-sentence pauses.
 * - FIFO `PlaybackItem` queue (`AudioChunk` + `EndOfTurnMarker`) guaranteeing race-free playback
 *   drain detection and clean multi-turn transitions (`ASSISTANT_SPEAKING -> COMPLETED -> LISTENING`).
 * - WebSocket `error` frame detection, `goAway` clean teardown, non-stalling `turnWatchdogJob`
 *   (never cancelled prematurely by `inputTranscription`), and serialized lifecycle cleanup.
 */
class GeminiLiveConversationManager(
    private val appContext: Context? = null,
    private val webSocketFactory: ((Request, WebSocketListener) -> WebSocket)? = null,
    private val enableAndroidAudioPipeline: Boolean = true
) : SaathiConversationClient {

    companion object {
        private const val INPUT_SAMPLE_RATE = 16000
        private const val OUTPUT_SAMPLE_RATE = 24000
        private const val INPUT_CHUNK_BYTES = 640 // 20 ms at 16 kHz mono 16-bit PCM
        private const val SETUP_TIMEOUT_MS = 10_000L
        private const val DRAIN_WAIT_MS = 140L
        private const val COMPLETED_GRACE_MS = 180L
        private const val PTT_MIN_HOLD_MS = 220L
    }

    private sealed interface PlaybackItem {
        data class AudioChunk(val pcm: ByteArray, val turnSeq: Long) : PlaybackItem
        data class EndOfTurnMarker(val turnSeq: Long, val hadAudio: Boolean) : PlaybackItem
    }

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private val sessionMutex = Mutex()
    private val lifecycleLock = Any()
    private val sessionGeneration = AtomicLong(0L)
    private val currentModelTurnSeq = AtomicLong(1L)

    @Volatile
    private var sessionScope: CoroutineScope? = null
    @Volatile
    private var webSocket: WebSocket? = null
    @Volatile
    private var activeToolHandler: AssistantToolHandler? = null
    @Volatile
    private var activeListener: ConversationListener? = null
    @Volatile
    private var activeConfig: GeminiLiveSessionConfig? = null

    private var audioRecord: AudioRecord? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null
    private var audioTrack: AudioTrack? = null
    @Volatile
    private var playbackChannel: Channel<PlaybackItem>? = null
    private var captureJob: Job? = null
    private var playbackJob: Job? = null
    private var setupWatchdogJob: Job? = null
    private var turnWatchdogJob: Job? = null
    private var audioSessionController: AndroidAudioSessionController? = null

    private val isMutedFlag = AtomicBoolean(false)
    private val isPushToTalkModeFlag = AtomicBoolean(false)
    private val isPttPressedFlag = AtomicBoolean(false)
    private val pttPressedAtMs = AtomicLong(0L)
    private val isSetupComplete = AtomicBoolean(false)
    private val isClosingVoluntarily = AtomicBoolean(false)
    private val isSpeakingFlag = AtomicBoolean(false)
    private val isModelTurnComplete = AtomicBoolean(true)
    private val currentTurnHasAudio = AtomicBoolean(false)
    private val isGatingOutgoingAudioForTool = AtomicBoolean(false)
    private val isGatingOutgoingAudioForText = AtomicBoolean(false)
    private val awaitingTextResponse = AtomicBoolean(false)
    private val aecHardwareActive = AtomicBoolean(false)
    private val inputFrameCounter = AtomicLong(0L)
    private val outputChunkCounter = AtomicLong(0L)

    private val pendingToolJobs = ConcurrentHashMap<String, Job>()
    private val cancelledToolCallIds = ConcurrentHashMap.newKeySet<String>()
    private val inFlightToolSignatures = ConcurrentHashMap.newKeySet<String>()

    private val userTranscriptBuffer = StringBuilder()
    private val assistantTranscriptBuffer = StringBuilder()

    @Volatile
    private var vadGate = ClientAudioVadGate()

    override suspend fun startSession(
        config: GeminiLiveSessionConfig,
        toolHandler: AssistantToolHandler,
        listener: ConversationListener
    ) {
        sessionMutex.withLock {
            stopSessionLocked()

            val genId = sessionGeneration.incrementAndGet()
            currentModelTurnSeq.set(1L)
            isClosingVoluntarily.set(false)
            isSetupComplete.set(false)
            isMutedFlag.set(false)
            isPushToTalkModeFlag.set(config.isPushToTalkMode)
            isPttPressedFlag.set(false)
            pttPressedAtMs.set(0L)
            isSpeakingFlag.set(false)
            isModelTurnComplete.set(true)
            currentTurnHasAudio.set(false)
            isGatingOutgoingAudioForTool.set(false)
            isGatingOutgoingAudioForText.set(false)
            awaitingTextResponse.set(false)
            aecHardwareActive.set(false)
            inputFrameCounter.set(0L)
            outputChunkCounter.set(0L)
            pendingToolJobs.clear()
            cancelledToolCallIds.clear()
            inFlightToolSignatures.clear()
            synchronized(lifecycleLock) {
                userTranscriptBuffer.clear()
                assistantTranscriptBuffer.clear()
            }
            vadGate = ClientAudioVadGate(config = config.vadConfig, frameBytes = INPUT_CHUNK_BYTES)

            activeToolHandler = toolHandler
            activeListener = listener
            activeConfig = config

            val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            sessionScope = scope

            SaathiLiveDiagnostics.logEvent(
                "SESSION_CONNECTING",
                "gen=$genId model=${config.model} textOnly=${config.isTextOnly} silenceMs=${config.vadConfig.silenceDurationMs}"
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

            val wsListener = object : WebSocketListener() {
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
                    val listenerToNotify: ConversationListener?
                    val wasManual: Boolean
                    synchronized(lifecycleLock) {
                        if (genId != sessionGeneration.get()) return
                        wasManual = isClosingVoluntarily.getAndSet(true)
                        SaathiLiveDiagnostics.logEvent("WS_CLOSED", "gen=$genId code=$code manual=$wasManual")
                        listenerToNotify = activeListener
                        cleanupResourcesLocked()
                    }
                    listenerToNotify?.onDisconnected(
                        wasUnexpected = !wasManual && code != 1000,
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
                        synchronized(lifecycleLock) {
                            cleanupResourcesLocked()
                        }
                    }
                }
            }

            webSocket = webSocketFactory?.invoke(request, wsListener)
                ?: okHttpClient.newWebSocket(request, wsListener)
        }
    }

    override suspend fun stopSession() {
        sessionMutex.withLock {
            stopSessionLocked()
        }
    }

    private fun stopSessionLocked() {
        synchronized(lifecycleLock) {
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
    }

    private fun handleUnexpectedDisconnectLocked(
        genId: Long,
        errorType: AssistantErrorType,
        reason: String
    ) {
        val listener: ConversationListener?
        synchronized(lifecycleLock) {
            if (genId != sessionGeneration.get()) return
            isClosingVoluntarily.set(true)
            runCatching { webSocket?.close(1000, "Recovering") }
            webSocket = null
            listener = activeListener
            cleanupResourcesLocked()
        }
        listener?.onError(errorType, reason)
        listener?.onDisconnected(wasUnexpected = true, reason = reason)
    }

    private fun handleServerGoAwayLocked(genId: Long, timeLeft: String) {
        val listener: ConversationListener?
        synchronized(lifecycleLock) {
            if (genId != sessionGeneration.get()) return
            isClosingVoluntarily.set(true)
            runCatching { webSocket?.close(1000, "Server goAway") }
            webSocket = null
            listener = activeListener
            cleanupResourcesLocked()
        }
        SaathiLiveDiagnostics.logEvent("SERVER_GO_AWAY", "gen=$genId timeLeft=$timeLeft")
        listener?.onDisconnected(
            wasUnexpected = true,
            reason = "Session refreshing..."
        )
    }

    override suspend fun toggleMute(): Boolean {
        val next = !isMutedFlag.get()
        isMutedFlag.set(next)
        if (next) {
            vadGate.resetTurn()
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
        isGatingOutgoingAudioForText.set(true)
        awaitingTextResponse.set(true)
        vadGate.resetTurn()

        val payload = GeminiLiveJson.toJson(
            mapOf(
                "clientContent" to mapOf(
                    "turns" to listOf(
                        mapOf(
                            "role" to "user",
                            "parts" to listOf(mapOf("text" to trimmed))
                        )
                    ),
                    "turnComplete" to true
                )
            )
        )
        val sent = runCatching { ws.send(payload) }.getOrDefault(false)
        if (!sent) {
            awaitingTextResponse.set(false)
            isGatingOutgoingAudioForText.set(false)
            handleUnexpectedDisconnectLocked(
                genId = genId,
                errorType = AssistantErrorType.NETWORK_UNAVAILABLE,
                reason = "Could not send message over the active session."
            )
            return
        }
        SaathiLiveDiagnostics.logEvent("TEXT_TURN_SENT", "gen=$genId chars=${trimmed.length}")
        activeListener?.onPhaseChanged(AssistantPhase.PROCESSING)
        armTurnWatchdog(genId)
    }

    override fun isMuted(): Boolean = isMutedFlag.get()

    override fun isConnected(): Boolean = webSocket != null && isSetupComplete.get()

    private fun idleOrListeningPhase(): AssistantPhase =
        if (activeConfig?.isTextOnly == true || isPushToTalkModeFlag.get()) {
            AssistantPhase.IDLE
        } else {
            AssistantPhase.LISTENING
        }

    override suspend fun setPushToTalkMode(enabled: Boolean) {
        isPushToTalkModeFlag.set(enabled)
        isPttPressedFlag.set(false)
        pttPressedAtMs.set(0L)
        vadGate.resetTurn()
        SaathiLiveDiagnostics.logEvent("PTT_MODE", "enabled=$enabled connected=${isConnected()}")
        if (isConnected() &&
            !isSpeakingFlag.get() &&
            pendingToolJobs.isEmpty() &&
            !awaitingTextResponse.get()
        ) {
            activeListener?.onAudioLevelChanged(0f)
            activeListener?.onPhaseChanged(idleOrListeningPhase())
        }
    }

    override suspend fun beginPushToTalk() {
        val genId = sessionGeneration.get()
        if (!isSetupComplete.get() || isClosingVoluntarily.get() || isGatingOutgoingAudioForTool.get()) {
            return
        }
        if (isSpeakingFlag.get()) {
            interruptPlayback(genId)
            commitBufferedTranscripts(discardAssistantPartial = true)
        }
        isMutedFlag.set(false)
        isGatingOutgoingAudioForText.set(false)
        awaitingTextResponse.set(false)
        turnWatchdogJob?.cancel()
        vadGate.resetTurn()

        pttPressedAtMs.set(System.currentTimeMillis())
        isPttPressedFlag.set(true)
        SaathiLiveDiagnostics.logEvent("PTT_PRESS_START", "gen=$genId")
        activeListener?.onPhaseChanged(AssistantPhase.LISTENING)
    }

    override suspend fun endPushToTalk() {
        if (!isPttPressedFlag.compareAndSet(true, false)) {
            return
        }
        val genId = sessionGeneration.get()
        val heldMs = (System.currentTimeMillis() - pttPressedAtMs.get()).coerceAtLeast(0L)
        activeListener?.onAudioLevelChanged(0f)

        if (!isSetupComplete.get() || isClosingVoluntarily.get()) {
            return
        }

        if (heldMs < PTT_MIN_HOLD_MS) {
            SaathiLiveDiagnostics.logEvent("PTT_TAP_TOO_SHORT", "gen=$genId heldMs=$heldMs")
            if (!isSpeakingFlag.get() && pendingToolJobs.isEmpty()) {
                activeListener?.onPhaseChanged(idleOrListeningPhase())
            }
            return
        }

        val ws = webSocket
        if (ws != null) {
            val streamEndJson = GeminiLiveJson.toJson(
                mapOf("realtimeInput" to mapOf("audioStreamEnd" to true))
            )
            val sent = runCatching { ws.send(streamEndJson) }.getOrDefault(false)
            if (!sent) {
                SaathiLiveDiagnostics.logEvent("PTT_END_SEND_FAIL", "gen=$genId")
                return
            }
        }

        SaathiLiveDiagnostics.logEvent("PTT_RELEASE_COMMIT", "gen=$genId heldMs=$heldMs")
        if (!isSpeakingFlag.get() && pendingToolJobs.isEmpty()) {
            activeListener?.onPhaseChanged(AssistantPhase.PROCESSING)
            armTurnWatchdog(genId)
        }
    }

    private fun sendSetupMessage(ws: WebSocket, config: GeminiLiveSessionConfig) {
        val declarations = activeToolHandler?.geminiFunctionDeclarations().orEmpty()
        val payloadMap = GeminiLiveService.buildSetupPayloadMap(config, declarations)
        val json = GeminiLiveJson.toJson(payloadMap)
        SaathiLiveDiagnostics.logEvent(
            "SETUP_SENT",
            "constraintsLocked=${config.constraintsLocked} tools=${declarations.size} silenceMs=${config.vadConfig.silenceDurationMs}"
        )
        ws.send(json)
    }

    @Suppress("UNCHECKED_CAST")
    private fun handleServerJson(genId: Long, raw: String) {
        if (raw.isBlank() || genId != sessionGeneration.get()) return
        val root = GeminiLiveJson.parseObject(raw) ?: return

        if (root.containsKey("setupComplete")) {
            if (isSetupComplete.compareAndSet(false, true)) {
                setupWatchdogJob?.cancel()
                setupWatchdogJob = null
                SaathiLiveDiagnostics.logEvent("SETUP_COMPLETE", "gen=$genId")
                startAudioPipeline(genId)
                val readyPhase = idleOrListeningPhase()
                activeListener?.onConnected()
                activeListener?.onPhaseChanged(readyPhase)
            }
            return
        }

        if (root.containsKey("error")) {
            val errObj = root["error"] as? Map<String, Any?>
            val code = (errObj?.get("code") as? Number)?.toInt() ?: -1
            val status = (errObj?.get("status") as? String).orEmpty()
            val message = (errObj?.get("message") as? String).orEmpty()
            val detail = listOfNotNull(
                if (code > 0) "HTTP $code" else null,
                status.takeIf { it.isNotBlank() },
                message.takeIf { it.isNotBlank() }
            ).joinToString(": ")
            SaathiLiveDiagnostics.logEvent("SERVER_ERROR", "gen=$genId code=$code status=$status")
            val (type, friendly) = GeminiLiveService.classifyGeminiError(detail)
            handleUnexpectedDisconnectLocked(genId, type, friendly)
            return
        }

        if (root.containsKey("toolCallCancellation")) {
            val cancelMap = root["toolCallCancellation"] as? Map<String, Any?>
            val ids = (cancelMap?.get("ids") as? List<*>)?.mapNotNull { it as? String }
            handleToolCallCancellation(genId, ids)
            return
        }

        if (root.containsKey("toolCall")) {
            turnWatchdogJob?.cancel()
            vadGate.resetTurn()
            val toolCallMap = root["toolCall"] as? Map<String, Any?>
            val calls = (toolCallMap?.get("functionCalls") as? List<*>)
                ?.mapNotNull { it as? Map<String, Any?> }
            if (!calls.isNullOrEmpty()) {
                dispatchFunctionCalls(genId, calls)
            }
            return
        }

        if (root.containsKey("goAway")) {
            val goAwayMap = root["goAway"] as? Map<String, Any?>
            val timeLeft = (goAwayMap?.get("timeLeft") as? String).orEmpty()
            handleServerGoAwayLocked(genId, timeLeft)
            return
        }

        val serverContent = root["serverContent"] as? Map<String, Any?> ?: return

        if ((serverContent["interrupted"] as? Boolean) == true) {
            turnWatchdogJob?.cancel()
            awaitingTextResponse.set(false)
            isGatingOutgoingAudioForText.set(false)
            SaathiLiveDiagnostics.logEvent("BARGE_IN_INTERRUPTED", "gen=$genId")
            interruptPlayback(genId)
            commitBufferedTranscripts(discardAssistantPartial = true)
            val resumePhase = if (isPttPressedFlag.get()) {
                AssistantPhase.LISTENING
            } else {
                idleOrListeningPhase()
            }
            activeListener?.onPhaseChanged(resumePhase)
            return
        }

        val inputTrans = (serverContent["inputTranscription"] as? Map<String, Any?>)?.get("text") as? String
        if (!inputTrans.isNullOrEmpty()) {
            synchronized(lifecycleLock) {
                userTranscriptBuffer.append(inputTrans)
                activeListener?.onMessageReceived(
                    isUser = true,
                    text = userTranscriptBuffer.toString(),
                    isPartial = true
                )
            }
        }

        val outputTrans = (serverContent["outputTranscription"] as? Map<String, Any?>)?.get("text") as? String
        if (!outputTrans.isNullOrEmpty()) {
            turnWatchdogJob?.cancel()
            synchronized(lifecycleLock) {
                assistantTranscriptBuffer.append(outputTrans)
                activeListener?.onMessageReceived(
                    isUser = false,
                    text = assistantTranscriptBuffer.toString(),
                    isPartial = true
                )
            }
        }

        val modelTurn = serverContent["modelTurn"] as? Map<String, Any?>
        val parts = (modelTurn?.get("parts") as? List<*>)?.mapNotNull { it as? Map<String, Any?> }
        if (!parts.isNullOrEmpty()) {
            turnWatchdogJob?.cancel()
            val turnSeq = currentModelTurnSeq.get()
            for (part in parts) {
                val inlineData = part["inlineData"] as? Map<String, Any?>
                if (inlineData != null) {
                    val mimeType = (inlineData["mimeType"] as? String).orEmpty().lowercase()
                    val dataB64 = (inlineData["data"] as? String).orEmpty()
                    if (mimeType.contains("audio/pcm") && dataB64.isNotBlank()) {
                        val pcmBytes = runCatching { java.util.Base64.getDecoder().decode(dataB64) }.getOrNull()
                        if (pcmBytes != null && pcmBytes.isNotEmpty()) {
                            isModelTurnComplete.set(false)
                            currentTurnHasAudio.set(true)
                            val chunkNum = outputChunkCounter.incrementAndGet()
                            if (chunkNum % 25L == 1L) {
                                SaathiLiveDiagnostics.logEvent(
                                    "AUDIO_DOWNSTREAM",
                                    "gen=$genId chunk=$chunkNum bytes=${pcmBytes.size} turnSeq=$turnSeq"
                                )
                            }
                            enqueuePlaybackItem(PlaybackItem.AudioChunk(pcmBytes, turnSeq))
                        }
                    }
                } else if (part.containsKey("text") && (part["thought"] as? Boolean) != true) {
                    val text = (part["text"] as? String).orEmpty()
                    if (text.isNotBlank()) {
                        synchronized(lifecycleLock) {
                            if (assistantTranscriptBuffer.isEmpty()) {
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
            }
        }

        if ((serverContent["generationComplete"] as? Boolean) == true) {
            SaathiLiveDiagnostics.logEvent("GENERATION_COMPLETE", "gen=$genId")
        }

        if ((serverContent["turnComplete"] as? Boolean) == true) {
            val completedTurnSeq = currentModelTurnSeq.getAndIncrement()
            val hadAudio = currentTurnHasAudio.getAndSet(false)
            SaathiLiveDiagnostics.logEvent(
                "TURN_COMPLETE",
                "gen=$genId turnSeq=$completedTurnSeq hadAudio=$hadAudio"
            )
            turnWatchdogJob?.cancel()
            isModelTurnComplete.set(true)
            awaitingTextResponse.set(false)
            isGatingOutgoingAudioForText.set(false)
            vadGate.resetTurn()
            commitBufferedTranscripts(discardAssistantPartial = false)

            val channel = playbackChannel
            if (channel == null || channel.trySend(PlaybackItem.EndOfTurnMarker(completedTurnSeq, hadAudio)).isFailure) {
                finalizeCompletedTurnUi(genId)
            }
        }
    }

    private fun finalizeCompletedTurnUi(genId: Long) {
        if (genId != sessionGeneration.get() || isClosingVoluntarily.get()) return
        if (pendingToolJobs.isNotEmpty()) return

        isSpeakingFlag.set(false)
        activeListener?.onAudioLevelChanged(0f)
        activeListener?.onPhaseChanged(AssistantPhase.COMPLETED)

        val scope = sessionScope ?: return
        scope.launch {
            delay(COMPLETED_GRACE_MS)
            if (genId == sessionGeneration.get() &&
                !isClosingVoluntarily.get() &&
                !isSpeakingFlag.get() &&
                pendingToolJobs.isEmpty() &&
                !vadGate.isSpeechCurrentlyActive() &&
                !isPttPressedFlag.get() &&
                !awaitingTextResponse.get()
            ) {
                activeListener?.onPhaseChanged(idleOrListeningPhase())
            }
        }
    }

    private fun commitBufferedTranscripts(discardAssistantPartial: Boolean) {
        val listener = activeListener ?: return
        val userText: String
        val assistantText: String
        synchronized(lifecycleLock) {
            userText = userTranscriptBuffer.toString().trim()
            userTranscriptBuffer.clear()
            assistantText = assistantTranscriptBuffer.toString().trim()
            assistantTranscriptBuffer.clear()
        }
        if (userText.isNotBlank()) {
            listener.onMessageReceived(isUser = true, text = userText, isPartial = false)
        }
        if (!discardAssistantPartial && assistantText.isNotBlank()) {
            listener.onMessageReceived(isUser = false, text = assistantText, isPartial = false)
        }
    }

    private fun handleToolCallCancellation(genId: Long, ids: List<String>?) {
        if (ids == null) return
        val cancelledList = mutableListOf<String>()
        for (id in ids) {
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
            if (!isSpeakingFlag.get() && !isClosingVoluntarily.get()) {
                activeListener?.onPhaseChanged(idleOrListeningPhase())
            }
        }
    }

    private fun dispatchFunctionCalls(genId: Long, calls: List<Map<String, Any?>>) {
        val scope = sessionScope ?: return
        val ws = webSocket ?: return
        val handler = activeToolHandler
        val timeoutMs = activeConfig?.vadConfig?.toolExecutionTimeoutMs ?: 8_000L

        isGatingOutgoingAudioForTool.set(true)
        activeListener?.onPhaseChanged(AssistantPhase.EXECUTING_TOOL)
        SaathiLiveDiagnostics.logEvent(
            "TOOL_AUDIO_GATE",
            "gen=$genId paused=true batchSize=${calls.size}"
        )

        val batchJob = scope.launch {
            val batchIds = mutableListOf<String>()
            val responses = mutableListOf<Map<String, Any>>()
            try {
                for ((i, call) in calls.withIndex()) {
                    if (genId != sessionGeneration.get()) return@launch
                    val id = (call["id"] as? String)?.takeIf { it.isNotBlank() } ?: "call-$i-${System.nanoTime()}"
                    val name = (call["name"] as? String).orEmpty()
                    val argsMap = filterNonNullMap(call["args"] as? Map<*, *>)
                    val signature = "$name:${argsMap.entries.sortedBy { it.key }.joinToString(",") { "${it.key}=${it.value}" }}"

                    if (cancelledToolCallIds.contains(id)) {
                        SaathiLiveDiagnostics.logEvent("TOOL_SKIPPED_CANCELLED", "gen=$genId tool=$name id=$id")
                        continue
                    }

                    batchIds.add(id)

                    if (!inFlightToolSignatures.add(signature)) {
                        SaathiLiveDiagnostics.logEvent("TOOL_DEDUP_SKIP", "gen=$genId tool=$name id=$id")
                        responses.add(
                            mapOf(
                                "id" to id,
                                "name" to name,
                                "response" to mapOf(
                                    "success" to false,
                                    "duplicateInFlight" to true,
                                    "message" to "Duplicate in-flight tool request ignored cleanly."
                                )
                            )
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
                                if (enableAndroidAudioPipeline) {
                                    withContext(Dispatchers.Main.immediate) {
                                        handler.executeFunctionCall(name, argsMap)
                                    }
                                } else {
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

                    responses.add(
                        mapOf(
                            "id" to id,
                            "name" to name,
                            "response" to buildToolResponsePayload(result)
                        )
                    )
                }

                if (genId == sessionGeneration.get() && responses.isNotEmpty() && !isClosingVoluntarily.get()) {
                    val payload = GeminiLiveJson.toJson(
                        mapOf("toolResponse" to mapOf("functionResponses" to responses))
                    )
                    ws.send(payload)
                    SaathiLiveDiagnostics.logEvent("TOOL_RESPONSE_SENT", "gen=$genId count=${responses.size}")
                }
            } finally {
                batchIds.forEach { pendingToolJobs.remove(it) }
                if (pendingToolJobs.isEmpty() && genId == sessionGeneration.get()) {
                    isGatingOutgoingAudioForTool.set(false)
                    SaathiLiveDiagnostics.logEvent("TOOL_AUDIO_GATE", "gen=$genId paused=false")
                    if (responses.isNotEmpty() && !isClosingVoluntarily.get()) {
                        activeListener?.onPhaseChanged(AssistantPhase.PROCESSING)
                        armTurnWatchdog(genId)
                    } else if (!isSpeakingFlag.get() && !isClosingVoluntarily.get()) {
                        activeListener?.onPhaseChanged(idleOrListeningPhase())
                    }
                }
            }
        }

        for (call in calls) {
            val id = (call["id"] as? String).orEmpty()
            if (id.isNotBlank()) {
                pendingToolJobs[id] = batchJob
            }
        }
    }

    private fun armTurnWatchdog(genId: Long) {
        val scope = sessionScope ?: return
        val timeoutMs = activeConfig?.vadConfig?.turnResponseTimeoutMs ?: 12_000L
        turnWatchdogJob?.cancel()
        turnWatchdogJob = scope.launch {
            delay(timeoutMs)
            if (genId == sessionGeneration.get() &&
                isSetupComplete.get() &&
                !isClosingVoluntarily.get() &&
                !isSpeakingFlag.get() &&
                pendingToolJobs.isEmpty()
            ) {
                val hadExplicitTurn = awaitingTextResponse.getAndSet(false) ||
                    synchronized(lifecycleLock) { userTranscriptBuffer.isNotBlank() }
                isGatingOutgoingAudioForText.set(false)
                vadGate.resetTurn()
                commitBufferedTranscripts(discardAssistantPartial = true)

                if (hadExplicitTurn) {
                    SaathiLiveDiagnostics.logEvent("TURN_RESPONSE_TIMEOUT", "gen=$genId timeoutMs=$timeoutMs explicit=true")
                    activeListener?.onError(
                        AssistantErrorType.NETWORK_UNAVAILABLE,
                        "Saathi didn't receive a response in time. Tap Retry or try speaking again."
                    )
                } else {
                    SaathiLiveDiagnostics.logEvent("TURN_RESPONSE_TIMEOUT", "gen=$genId timeoutMs=$timeoutMs explicit=false")
                    activeListener?.onPhaseChanged(idleOrListeningPhase())
                }
            }
        }
    }

    private fun buildToolResponsePayload(result: SaathiToolResult): Map<String, Any> {
        val raw = (if (result.success) result.result else result.error).orEmpty()
        val parsed = GeminiLiveJson.parseObject(raw)
        if (parsed != null) return filterNonNullMap(parsed)
        return buildMap {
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
        val isTextOnly = activeConfig?.isTextOnly == true

        val channel = Channel<PlaybackItem>(Channel.UNLIMITED)
        playbackChannel = channel

        var activeTrack: AudioTrack? = null
        if (enableAndroidAudioPipeline) {
            val focusController = AndroidAudioSessionController(appContext) {
                if (isMutedFlag.compareAndSet(false, true)) {
                    vadGate.resetTurn()
                    SaathiLiveDiagnostics.logEvent("AUDIO_FOCUS_LOST_MUTE", "gen=$genId")
                    activeListener?.onAudioLevelChanged(0f)
                }
            }
            audioSessionController = focusController
            focusController.acquire()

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
            activeTrack = track
        }

        playbackJob = scope.launch {
            try {
                for (item in channel) {
                    if (!isActive || genId != sessionGeneration.get()) break
                    when (item) {
                        is PlaybackItem.AudioChunk -> {
                            if (isSpeakingFlag.compareAndSet(false, true)) {
                                SaathiLiveDiagnostics.logEvent("PLAYBACK_START", "gen=$genId turnSeq=${item.turnSeq}")
                                activeListener?.onPhaseChanged(AssistantPhase.ASSISTANT_SPEAKING)
                            }
                            if (activeTrack != null) {
                                val written = runCatching {
                                    activeTrack.write(item.pcm, 0, item.pcm.size)
                                }.getOrDefault(-1)
                                if (written < 0) {
                                    SaathiLiveDiagnostics.logEvent("AUDIO_TRACK_WRITE_ERR", "gen=$genId err=$written")
                                }
                            }
                            activeListener?.onAudioLevelChanged(
                                ClientAudioVadGate.computePcmRms(item.pcm, item.pcm.size)
                            )
                        }

                        is PlaybackItem.EndOfTurnMarker -> {
                            if (item.hadAudio && enableAndroidAudioPipeline) {
                                delay(DRAIN_WAIT_MS)
                            }
                            if (genId == sessionGeneration.get() &&
                                !isClosingVoluntarily.get() &&
                                (channel.isEmpty || isModelTurnComplete.get())
                            ) {
                                if (isSpeakingFlag.compareAndSet(true, false) || !item.hadAudio) {
                                    SaathiLiveDiagnostics.logEvent(
                                        "PLAYBACK_END",
                                        "gen=$genId turnSeq=${item.turnSeq} reason=turnComplete"
                                    )
                                    finalizeCompletedTurnUi(genId)
                                }
                            }
                        }
                    }
                }
            } catch (_: CancellationException) {
            } catch (err: Throwable) {
                SaathiLiveDiagnostics.logEvent("PLAYBACK_LOOP_ERR", "gen=$genId")
            }
        }

        if (isTextOnly || !enableAndroidAudioPipeline) {
            SaathiLiveDiagnostics.logEvent(
                "AUDIO_PIPELINE_READY",
                "gen=$genId micEnabled=${!isTextOnly && enableAndroidAudioPipeline}"
            )
            return
        }

        val ctx = appContext
        if (ctx != null &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
        ) {
            SaathiLiveDiagnostics.logEvent("MIC_PERMISSION_MISSING", "gen=$genId")
            activeListener?.onError(
                AssistantErrorType.MIC_PERMISSION_DENIED,
                "Microphone access is needed for voice chat."
            )
            return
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
        SaathiLiveDiagnostics.logEvent("MIC_START", "gen=$genId")

        captureJob = scope.launch {
            val buffer = ByteArray(INPUT_CHUNK_BYTES)
            var consecutiveReadErrors = 0

            while (isActive && genId == sessionGeneration.get() && !isClosingVoluntarily.get()) {
                val bytesRead = runCatching { record.read(buffer, 0, buffer.size) }.getOrElse { -1 }
                if (bytesRead <= 0) {
                    consecutiveReadErrors++
                    if (consecutiveReadErrors >= 25) {
                        SaathiLiveDiagnostics.logEvent("MIC_READ_ERROR", "gen=$genId code=$bytesRead")
                        break
                    }
                    delay(10)
                    continue
                }
                consecutiveReadErrors = 0

                if (isMutedFlag.get() ||
                    !isSetupComplete.get() ||
                    isGatingOutgoingAudioForTool.get() ||
                    isGatingOutgoingAudioForText.get()
                ) {
                    continue
                }

                val framesToEmit: List<ByteArray>
                var speechActiveForLog = false

                if (isPushToTalkModeFlag.get()) {
                    if (!isPttPressedFlag.get()) {
                        continue
                    }
                    val rms = ClientAudioVadGate.computePcmRms(buffer, bytesRead)
                    if (!isSpeakingFlag.get()) {
                        activeListener?.onAudioLevelChanged(rms)
                    }
                    framesToEmit = listOf(buffer.copyOf(bytesRead))
                    speechActiveForLog = true
                } else {
                    val nowMs = System.currentTimeMillis()
                    val decision = vadGate.processFrame(
                        pcmBuffer = buffer,
                        length = bytesRead,
                        nowMs = nowMs,
                        isAssistantSpeaking = isSpeakingFlag.get(),
                        aecHardwareActive = aecHardwareActive.get()
                    )

                    if (!isSpeakingFlag.get()) {
                        activeListener?.onAudioLevelChanged(if (decision.speechActive) decision.rms else 0f)
                    }

                    if (decision.noiseRejected) {
                        SaathiLiveDiagnostics.logEvent(
                            "VAD_NOISE_REJECTED",
                            "gen=$genId durMs=${decision.candidateDurationMs} floor=${vadGate.currentNoiseFloor()}"
                        )
                    }

                    if (decision.speechActivated) {
                        turnWatchdogJob?.cancel()
                        SaathiLiveDiagnostics.logEvent(
                            if (decision.bargeInActivated) "VAD_BARGE_IN_START" else "VAD_SPEECH_START",
                            "gen=$genId preRollFrames=${decision.framesToSend.size} threshold=${decision.activeThreshold}"
                        )
                    }

                    if (decision.speechCommitted) {
                        SaathiLiveDiagnostics.logEvent(
                            "VAD_SILENCE_COMMIT",
                            "gen=$genId silenceMs=${activeConfig?.vadConfig?.silenceDurationMs ?: 1400}"
                        )
                        if (!isSpeakingFlag.get() && pendingToolJobs.isEmpty()) {
                            activeListener?.onPhaseChanged(AssistantPhase.PROCESSING)
                            armTurnWatchdog(genId)
                        }
                    }

                    framesToEmit = decision.framesToSend
                    speechActiveForLog = decision.speechActive
                }

                for (chunkBytes in framesToEmit) {
                    if (!isActive || genId != sessionGeneration.get() || isClosingVoluntarily.get()) break
                    val frameIdx = inputFrameCounter.incrementAndGet()
                    if (frameIdx % 100L == 0L) {
                        SaathiLiveDiagnostics.logEvent(
                            "AUDIO_UPSTREAM",
                            "gen=$genId frames=$frameIdx speechActive=$speechActiveForLog speaking=${isSpeakingFlag.get()} ptt=${isPushToTalkModeFlag.get()}"
                        )
                    }
                    val b64 = java.util.Base64.getEncoder().encodeToString(chunkBytes)
                    val frameJson = GeminiLiveJson.toJson(
                        mapOf(
                            "realtimeInput" to mapOf(
                                "audio" to mapOf(
                                    "mimeType" to "audio/pcm;rate=$INPUT_SAMPLE_RATE",
                                    "data" to b64
                                )
                            )
                        )
                    )
                    val sent = runCatching { webSocket?.send(frameJson) == true }.getOrDefault(false)
                    if (!sent) {
                        SaathiLiveDiagnostics.logEvent("AUDIO_WS_SEND_STOP", "gen=$genId")
                        return@launch
                    }
                }
            }
            SaathiLiveDiagnostics.logEvent("MIC_STOP", "gen=$genId")
        }
    }

    private fun enqueuePlaybackItem(item: PlaybackItem) {
        playbackChannel?.trySend(item)
    }

    private fun interruptPlayback(genId: Long) {
        isModelTurnComplete.set(true)
        currentTurnHasAudio.set(false)
        currentModelTurnSeq.incrementAndGet()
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
        SaathiLiveDiagnostics.logEvent("PLAYBACK_END", "gen=$genId reason=interrupted droppedChunks=$droppedChunks")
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
        isGatingOutgoingAudioForText.set(false)
        awaitingTextResponse.set(false)

        playbackChannel?.close()
        playbackChannel = null

        if (audioRecord != null) {
            runCatching {
                audioRecord?.stop()
            }
            runCatching {
                audioRecord?.release()
            }
            SaathiLiveDiagnostics.logEvent("MIC_STOP", "reason=cleanup")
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
        isPttPressedFlag.set(false)
        currentTurnHasAudio.set(false)
        vadGate.resetTurn()
    }

    private fun filterNonNullMap(source: Map<*, *>?): Map<String, Any> {
        if (source == null) return emptyMap()
        val result = linkedMapOf<String, Any>()
        source.forEach { (k, v) ->
            if (k != null && v != null) {
                result[k.toString()] = when (v) {
                    is Map<*, *> -> filterNonNullMap(v)
                    is Iterable<*> -> filterNonNullList(v)
                    else -> v
                }
            }
        }
        return result
    }

    private fun filterNonNullList(source: Iterable<*>): List<Any> = buildList {
        source.forEach { item ->
            if (item != null) {
                add(
                    when (item) {
                        is Map<*, *> -> filterNonNullMap(item)
                        is Iterable<*> -> filterNonNullList(item)
                        else -> item
                    }
                )
            }
        }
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
