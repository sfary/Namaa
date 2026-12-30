package com.sfary.namaa.domain.adhkar

import java.time.LocalDate

/** Period of a dhikr goal. */
enum class GoalSpan { DAY, MONTH, YEAR }

/**
 * State of the tasbeeh counter. Pure and immutable: the data layer stores it, the UI shows it.
 *
 * Reaching [target] completes the round once. The user then restarts (count back to 0) or continues
 * counting past the target ([continued] = true), in which case no further completion is reported
 * until the round is restarted or undone below the target.
 */
data class CounterState(val count: Int = 0, val target: Int = 100, val continued: Boolean = false) {
    init {
        require(count >= 0) { "count must not be negative" }
        require(target in TARGET_RANGE) { "target out of range" }
    }

    /** Adds one. [Tap.completed] is true exactly when this tap reached the target. */
    fun tap(): Tap {
        val next = copy(count = count + 1)
        return Tap(next, completed = !continued && next.count == target)
    }

    /** Removes the last tap; going back below the target re-arms the completion. */
    fun undo(): CounterState {
        val n = (count - 1).coerceAtLeast(0)
        return copy(count = n, continued = continued && n >= target)
    }

    fun restart(): CounterState = copy(count = 0, continued = false)
    fun continuePastTarget(): CounterState = copy(continued = true)

    /** A new target keeps the count; completion is re-armed when the count is below the new target. */
    fun withTarget(newTarget: Int): CounterState = copy(target = newTarget, continued = count >= newTarget && continued)

    val percent: Int get() = DhikrMath.percent(count.toLong(), target.toLong())

    data class Tap(val state: CounterState, val completed: Boolean)

    companion object {
        val PRESETS = listOf(10, 33, 100, 1000)
        val TARGET_RANGE = 1..1_000_000
    }
}

object DhikrMath {
    /** First and last day (inclusive) of the goal period that contains [today]. */
    fun range(span: GoalSpan, today: LocalDate): Pair<LocalDate, LocalDate> = when (span) {
        GoalSpan.DAY -> today to today
        GoalSpan.MONTH -> today.withDayOfMonth(1) to today.withDayOfMonth(today.lengthOfMonth())
        GoalSpan.YEAR -> today.withDayOfYear(1) to today.withDayOfYear(today.lengthOfYear())
    }

    /** Whole percent, capped at 100. */
    fun percent(done: Long, target: Long): Int =
        if (target <= 0) 0 else ((done.coerceAtLeast(0) * 100) / target).coerceAtMost(100).toInt()

    /**
     * Consecutive days on which the daily [target] was met, ending today. If today's target is not
     * met yet, the streak ending yesterday still counts (the day is not over).
     */
    fun streak(countsByDay: Map<LocalDate, Int>, target: Int, today: LocalDate): Int {
        if (target <= 0) return 0
        fun met(d: LocalDate) = (countsByDay[d] ?: 0) >= target
        var day = if (met(today)) today else today.minusDays(1)
        var n = 0
        while (met(day)) { n++; day = day.minusDays(1) }
        return n
    }
}

/** Progress through a list of adhkar where each item has its own number of repetitions. */
object SessionProgress {
    /** Counts above an item's repetitions do not add progress. */
    fun percent(repeats: Map<String, Int>, counts: Map<String, Int>): Int {
        val total = repeats.values.sum().toLong()
        val done = repeats.entries.sumOf { (k, r) -> (counts[k] ?: 0).coerceIn(0, r).toLong() }
        return DhikrMath.percent(done, total)
    }

    fun isComplete(repeats: Map<String, Int>, counts: Map<String, Int>): Boolean =
        repeats.isNotEmpty() && repeats.all { (k, r) -> (counts[k] ?: 0) >= r }

    /** The count after tapping an item: one more, never above its repetitions. */
    fun tap(current: Int, repeats: Int): Int = (current + 1).coerceAtMost(repeats)
}
