package com.sfary.namaa.domain.medications

import com.sfary.namaa.domain.time.RepeatRule
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * When a medicine is taken: [times] each day on [days] (empty = every day), from [start] to [end].
 * Only reminders and home stock are handled; nothing here gives medical advice.
 */
data class DoseSchedule(
    val times: List<LocalTime>,
    val days: Set<DayOfWeek> = emptySet(),
    val start: LocalDate,
    val end: LocalDate? = null,
) {
    init { require(times.isNotEmpty()) { "at least one time" } }

    fun takenOn(date: LocalDate): Boolean =
        !date.isBefore(start) && (end == null || !date.isAfter(end)) && (days.isEmpty() || date.dayOfWeek in days)

    /** Every dose time from [from] to [to] (inclusive dates), in order. */
    fun doses(from: LocalDate, to: LocalDate): List<LocalDateTime> =
        generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }
            .filter(::takenOn)
            .flatMap { d -> times.sorted().asSequence().map { d.atTime(it) } }
            .toList()

    /** Average doses per day over a week (3 times on 2 days a week = 6/7). */
    val dosesPerDay: Double get() = times.size * (if (days.isEmpty()) 7 else days.size) / 7.0

    companion object {
        fun timesFromText(text: String): List<LocalTime> =
            text.split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it in 0 until 24 * 60 }.distinct().sorted().map { LocalTime.of(it / 60, it % 60) }
        fun timesToText(times: List<LocalTime>): String = times.map { it.hour * 60 + it.minute }.distinct().sorted().joinToString(",")
        fun daysFromMask(mask: Int): Set<DayOfWeek> = RepeatRule.daysOf(mask)
        fun daysToMask(days: Set<DayOfWeek>): Int = RepeatRule.maskOf(days)
    }
}

object Stock {
    /** Whole days the stock lasts at the scheduled rate, or null when nothing is scheduled. */
    fun daysLeft(units: Int, unitsPerDose: Int, dosesPerDay: Double): Int? {
        if (dosesPerDay <= 0.0 || unitsPerDose <= 0) return null
        return (units.coerceAtLeast(0) / (unitsPerDose * dosesPerDay)).toInt()
    }

    /** Low when the stock does not cover one more dose, or lasts fewer than [lowDays] days. */
    fun isLow(units: Int, unitsPerDose: Int, dosesPerDay: Double, lowDays: Int): Boolean {
        if (units < unitsPerDose) return true
        val left = daysLeft(units, unitsPerDose, dosesPerDay) ?: return false
        return left < lowDays
    }

    /** Stock after taking a dose (never negative) and after undoing it. */
    fun afterDose(units: Int, unitsPerDose: Int): Int = (units - unitsPerDose).coerceAtLeast(0)
    fun afterUndo(units: Int, unitsPerDose: Int): Int = units + unitsPerDose
}
