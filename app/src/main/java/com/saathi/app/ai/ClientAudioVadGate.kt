package com.saathi.app.ai

import kotlin.math.sqrt

data class VadFrameDecision(
    val framesToSend: List<ByteArray>,
    val speechActivated: Boolean = false,
    val bargeInActivated: Boolean = false,
    val speechCommitted: Boolean = false,
    val speechActive: Boolean = false,
    val noiseRejected: Boolean = false,
    val rms: Float = 0f,
    val activeThreshold: Float = 0f,
    val candidateDurationMs: Long = 0L
)

/**
 * Pure-Kotlin client-side Voice Activity Pre-Gate & Adaptive Noise Filter.
 *
 * Works alongside Gemini Live's server-side automatic VAD (`automaticActivityDetection`):
 * - Maintains an adaptive ambient noise floor and adjustable RMS energy threshold.
 * - Rejects brief impulses (breathing, coughs, keyboard clicks, mic bumps) shorter than
 *   `minSpeechDurationMs` by substituting zeroed silent PCM frames so Gemini never false-triggers.
 * - Keeps a `preRollDurationMs` circular buffer so genuine speech onset flushes the leading
 *   syllables cleanly without clipping the start of Grandpa's sentence.
 * - Applies elevated echo gating during assistant speech when hardware AEC is unavailable.
 */
class ClientAudioVadGate(
    private val config: GeminiVadConfig = GeminiVadConfig(),
    private val frameBytes: Int = 640
) {
    private val silentFrame = ByteArray(frameBytes)
    private val maxPreRollFrames = (config.preRollDurationMs / 20).coerceIn(4, 30)
    private val preRollBuffer = ArrayDeque<ByteArray>(maxPreRollFrames)

    private var noiseFloorRms: Float = 0.008f
    private var candidateStartMs: Long = 0L
    private var candidateDipFrames: Int = 0
    private var isSpeechActive: Boolean = false
    private var lastVoiceActiveAtMs: Long = 0L

    fun currentNoiseFloor(): Float = noiseFloorRms

    fun isSpeechCurrentlyActive(): Boolean = isSpeechActive

    fun resetAll() {
        preRollBuffer.clear()
        noiseFloorRms = 0.008f
        candidateStartMs = 0L
        candidateDipFrames = 0
        isSpeechActive = false
        lastVoiceActiveAtMs = 0L
    }

    fun resetTurn() {
        preRollBuffer.clear()
        candidateStartMs = 0L
        candidateDipFrames = 0
        isSpeechActive = false
        lastVoiceActiveAtMs = 0L
    }

    fun processFrame(
        pcmBuffer: ByteArray,
        length: Int,
        nowMs: Long,
        isAssistantSpeaking: Boolean,
        aecHardwareActive: Boolean
    ): VadFrameDecision {
        val safeLen = length.coerceIn(0, pcmBuffer.size)
        val rms = computePcmRms(pcmBuffer, safeLen)

        val baseThreshold = maxOf(
            config.minSpeechRmsThreshold,
            noiseFloorRms * config.noiseFloorMultiplier
        )
        val activeThreshold = if (isAssistantSpeaking) {
            if (aecHardwareActive) {
                maxOf(config.minSpeechRmsThreshold * 1.45f, noiseFloorRms * 2.8f)
            } else {
                maxOf(config.noAecEchoGateRms, noiseFloorRms * 3.2f)
            }
        } else {
            baseThreshold
        }

        val frameCopy = if (safeLen == frameBytes) {
            pcmBuffer.copyOf(frameBytes)
        } else {
            ByteArray(frameBytes).also { out ->
                System.arraycopy(pcmBuffer, 0, out, 0, minOf(safeLen, frameBytes))
            }
        }

        if (isSpeechActive) {
            if (rms >= activeThreshold) {
                lastVoiceActiveAtMs = nowMs
            } else if (!isAssistantSpeaking) {
                // Slowly update ambient noise estimate only when clearly quiet.
                if (rms < noiseFloorRms * 1.3f) {
                    noiseFloorRms = ((noiseFloorRms * 0.98f) + (rms * 0.02f)).coerceIn(0.004f, 0.040f)
                }
            }

            val silenceElapsedMs = nowMs - lastVoiceActiveAtMs
            if (silenceElapsedMs >= config.silenceDurationMs.toLong()) {
                isSpeechActive = false
                lastVoiceActiveAtMs = 0L
                preRollBuffer.clear()
                return VadFrameDecision(
                    framesToSend = listOf(silentFrame),
                    speechCommitted = true,
                    speechActive = false,
                    rms = rms,
                    activeThreshold = activeThreshold
                )
            }

            return VadFrameDecision(
                framesToSend = listOf(frameCopy),
                speechActive = true,
                rms = rms,
                activeThreshold = activeThreshold
            )
        }

        // Not in active speech: ring-buffer recent audio for lossless onset flush.
        if (preRollBuffer.size >= maxPreRollFrames) {
            preRollBuffer.removeFirst()
        }
        preRollBuffer.addLast(frameCopy)

        if (rms >= activeThreshold) {
            candidateDipFrames = 0
            if (candidateStartMs == 0L) {
                candidateStartMs = nowMs
            }
            val elapsedMs = nowMs - candidateStartMs
            val requiredDurationMs = if (isAssistantSpeaking) {
                config.bargeInMinDurationMs
            } else {
                config.minSpeechDurationMs
            }

            if (elapsedMs >= requiredDurationMs) {
                val flushed = preRollBuffer.toList()
                preRollBuffer.clear()
                candidateStartMs = 0L
                candidateDipFrames = 0
                isSpeechActive = true
                lastVoiceActiveAtMs = nowMs

                return VadFrameDecision(
                    framesToSend = flushed,
                    speechActivated = true,
                    bargeInActivated = isAssistantSpeaking,
                    speechActive = true,
                    rms = rms,
                    activeThreshold = activeThreshold
                )
            }

            // Still inside minimum-duration window: emit silence to avoid premature triggers.
            return VadFrameDecision(
                framesToSend = listOf(silentFrame),
                speechActive = false,
                rms = rms,
                activeThreshold = activeThreshold
            )
        } else {
            var noiseRejected = false
            var rejectedDur = 0L
            if (candidateStartMs != 0L) {
                candidateDipFrames++
                if (candidateDipFrames > 1) {
                    rejectedDur = nowMs - candidateStartMs
                    noiseRejected = rejectedDur >= 20L
                    candidateStartMs = 0L
                    candidateDipFrames = 0
                }
            }

            if (!isAssistantSpeaking) {
                // Smoothly adapt ambient noise floor when below speech threshold.
                noiseFloorRms = ((noiseFloorRms * 0.94f) + (rms * 0.06f)).coerceIn(0.004f, 0.040f)
            }

            return VadFrameDecision(
                framesToSend = listOf(silentFrame),
                speechActive = false,
                noiseRejected = noiseRejected,
                rms = rms,
                activeThreshold = activeThreshold,
                candidateDurationMs = rejectedDur
            )
        }
    }

    companion object {
        fun computePcmRms(bytes: ByteArray, length: Int): Float {
            if (length < 2) return 0f
            var sum = 0.0
            var samples = 0
            var i = 0
            while (i + 1 < length) {
                val sample = ((bytes[i + 1].toInt() shl 8) or (bytes[i].toInt() and 0xFF)).toShort()
                sum += sample.toDouble() * sample.toDouble()
                samples++
                i += 2
            }
            if (samples == 0) return 0f
            val rms = sqrt(sum / samples) / 10000.0
            return rms.toFloat().coerceIn(0f, 1f)
        }
    }
}
