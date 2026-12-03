package com.saathi.app.ai

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.firebase.auth.FirebaseAuth
import com.saathi.app.BuildConfig
import com.saathi.app.model.AppLanguage
import com.saathi.app.model.ElderlyInterestsPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private val Context.geminiPrefsDataStore by preferencesDataStore(name = "saathi_gemini_prefs")

data class GeminiLiveSessionConfig(
    val ephemeralToken: String,
    val model: String,
    val webSocketUrl: String,
    val constraintsLocked: Boolean,
    val systemPrompt: String,
    val vadConfig: GeminiVadConfig = GeminiVadConfig(),
    val isTextOnly: Boolean = false,
    val isPushToTalkMode: Boolean = false
)

sealed class GeminiTokenFetchResult {
    data class Success(val config: GeminiLiveSessionConfig) : GeminiTokenFetchResult()
    data class Error(
        val type: AssistantErrorType,
        val message: String
    ) : GeminiTokenFetchResult()
}

interface GeminiSessionConfigProvider {
    val savedConfigFlow: Flow<String>
    val vadSilenceDurationFlow: Flow<Int>
    suspend fun saveConfiguration(rawInput: String): Result<String>
    suspend fun saveVadSilenceDuration(durationMs: Int)
    suspend fun fetchSessionConfig(
        language: AppLanguage,
        userName: String,
        contactCount: Int,
        interestsPrefs: ElderlyInterestsPreferences = ElderlyInterestsPreferences(),
        recentMissions: List<String> = emptyList(),
        familyAssignedMission: String? = null,
        memoryContext: String = "",
        routineContext: String = "",
        wellbeingContext: String = ""
    ): GeminiTokenFetchResult
}

/**
 * Resolves Gemini Live session configuration, VAD timing, and credentials.
 *
 * Security model:
 * - Never embeds permanent Gemini API keys inside source code, BuildConfig, or APKs.
 * - Supports a backend token endpoint (`GEMINI_TOKEN_ENDPOINT`), a short-lived
 *   `auth_tokens/...` session token, or a device-only runtime key entered via Setup.
 */
