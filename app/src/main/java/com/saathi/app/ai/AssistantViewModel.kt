package com.saathi.app.ai

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.saathi.app.BuildConfig
import com.saathi.app.model.CloseContact
import com.saathi.app.state.SaathiViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class AssistantViewModel(
    private val appContext: Context?,
    private val saathiViewModel: SaathiViewModel,
    private val geminiLiveService: GeminiSessionConfigProvider,
    private val conversationManager: SaathiConversationClient,
    customScope: CoroutineScope? = null
) : ViewModel() {

    private val scope: CoroutineScope = customScope ?: viewModelScope
    private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a")

    private val _uiState = MutableStateFlow(
        AssistantUiState(
            activeLanguage = saathiViewModel.uiState.value.remoteConfig.preferredLanguage,
            configuredTokenEndpoint = BuildConfig.GEMINI_TOKEN_ENDPOINT.trim()
        )
    )
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

    private var onDialPhone: (CloseContact) -> Unit = {}
    private var onNavigateToContacts: () -> Unit = {}
    private var onNavigateToWellbeing: () -> Unit = {}
    private var onNavigateToDigitalGuard: () -> Unit = {}
    private var onNavigateToSos: () -> Unit = {}

    private var streamingAssistantMsgId: String? = null
    private var userEndedManually: Boolean = false
    private var reconnectAttempts: Int = 0
    private var connectJob: Job? = null

    private val toolHandler = AssistantToolHandler(
        saathiViewModel = saathiViewModel,
        onDialPhone = { contact -> onDialPhone(contact) },
        onNavigateToContacts = { onNavigateToContacts() },
        onNavigateToWellbeing = { onNavigateToWellbeing() },
        onNavigateToDigitalGuard = { onNavigateToDigitalGuard() },
        onNavigateToSos = { onNavigateToSos() },
        onUiFeedback = { offerSos, pendingCall, feedback ->
            _uiState.update { state ->
                state.copy(
                    offerSosShortcut = state.offerSosShortcut || offerSos,
                    pendingCallContact = pendingCall ?: state.pendingCallContact,
                    lastActionFeedback = feedback ?: state.lastActionFeedback
                )
            }
        }
    )

    init {
        refreshMicPermission()

        scope.launch {
            geminiLiveService.savedConfigFlow.collect { endpointOrToken ->
                _uiState.update { it.copy(configuredTokenEndpoint = endpointOrToken) }
            }
        }

        scope.launch {
            geminiLiveService.vadSilenceDurationFlow.collect { silenceMs ->
                _uiState.update { it.copy(vadSilenceDurationMs = silenceMs) }
            }
        }

        scope.launch {
            saathiViewModel.uiState.collect { appState ->
                val newLang = appState.remoteConfig.preferredLanguage
                val prevLang = _uiState.value.activeLanguage
                _uiState.update { it.copy(activeLanguage = newLang) }
                if (prevLang != newLang && conversationManager.isConnected()) {
                    conversationManager.sendTextMessage(
                        "System language setting changed to ${newLang.nativeLabel} (${newLang.code}). Please continue responding in ${newLang.nativeLabel}."
                    )
                }
            }
        }
    }

    fun bindNavigationActions(
        onDialPhone: (CloseContact) -> Unit,
        onNavigateToContacts: () -> Unit,
        onNavigateToWellbeing: () -> Unit,
        onNavigateToDigitalGuard: () -> Unit,
        onNavigateToSos: () -> Unit
    ) {
        this.onDialPhone = onDialPhone
        this.onNavigateToContacts = onNavigateToContacts
        this.onNavigateToWellbeing = onNavigateToWellbeing
        this.onNavigateToDigitalGuard = onNavigateToDigitalGuard
        this.onNavigateToSos = onNavigateToSos
    }

    fun refreshMicPermission() {
        val ctx = appContext ?: return
        val granted =
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        _uiState.update { it.copy(hasMicPermission = granted) }
    }

    fun onMicPermissionResult(granted: Boolean) {
        _uiState.update { state ->
            state.copy(
                hasMicPermission = granted,
                phase = if (!granted) AssistantPhase.ERROR else state.phase,
                errorType = if (!granted) AssistantErrorType.MIC_PERMISSION_DENIED else AssistantErrorType.NONE,
                errorMessage = if (!granted) {
                    "Microphone permission is needed to talk by voice. You can still type your question below."
                } else {
                    null
                }
            )
        }
        if (granted) {
            startVoiceConversation(textOnly = false)
        }
    }

    fun saveConnectionConfig(rawEndpointOrToken: String) {
        scope.launch {
            val saved = geminiLiveService.saveConfiguration(rawEndpointOrToken)
            saved.onSuccess { clean ->
                _uiState.update {
                    it.copy(
                        configuredTokenEndpoint = clean,
                        errorType = AssistantErrorType.NONE,
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        errorType = AssistantErrorType.AGENT_NOT_CONFIGURED,
                        errorMessage = err.message ?: "Invalid Gemini Live setup configuration."
                    )
                }
            }
        }
    }

    fun saveVadSilenceDuration(durationMs: Int) {
        scope.launch {
            geminiLiveService.saveVadSilenceDuration(durationMs)
            _uiState.update { it.copy(vadSilenceDurationMs = durationMs.coerceIn(800, 3000)) }
        }
    }

    fun startVoiceConversation(textOnly: Boolean = false) {
        val currentPhase = _uiState.value.phase
        if (currentPhase == AssistantPhase.CONNECTING || currentPhase == AssistantPhase.RECONNECTING) {
            return
        }
        userEndedManually = false
        reconnectAttempts = 0
        connectVoiceSession(textOnly = textOnly, isReconnect = false)
    }

    private fun connectVoiceSession(textOnly: Boolean, isReconnect: Boolean) {
        if (!textOnly) {
            refreshMicPermission()
            if (!_uiState.value.hasMicPermission) {
                transitionPhase(AssistantPhase.ERROR)
                _uiState.update {
                    it.copy(
                        phase = AssistantPhase.ERROR,
                        errorType = AssistantErrorType.MIC_PERMISSION_DENIED,
                        errorMessage = "Please allow microphone access so Saathi can hear you, or use the text box below."
                    )
                }
                return
            }
        }

        val appState = saathiViewModel.uiState.value
        val language = appState.remoteConfig.preferredLanguage
        val honorific = appState.remoteConfig.honorificName
            .ifBlank { appState.elderlyProfile.honorificName }
            .ifBlank { "Friend" }
        val contactCount = appState.closeContacts.size

        connectJob?.cancel()
        connectJob = scope.launch {
            val targetPhase = if (isReconnect) AssistantPhase.RECONNECTING else AssistantPhase.CONNECTING
            transitionPhase(targetPhase)
            _uiState.update {
                it.copy(
                    phase = targetPhase,
                    isTextOnlyMode = textOnly,
                    errorType = AssistantErrorType.NONE,
                    errorMessage = if (isReconnect) "Reconnecting to Saathi..." else null,
                    isQuotaExhausted = false,
                    liveUserTranscript = ""
                )
            }

            when (
                val tokenResult = geminiLiveService.fetchSessionConfig(
                    language = language,
                    userName = honorific,
                    contactCount = contactCount,
                    interestsPrefs = appState.remoteConfig.toInterestsPreferences(),
                    recentMissions = appState.recentMissionHistory,
                    familyAssignedMission = appState.familyAssignedMission
                )
            ) {
                is GeminiTokenFetchResult.Error -> {
                    transitionPhase(AssistantPhase.ERROR)
                    _uiState.update {
                        it.copy(
                            phase = AssistantPhase.ERROR,
                            isSessionActive = false,
                            errorType = tokenResult.type,
                            errorMessage = tokenResult.message,
                            isQuotaExhausted = tokenResult.type == AssistantErrorType.QUOTA_EXHAUSTED
                        )
                    }
                }

                is GeminiTokenFetchResult.Success -> {
                    conversationManager.startSession(
                        config = tokenResult.config,
                        toolHandler = toolHandler,
                        listener = object : ConversationListener {
                            override fun onConnected() {
                                reconnectAttempts = 0
                                streamingAssistantMsgId = null
                                val connectedPhase = if (textOnly) AssistantPhase.IDLE else AssistantPhase.LISTENING
                                transitionPhase(connectedPhase)
                                _uiState.update {
                                    it.copy(
                                        isSessionActive = true,
                                        phase = connectedPhase,
                                        errorType = AssistantErrorType.NONE,
                                        errorMessage = null
                                    )
                                }
                            }

                            override fun onPhaseChanged(phase: AssistantPhase) {
                                _uiState.update { state ->
                                    if (!state.isSessionActive &&
                                        (phase == AssistantPhase.IDLE || phase == AssistantPhase.DISCONNECTED) &&
                                        state.errorType != AssistantErrorType.NONE
                                    ) {
                                        state
                                    } else {
                                        transitionPhase(phase)
                                        state.copy(phase = phase)
                                    }
                                }
                            }

                            override fun onMessageReceived(isUser: Boolean, text: String, isPartial: Boolean) {
                                if (isUser) {
                                    if (isPartial) {
                                        _uiState.update { it.copy(liveUserTranscript = text) }
                                    } else {
                                        appendMessage(isUser = true, text = text)
                                        _uiState.update { it.copy(liveUserTranscript = "") }
                                    }
                                } else {
                                    upsertAssistantMessage(text = text, isFinal = !isPartial)
                                }
                            }

                            override fun onAudioLevelChanged(level: Float) {
                                _uiState.update { it.copy(audioLevel = level) }
                            }

                            override fun onError(type: AssistantErrorType, message: String) {
                                transitionPhase(AssistantPhase.ERROR)
                                _uiState.update {
                                    it.copy(
                                        phase = AssistantPhase.ERROR,
                                        isSessionActive = false,
                                        audioLevel = 0f,
                                        errorType = type,
                                        errorMessage = message,
                                        isQuotaExhausted = type == AssistantErrorType.QUOTA_EXHAUSTED
                                    )
                                }
                            }

                            override fun onDisconnected(wasUnexpected: Boolean, reason: String?) {
                                streamingAssistantMsgId = null
                                val canReconnect = wasUnexpected &&
                                    !userEndedManually &&
                                    reconnectAttempts < 2 &&
                                    _uiState.value.errorType != AssistantErrorType.MIC_PERMISSION_DENIED &&
                                    _uiState.value.errorType != AssistantErrorType.QUOTA_EXHAUSTED &&
                                    _uiState.value.errorType != AssistantErrorType.AUTH_FAILED &&
                                    !GeminiLiveService.isEphemeralTokenFormat(_uiState.value.configuredTokenEndpoint)

                                if (canReconnect) {
                                    reconnectAttempts++
                                    SaathiLiveDiagnostics.logEvent("RECOVERY_RETRY", "attempt=$reconnectAttempts")
                                    transitionPhase(AssistantPhase.RECONNECTING)
                                    _uiState.update {
                                        it.copy(
                                            isSessionActive = false,
                                            audioLevel = 0f,
                                            liveUserTranscript = "",
                                            phase = AssistantPhase.RECONNECTING,
                                            errorType = AssistantErrorType.NONE,
                                            errorMessage = "Connection dropped. Reconnecting to Saathi..."
                                        )
                                    }
                                    scope.launch {
                                        delay(1200L)
                                        if (!userEndedManually) {
                                            connectVoiceSession(textOnly = textOnly, isReconnect = true)
                                        }
                                    }
                                    return
                                }

                                val nextPhase = when {
                                    _uiState.value.errorType != AssistantErrorType.NONE -> AssistantPhase.ERROR
                                    userEndedManually -> AssistantPhase.IDLE
                                    else -> AssistantPhase.DISCONNECTED
                                }
                                transitionPhase(nextPhase)
                                _uiState.update { state ->
                                    state.copy(
                                        isSessionActive = false,
                                        audioLevel = 0f,
                                        liveUserTranscript = "",
                                        phase = nextPhase
                                    )
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    fun stopConversation() {
        userEndedManually = true
        connectJob?.cancel()
        streamingAssistantMsgId = null
        transitionPhase(AssistantPhase.IDLE)
        scope.launch {
            conversationManager.stopSession()
            _uiState.update {
                it.copy(
                    isSessionActive = false,
                    phase = AssistantPhase.IDLE,
                    audioLevel = 0f,
                    liveUserTranscript = "",
                    isMuted = false
                )
            }
        }
    }

    fun toggleMute() {
        if (!_uiState.value.isSessionActive || _uiState.value.isTextOnlyMode) return
        scope.launch {
            val muted = conversationManager.toggleMute()
            _uiState.update { it.copy(isMuted = muted) }
        }
    }

    fun sendTextFallbackMessage(rawInput: String) {
        val text = rawInput.trim()
        if (text.isEmpty()) return

        appendMessage(isUser = true, text = text)

        if (conversationManager.isConnected()) {
            transitionPhase(AssistantPhase.PROCESSING)
            _uiState.update { it.copy(phase = AssistantPhase.PROCESSING) }
            scope.launch {
                conversationManager.sendTextMessage(text)
            }
            return
        }

        val reply = toolHandler.handleOfflineOrFallbackMessage(text, _uiState.value.activeLanguage)
        appendMessage(isUser = false, text = reply)
    }

    fun confirmPendingCall() {
        val target = _uiState.value.pendingCallContact ?: return
        _uiState.update {
            it.copy(
                pendingCallContact = null,
                lastActionFeedback = "Calling ${target.name}..."
            )
        }
        onDialPhone(target)
    }

    fun dismissPendingCall() {
        _uiState.update { it.copy(pendingCallContact = null) }
    }

    fun dismissActionFeedback() {
        _uiState.update { it.copy(lastActionFeedback = null) }
    }

    fun dismissSosBanner() {
        _uiState.update { it.copy(offerSosShortcut = false) }
    }

    private fun transitionPhase(next: AssistantPhase) {
        val current = _uiState.value.phase
        if (current != next) {
            SaathiLiveDiagnostics.logEvent("STATE", "$current -> $next")
        }
    }

    private fun upsertAssistantMessage(text: String, isFinal: Boolean) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val timestamp = LocalTime.now().format(timeFormatter)
        val activeId = streamingAssistantMsgId

        _uiState.update { state ->
            val currentList = state.messages
            if (activeId != null) {
                val idx = currentList.indexOfLast { it.id == activeId }
                if (idx >= 0) {
                    val updated = currentList.toMutableList()
                    updated[idx] = updated[idx].copy(text = clean, timestampLabel = timestamp)
                    return@update state.copy(messages = updated)
                }
            }
            val newId = "msg-${System.nanoTime()}"
            streamingAssistantMsgId = if (isFinal) null else newId
            val msg = AssistantMessage(
                id = newId,
                isUser = false,
                text = clean,
                timestampLabel = timestamp
            )
            state.copy(messages = (currentList + msg).takeLast(40))
        }

        if (isFinal) {
            streamingAssistantMsgId = null
        }
    }

    private fun appendMessage(isUser: Boolean, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val timestamp = LocalTime.now().format(timeFormatter)
        val msg = AssistantMessage(
            id = "msg-${System.nanoTime()}",
            isUser = isUser,
            text = clean,
            timestampLabel = timestamp
        )
        _uiState.update { state ->
            val last = state.messages.lastOrNull()
            if (last != null && last.isUser == isUser && last.text == clean) {
                state
            } else {
                state.copy(messages = (state.messages + msg).takeLast(40))
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        userEndedManually = true
        connectJob?.cancel()
        scope.launch { conversationManager.stopSession() }
    }

    companion object {
        fun factory(
            context: Context,
            saathiViewModel: SaathiViewModel
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val appContext = context.applicationContext
                val service = GeminiLiveService(appContext)
                val manager = GeminiLiveConversationManager(appContext)
                return AssistantViewModel(
                    appContext = appContext,
                    saathiViewModel = saathiViewModel,
                    geminiLiveService = service,
                    conversationManager = manager
                ) as T
            }
        }
    }
}
