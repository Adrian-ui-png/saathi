package com.saathi.app

import com.saathi.app.model.DailyQuoteSelector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DailyQuoteSelectorTest {

    @Test
    fun sameUserAndDate_alwaysReturnsSameQuoteAcrossRestarts() {
        val date = LocalDate.of(2026, 12, 3)
        val firstOpen = DailyQuoteSelector.selectIndex("elderly-uid-1", date, 42)
        val secondOpen = DailyQuoteSelector.selectIndex("elderly-uid-1", date, 42)
        assertEquals(firstOpen, secondOpen)
        assertTrue(firstOpen in 0 until 42)
    }

    @Test
    fun consecutiveDays_neverRepeatUntilFullCollectionExhausted() {
        val quoteCount = 42
        val startDate = LocalDate.ofEpochDay(0)
        val seenInCycleOne = mutableSetOf<Int>()

        for (dayOffset in 0 until quoteCount) {
            val idx = DailyQuoteSelector.selectIndex("elderly-uid-1", startDate.plusDays(dayOffset.toLong()), quoteCount)
            assertTrue("Quote index $idx repeated before exhausting $quoteCount quotes", seenInCycleOne.add(idx))
        }
        assertEquals(quoteCount, seenInCycleOne.size)

        // Crossing midnight from cycle 1 end to cycle 2 start must change the quote cleanly
        val lastOfCycleOne = DailyQuoteSelector.selectIndex("elderly-uid-1", startDate.plusDays((quoteCount - 1).toLong()), quoteCount)
        val firstOfCycleTwo = DailyQuoteSelector.selectIndex("elderly-uid-1", startDate.plusDays(quoteCount.toLong()), quoteCount)
        assertNotEquals(lastOfCycleOne, firstOfCycleTwo)

        // Verify entire second cycle is also a complete non-repeating permutation
        val seenInCycleTwo = mutableSetOf<Int>()
        for (dayOffset in quoteCount until quoteCount * 2) {
            val idx = DailyQuoteSelector.selectIndex("elderly-uid-1", startDate.plusDays(dayOffset.toLong()), quoteCount)
            assertTrue("Cycle 2 repeated $idx prematurely", seenInCycleTwo.add(idx))
        }
        assertEquals(quoteCount, seenInCycleTwo.size)
    }
}
