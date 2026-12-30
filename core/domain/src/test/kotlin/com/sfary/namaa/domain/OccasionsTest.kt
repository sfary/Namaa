package com.sfary.namaa.domain

import com.sfary.namaa.domain.family.Occasions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class OccasionsTest {
    private fun d(day: Int, month: Int, year: Int) = LocalDate.of(year, month, day)

    @Test fun yearlyOccasionsComeBackEveryYear() {
        val birthday = d(15, 3, 1990)
        assertEquals(d(15, 3, 2027), Occasions.next(birthday, d(1, 1, 2027)))
        assertEquals(d(15, 3, 2027), Occasions.next(birthday, d(15, 3, 2027))) // today counts
        assertEquals(d(15, 3, 2028), Occasions.next(birthday, d(16, 3, 2027)))
        assertEquals(37, Occasions.years(birthday, d(15, 3, 2027)))
    }

    @Test fun leapDayIsKeptOnTheTwentyEighthInOtherYears() {
        val leap = d(29, 2, 2000)
        assertEquals(d(28, 2, 2027), Occasions.next(leap, d(1, 2, 2027)))
        assertEquals(d(29, 2, 2028), Occasions.next(leap, d(1, 3, 2027)))
        assertEquals(27, Occasions.years(leap, d(28, 2, 2027)))
        assertEquals(28, Occasions.years(leap, d(29, 2, 2028)))
    }

    @Test fun oneTimeOccasionsDoNotRepeat() {
        assertEquals(d(10, 5, 2027), Occasions.next(d(10, 5, 2027), d(1, 5, 2027), yearly = false))
        assertNull(Occasions.next(d(10, 5, 2027), d(11, 5, 2027), yearly = false))
    }

    @Test fun futureFirstDateAndDaysUntil() {
        assertEquals(d(20, 6, 2027), Occasions.next(d(20, 6, 2027), d(1, 1, 2027)))
        assertEquals(0, Occasions.years(d(20, 6, 2027), d(20, 6, 2027)))
        assertEquals(31, Occasions.daysUntil(d(1, 1, 2027), d(1, 2, 2027)))
    }
}
