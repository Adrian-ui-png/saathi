package com.saathi.app.model

import java.time.LocalTime

enum class TimeGreetingPeriod {
    MORNING,
    AFTERNOON,
    EVENING,
    NIGHT
}

object TimeGreetingSelector {
    fun periodForHour(hour24: Int): TimeGreetingPeriod {
        val h = ((hour24 % 24) + 24) % 24
        return when (h) {
            in 5..11 -> TimeGreetingPeriod.MORNING
            in 12..16 -> TimeGreetingPeriod.AFTERNOON
            in 17..20 -> TimeGreetingPeriod.EVENING
            else -> TimeGreetingPeriod.NIGHT
        }
    }

    fun currentPeriod(now: LocalTime = LocalTime.now()): TimeGreetingPeriod =
        periodForHour(now.hour)
}
