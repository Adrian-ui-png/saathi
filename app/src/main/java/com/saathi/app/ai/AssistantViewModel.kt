package com.saathi.app.ai

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.saathi.app.model.AppLanguage
import com.saathi.app.model.CloseContact
import com.saathi.app.state.SaathiViewModel
import kotlinx.coroutines.CoroutineScope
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
    private val elevenLabsService: ElevenLabsService,
    private val conversationManager: SaathiConversationClient,
    customScope: CoroutineScope? = null
) : ViewModel() {

    private val scope: CoroutineScope = customScope ?: viewModelScope
    private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a")

    private val _uiState = MutableStateFlow(
        AssistantUiState(
            activeLanguage = saathiViewModel.uiState.value.remoteConfig.preferredLanguage,
            configuredAgentId = elevenLabsService.resolveEffectiveAgentId("")
        )
    )
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

    private var onDialPhone: (CloseContact) -> Unit = {}
    private var onNavigateToContacts: () -> Unit = {}
    private var onNavigateToWellbeing: () -> Unit = {}
    private var onNavigateToDigitalGuard: () -> Unit = {}
    private var onNavigateToSos: () -> Unit = {}
    private var overridesDisabledForAgent: Boolean = false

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
            elevenLabsService.savedAgentIdFlow.collect { savedId ->
                _uiState.update {
                    it.copy(configuredAgentId = elevenLabsService.resolveEffectiveAgentId(savedId))
                }
            }
        }

        scope.launch {
            saathiViewModel.uiState.collect { appState ->
                val newLang = appState.remoteConfig.preferredLanguage
                val prevLang = _uiState.value.activeLanguage
                _uiState.update { it.copy(activeLanguage = newLang) }
                if (prevLang != newLang && _uiState.value.isSessionActive) {
                    conversationManager.sendContextualUpdate(
                        "User language setting changed to ${newLang.nativeLabel} (${newLang.code}). Continue responding only in ${newLang.nativeLabel}."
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
        val granted = appContext?.let { ctx ->
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        } ?: false
        _uiState.update { it.copy(hasMicPermission = granted) }
    }

    fun onMicPermissionResult(granted: Boolean) {
        _uiState.update { state ->
            state.copy(
                hasMicPermission = granted,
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

    fun saveAgentId(agentId: String) {
        val clean = agentId.trim()
        overridesDisabledForAgent = false
        scope.launch {
            elevenLabsService.saveRuntimeAgentId(clean)
            _uiState.update {
                it.copy(
                    configuredAgentId = elevenLabsService.resolveEffectiveAgentId(clean),
                    errorType = AssistantErrorType.NONE,
                    errorMessage = null
                )
            }
        }
    }

    private fun isOverridePolicyError(message: String?): Boolean {
        val lower = message.orEmpty().lowercase()
        return "1008" in lower || "override" in lower || "not allowed by config" in lower
    }

    fun startVoiceConversation(
        textOnly: Boolean = false,
        attemptWithoutOverrides: Boolean = overridesDisabledForAgent
    ) {
        if (!textOnly) {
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
        }

        val appState = saathiViewModel.uiState.value
        val language = appState.remoteConfig.preferredLanguage
        val honorific = appState.remoteConfig.honorificName
            .ifBlank { appState.elderlyProfile.honorificName }
            .ifBlank { "Friend" }

        scope.launch {
            _uiState.update {
                it.copy(
                    phase = AssistantPhase.CONNECTING,
                    isTextOnlyMode = textOnly,
                    errorType = AssistantErrorType.NONE,
                    errorMessage = null,
                    isQuotaExhausted = false,
                    liveUserTranscript = ""
                )
            }

            when (
                val credResult = elevenLabsService.prepareSessionCredentials(
                    runtimeAgentId = _uiState.value.configuredAgentId,
                    language = language,
                    honorificName = honorific,
                    allowOverrides = !attemptWithoutOverrides
                )
            ) {
                is ElevenLabsCredentialResult.Failure -> {
                    _uiState.update {
                        it.copy(
                            phase = AssistantPhase.ERROR,
                            isSessionActive = false,
                            errorType = credResult.errorType,
                            errorMessage = credResult.message,
                            isQuotaExhausted = credResult.errorType == AssistantErrorType.QUOTA_EXHAUSTED
                        )
                    }
                }
                is ElevenLabsCredentialResult.Success -> {
                    conversationManager.startSession(
                        credentials = credResult.credentials,
                        userId = appState.currentUser?.uid ?: appState.remoteConfig.elderlyId,
                        textOnly = textOnly,
                        clientTools = toolHandler.buildClientTools(),
                        listener = object : ConversationListener {
                            override fun onConnected(conversationId: String) {
                                _uiState.update {
                                    it.copy(
                                        isSessionActive = true,
                                        conversationId = conversationId,
                                        phase = if (textOnly) AssistantPhase.IDLE else AssistantPhase.LISTENING,
                                        errorType = AssistantErrorType.NONE,
                                        errorMessage = null
                                    )
                                }
                                if (attemptWithoutOverrides) {
                                    conversationManager.sendContextualUpdate(
                                        "User name: $honorific. Preferred language: ${language.nativeLabel} (${language.code})."
                                    )
                                }
                            }

                            override fun onPhaseChanged(phase: AssistantPhase) {
                                _uiState.update { state ->
                                    if (!state.isSessionActive && phase == AssistantPhase.IDLE && state.errorType != AssistantErrorType.NONE) {
                                        state
                                    } else {
                                        state.copy(phase = phase)
                                    }
                                }
                            }

                            override fun onTentativeUserTranscript(text: String) {
                                _uiState.update { it.copy(liveUserTranscript = text) }
                            }

                            override fun onUserTranscript(text: String) {
                                appendMessage(isUser = true, text = text)
                                _uiState.update { it.copy(liveUserTranscript = "") }
                            }

                            override fun onAgentResponse(text: String) {
                                appendMessage(isUser = false, text = text)
                            }

                            override fun onInterruption() {
                                _uiState.update {
                                    it.copy(
                                        phase = AssistantPhase.LISTENING,
                                        liveUserTranscript = ""
                                    )
                                }
                            }

                            override fun onMutedChanged(muted: Boolean) {
                                _uiState.update { it.copy(isMuted = muted) }
                            }

                            override fun onAudioLevelChanged(level: Float) {
                                _uiState.update { it.copy(audioLevel = level) }
                            }

                            override fun onError(errorType: AssistantErrorType, message: String) {
                                if (!attemptWithoutOverrides && isOverridePolicyError(message)) {
                                    overridesDisabledForAgent = true
                                    startVoiceConversation(
                                        textOnly = textOnly,
                                        attemptWithoutOverrides = true
                                    )
                                    return
                                }
                                _uiState.update {
                                    it.copy(
                                        phase = AssistantPhase.ERROR,
                                        isSessionActive = false,
                                        audioLevel = 0f,
                                        errorType = errorType,
                                        errorMessage = message,
                                        isQuotaExhausted = errorType == AssistantErrorType.QUOTA_EXHAUSTED
                                    )
                                }
                            }

                            override fun onDisconnected(reason: String?) {
                                if (!attemptWithoutOverrides && isOverridePolicyError(reason)) {
                                    overridesDisabledForAgent = true
                                    startVoiceConversation(
                                        textOnly = textOnly,
                                        attemptWithoutOverrides = true
                                    )
                                    return
                                }
                                _uiState.update { state ->
                                    state.copy(
                                        isSessionActive = false,
                                        audioLevel = 0f,
                                        liveUserTranscript = "",
                                        phase = if (state.errorType == AssistantErrorType.NONE) AssistantPhase.IDLE else AssistantPhase.ERROR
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
        scope.launch {
            conversationManager.endSession()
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
            conversationManager.toggleMute()
        }
    }

    fun sendTextFallbackMessage(rawInput: String) {
        val text = rawInput.trim()
        if (text.isEmpty()) return

        appendMessage(isUser = true, text = text)

        if (conversationManager.isConnected.value) {
            _uiState.update { it.copy(phase = AssistantPhase.PROCESSING) }
            conversationManager.sendUserMessage(text)
            return
        }

        // Offline / quota-exhausted / unconfigured fallback using real Saathi tools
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
        scope.launch { conversationManager.endSession() }
    }

    companion object {
        fun factory(
            context: Context,
            saathiViewModel: SaathiViewModel
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val appContext = context.applicationContext
                val service = ElevenLabsService(appContext)
                val manager = ElevenLabsConversationManager(appContext, service)
                return AssistantViewModel(
                    appContext = appContext,
                    saathiViewModel = saathiViewModel,
                    elevenLabsService = service,
                    conversationManager = manager
                ) as T
            }
        }
    }
}
