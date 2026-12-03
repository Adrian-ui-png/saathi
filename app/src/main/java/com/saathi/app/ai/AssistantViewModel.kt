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
    private var wasActiveBeforeBackground: Boolean = false
    private var pendingPttHoldOnConnect: Boolean = false
    private var reconnectAttempts: Int = 0
    private var sessionToken: Long = 0L
    private var connectJob: Job? = null
    private var reconnectJob: Job? = null
    private var lastTextSentAtMs: Long = 0L
    private var lastTextSentContent: String = ""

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
        val currentState = _uiState.value
        val currentPhase = currentState.phase
        if (currentPhase == AssistantPhase.CONNECTING ||
            currentPhase == AssistantPhase.RECONNECTING ||
            (currentState.isSessionActive && currentPhase != AssistantPhase.ERROR && currentPhase != AssistantPhase.DISCONNECTED)
        ) {
            SaathiLiveDiagnostics.logEvent("START_IGNORED", "phase=$currentPhase active=${currentState.isSessionActive}")
            return
        }
        userEndedManually = false
        wasActiveBeforeBackground = false
        reconnectAttempts = 0
        reconnectJob?.cancel()
        connectVoiceSession(textOnly = textOnly, isReconnect = false)
    }

    fun retryLastSession() {
        val wasTextOnly = _uiState.value.isTextOnlyMode
        userEndedManually = false
        reconnectAttempts = 0
        reconnectJob?.cancel()
        connectJob?.cancel()
        connectVoiceSession(textOnly = wasTextOnly, isReconnect = false)
    }

    fun onAppBackgrounded() {
        val state = _uiState.value
        val wasVoiceRunning = (state.isSessionActive ||
            state.phase == AssistantPhase.CONNECTING ||
            state.phase == AssistantPhase.RECONNECTING) && !state.isTextOnlyMode
        wasActiveBeforeBackground = wasVoiceRunning
        if (wasVoiceRunning || state.isSessionActive) {
            SaathiLiveDiagnostics.logEvent("LIFECYCLE_BACKGROUND", "wasVoiceRunning=$wasVoiceRunning")
            stopConversation(preserveBackgroundResumeFlag = wasVoiceRunning)
        }
    }

    fun onAppForegrounded() {
        if (wasActiveBeforeBackground) {
            wasActiveBeforeBackground = false
            SaathiLiveDiagnostics.logEvent("LIFECYCLE_FOREGROUND", "resumingVoice=true")
            startVoiceConversation(textOnly = false)
        }
    }

    fun onScreenExited() {
        wasActiveBeforeBackground = false
        stopConversation()
    }

    private fun connectVoiceSession(textOnly: Boolean, isReconnect: Boolean) {
        if (!textOnly) {
            refreshMicPermission()
            if (!_uiState.value.hasMicPermission) {
                transitionPhase(AssistantPhase.ERROR)
                _uiState.update {
                    it.copy(
                        phase = AssistantPhase.ERROR,
                        isSessionActive = false,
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
        val activeToken = ++sessionToken

        reconnectJob?.cancel()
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
                    familyAssignedMission = appState.familyAssignedMission,
                    memoryContext = saathiViewModel.buildPromptMemoryContext(),
                    routineContext = saathiViewModel.buildPromptRoutineContext(),
                    wellbeingContext = saathiViewModel.buildPromptWellbeingContext()
                )
            ) {
                is GeminiTokenFetchResult.Error -> {
                    if (activeToken != sessionToken) return@launch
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
                    if (activeToken != sessionToken) return@launch
                    val isPtt = _uiState.value.isPushToTalkMode
                    conversationManager.startSession(
                        config = tokenResult.config.copy(
                            isTextOnly = textOnly,
                            isPushToTalkMode = isPtt
                        ),
                        toolHandler = toolHandler,
                        listener = object : ConversationListener {
                            override fun onConnected() {
                                if (activeToken != sessionToken) return
                                reconnectAttempts = 0
                                streamingAssistantMsgId = null
                                val isPttNow = _uiState.value.isPushToTalkMode
                                val connectedPhase = if (textOnly || isPttNow) AssistantPhase.IDLE else AssistantPhase.LISTENING
                                transitionPhase(connectedPhase)
                                _uiState.update {
                                    it.copy(
                                        isSessionActive = true,
                                        phase = connectedPhase,
                                        errorType = AssistantErrorType.NONE,
                                        errorMessage = null
                                    )
                                }
                                if (!textOnly && isPttNow && pendingPttHoldOnConnect) {
                                    pendingPttHoldOnConnect = false
                                    scope.launch {
                                        conversationManager.beginPushToTalk()
                                    }
                                }
                            }

                            override fun onPhaseChanged(phase: AssistantPhase) {
                                if (activeToken != sessionToken) return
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
                                if (activeToken != sessionToken) return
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
                                if (activeToken != sessionToken) return
                                _uiState.update { it.copy(audioLevel = level) }
                            }

                            override fun onError(type: AssistantErrorType, message: String) {
                                if (activeToken != sessionToken) return
                                pendingPttHoldOnConnect = false
                                transitionPhase(AssistantPhase.ERROR)
                                _uiState.update {
                                    it.copy(
                                        phase = AssistantPhase.ERROR,
                                        isSessionActive = false,
                                        isPushToTalkPressed = false,
                                        audioLevel = 0f,
                                        errorType = type,
                                        errorMessage = message,
                                        isQuotaExhausted = type == AssistantErrorType.QUOTA_EXHAUSTED
                                    )
                                }
                            }

                            override fun onDisconnected(wasUnexpected: Boolean, reason: String?) {
                                if (activeToken != sessionToken) return
                                pendingPttHoldOnConnect = false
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
                                    reconnectJob?.cancel()
                                    reconnectJob = scope.launch {
                                        delay(1200L)
                                        if (!userEndedManually && activeToken == sessionToken) {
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
                                        isPushToTalkPressed = false,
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

    fun stopConversation(preserveBackgroundResumeFlag: Boolean = false) {
        if (!preserveBackgroundResumeFlag) {
            wasActiveBeforeBackground = false
        }
        pendingPttHoldOnConnect = false
        userEndedManually = true
        sessionToken++
        connectJob?.cancel()
        reconnectJob?.cancel()
        streamingAssistantMsgId = null
        transitionPhase(AssistantPhase.IDLE)
        scope.launch {
            conversationManager.stopSession()
            _uiState.update {
                it.copy(
                    isSessionActive = false,
                    isPushToTalkPressed = false,
                    phase = AssistantPhase.IDLE,
                    audioLevel = 0f,
                    liveUserTranscript = "",
                    isMuted = false
                )
            }
        }
    }

    fun setPushToTalkMode(enabled: Boolean) {
        if (_uiState.value.isPushToTalkMode == enabled) return
        pendingPttHoldOnConnect = false
        _uiState.update {
            it.copy(
                isPushToTalkMode = enabled,
                isPushToTalkPressed = false,
                isMuted = if (enabled) false else it.isMuted
            )
        }
        if (conversationManager.isConnected()) {
            scope.launch {
                conversationManager.setPushToTalkMode(enabled)
            }
        }
    }

    fun onPushToTalkPress() {
        if (!_uiState.value.isPushToTalkMode) return
        refreshMicPermission()
        if (!_uiState.value.hasMicPermission) {
            _uiState.update {
                it.copy(
                    phase = AssistantPhase.ERROR,
                    errorType = AssistantErrorType.MIC_PERMISSION_DENIED,
                    errorMessage = "Please allow microphone access so Saathi can hear you, or use the text box below."
                )
            }
            return
        }

        pendingPttHoldOnConnect = true
        _uiState.update { it.copy(isPushToTalkPressed = true, isMuted = false, errorMessage = null, errorType = AssistantErrorType.NONE) }

        if (conversationManager.isConnected()) {
            pendingPttHoldOnConnect = false
            scope.launch {
                conversationManager.beginPushToTalk()
            }
        } else {
            val phase = _uiState.value.phase
            if (phase != AssistantPhase.CONNECTING && phase != AssistantPhase.RECONNECTING) {
                startVoiceConversation(textOnly = false)
            }
        }
    }

    fun onPushToTalkRelease() {
        pendingPttHoldOnConnect = false
        if (!_uiState.value.isPushToTalkPressed) return
        _uiState.update { it.copy(isPushToTalkPressed = false) }
        if (conversationManager.isConnected()) {
            scope.launch {
                conversationManager.endPushToTalk()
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

        val nowMs = System.currentTimeMillis()
        val curPhase = _uiState.value.phase
        if (conversationManager.isConnected()) {
            if (curPhase == AssistantPhase.PROCESSING || curPhase == AssistantPhase.EXECUTING_TOOL) {
                return
            }
            if (text == lastTextSentContent && (nowMs - lastTextSentAtMs) < 1500L) {
                return
            }
            lastTextSentContent = text
            lastTextSentAtMs = nowMs
            appendMessage(isUser = true, text = text)
            transitionPhase(AssistantPhase.PROCESSING)
            _uiState.update { it.copy(phase = AssistantPhase.PROCESSING, errorMessage = null, errorType = AssistantErrorType.NONE) }
            scope.launch {
                conversationManager.sendTextMessage(text)
            }
            return
        }

        appendMessage(isUser = true, text = text)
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
        wasActiveBeforeBackground = false
        userEndedManually = true
        sessionToken++
        connectJob?.cancel()
        reconnectJob?.cancel()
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
