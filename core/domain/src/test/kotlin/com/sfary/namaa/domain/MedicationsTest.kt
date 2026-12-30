package com.sfary.namaa.domain

import com.sfary.namaa.domain.medications.DoseSchedule
import com.sfary.namaa.domain.medications.Stock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

class MedicationsTest {
    private fun d(day: Int) = LocalDate.of(2027, 1, day) // 1 Jan 2027 is a Friday
    private val morning = LocalTime.of(8, 0)
    private val evening = LocalTime.of(20, 0)

    @Test fun dailyDosesInOrderWithinStartAndEnd() {
        val s = DoseSchedule(listOf(evening, morning), start = d(2), end = d(3))
        assertEquals(listOf(d(2).atTime(8, 0), d(2).atTime(20, 0), d(3).atTime(8, 0), d(3).atTime(20, 0)), s.doses(d(1), d(5)))
        assertEquals(2.0, s.dosesPerDay, 0.0)
    }

    @Test fun selectedWeekdaysOnly() {
        val s = DoseSchedule(listOf(morning), days = setOf(DayOfWeek.FRIDAY, DayOfWeek.MONDAY), start = d(1))
        assertEquals(listOf(d(1).atTime(8, 0), d(4).atTime(8, 0), d(8).atTime(8, 0)), s.doses(d(1), d(10)))
        assertEquals(2 / 7.0, s.dosesPerDay, 1e-9)
    }

    @Test fun timesRoundTripThroughText() {
        assertEquals("480,1200", DoseSchedule.timesToText(listOf(evening, morning, morning)))
        assertEquals(listOf(morning, evening), DoseSchedule.timesFromText("1200, 480, x, 99999"))
        val days = setOf(DayOfWeek.SUNDAY, DayOfWeek.WEDNESDAY)
        assertEquals(days, DoseSchedule.daysFromMask(DoseSchedule.daysToMask(days)))
    }

    @Test(expected = IllegalArgumentException::class) fun aScheduleNeedsATime() { DoseSchedule(emptyList(), start = d(1)) }

    @Test fun stockDaysAndLowAlert() {
        assertEquals(10, Stock.daysLeft(20, 1, 2.0))        // 20 tablets, 2 a day
        assertEquals(3, Stock.daysLeft(20, 2, 3.0))         // 6 a day → 3.3 days
        assertNull(Stock.daysLeft(20, 1, 0.0))
        assertFalse(Stock.isLow(20, 1, 2.0, lowDays = 5))
        assertTrue(Stock.isLow(8, 1, 2.0, lowDays = 5))     // 4 days left
        assertTrue("less than one dose left", Stock.isLow(1, 2, 0.5, lowDays = 0))
        assertEquals(0, Stock.afterDose(1, 2))
        assertEquals(3, Stock.afterUndo(1, 2))
    }
}
