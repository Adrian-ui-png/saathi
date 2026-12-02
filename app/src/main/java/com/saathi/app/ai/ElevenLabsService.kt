package com.saathi.app.ai

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.firebase.auth.FirebaseAuth
import com.saathi.app.BuildConfig
import com.saathi.app.data.remote.awaitResult
import com.saathi.app.model.AppLanguage
import io.elevenlabs.AgentOverrides
import io.elevenlabs.Language
import io.elevenlabs.Overrides
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

private val Context.elevenLabsPrefs: DataStore<Preferences> by preferencesDataStore(
    name = "saathi_elevenlabs_prefs"
)

data class ElevenLabsSessionCredentials(
    val agentId: String?,
    val conversationToken: String?,
    val signedUrl: String?,
    val language: AppLanguage,
    val overrides: Overrides?,
    val dynamicVariables: Map<String, Any>
)

sealed interface ElevenLabsCredentialResult {
    data class Success(val credentials: ElevenLabsSessionCredentials) : ElevenLabsCredentialResult
    data class Failure(val errorType: AssistantErrorType, val message: String) : ElevenLabsCredentialResult
}

/**
 * Resolves ElevenLabs ElevenAgents configuration, localized language overrides,
 * and optional backend-minted short-lived conversation tokens without hardcoding
 * private API keys in Android source code.
 */
class ElevenLabsService(private val context: Context) {

    private object Keys {
        val RUNTIME_AGENT_ID = stringPreferencesKey("runtime_elevenlabs_agent_id")
    }

    val savedAgentIdFlow: Flow<String> = context.elevenLabsPrefs.data.map { prefs ->
        prefs[Keys.RUNTIME_AGENT_ID]?.trim().orEmpty()
    }

    suspend fun saveRuntimeAgentId(agentId: String) {
        val clean = agentId.trim()
        context.elevenLabsPrefs.edit { prefs ->
            if (clean.isNotEmpty()) {
                prefs[Keys.RUNTIME_AGENT_ID] = clean
            } else {
                prefs.remove(Keys.RUNTIME_AGENT_ID)
            }
        }
    }

    fun resolveEffectiveAgentId(runtimeOverride: String): String {
        val trimmedOverride = runtimeOverride.trim()
        if (trimmedOverride.isNotEmpty()) return trimmedOverride
        return BuildConfig.ELEVENLABS_AGENT_ID.trim()
    }

    fun toElevenLabsLanguage(language: AppLanguage): Language = when (language) {
        AppLanguage.ENGLISH -> Language.EN
        AppLanguage.MALAYALAM -> Language.ML
        AppLanguage.HINDI -> Language.HI
    }

    fun buildSystemPrompt(language: AppLanguage, honorificName: String): String {
        val langInstruction = when (language) {
            AppLanguage.ENGLISH -> "Always speak and respond in simple, clear English."
            AppLanguage.MALAYALAM -> "Always speak and respond in natural, polite Malayalam (മലയാളം). Keep sentences easy for an elderly person in Kerala to follow."
            AppLanguage.HINDI -> "Always speak and respond in warm, respectful Hindi (हिन्दी). Use simple everyday words."
        }
        return """
            You are Saathi, a friendly digital companion designed to assist older adults.
            The user prefers to be addressed warmly (such as $honorificName).
            $langInstruction
            Speak naturally, patiently, slowly, and respectfully.
            Keep responses short, clear, and reassuring.
            Never invent information about medication, health records, reminders, or family members. Always call the appropriate tool first before answering factual questions about medications, reminders, wellbeing logs, or contacts.
            Never assume a medicine was taken if no taken record exists for today.
            When an action requires confirmation (marking medication taken, creating/canceling/modifying a reminder, or calling a family contact), ask the user clearly before executing it with confirmed=true.
            You are not a medical professional. Never diagnose illnesses, recommend changing medication dosages, or replace professional healthcare.
            You are never a replacement for SOS emergency help. If the user says they are in danger or need emergency help, immediately call the open_sos_emergency tool and guide them calmly.
        """.trimIndent()
    }

    fun buildFirstMessage(language: AppLanguage, honorificName: String): String = when (language) {
        AppLanguage.ENGLISH -> "Hello $honorificName! How can I help you today?"
        AppLanguage.MALAYALAM -> "നമസ്കാരം $honorificName! ഇന്ന് ഞാൻ നിങ്ങളെ എങ്ങനെ സഹായിക്കാം?"
        AppLanguage.HINDI -> "नमस्ते $honorificName! आज मैं आपकी क्या मदद कर सकता हूँ?"
    }

