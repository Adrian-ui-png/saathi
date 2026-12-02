package com.saathi.app.ai

import android.content.Context
import io.elevenlabs.ClientTool
import io.elevenlabs.ConversationClient
import io.elevenlabs.ConversationConfig
import io.elevenlabs.ConversationSession
import io.elevenlabs.models.ConversationMode
import io.elevenlabs.models.ConversationStatus
import io.elevenlabs.models.DisconnectionDetails
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

interface ConversationListener {
    fun onConnected(conversationId: String)
    fun onPhaseChanged(phase: AssistantPhase)
    fun onTentativeUserTranscript(text: String)
    fun onUserTranscript(text: String)
    fun onAgentResponse(text: String)
    fun onInterruption()
    fun onMutedChanged(muted: Boolean)
    fun onAudioLevelChanged(level: Float)
    fun onError(errorType: AssistantErrorType, message: String)
    fun onDisconnected(reason: String?)
}

interface SaathiConversationClient {
    val isConnected: StateFlow<Boolean>
    suspend fun startSession(
        credentials: ElevenLabsSessionCredentials,
        userId: String?,
        textOnly: Boolean,
        clientTools: Map<String, ClientTool>,
        listener: ConversationListener
    )

    suspend fun endSession()
    suspend fun toggleMute()
    fun sendUserMessage(text: String)
    fun sendContextualUpdate(text: String)
}

/**
 * Manages live ElevenLabs ElevenAgents WebRTC/WebSocket sessions via the official Android SDK.
 * Supports interruption, mic muting, tool execution state, audio level visualization, and text-only sessions.
 */
class ElevenLabsConversationManager(
    private val context: Context,
    private val elevenLabsService: ElevenLabsService
) : SaathiConversationClient {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var activeSession: ConversationSession? = null
    private var muteCollectJob: Job? = null
    private var audioCollectJob: Job? = null

    private val _isConnected = MutableStateFlow(false)
    override val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    override suspend fun startSession(
        credentials: ElevenLabsSessionCredentials,
        userId: String?,
        textOnly: Boolean,
        clientTools: Map<String, ClientTool>,
        listener: ConversationListener
    ) {
        endSession()
        listener.onPhaseChanged(AssistantPhase.CONNECTING)

        val config = ConversationConfig(
            agentId = credentials.agentId,
            conversationToken = credentials.conversationToken,
            signedUrl = credentials.signedUrl,
            userId = userId,
            textOnly = textOnly,
            overrides = credentials.overrides,
            dynamicVariables = credentials.dynamicVariables,
            clientTools = clientTools,
            onConnect = { conversationId ->
                _isConnected.value = true
                listener.onConnected(conversationId)
                listener.onPhaseChanged(AssistantPhase.LISTENING)
            },
            onStatusChange = { status ->
                when (status) {
                    ConversationStatus.CONNECTING -> listener.onPhaseChanged(AssistantPhase.CONNECTING)
                    ConversationStatus.CONNECTED -> {
                        _isConnected.value = true
                        listener.onPhaseChanged(AssistantPhase.LISTENING)
                    }
                    ConversationStatus.ERROR -> {
                        _isConnected.value = false
                        listener.onPhaseChanged(AssistantPhase.ERROR)
                    }
                    ConversationStatus.DISCONNECTED, ConversationStatus.DISCONNECTING -> {
                        _isConnected.value = false
                    }
                }
            },
            onModeChange = { mode ->
                when (mode) {
                    ConversationMode.SPEAKING -> listener.onPhaseChanged(AssistantPhase.SPEAKING)
                    ConversationMode.LISTENING -> listener.onPhaseChanged(AssistantPhase.LISTENING)
                }
            },
            onTentativeUserTranscriptEvent = { text, _ ->
                if (text.isNotBlank()) {
                    listener.onTentativeUserTranscript(text)
                }
            },
            onUserTranscriptEvent = { text, _ ->
                if (text.isNotBlank()) {
                    listener.onUserTranscript(text)
                    listener.onPhaseChanged(AssistantPhase.PROCESSING)
                }
            },
            onAgentToolRequest = { _ ->
                listener.onPhaseChanged(AssistantPhase.PROCESSING)
            },
            onAgentResponseEvent = { text, _ ->
                if (text.isNotBlank()) {
                    listener.onAgentResponse(text)
                }
            },
            onAudioLevelChanged = { level ->
                listener.onAudioLevelChanged(level)
            },
            onInterruption = { _ ->
                listener.onInterruption()
                listener.onPhaseChanged(AssistantPhase.LISTENING)
            },
            onError = { code, msg ->
                _isConnected.value = false
                val (type, friendly) = elevenLabsService.classifySdkError(code, msg)
                listener.onError(type, friendly)
            },
            onDisconnect = { details ->
                _isConnected.value = false
                when (details) {
                    is DisconnectionDetails.Error -> {
                        val (type, friendly) = elevenLabsService.classifySdkError(null, details.reason)
                        listener.onError(type, friendly)
                    }
                    else -> {
                        listener.onDisconnected(details.reason)
                    }
                }
            }
        )

        val result = runCatching {
            ConversationClient.startSession(config, context.applicationContext)
        }

        result.onSuccess { session ->
            activeSession = session
            _isConnected.value = true
            muteCollectJob = scope.launch {
                session.isMuted.collect { muted ->
                    listener.onMutedChanged(muted)
                }
            }
            audioCollectJob = scope.launch {
                session.audioLevel.collect { level ->
                    listener.onAudioLevelChanged(level)
                }
            }
        }.onFailure { err ->
            _isConnected.value = false
            val (type, friendly) = elevenLabsService.classifySdkError(null, err.message)
            listener.onError(type, friendly)
        }
    }

    override suspend fun endSession() {
        muteCollectJob?.cancel()
        muteCollectJob = null
        audioCollectJob?.cancel()
        audioCollectJob = null
        val session = activeSession
        activeSession = null
        _isConnected.value = false
        if (session != null) {
            runCatching { session.endSession() }
        }
    }

    override suspend fun toggleMute() {
        runCatching { activeSession?.toggleMute() }
    }

    override fun sendUserMessage(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        runCatching {
            activeSession?.sendUserActivity()
            activeSession?.sendUserMessage(clean)
        }
    }

    override fun sendContextualUpdate(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        runCatching {
            activeSession?.sendContextualUpdate(clean)
        }
    }
}
