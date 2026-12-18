package com.sfary.namaa.domain

import com.sfary.namaa.domain.goals.GoalProgress
import com.sfary.namaa.domain.goals.ProgressInput
import com.sfary.namaa.domain.goals.ProgressMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** AT-010: goal progress for every mode, hand-computed. */
class GoalProgressTest {
    @Test fun manual() {
        assertEquals(35, GoalProgress.percent(ProgressInput(ProgressMode.MANUAL, manualPercent = 35)))
        assertEquals(100, GoalProgress.percent(ProgressInput(ProgressMode.MANUAL, manualPercent = 140)))
    }

    @Test fun targetValue() {
        // Read 7 of 24 books → 29 % (29.17 floored)
        assertEquals(29, GoalProgress.percent(ProgressInput(ProgressMode.TARGET_VALUE, targetValue = 24, currentValue = 7)))
        assertEquals(17L, GoalProgress.remaining(ProgressInput(ProgressMode.TARGET_VALUE, targetValue = 24, currentValue = 7)))
        assertEquals(0, GoalProgress.percent(ProgressInput(ProgressMode.TARGET_VALUE, targetValue = null, currentValue = 7)))
    }

    @Test fun financialUsesLinkedAccountBalance() {
        // Car fund: target 60,000.00, savings account holds 13,250.00 → 22 % (22.08), 46,750.00 to go
        val i = ProgressInput(ProgressMode.FINANCIAL, targetValue = 6_000_000, currentValue = 999, linkedBalance = 1_325_000)
        assertEquals(22, GoalProgress.percent(i))
        assertEquals(4_675_000L, GoalProgress.remaining(i))
        // No linked account: the manually tracked amount is used
        assertEquals(50, GoalProgress.percent(ProgressInput(ProgressMode.FINANCIAL, targetValue = 1_000, currentValue = 500)))
        // Overdrawn account counts as zero, never negative progress
        assertEquals(0, GoalProgress.percent(ProgressInput(ProgressMode.FINANCIAL, targetValue = 1_000, linkedBalance = -300)))
        // 99.99 % is not shown as complete
        assertEquals(99, GoalProgress.percent(ProgressInput(ProgressMode.FINANCIAL, targetValue = 10_000, linkedBalance = 9_999)))
        assertEquals(100, GoalProgress.percent(ProgressInput(ProgressMode.FINANCIAL, targetValue = 10_000, linkedBalance = 12_000)))
        assertEquals(0L, GoalProgress.remaining(ProgressInput(ProgressMode.FINANCIAL, targetValue = 10_000, linkedBalance = 12_000)))
    }

    @Test fun milestonesAndTasks() {
        assertEquals(66, GoalProgress.percent(ProgressInput(ProgressMode.MILESTONES, milestonesDone = 2, milestonesTotal = 3)))
        assertEquals(0, GoalProgress.percent(ProgressInput(ProgressMode.MILESTONES)))
        assertEquals(40, GoalProgress.percent(ProgressInput(ProgressMode.TASKS, tasksDone = 2, tasksTotal = 5)))
        assertEquals(100, GoalProgress.percent(ProgressInput(ProgressMode.TASKS, tasksDone = 0, tasksTotal = 5, completed = true)))
    }

    @Test fun monthlySavingsNeeded() {
        // 46,750.00 over 11 months = 4,250.00 per month exactly
        assertEquals(425_000L, GoalProgress.monthlyNeeded(4_675_000, 11))
        // 100.00 over 3 months = 33.333… → 33.34 (rounded up so the target is reached)
        assertEquals(3_334L, GoalProgress.monthlyNeeded(10_000, 3))
        assertEquals(10_000L, GoalProgress.monthlyNeeded(10_000, 0)) // deadline passed: all now
        assertNull(GoalProgress.monthlyNeeded(null, 5))
    }
}
