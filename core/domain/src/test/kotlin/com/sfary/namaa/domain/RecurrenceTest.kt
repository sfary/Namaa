package com.sfary.namaa.domain

import com.sfary.namaa.domain.time.Freq
import com.sfary.namaa.domain.time.Recurrence
import com.sfary.namaa.domain.time.RepeatRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SUNDAY
import java.time.DayOfWeek.THURSDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDate

class RecurrenceTest {
    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day)

    @Test fun monthlyOnThe31stClampsWithoutDrift() {
        val anchor = d(2026, 1, 31); val rule = RepeatRule(Freq.MONTHLY)
        assertEquals(d(2026, 2, 28), Recurrence.next(anchor, rule, anchor))
        assertEquals(d(2026, 3, 31), Recurrence.next(anchor, rule, d(2026, 2, 28)))
        assertEquals(
            listOf(d(2026, 1, 31), d(2026, 2, 28), d(2026, 3, 31), d(2026, 4, 30), d(2026, 5, 31)),
            Recurrence.occurrences(anchor, rule, d(2026, 1, 1), d(2026, 5, 31)),
        )
        // Every 3 months from Jan 15
        assertEquals(d(2026, 7, 15), Recurrence.next(d(2026, 1, 15), RepeatRule(Freq.MONTHLY, 3), d(2026, 4, 15)))
    }

    @Test fun yearlyLeapDay() {
        val anchor = d(2028, 2, 29); val rule = RepeatRule(Freq.YEARLY)
        assertEquals(d(2029, 2, 28), Recurrence.next(anchor, rule, anchor))
        assertEquals(d(2032, 2, 29), Recurrence.next(anchor, rule, d(2031, 3, 1)))
    }

    @Test fun dailyWithInterval() {
        val rule = RepeatRule(Freq.DAILY, 3)
        assertEquals(d(2026, 12, 4), Recurrence.next(d(2026, 12, 1), rule, d(2026, 12, 2)))
        assertEquals(d(2026, 12, 7), Recurrence.next(d(2026, 12, 1), rule, d(2026, 12, 4)))
    }

    @Test fun weeklyOnSeveralDaysEveryOtherWeek() {
        // Anchor Monday 7 Dec 2026, Mon + Thu, every 2 weeks
        val rule = RepeatRule(Freq.WEEKLY, 2, setOf(MONDAY, THURSDAY))
        assertEquals(
            listOf(d(2026, 12, 7), d(2026, 12, 10), d(2026, 12, 21), d(2026, 12, 24)),
            Recurrence.occurrences(d(2026, 12, 7), rule, d(2026, 12, 1), d(2027, 1, 3)),
        )
        assertEquals(d(2027, 1, 4), Recurrence.next(d(2026, 12, 7), rule, d(2026, 12, 24)))
    }

    @Test fun weeklyDoesNotProduceDatesBeforeAnchor() {
        // Anchor Wednesday 9 Dec, Mon + Wed: Monday 7 Dec is before the anchor and must be skipped.
        val rule = RepeatRule(Freq.WEEKLY, 1, setOf(MONDAY, WEDNESDAY))
        assertEquals(listOf(d(2026, 12, 9), d(2026, 12, 14), d(2026, 12, 16)), Recurrence.occurrences(d(2026, 12, 9), rule, d(2026, 12, 1), d(2026, 12, 17)))
        // No weekdays given → the anchor's own weekday
        assertEquals(d(2026, 12, 16), Recurrence.next(d(2026, 12, 9), RepeatRule(Freq.WEEKLY), d(2026, 12, 9)))
    }

    @Test fun untilAndNone() {
        val rule = RepeatRule(Freq.DAILY, until = d(2026, 12, 3))
        assertEquals(listOf(d(2026, 12, 1), d(2026, 12, 2), d(2026, 12, 3)), Recurrence.occurrences(d(2026, 12, 1), rule, d(2026, 11, 1), d(2027, 1, 1)))
        assertNull(Recurrence.next(d(2026, 12, 1), rule, d(2026, 12, 3)))
        assertEquals(d(2026, 12, 5), Recurrence.next(d(2026, 12, 5), RepeatRule.NONE, d(2026, 12, 1)))
        assertNull(Recurrence.next(d(2026, 12, 5), RepeatRule.NONE, d(2026, 12, 5)))
    }

    @Test fun weekdayMask() {
        assertEquals(1 or 8, RepeatRule.maskOf(setOf(MONDAY, THURSDAY)))
        assertEquals(setOf(MONDAY, SUNDAY), RepeatRule.daysOf(1 or 64))
    }
}
