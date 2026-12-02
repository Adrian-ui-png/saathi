package com.saathi.app.wellbeing

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

sealed interface ReminderTimeParseResult {
    data class Resolved(
        val hour24: Int,
        val minute: Int,
        val formattedTime: String,
        val dateIso: String,
        val triggerAtMillis: Long,
        val timeZoneId: String
    ) : ReminderTimeParseResult

    data class AmbiguousAmPm(
        val hour12: Int,
        val minute: Int,
        val amOption: String,
        val pmOption: String
    ) : ReminderTimeParseResult

    data class Invalid(val reason: String) : ReminderTimeParseResult
}

/**
 * Parses natural spoken or typed reminder times in English, Malayalam, and Hindi.
 * Detects missing AM/PM (e.g., "5:30") so Saathi asks for clarification instead of guessing.
 */
object ReminderTimeParser {

    private val displayFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

    fun parse(
        rawTime: String,
        rawDate: String? = null,
        zoneId: ZoneId = ZoneId.systemDefault(),
        now: LocalDateTime = LocalDateTime.now(zoneId)
    ): ReminderTimeParseResult {
        val text = rawTime.trim()
        if (text.isEmpty()) {
            return ReminderTimeParseResult.Invalid("No time was provided.")
        }

        val lower = text.lowercase(Locale.US)
        val hasTomorrow = "tomorrow" in lower ||
            "നാളെ" in rawTime ||
            "कल" in rawTime ||
            rawDate?.trim()?.equals("tomorrow", ignoreCase = true) == true

        val match = Regex("(\\d{1,2})(?::(\\d{2}))?").find(lower)
            ?: return when {
                hasMorningCue(lower, rawTime) -> resolveTime(
                    hour24 = 8,
                    minute = 0,
                    dateOverride = resolveBaseDate(rawDate, hasTomorrow, now.toLocalDate()),
                    forceFuture = !hasTomorrow && rawDate.isNullOrBlank(),
                    zoneId = zoneId,
                    now = now
                )
                hasEveningCue(lower, rawTime) -> resolveTime(
                    hour24 = 18,
                    minute = 0,
                    dateOverride = resolveBaseDate(rawDate, hasTomorrow, now.toLocalDate()),
                    forceFuture = !hasTomorrow && rawDate.isNullOrBlank(),
                    zoneId = zoneId,
                    now = now
                )
                hasNightCue(lower, rawTime) -> resolveTime(
                    hour24 = 20,
                    minute = 0,
                    dateOverride = resolveBaseDate(rawDate, hasTomorrow, now.toLocalDate()),
                    forceFuture = !hasTomorrow && rawDate.isNullOrBlank(),
                    zoneId = zoneId,
                    now = now
                )
                else -> ReminderTimeParseResult.Invalid("Could not find a valid time in '$rawTime'.")
            }

        val rawHour = match.groupValues[1].toIntOrNull()
            ?: return ReminderTimeParseResult.Invalid("Invalid hour in '$rawTime'.")
        val minute = if (match.groupValues[2].isNotEmpty()) {
            match.groupValues[2].toIntOrNull() ?: 0
        } else {
            0
        }
        if (rawHour !in 0..23 || minute !in 0..59) {
            return ReminderTimeParseResult.Invalid("Time '$rawTime' is out of range.")
        }

        val hasAm = Regex("\\b(am|a\\.m\\.)\\b").containsMatchIn(lower) || hasMorningCue(lower, rawTime)
        val hasPm = Regex("\\b(pm|p\\.m\\.)\\b").containsMatchIn(lower) ||
            hasEveningCue(lower, rawTime) ||
            hasNightCue(lower, rawTime) ||
            hasAfternoonCue(lower, rawTime)

        val baseDate = resolveBaseDate(rawDate, hasTomorrow, now.toLocalDate())

        // 24-hour unambiguous times (e.g., 17:30 or 00:30)
        if (rawHour >= 13 || rawHour == 0) {
            return resolveTime(
                hour24 = rawHour,
                minute = minute,
                dateOverride = baseDate,
                forceFuture = !hasTomorrow && rawDate.isNullOrBlank(),
                zoneId = zoneId,
                now = now
            )
        }

        // 1..12 without AM or PM cue is ambiguous
        if (!hasAm && !hasPm) {
            val h12 = if (rawHour == 0) 12 else rawHour
            val mm = minute.toString().padStart(2, '0')
            return ReminderTimeParseResult.AmbiguousAmPm(
                hour12 = h12,
                minute = minute,
                amOption = "$h12:$mm AM",
                pmOption = "$h12:$mm PM"
            )
        }

        val hour24 = when {
            hasAm -> if (rawHour == 12) 0 else rawHour
            else -> if (rawHour == 12) 12 else rawHour + 12
        }

        return resolveTime(
            hour24 = hour24,
            minute = minute,
            dateOverride = baseDate,
            forceFuture = !hasTomorrow && rawDate.isNullOrBlank(),
            zoneId = zoneId,
            now = now
        )
    }

    private fun resolveBaseDate(
        rawDate: String?,
        hasTomorrow: Boolean,
        today: LocalDate
    ): LocalDate {
        if (hasTomorrow) return today.plusDays(1)
        val trimmed = rawDate?.trim().orEmpty()
        if (trimmed.isNotEmpty()) {
            runCatching { LocalDate.parse(trimmed) }.getOrNull()?.let { return it }
        }
        return today
    }

    private fun resolveTime(
        hour24: Int,
        minute: Int,
        dateOverride: LocalDate,
        forceFuture: Boolean,
        zoneId: ZoneId,
        now: LocalDateTime
    ): ReminderTimeParseResult.Resolved {
        val localTime = LocalTime.of(hour24, minute)
        var targetDateTime = LocalDateTime.of(dateOverride, localTime)
        if (forceFuture && !targetDateTime.isAfter(now)) {
            targetDateTime = targetDateTime.plusDays(1)
        }
        val triggerMs = targetDateTime.atZone(zoneId).toInstant().toEpochMilli()
        return ReminderTimeParseResult.Resolved(
            hour24 = hour24,
            minute = minute,
            formattedTime = localTime.format(displayFmt),
            dateIso = targetDateTime.toLocalDate().toString(),
            triggerAtMillis = triggerMs,
            timeZoneId = zoneId.id
        )
    }

    private fun hasMorningCue(lower: String, raw: String): Boolean =
        "morning" in lower || "രാവിലെ" in raw || "सुबह" in raw

    private fun hasAfternoonCue(lower: String, raw: String): Boolean =
        "afternoon" in lower || "noon" in lower || "ഉച്ചയ്ക്ക്" in raw || "दोपहर" in raw

    private fun hasEveningCue(lower: String, raw: String): Boolean =
        "evening" in lower || "വൈകുന്നേരം" in raw || "വൈകിട്ട്" in raw || "शाम" in raw

    private fun hasNightCue(lower: String, raw: String): Boolean =
        "night" in lower || "രാത്രി" in raw || "रात" in raw
}
