package com.sfary.namaa.domain.time

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Inclusive date range [start]..[end]. */
data class DateRange(val start: LocalDate, val end: LocalDate) {
    init { require(!end.isBefore(start)) { "end $end before start $start" } }
    operator fun contains(date: LocalDate) = !date.isBefore(start) && !date.isAfter(end)
    val days: Long get() = end.toEpochDay() - start.toEpochDay() + 1
    fun dates(): Sequence<LocalDate> = generateSequence(start) { it.plusDays(1) }.takeWhile { !it.isAfter(end) }
}

enum class PeriodType { DAILY, WEEKLY, MONTHLY, ANNUAL }

object Periods {
    fun day(date: LocalDate) = DateRange(date, date)

    fun week(date: LocalDate, weekStart: DayOfWeek): DateRange {
        val start = date.with(TemporalAdjusters.previousOrSame(weekStart))
        return DateRange(start, start.plusDays(6))
    }

    fun month(date: LocalDate): DateRange {
        val start = date.withDayOfMonth(1)
        return DateRange(start, start.plusMonths(1).minusDays(1))
    }

    fun year(date: LocalDate): DateRange {
        val start = date.withDayOfYear(1)
        return DateRange(start, start.plusYears(1).minusDays(1))
    }

    fun of(type: PeriodType, date: LocalDate, weekStart: DayOfWeek): DateRange = when (type) {
        PeriodType.DAILY -> day(date)
        PeriodType.WEEKLY -> week(date, weekStart)
        PeriodType.MONTHLY -> month(date)
        PeriodType.ANNUAL -> year(date)
    }

    /** The period immediately before/after the one containing [date]. */
    fun shift(type: PeriodType, date: LocalDate, weekStart: DayOfWeek, steps: Long): DateRange {
        val start = of(type, date, weekStart).start
        val moved = when (type) {
            PeriodType.DAILY -> start.plusDays(steps)
            PeriodType.WEEKLY -> start.plusWeeks(steps)
            PeriodType.MONTHLY -> start.plusMonths(steps)
            PeriodType.ANNUAL -> start.plusYears(steps)
        }
        return of(type, moved, weekStart)
    }

    /** The last [count] months ending with the month that contains [date], oldest first. */
    fun lastMonths(date: LocalDate, count: Int): List<DateRange> =
        (count - 1 downTo 0).map { month(date.withDayOfMonth(1).minusMonths(it.toLong())) }
}
