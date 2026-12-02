package com.saathi.app.ai

import android.util.Log

/**
 * Operational diagnostics for Gemini Live voice sessions.
 * Security rule: NEVER log API keys, ephemeral tokens, user transcripts, or medical data.
 */
object SaathiLiveDiagnostics {
    private const val TAG = "SaathiLiveDiag"

    @Volatile
    var testSink: ((String) -> Unit)? = null

    fun logEvent(category: String, detail: String) {
        val safeDetail = sanitize(detail)
        val line = "[$category] t=${System.currentTimeMillis()} $safeDetail"
        testSink?.invoke(line)
        runCatching { Log.d(TAG, line) }
    }

    fun sanitize(input: String): String =
        input
            .replace(Regex("(AIza|AQ\\.|auth_tokens/)[A-Za-z0-9_\\-./]+"), "[REDACTED_CREDENTIAL]")
            .replace(Regex("key=[^&\\s]+"), "key=[REDACTED]")
            .replace(Regex("access_token=[^&\\s]+"), "access_token=[REDACTED]")
}
