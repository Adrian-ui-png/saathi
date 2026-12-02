package com.saathi.app.ai

import androidx.compose.runtime.Immutable
import com.saathi.app.model.AppLanguage
import com.saathi.app.model.CloseContact

enum class AssistantPhase {
    IDLE,
    CONNECTING,
    LISTENING,
    PROCESSING,
    SPEAKING,
    ERROR
}

enum class AssistantErrorType {
    NONE,
    MIC_PERMISSION_DENIED,
    NETWORK_UNAVAILABLE,
    QUOTA_EXHAUSTED,
    AUTH_FAILED,
    INVALID_CREDENTIALS,
    AGENT_NOT_CONFIGURED,
    TOOL_FAILED,
    UNSUPPORTED_LANGUAGE
}

@Immutable
data class AssistantMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampLabel: String
)

@Immutable
data class AssistantUiState(
    val phase: AssistantPhase = AssistantPhase.IDLE,
    val activeLanguage: AppLanguage = AppLanguage.ENGLISH,
    val isSessionActive: Boolean = false,
    val isMuted: Boolean = false,
    val isTextOnlyMode: Boolean = false,
    val hasMicPermission: Boolean = false,
    val audioLevel: Float = 0f,
    val conversationId: String? = null,
    val messages: List<AssistantMessage> = emptyList(),
    val liveUserTranscript: String = "",
    val errorType: AssistantErrorType = AssistantErrorType.NONE,
    val errorMessage: String? = null,
    val isQuotaExhausted: Boolean = false,
    val configuredAgentId: String = "",
    val offerSosShortcut: Boolean = false,
    val pendingCallContact: CloseContact? = null,
    val lastActionFeedback: String? = null
)
