package com.sfary.namaa.domain

import com.sfary.namaa.domain.time.DateRange
import com.sfary.namaa.domain.time.PeriodType
import com.sfary.namaa.domain.time.Periods
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class PeriodsTest {
    private val d = LocalDate.of(2026, 12, 18) // a Friday

    @Test fun weekRespectsConfiguredStart() {
        assertEquals(DateRange(LocalDate.of(2026, 12, 12), LocalDate.of(2026, 12, 18)), Periods.week(d, DayOfWeek.SATURDAY))
        assertEquals(DateRange(LocalDate.of(2026, 12, 13), LocalDate.of(2026, 12, 19)), Periods.week(d, DayOfWeek.SUNDAY))
        assertEquals(DateRange(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 20)), Periods.week(d, DayOfWeek.MONDAY))
    }

    @Test fun monthAndYearBoundaries() {
        assertEquals(DateRange(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)), Periods.month(d))
        assertEquals(29, Periods.month(LocalDate.of(2028, 2, 10)).days.toInt()) // leap year
        assertEquals(365, Periods.year(d).days.toInt())
        assertEquals(LocalDate.of(2027, 1, 1), Periods.shift(PeriodType.MONTHLY, d, DayOfWeek.MONDAY, 1).start)
        assertEquals(LocalDate.of(2026, 11, 30), Periods.shift(PeriodType.MONTHLY, d, DayOfWeek.MONDAY, -1).end)
    }

    @Test fun lastMonthsOldestFirst() {
        val months = Periods.lastMonths(LocalDate.of(2026, 3, 31), 4)
        assertEquals(listOf(12, 1, 2, 3), months.map { it.start.monthValue })
        assertEquals(LocalDate.of(2025, 12, 1), months.first().start)
    }

    @Test fun containsIsInclusive() {
        val r = Periods.month(d)
        assertTrue(LocalDate.of(2026, 12, 1) in r)
        assertTrue(LocalDate.of(2026, 12, 31) in r)
        assertFalse(LocalDate.of(2027, 1, 1) in r)
    }
}
