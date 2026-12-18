package com.sfary.namaa.domain.habits

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

enum class HabitPeriod { DAILY, WEEKLY, MONTHLY }

data class HabitStatsResult(
    val currentStreak: Int,
    val bestStreak: Int,
    /** Completed periods / elapsed periods since the start (0..100). */
    val completionRate: Int,
    val totalCompletions: Int,
    val doneThisPeriod: Int,
)

/**
 * Habit streaks: a period (day, week or month) counts as achieved when its check-ins reach
 * [target]. The current streak counts consecutive achieved periods ending with the current one;
 * the current period is not held against the user while it is still in progress.
 */
object HabitStats {
    fun periodStart(date: LocalDate, period: HabitPeriod, weekStart: DayOfWeek): LocalDate = when (period) {
        HabitPeriod.DAILY -> date
        HabitPeriod.WEEKLY -> date.with(TemporalAdjusters.previousOrSame(weekStart))
        HabitPeriod.MONTHLY -> date.withDayOfMonth(1)
    }

    private fun previous(start: LocalDate, period: HabitPeriod): LocalDate = when (period) {
        HabitPeriod.DAILY -> start.minusDays(1)
        HabitPeriod.WEEKLY -> start.minusWeeks(1)
        HabitPeriod.MONTHLY -> start.minusMonths(1)
    }

    private fun next(start: LocalDate, period: HabitPeriod): LocalDate = when (period) {
        HabitPeriod.DAILY -> start.plusDays(1)
        HabitPeriod.WEEKLY -> start.plusWeeks(1)
        HabitPeriod.MONTHLY -> start.plusMonths(1)
    }

    fun compute(
        logs: Map<LocalDate, Int>,
        period: HabitPeriod,
        target: Int,
        startDate: LocalDate,
        today: LocalDate,
        weekStart: DayOfWeek = DayOfWeek.MONDAY,
    ): HabitStatsResult {
        val goal = target.coerceAtLeast(1)
        val perPeriod = HashMap<LocalDate, Int>()
        logs.forEach { (d, c) -> if (!d.isAfter(today)) perPeriod.merge(periodStart(d, period, weekStart), c, Int::plus) }
        fun achieved(p: LocalDate) = (perPeriod[p] ?: 0) >= goal

        val currentStart = periodStart(today, period, weekStart)
        val firstStart = periodStart(startDate, period, weekStart)

        // Current streak: include the current period only if already achieved.
        var streak = 0
        var p = if (achieved(currentStart)) currentStart else previous(currentStart, period)
        while (!p.isBefore(firstStart) && achieved(p)) { streak++; p = previous(p, period) }

        // Best streak and completion rate over all elapsed periods.
        var best = 0; var run = 0; var achievedCount = 0; var elapsed = 0
        var q = firstStart
        while (!q.isAfter(currentStart)) {
            val ok = achieved(q)
            val inProgress = q == currentStart
            if (ok) { run++; achievedCount++; best = maxOf(best, run) } else if (!inProgress) run = 0
            if (!inProgress || ok) elapsed++
            q = next(q, period)
        }
        val rate = if (elapsed == 0) 0 else achievedCount * 100 / elapsed
        return HabitStatsResult(streak, maxOf(best, streak), rate, logs.filterKeys { !it.isAfter(today) }.values.sum(), perPeriod[currentStart] ?: 0)
    }
}