class GeminiLiveService(
    private val context: Context,
    private val firebaseAuth: FirebaseAuth = FirebaseAuth.getInstance()
) : GeminiSessionConfigProvider {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    companion object {
        const val GEMINI_LIVE_MODEL = "models/gemini-2.5-flash-native-audio-preview-12-2025"
        private const val WS_CONSTRAINED_PREFIX =
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1alpha.GenerativeService.BidiGenerateContentConstrained?access_token="
        private const val WS_DIRECT_PREFIX =
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key="
        private val KEY_RUNTIME_CONFIG = stringPreferencesKey("runtime_gemini_config")
        private val KEY_VAD_SILENCE_MS = intPreferencesKey("vad_silence_duration_ms")

        fun buildConstrainedWebSocketUrl(ephemeralToken: String): String =
            "$WS_CONSTRAINED_PREFIX$ephemeralToken"

        fun buildDirectWebSocketUrl(apiKey: String): String =
            "$WS_DIRECT_PREFIX$apiKey"

        fun isEphemeralTokenFormat(value: String): Boolean =
            value.trim().startsWith("auth_tokens/")

        fun isRuntimeApiKeyFormat(value: String): Boolean {
            val trimmed = value.trim()
            return trimmed.startsWith("AIza") || trimmed.startsWith("AQ.")
        }

        fun isHttpEndpoint(value: String): Boolean {
            val trimmed = value.trim()
            return trimmed.startsWith("https://") || trimmed.startsWith("http://")
        }

        fun buildSystemPrompt(
            language: AppLanguage,
            userName: String,
            contactCount: Int,
            interestsPrefs: ElderlyInterestsPreferences = ElderlyInterestsPreferences(),
            recentMissions: List<String> = emptyList(),
            familyAssignedMission: String? = null,
            memoryContext: String = "",
            routineContext: String = "",
            wellbeingContext: String = ""
        ): String {
            val safeName = userName.ifBlank { "Appa/Amma" }
            val langHint = when (language) {
                AppLanguage.MALAYALAM -> "Respond warmly in simple Malayalam. If the user speaks English or Hindi, switch naturally."
                AppLanguage.HINDI -> "Respond warmly in simple Hindi. If the user speaks English or Malayalam, switch naturally."
                AppLanguage.ENGLISH -> "Respond warmly in simple, gentle English. If the user speaks Malayalam or Hindi, switch naturally."
            }
            return buildString {
                append("You are Saathi, a warm, respectful, emotionally supportive AI companion for $safeName. ")
                append(langHint)
                append(" Speak naturally in short, soothing, easy-to-follow sentences, like a caring family companion. ")
                append("Always use the declared application tools for medications, reminders, mood, sleep, exercise, water intake, daily notes, meditation, breathing exercises, Daily Sparks missions, persistent memories (saveCompanionMemory / recallCompanionMemories), routine insights (getRoutineInsights), preference saving, and close contacts ($contactCount available). ")
                append("CRITICAL WELLBEING RULES: Never guess medication intake, water, or mood numbers—always read verified tools first; never mark medication taken or create a formal mood record from an emotional remark without asking confirmation first; never modify dosage or medical instructions; avoid repeatedly suggesting breathing or meditation exercises already completed today. ")
                append("Ask for AM or PM if time is unclear, ask which medicine if multiple exist, and only confirm success after the tool returns success. ")
                append("MEMORY RULES: When $safeName shares meaningful personal preferences (music, hobbies, food), daily habits, or important life moments, remember them with saveCompanionMemory. Only recall natural memories—never fabricate memories or claim things you don't see in tools or verified context. ")
                append("DAILY SPARKS RULES: Never assume someone else is physically present, never invent nearby events or people, never force social interactions, never suggest unsafe exercise, purchases, money transfers, or sharing sensitive info, and always offer to skip or suggest another mission. ")
                if (wellbeingContext.isNotBlank()) {
                    append("Verified today wellbeing snapshot: $wellbeingContext ")
                }
                if (routineContext.isNotBlank()) {
                    append("Learned multi-day routine context: $routineContext ")
                }
                if (memoryContext.isNotBlank()) {
                    append("Relevant personal memories: $memoryContext ")
                }
                if (interestsPrefs.hasAnyContent) {
                    if (interestsPrefs.interests.isNotEmpty()) {
                        append("Known interests: ${interestsPrefs.interests.joinToString(", ")}. ")
                    }
                    if (interestsPrefs.socialPreferences.isNotEmpty()) {
                        append("Social comfort: ${interestsPrefs.socialPreferences.joinToString(", ")}. ")
                    }
                    if (interestsPrefs.preferredActivityTime.isNotBlank()) {
                        append("Preferred time: ${interestsPrefs.preferredActivityTime}. ")
                    }
                    if (interestsPrefs.activityPreference.isNotBlank()) {
                        append("Environment: ${interestsPrefs.activityPreference}. ")
                    }
                    if (interestsPrefs.activityIntensity.isNotBlank()) {
                        append("Intensity: ${interestsPrefs.activityIntensity}. ")
                    }
                    if (interestsPrefs.favoriteActivities.isNotEmpty()) {
                        append("Particular favorites: ${interestsPrefs.favoriteActivities.joinToString(", ")}. ")
                    }
                    val avoided = (interestsPrefs.dislikedActivities + interestsPrefs.activitiesToAvoid).distinct()
                    if (avoided.isNotEmpty()) {
                        append("NEVER suggest these disliked or avoided activities: ${avoided.joinToString(", ")}. ")
                    }
                    if (interestsPrefs.familyNotes.isNotBlank()) {
                        append("Family personalisation context: ${interestsPrefs.familyNotes}. ")
                    }
                    if (!familyAssignedMission.isNullOrBlank()) {
                        append("Family-assigned mission today: $familyAssignedMission. ")
                    }
                    if (recentMissions.isNotEmpty()) {
                        append("Recent mission IDs already used (do not repeat): ${recentMissions.joinToString(", ")}. ")
                    }
                } else {
                    append("No personal interests have been configured yet—NEVER pretend to know hobbies. Suggest gentle, universally enjoyable low-risk activities via getDailySparkMission, and if they naturally mention something they enjoy, ask permission before calling saveElderlyPreference.")
                }
            }
        }

        fun classifyGeminiError(rawMessage: String?): Pair<AssistantErrorType, String> {
            val lower = rawMessage.orEmpty().lowercase()
            return when {
                lower.contains("429") ||
                    lower.contains("quota") ||
                    lower.contains("resource_exhausted") ||
                    lower.contains("rate limit") ->
                    AssistantErrorType.QUOTA_EXHAUSTED to "Saathi voice capacity is busy right now. You can use text mode below or try again in a moment."

                lower.contains("permission") ||
                    lower.contains("microphone") ||
                    lower.contains("record_audio") ->
                    AssistantErrorType.MIC_PERMISSION_DENIED to "Microphone access is needed for voice chat."

                lower.contains("401") ||
                    lower.contains("403") ||
                    lower.contains("unauthenticated") ||
                    (lower.contains("token") && lower.contains("expired")) ->
                    AssistantErrorType.AUTH_FAILED to "Voice API authorization failed ($rawMessage). Verify your Gemini Live API key or session token in Settings."

                lower.contains("network") ||
                    lower.contains("unknownhost") ||
                    lower.contains("connect") ||
                    lower.contains("timeout") ||
                    lower.contains("socket") ->
                    AssistantErrorType.NETWORK_UNAVAILABLE to "No stable internet connection. You can still use text chat below."

                else ->
                    AssistantErrorType.NETWORK_UNAVAILABLE to (rawMessage?.takeIf { it.isNotBlank() }
                        ?: "Could not connect to Gemini Live right now.")
            }
        }

        fun buildSetupPayloadMap(
            config: GeminiLiveSessionConfig,
            declarations: List<Map<String, Any>>
        ): Map<String, Any> {
            val setupBody = linkedMapOf<String, Any>(
                "model" to config.model
            )
            if (!config.constraintsLocked) {
                setupBody["generationConfig"] = mapOf(
                    "responseModalities" to listOf("AUDIO"),
                    "speechConfig" to mapOf(
                        "voiceConfig" to mapOf(
                            "prebuiltVoiceConfig" to mapOf("voiceName" to "Aoede")
                        )
                    )
                )
                setupBody["systemInstruction"] = mapOf(
                    "parts" to listOf(mapOf("text" to config.systemPrompt))
                )
                setupBody["realtimeInputConfig"] = mapOf(
                    "automaticActivityDetection" to mapOf(
                        "disabled" to config.vadConfig.disabled,
                        "startOfSpeechSensitivity" to config.vadConfig.startOfSpeechSensitivity,
                        "endOfSpeechSensitivity" to config.vadConfig.endOfSpeechSensitivity,
                        "prefixPaddingMs" to config.vadConfig.prefixPaddingMs,
                        "silenceDurationMs" to config.vadConfig.silenceDurationMs
                    )
                )
                if (declarations.isNotEmpty()) {
                    setupBody["tools"] = listOf(
                        mapOf("functionDeclarations" to declarations)
                    )
                }
                setupBody["inputAudioTranscription"] = emptyMap<String, Any>()
                setupBody["outputAudioTranscription"] = emptyMap<String, Any>()
            }
            return mapOf("setup" to setupBody)
        }
    }

    override val savedConfigFlow: Flow<String> = context.geminiPrefsDataStore.data.map { prefs ->
        val stored = prefs[KEY_RUNTIME_CONFIG]?.trim().orEmpty()
        if (stored.isNotBlank()) stored else BuildConfig.GEMINI_TOKEN_ENDPOINT.trim()
    }

    override val vadSilenceDurationFlow: Flow<Int> = context.geminiPrefsDataStore.data.map { prefs ->
        val stored = prefs[KEY_VAD_SILENCE_MS] ?: GeminiVadConfig.DEFAULT_SILENCE_DURATION_MS
        stored.coerceIn(800, 3000)
    }

    override suspend fun saveVadSilenceDuration(durationMs: Int) {
        val clamped = durationMs.coerceIn(800, 3000)
        context.geminiPrefsDataStore.edit { prefs ->
            prefs[KEY_VAD_SILENCE_MS] = clamped
        }
    }

    suspend fun getVadConfig(): GeminiVadConfig {
        val prefs = context.geminiPrefsDataStore.data.first()
        val silenceMs = (prefs[KEY_VAD_SILENCE_MS] ?: GeminiVadConfig.DEFAULT_SILENCE_DURATION_MS).coerceIn(800, 3000)
        return GeminiVadConfig(silenceDurationMs = silenceMs)
    }

    suspend fun getConfiguredEndpointOrToken(): String {
        val prefs = context.geminiPrefsDataStore.data.first()
        val stored = prefs[KEY_RUNTIME_CONFIG]?.trim().orEmpty()
        if (stored.isNotBlank()) return stored
        return BuildConfig.GEMINI_TOKEN_ENDPOINT.trim()
    }

    override suspend fun saveConfiguration(rawInput: String): Result<String> {
        val trimmed = rawInput.trim()
        if (trimmed.isNotBlank() &&
            !isHttpEndpoint(trimmed) &&
            !isEphemeralTokenFormat(trimmed) &&
            !isRuntimeApiKeyFormat(trimmed)
        ) {
            return Result.failure(
                IllegalArgumentException(
                    "Enter a Gemini API key (AIza... or AQ....), a temporary auth_tokens/... token, or an https:// backend URL."
                )
            )
        }
        context.geminiPrefsDataStore.edit { prefs ->
            if (trimmed.isBlank()) {
                prefs.remove(KEY_RUNTIME_CONFIG)
            } else {
                prefs[KEY_RUNTIME_CONFIG] = trimmed
            }
        }
        return Result.success(trimmed)
    }

    suspend fun hasConfiguration(): Boolean =
        getConfiguredEndpointOrToken().isNotBlank()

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
    ): GeminiTokenFetchResult = withContext(Dispatchers.IO) {
        val configured = getConfiguredEndpointOrToken()
        if (configured.isBlank()) {
            return@withContext GeminiTokenFetchResult.Error(
                type = AssistantErrorType.AGENT_NOT_CONFIGURED,
                message = "Gemini Live is not configured yet. Tap the Settings gear icon above to enter a Gemini API key or token URL."
            )
        }

        val prompt = buildSystemPrompt(
            language = language,
            userName = userName,
            contactCount = contactCount,
            interestsPrefs = interestsPrefs,
            recentMissions = recentMissions,
            familyAssignedMission = familyAssignedMission,
            memoryContext = memoryContext,
            routineContext = routineContext,
            wellbeingContext = wellbeingContext
        )
        val vadConfig = getVadConfig()

        if (isRuntimeApiKeyFormat(configured)) {
            // Safeguard: block any key injected via BuildConfig, permitting only runtime device setup for prototype testing.
            val prefs = context.geminiPrefsDataStore.data.first()
            val runtimeStored = prefs[KEY_RUNTIME_CONFIG]?.trim().orEmpty()
            if (runtimeStored != configured) {
                return@withContext GeminiTokenFetchResult.Error(
                    type = AssistantErrorType.AGENT_NOT_CONFIGURED,
                    message = "API keys must not be embedded in BuildConfig. Enter the key inside Companion Setup for runtime prototype use."
                )
            }
            return@withContext GeminiTokenFetchResult.Success(
                GeminiLiveSessionConfig(
                    ephemeralToken = configured,
                    model = GEMINI_LIVE_MODEL,
                    webSocketUrl = buildDirectWebSocketUrl(configured),
                    constraintsLocked = false,
                    systemPrompt = prompt,
                    vadConfig = vadConfig
                )
            )
        }

        if (isEphemeralTokenFormat(configured)) {
            return@withContext GeminiTokenFetchResult.Success(
                GeminiLiveSessionConfig(
                    ephemeralToken = configured,
                    model = GEMINI_LIVE_MODEL,
                    webSocketUrl = buildConstrainedWebSocketUrl(configured),
                    constraintsLocked = false,
                    systemPrompt = prompt,
                    vadConfig = vadConfig
                )
            )
        }

        if (!isHttpEndpoint(configured)) {
            return@withContext GeminiTokenFetchResult.Error(
                type = AssistantErrorType.AGENT_NOT_CONFIGURED,
                message = "Invalid Gemini backend URL. Expected https://... token endpoint."
            )
        }

        val user = firebaseAuth.currentUser
            ?: return@withContext GeminiTokenFetchResult.Error(
                type = AssistantErrorType.AUTH_FAILED,
                message = "Please sign in before starting a voice session."
            )

        val idToken = runCatching { user.getIdToken(false).await().token }.getOrNull()
        if (idToken.isNullOrBlank()) {
            return@withContext GeminiTokenFetchResult.Error(
                type = AssistantErrorType.AUTH_FAILED,
                message = "Could not verify your account session."
            )
        }

        val requestJson = JSONObject().apply {
            put("language", language.code)
            put("userName", userName)
        }

        val request = Request.Builder()
            .url(configured)
            .addHeader("Authorization", "Bearer $idToken")
            .post(requestJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val serverErr = runCatching { JSONObject(rawBody).optString("error") }.getOrNull()
                    val (errType, friendly) = classifyGeminiError("HTTP ${response.code}: ${serverErr.orEmpty()}")
                    return@use GeminiTokenFetchResult.Error(errType, serverErr?.takeIf { it.isNotBlank() } ?: friendly)
                }

                val parsed = JSONObject(rawBody)
                val token = parsed.optString("ephemeralToken").trim()
                if (token.isBlank()) {
                    return@use GeminiTokenFetchResult.Error(
                        type = AssistantErrorType.INVALID_CREDENTIALS,
                        message = "Backend response did not include an ephemeralToken."
                    )
                }
                val model = parsed.optString("model").trim().ifBlank { GEMINI_LIVE_MODEL }
                val constraintsLocked = parsed.optBoolean("constraintsLocked", true)
                GeminiTokenFetchResult.Success(
                    GeminiLiveSessionConfig(
                        ephemeralToken = token,
                        model = model,
                        webSocketUrl = buildConstrainedWebSocketUrl(token),
                        constraintsLocked = constraintsLocked,
                        systemPrompt = prompt,
                        vadConfig = vadConfig
                    )
                )
            }
        }.getOrElse { err ->
            val (type, friendly) = classifyGeminiError(err.message)
            GeminiTokenFetchResult.Error(type, friendly)
        }
    }
}
