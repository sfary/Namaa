package com.sfary.namaa.domain

import com.sfary.namaa.domain.habits.HabitPeriod
import com.sfary.namaa.domain.habits.HabitStats
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class HabitStatsTest {
    private fun d(day: Int, month: Int = 12) = LocalDate.of(2026, month, day)
    private fun logs(vararg days: Int) = days.associate { d(it) to 1 }

    @Test fun dailyStreakCountsTodayOnlyWhenDone() {
        // Started Dec 1. Done 1-3, missed 4, done 5-8. Today Dec 9 not yet done.
        val l = logs(1, 2, 3, 5, 6, 7, 8)
        val s = HabitStats.compute(l, HabitPeriod.DAILY, 1, d(1), today = d(9))
        assertEquals(4, s.currentStreak)  // 5..8, today still open
        assertEquals(4, s.bestStreak)
        assertEquals(87, s.completionRate) // 7 of 8 finished days (today in progress not counted)
        val done = HabitStats.compute(l + (d(9) to 1), HabitPeriod.DAILY, 1, d(1), today = d(9))
        assertEquals(5, done.currentStreak)
        assertEquals(88, done.completionRate) // 8 of 9
        val broken = HabitStats.compute(l, HabitPeriod.DAILY, 1, d(1), today = d(10))
        assertEquals(0, broken.currentStreak) // Dec 9 missed
        assertEquals(4, broken.bestStreak)
    }

    @Test fun weeklyTargetCount() {
        // Gym 3× per week, weeks start Monday. Week of Nov 30: 3 times; week of Dec 7: 2 times; week of Dec 14 (current): 3 times.
        val l = mapOf(d(30, 11) to 1, d(2) to 1, d(4) to 1, d(8) to 1, d(10) to 1, d(14) to 1, d(15) to 1, d(16) to 1)
        val s = HabitStats.compute(l, HabitPeriod.WEEKLY, 3, d(30, 11), today = d(17), weekStart = DayOfWeek.MONDAY)
        assertEquals(1, s.currentStreak)  // current week achieved, previous week failed
        assertEquals(1, s.bestStreak)
        assertEquals(3, s.doneThisPeriod)
        assertEquals(66, s.completionRate) // 2 of 3 weeks
        assertEquals(8, s.totalCompletions)
    }

    @Test fun monthlyAndFutureLogsIgnored() {
        val l = mapOf(d(5, 10) to 1, d(20, 11) to 1, d(3) to 1, d(25) to 1)
        val s = HabitStats.compute(l, HabitPeriod.MONTHLY, 1, d(1, 10), today = d(18))
        assertEquals(3, s.currentStreak)
        assertEquals(3, s.totalCompletions) // Dec 25 is in the future
    }

    @Test fun multipleCheckInsPerDayCount() {
        // Drink water 8× daily
        val s = HabitStats.compute(mapOf(d(1) to 8, d(2) to 5), HabitPeriod.DAILY, 8, d(1), today = d(2))
        assertEquals(1, s.currentStreak)
        assertEquals(5, s.doneThisPeriod)
    }
}
