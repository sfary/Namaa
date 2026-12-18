package com.sfary.namaa.domain.goals

import java.math.BigDecimal
import java.math.RoundingMode

enum class ProgressMode { MANUAL, TARGET_VALUE, FINANCIAL, MILESTONES, TASKS }

/** Everything that can drive a goal's progress; only the fields of the chosen mode are used. */
data class ProgressInput(
    val mode: ProgressMode,
    val manualPercent: Int = 0,
    val targetValue: Long? = null,
    val currentValue: Long = 0,
    /** Balance of the linked savings account (minor units) for FINANCIAL goals, if one is linked. */
    val linkedBalance: Long? = null,
    val milestonesDone: Int = 0,
    val milestonesTotal: Int = 0,
    val tasksDone: Int = 0,
    val tasksTotal: Int = 0,
    val completed: Boolean = false,
)

object GoalProgress {
    /**
     * Progress 0..100 (floor, so 100 % is shown only when truly reached).
     * - MANUAL: the user's own percentage.
     * - TARGET_VALUE: current / target.
     * - FINANCIAL: linked account balance (or the manually tracked amount when no account is linked) / target amount; negative balances count as 0.
     * - MILESTONES / TASKS: done / total (0 when there are none).
     * A goal marked completed is always 100.
     */
    fun percent(i: ProgressInput): Int {
        if (i.completed) return 100
        val p = when (i.mode) {
            ProgressMode.MANUAL -> i.manualPercent
            ProgressMode.TARGET_VALUE -> ratio(i.currentValue, i.targetValue)
            ProgressMode.FINANCIAL -> ratio((i.linkedBalance ?: i.currentValue).coerceAtLeast(0), i.targetValue)
            ProgressMode.MILESTONES -> ratio(i.milestonesDone.toLong(), i.milestonesTotal.toLong())
            ProgressMode.TASKS -> ratio(i.tasksDone.toLong(), i.tasksTotal.toLong())
        }
        return p.coerceIn(0, 100)
    }

    /** Amount still needed for TARGET_VALUE / FINANCIAL goals (never negative), or null without a target. */
    fun remaining(i: ProgressInput): Long? {
        val target = i.targetValue ?: return null
        val current = if (i.mode == ProgressMode.FINANCIAL) (i.linkedBalance ?: i.currentValue) else i.currentValue
        return (target - current).coerceAtLeast(0)
    }

    private fun ratio(part: Long, whole: Long?): Int {
        if (whole == null || whole <= 0) return 0
        return BigDecimal.valueOf(part).multiply(BigDecimal(100)).divide(BigDecimal.valueOf(whole), 0, RoundingMode.FLOOR).toInt()
    }

    /**
     * Amount to save per month to reach the target by the deadline: remaining / months left
     * (rounded up to the minor unit). Null when there is no target or deadline.
     */
    fun monthlyNeeded(remaining: Long?, monthsLeft: Long): Long? {
        if (remaining == null) return null
        if (remaining == 0L) return 0
        val months = monthsLeft.coerceAtLeast(1)
        return BigDecimal.valueOf(remaining).divide(BigDecimal.valueOf(months), 0, RoundingMode.CEILING).toLong()
    }
}
