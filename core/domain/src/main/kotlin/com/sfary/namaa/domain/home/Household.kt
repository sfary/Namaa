package com.sfary.namaa.domain.home

import com.sfary.namaa.domain.time.Freq
import com.sfary.namaa.domain.time.Recurrence
import com.sfary.namaa.domain.time.RepeatRule
import java.time.LocalDate

enum class ChoreFreq(val freq: Freq) { DAILY(Freq.DAILY), WEEKLY(Freq.WEEKLY), MONTHLY(Freq.MONTHLY) }

object Chores {
    fun rule(freq: ChoreFreq, interval: Int): RepeatRule = RepeatRule(freq.freq, interval.coerceAtLeast(1))

    /**
     * When the chore is due next after being done on [doneOn]. Occurrences missed while it was
     * overdue are skipped: the next date is the first one after both the current due date and the
     * day it was done. Dates follow the [anchor], so monthly chores on the 31st do not drift.
     */
    fun nextDue(anchor: LocalDate, freq: ChoreFreq, interval: Int, due: LocalDate, doneOn: LocalDate): LocalDate {
        val after = if (doneOn.isAfter(due)) doneOn else due
        return Recurrence.next(anchor, rule(freq, interval), after) ?: error("chores always repeat")
    }

    /** Position of the next person in the rotation, or null when nobody is assigned. */
    fun nextInRotation(index: Int, count: Int): Int? = if (count <= 0) null else (index + 1).mod(count)

    /** The assignee at [index], tolerating a list that became shorter. */
    fun <T> assignee(list: List<T>, index: Int): T? = if (list.isEmpty()) null else list[index.mod(list.size)]

    fun idsFromText(text: String): List<Long> = text.split(',').mapNotNull { it.trim().toLongOrNull() }.distinct()
    fun idsToText(ids: List<Long>): String = ids.distinct().joinToString(",")
}

object Shopping {
    /** Estimated cost per currency of the given (price, currency) pairs; items without a price are left out. */
    fun totals(items: List<Pair<Long?, String?>>): Map<String, Long> =
        items.mapNotNull { (p, c) -> if (p != null && c != null) c to p else null }.groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }.toSortedMap()
}
