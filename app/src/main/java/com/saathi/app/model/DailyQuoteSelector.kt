package com.saathi.app.model

import java.time.LocalDate
import kotlin.random.Random

/**
 * Deterministic, offline daily quote index selector.
 *
 * Properties:
 * - Same `(userKey, date)` always returns the exact same index across app restarts and languages.
 * - Steps through a full shuffled permutation of all available quotes before repeating any quote,
 *   swapping the first two entries of a new cycle if needed so a cycle boundary never repeats
 *   the previous day's quote.
 */
object DailyQuoteSelector {

    private const val GOLDEN_RATIO_MIX: Long = -7046029254386353131L // 0x9E3779B97F4A7C15

    fun selectIndex(
        userKey: String,
        date: LocalDate,
        quoteCount: Int
    ): Int {
        if (quoteCount <= 1) return 0

        val normalizedUser = userKey.trim().ifBlank { "default-saathi-user" }
        val epochDay = date.toEpochDay()
        val cycleIndex = Math.floorDiv(epochDay, quoteCount.toLong())
        val posInCycle = Math.floorMod(epochDay, quoteCount)

        val currentOrder = shuffledCycle(normalizedUser, cycleIndex, quoteCount)
        if (posInCycle <= 1) {
            val prevLast = shuffledCycle(normalizedUser, cycleIndex - 1L, quoteCount).last()
            if (currentOrder[0] == prevLast) {
                val first = currentOrder[0]
                currentOrder[0] = currentOrder[1]
                currentOrder[1] = first
            }
        }
        return currentOrder[posInCycle]
    }

    private fun shuffledCycle(
        userKey: String,
        cycleIndex: Long,
        quoteCount: Int
    ): IntArray {
        val list = IntArray(quoteCount) { it }
        val seed = (userKey.hashCode().toLong() shl 32) xor (cycleIndex * GOLDEN_RATIO_MIX)
        val rng = Random(seed)
        for (i in quoteCount - 1 downTo 1) {
            val j = rng.nextInt(i + 1)
            val tmp = list[i]
            list[i] = list[j]
            list[j] = tmp
        }
        return list
    }
}
