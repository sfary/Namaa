package com.sfary.namaa.domain

import com.sfary.namaa.domain.projects.Ownership
import com.sfary.namaa.domain.projects.Ownership.MaintenanceCost
import com.sfary.namaa.domain.projects.ProjectProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ProjectsTest {
    @Test fun autoProgressCountsMilestonesAndTasks() {
        // 1 of 3 milestones + 3 of 5 tasks = 4 of 8 = 50 %
        assertEquals(50, ProjectProgress.percent(false, 0, 1, 3, 3, 5, false))
        // 2 of 3 = 66 % (floored)
        assertEquals(66, ProjectProgress.percent(false, 0, 2, 3, 0, 0, false))
        assertEquals(0, ProjectProgress.percent(false, 0, 0, 0, 0, 0, false))
        assertEquals(35, ProjectProgress.percent(true, 35, 3, 3, 0, 0, false))
        assertEquals(100, ProjectProgress.percent(false, 0, 0, 4, 0, 0, true))
    }

    @Test fun budgetAndOverdue() {
        assertEquals(75, ProjectProgress.budgetUsed(750_000, 1_000_000))
        assertEquals(120, ProjectProgress.budgetUsed(1_200_000, 1_000_000))
        assertNull(ProjectProgress.budgetUsed(100, null))
        val today = LocalDate.of(2026, 12, 18)
        assertTrue(ProjectProgress.isOverdue(LocalDate.of(2026, 12, 17), false, today))
        assertFalse(ProjectProgress.isOverdue(LocalDate.of(2026, 12, 17), true, today))
        assertFalse(ProjectProgress.isOverdue(today, false, today))
    }

    @Test fun ownershipCostCountsEachExpenseOnce() {
        // Car bought 15,000.00; services 300.00 (posted as tx 7) and 250.00; repair 1,200.00 (tx 9);
        // other expenses linked to the car: insurance 900.00 (tx 11) and tx 7/9 again (already counted).
        val cost = Ownership.cost(
            purchase = 1_500_000,
            records = listOf(MaintenanceCost(30_000, false, 7), MaintenanceCost(25_000, false, null), MaintenanceCost(120_000, true, 9)),
            linkedExpenses = mapOf(7L to 30_000L, 9L to 120_000L, 11L to 90_000L),
        )
        assertEquals(55_000, cost.maintenance)
        assertEquals(120_000, cost.repairs)
        assertEquals(90_000, cost.otherExpenses)
        assertEquals(1_765_000, cost.total) // 15,000 + 550 + 1,200 + 900 = 17,650.00
        assertEquals(300_000L, cost.depreciation(1_200_000))
    }

    @Test fun maintenanceAndWarranty() {
        assertEquals(LocalDate.of(2027, 6, 18), Ownership.nextMaintenance(LocalDate.of(2026, 12, 18), 6))
        assertNull(Ownership.nextMaintenance(LocalDate.of(2026, 12, 18), null))
        val today = LocalDate.of(2026, 12, 18)
        assertTrue(Ownership.warrantyActive(today, today))
        assertFalse(Ownership.warrantyActive(today.minusDays(1), today))
    }
}
