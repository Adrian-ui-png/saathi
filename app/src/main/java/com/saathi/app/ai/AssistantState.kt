package com.saathi.app.ai

import androidx.compose.runtime.Immutable
import com.saathi.app.model.AppLanguage
import com.saathi.app.model.CloseContact

enum class AssistantPhase {
    DISCONNECTED,
    CONNECTING,
    IDLE,
    LISTENING,
    PROCESSING,
    ASSISTANT_SPEAKING,
    COMPLETED,
    EXECUTING_TOOL,
    RECONNECTING,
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
data class GeminiVadConfig(
    val disabled: Boolean = false,
    val startOfSpeechSensitivity: String = "START_SENSITIVITY_LOW",
    val endOfSpeechSensitivity: String = "END_SENSITIVITY_LOW",
    val prefixPaddingMs: Int = 200,
    val silenceDurationMs: Int = DEFAULT_SILENCE_DURATION_MS,
    val turnResponseTimeoutMs: Long = 12_000L,
    val toolExecutionTimeoutMs: Long = 8_000L,
    val minSpeechRmsThreshold: Float = 0.022f,
    val noiseFloorMultiplier: Float = 2.4f,
    val minSpeechDurationMs: Long = 220L,
    val preRollDurationMs: Int = 320,
    val noAecEchoGateRms: Float = 0.055f,
    val bargeInMinDurationMs: Long = 180L
) {
    companion object {
        const val DEFAULT_SILENCE_DURATION_MS = 1400
        const val EXTENDED_SILENCE_DURATION_MS = 2000
    }
}

@Immutable
data class AssistantUiState(
    val phase: AssistantPhase = AssistantPhase.IDLE,
    val activeLanguage: AppLanguage = AppLanguage.ENGLISH,
    val isSessionActive: Boolean = false,
    val isMuted: Boolean = false,
    val isTextOnlyMode: Boolean = false,
    val isPushToTalkMode: Boolean = false,
    val isPushToTalkPressed: Boolean = false,
    val hasMicPermission: Boolean = false,
    val audioLevel: Float = 0f,
    val conversationId: String? = null,
    val messages: List<AssistantMessage> = emptyList(),
    val liveUserTranscript: String = "",
    val errorType: AssistantErrorType = AssistantErrorType.NONE,
    val errorMessage: String? = null,
    val isQuotaExhausted: Boolean = false,
    val configuredTokenEndpoint: String = "",
    val vadSilenceDurationMs: Int = GeminiVadConfig.DEFAULT_SILENCE_DURATION_MS,
    val offerSosShortcut: Boolean = false,
    val pendingCallContact: CloseContact? = null,
    val lastActionFeedback: String? = null
)