    suspend fun prepareSessionCredentials(
        runtimeAgentId: String,
        language: AppLanguage,
        honorificName: String,
        allowOverrides: Boolean = true
    ): ElevenLabsCredentialResult {
        val cleanName = honorificName.trim().ifBlank { "Friend" }
        // Never send first_message or prompt overrides: preserve the published dashboard agent prompt & greeting.
        val overrides = if (allowOverrides) {
            Overrides(
                agent = AgentOverrides(
                    prompt = null,
                    firstMessage = null,
                    language = toElevenLabsLanguage(language)
                )
            )
        } else {
            null
        }
        val dynamicVariables = mapOf<String, Any>(
            "user_name" to cleanName,
            "preferred_language" to language.nativeLabel,
            "language_code" to language.code,
            "current_date" to LocalDate.now().toString()
        )

        val tokenEndpoint = BuildConfig.ELEVENLABS_TOKEN_ENDPOINT.trim()
        val agentId = resolveEffectiveAgentId(runtimeAgentId)

        if (tokenEndpoint.isNotEmpty()) {
            val tokenResult = fetchTokenFromAuthenticatedBackend(
                endpointUrl = tokenEndpoint,
                agentId = agentId
            )
            return when (tokenResult) {
                is TokenFetchOutcome.Success -> ElevenLabsCredentialResult.Success(
                    ElevenLabsSessionCredentials(
                        agentId = null,
                        conversationToken = tokenResult.conversationToken,
                        signedUrl = tokenResult.signedUrl,
                        language = language,
                        overrides = overrides,
                        dynamicVariables = dynamicVariables
                    )
                )
                is TokenFetchOutcome.Error -> {
                    // If public agentId exists and endpoint only failed auth vs network, report clearly
                    ElevenLabsCredentialResult.Failure(tokenResult.errorType, tokenResult.message)
                }
            }
        }

        if (agentId.isEmpty()) {
            return ElevenLabsCredentialResult.Failure(
                errorType = AssistantErrorType.AGENT_NOT_CONFIGURED,
                message = "ElevenLabs Agent ID is not set yet. Tap Settings to enter your Agent ID, or use text mode below."
            )
        }

        return ElevenLabsCredentialResult.Success(
            ElevenLabsSessionCredentials(
                agentId = agentId,
                conversationToken = null,
                signedUrl = null,
                language = language,
                overrides = overrides,
                dynamicVariables = dynamicVariables
            )
        )
    }

    private sealed interface TokenFetchOutcome {
        data class Success(val conversationToken: String?, val signedUrl: String?) : TokenFetchOutcome
        data class Error(val errorType: AssistantErrorType, val message: String) : TokenFetchOutcome
    }

    private suspend fun fetchTokenFromAuthenticatedBackend(
        endpointUrl: String,
        agentId: String
    ): TokenFetchOutcome = withContext(Dispatchers.IO) {
        val user = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
            ?: return@withContext TokenFetchOutcome.Error(
                AssistantErrorType.AUTH_FAILED,
                "Please sign in before starting a private Saathi voice session."
            )
        val idToken = runCatching { user.getIdToken(false).awaitResult().token }.getOrNull()
            ?: return@withContext TokenFetchOutcome.Error(
                AssistantErrorType.AUTH_FAILED,
                "Could not verify Firebase session token."
            )

        var conn: HttpURLConnection? = null
        try {
            val targetUrl = if (agentId.isNotEmpty() && !endpointUrl.contains("agentId=")) {
                val sep = if ('?' in endpointUrl) '&' else '?'
                "$endpointUrl${sep}agentId=$agentId"
            } else {
                endpointUrl
            }
            conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 10_000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $idToken")
                setRequestProperty("Content-Type", "application/json")
            }
            val body = JSONObject().apply {
                if (agentId.isNotEmpty()) put("agentId", agentId)
            }.toString()
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val responseText = stream?.bufferedReader()?.use { it.readText() }.orEmpty()

            if (code in 200..299) {
                val json = JSONObject(responseText)
                val convToken = json.optString("conversationToken").takeIf { it.isNotBlank() }
                    ?: json.optString("token").takeIf { it.isNotBlank() }
                val signedUrl = json.optString("signedUrl").takeIf { it.isNotBlank() }
                    ?: json.optString("signed_url").takeIf { it.isNotBlank() }
                if (convToken == null && signedUrl == null) {
                    return@withContext TokenFetchOutcome.Error(
                        AssistantErrorType.INVALID_CREDENTIALS,
                        "Backend did not return valid ElevenLabs conversation credentials."
                    )
                }
                return@withContext TokenFetchOutcome.Success(convToken, signedUrl)
            }

            return@withContext when (code) {
                401, 403 -> TokenFetchOutcome.Error(
                    AssistantErrorType.AUTH_FAILED,
                    "Authentication failed when requesting voice credentials."
                )
                429 -> TokenFetchOutcome.Error(
                    AssistantErrorType.QUOTA_EXHAUSTED,
                    "ElevenLabs free-tier quota reached. You can continue using text mode below."
                )
                else -> TokenFetchOutcome.Error(
                    AssistantErrorType.INVALID_CREDENTIALS,
                    "Voice service error ($code). Please try again or use text mode."
                )
            }
        } catch (io: IOException) {
            TokenFetchOutcome.Error(
                AssistantErrorType.NETWORK_UNAVAILABLE,
                "Internet connection problem. Please check Wi-Fi or mobile data."
            )
        } finally {
            conn?.disconnect()
        }
    }

    fun classifySdkError(errorCode: Int?, rawMessage: String?): Pair<AssistantErrorType, String> {
        val msg = rawMessage.orEmpty().lowercase()
        return when {
            errorCode == 429 || "quota" in msg || "limit" in msg || "credit" in msg || "exhausted" in msg ->
                AssistantErrorType.QUOTA_EXHAUSTED to
                    "Voice minutes quota is currently exhausted. You can still use text mode below."
            errorCode == 401 || errorCode == 403 || "unauthorized" in msg || "forbidden" in msg ->
                AssistantErrorType.INVALID_CREDENTIALS to
                    "Invalid or expired ElevenLabs conversation credentials."
            "language" in msg || "unsupported" in msg ->
                AssistantErrorType.UNSUPPORTED_LANGUAGE to
                    "This language setting could not be loaded by the voice agent."
            "network" in msg || "timeout" in msg || "host" in msg || "socket" in msg || "connect" in msg ->
                AssistantErrorType.NETWORK_UNAVAILABLE to
                    "Connection problem. Please check your internet and try again."
            else ->
                AssistantErrorType.NETWORK_UNAVAILABLE to
                    (rawMessage?.takeIf { it.isNotBlank() } ?: "Connection problem. Please try again.")
        }
    }
}
