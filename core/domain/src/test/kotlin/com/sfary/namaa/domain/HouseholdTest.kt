package com.sfary.namaa.domain

import com.sfary.namaa.domain.home.ChoreFreq
import com.sfary.namaa.domain.home.Chores
import com.sfary.namaa.domain.home.Shopping
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class HouseholdTest {
    private fun d(day: Int, month: Int = 1) = LocalDate.of(2027, month, day)

    @Test fun doneOnTimeMovesToTheNextOccurrence() {
        assertEquals(d(8), Chores.nextDue(d(1), ChoreFreq.WEEKLY, 1, due = d(1), doneOn = d(1)))
        assertEquals(d(3), Chores.nextDue(d(1), ChoreFreq.DAILY, 2, due = d(1), doneOn = d(1)))
        assertEquals(d(28, 2), Chores.nextDue(d(31), ChoreFreq.MONTHLY, 1, due = d(31), doneOn = d(31)))
        assertEquals(d(31, 3), Chores.nextDue(d(31), ChoreFreq.MONTHLY, 1, due = d(28, 2), doneOn = d(28, 2)))
    }

    @Test fun doneLateSkipsMissedOccurrences() {
        // Weekly from 1 Jan, due on the 8th, done on the 20th → next is the 22nd, not the 15th.
        assertEquals(d(22), Chores.nextDue(d(1), ChoreFreq.WEEKLY, 1, due = d(8), doneOn = d(20)))
        // Done early → still the occurrence after the due date.
        assertEquals(d(15), Chores.nextDue(d(1), ChoreFreq.WEEKLY, 1, due = d(8), doneOn = d(6)))
    }

    @Test fun rotationCyclesThroughAssignees() {
        assertEquals(1, Chores.nextInRotation(0, 3))
        assertEquals(0, Chores.nextInRotation(2, 3))
        assertNull(Chores.nextInRotation(0, 0))
        assertEquals("b", Chores.assignee(listOf("a", "b"), 3)) // list got shorter
        assertNull(Chores.assignee(emptyList<String>(), 0))
        assertEquals(listOf(3L, 1L), Chores.idsFromText("3, 1, 3, x"))
        assertEquals("3,1", Chores.idsToText(listOf(3, 1, 3)))
    }

    @Test fun shoppingTotalsPerCurrencySkipItemsWithoutPrice() {
        assertEquals(mapOf("SAR" to 1_750L, "USD" to 500L), Shopping.totals(listOf(1_000L to "SAR", 750L to "SAR", null to "SAR", 500L to "USD", 9L to null)))
    }
}
