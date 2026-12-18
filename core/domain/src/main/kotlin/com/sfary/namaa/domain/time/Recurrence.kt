package com.sfary.namaa.domain.time

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

enum class Freq { NONE, DAILY, WEEKLY, MONTHLY, YEARLY }

/**
 * A repetition rule anchored at the first occurrence.
 * - MONTHLY/YEARLY occurrences are computed from the anchor each time (anchor + k·interval), so a
 *   rule anchored on the 31st falls on the last day of shorter months and returns to the 31st
 *   afterwards (no drift). Feb 29 yearly falls on Feb 28 in non-leap years.
 * - WEEKLY may list several weekdays; weeks are counted from the anchor's week.
 */
data class RepeatRule(
    val freq: Freq,
    val interval: Int = 1,
    val weekdays: Set<DayOfWeek> = emptySet(),
    val until: LocalDate? = null,
) {
    init { require(interval >= 1) { "interval must be >= 1" } }

    companion object {
        val NONE = RepeatRule(Freq.NONE)

        /** Monday=1, Tuesday=2, Wednesday=4 … Sunday=64. */
        fun maskOf(days: Set<DayOfWeek>): Int = days.fold(0) { m, d -> m or (1 shl (d.value - 1)) }
        fun daysOf(mask: Int): Set<DayOfWeek> = DayOfWeek.entries.filter { mask and (1 shl (it.value - 1)) != 0 }.toSet()
    }
}

object Recurrence {
    /** First occurrence strictly after [after], or null when the series has ended or does not repeat. */
    fun next(anchor: LocalDate, rule: RepeatRule, after: LocalDate): LocalDate? {
        if (rule.freq == Freq.NONE) return if (anchor.isAfter(after)) anchor else null
        if (anchor.isAfter(after)) return anchor.takeIfWithin(rule)
        val candidate = when (rule.freq) {
            Freq.DAILY -> {
                val k = ChronoUnit.DAYS.between(anchor, after) / rule.interval + 1
                anchor.plusDays(k * rule.interval)
            }
            Freq.MONTHLY -> {
                var k = ChronoUnit.MONTHS.between(anchor.withDayOfMonth(1), after.withDayOfMonth(1)) / rule.interval
                var d = anchor.plusMonths(k * rule.interval)
                while (!d.isAfter(after)) { k++; d = anchor.plusMonths(k * rule.interval) }
                d
            }
            Freq.YEARLY -> {
                var k = (after.year - anchor.year).toLong() / rule.interval
                var d = anchor.plusYears(k * rule.interval)
                while (!d.isAfter(after)) { k++; d = anchor.plusYears(k * rule.interval) }
                d
            }
            Freq.WEEKLY -> nextWeekly(anchor, rule, after)
            Freq.NONE -> null
        }
        return candidate?.takeIfWithin(rule)
    }

    /** All occurrences within [from]..[to] (inclusive), at most [limit]. */
    fun occurrences(anchor: LocalDate, rule: RepeatRule, from: LocalDate, to: LocalDate, limit: Int = 1000): List<LocalDate> {
        val out = ArrayList<LocalDate>()
        var d: LocalDate? = if (!anchor.isBefore(from)) anchor.takeIfWithin(rule) else next(anchor, rule, from.minusDays(1))
        while (d != null && !d.isAfter(to) && out.size < limit) {
            out += d
            d = next(anchor, rule, d)
        }
        return out
    }

    private fun nextWeekly(anchor: LocalDate, rule: RepeatRule, after: LocalDate): LocalDate {
        val days = (rule.weekdays.ifEmpty { setOf(anchor.dayOfWeek) }).sortedBy { it.value }
        val anchorWeek = anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val afterWeek = after.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        var weekIndex = ChronoUnit.WEEKS.between(anchorWeek, afterWeek)
        // Align to the first active week (multiple of interval) at or after the week containing `after`.
        if (weekIndex % rule.interval != 0L) weekIndex += rule.interval - weekIndex % rule.interval
        while (true) {
            val weekStart = anchorWeek.plusWeeks(weekIndex)
            for (day in days) {
                val d = weekStart.plusDays((day.value - 1).toLong())
                if (d.isAfter(after) && !d.isBefore(anchor)) return d
            }
            weekIndex += rule.interval
        }
    }

    private fun LocalDate.takeIfWithin(rule: RepeatRule): LocalDate? = if (rule.until != null && isAfter(rule.until)) null else this
}
