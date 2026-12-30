package com.sfary.namaa.domain.family

import java.time.LocalDate
import java.time.temporal.ChronoUnit

object Occasions {
    /**
     * The next time a dated occasion happens on or after [today]. Yearly occasions repeat on the
     * same day and month; 29 February is kept on 28 February in years without it. A one-time
     * occasion happens only on [date] (null once it has passed).
     */
    fun next(date: LocalDate, today: LocalDate, yearly: Boolean = true): LocalDate? {
        if (!yearly) return date.takeIf { !it.isBefore(today) }
        if (!date.isBefore(today)) return date
        var year = today.year
        while (true) {
            val candidate = onYear(date, year)
            if (!candidate.isBefore(today)) return candidate
            year++
        }
    }

    /** The occasion's day in [year] (29 Feb → 28 Feb in non-leap years). */
    fun onYear(date: LocalDate, year: Int): LocalDate =
        date.withYear(year) // java.time already maps 29 Feb to 28 Feb in non-leap years

    /** Which anniversary [on] is (a birthday's age, a wedding's year count); 0 on the original date. */
    fun years(date: LocalDate, on: LocalDate): Int = ChronoUnit.YEARS.between(date, on).toInt().coerceAtLeast(0).let {
        // between() counts full years; on an anniversary moved from 29 Feb to 28 Feb it is one short.
        if (date.monthValue == 2 && date.dayOfMonth == 29 && on.monthValue == 2 && on.dayOfMonth == 28 && !on.isLeapYear) it + 1 else it
    }

    fun daysUntil(today: LocalDate, on: LocalDate): Long = ChronoUnit.DAYS.between(today, on)
}
