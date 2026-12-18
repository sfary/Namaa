package com.sfary.namaa.domain.projects

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

object ProjectProgress {
    /**
     * AUTO progress counts every milestone and every top-level task as one unit of work:
     * (done milestones + done tasks) / (all milestones + all tasks), floored. MANUAL uses the user's
     * percentage. A completed project is always 100.
     */
    fun percent(manualMode: Boolean, manual: Int, milestonesDone: Int, milestonesTotal: Int, tasksDone: Int, tasksTotal: Int, completed: Boolean): Int {
        if (completed) return 100
        if (manualMode) return manual.coerceIn(0, 100)
        val total = milestonesTotal + tasksTotal
        if (total == 0) return 0
        return ((milestonesDone + tasksDone) * 100 / total).coerceIn(0, 100)
    }

    /** Budget use: spent / budget in percent (null without a budget). */
    fun budgetUsed(spent: Long, budget: Long?): Int? {
        if (budget == null || budget <= 0) return null
        return BigDecimal.valueOf(spent).multiply(BigDecimal(100)).divide(BigDecimal.valueOf(budget), 0, RoundingMode.HALF_EVEN).toInt()
    }

    fun isOverdue(expectedEnd: LocalDate?, completed: Boolean, today: LocalDate) = !completed && expectedEnd != null && expectedEnd.isBefore(today)
}

data class OwnershipCost(val purchase: Long, val maintenance: Long, val repairs: Long, val otherExpenses: Long) {
    val total: Long get() = Math.addExact(Math.addExact(purchase, maintenance), Math.addExact(repairs, otherExpenses))
    /** Loss of value: purchase − current value (null when no current value is known). */
    fun depreciation(currentValue: Long?): Long? = currentValue?.let { purchase - it }
}

object Ownership {
    data class MaintenanceCost(val cost: Long, val isRepair: Boolean, val transactionId: Long?)

    /**
     * Total cost of owning an asset = purchase value + maintenance + repairs + other expenses linked
     * to the asset. Expenses that were recorded through a maintenance entry are counted once.
     */
    fun cost(purchase: Long, records: List<MaintenanceCost>, linkedExpenses: Map<Long, Long>): OwnershipCost {
        val viaRecords = records.mapNotNull { it.transactionId }.toSet()
        return OwnershipCost(
            purchase = purchase,
            maintenance = records.filter { !it.isRepair }.sumOf { it.cost },
            repairs = records.filter { it.isRepair }.sumOf { it.cost },
            otherExpenses = linkedExpenses.filterKeys { it !in viaRecords }.values.sum(),
        )
    }

    /** Next maintenance after a service on [serviceDate] with an interval in months. */
    fun nextMaintenance(serviceDate: LocalDate, intervalMonths: Int?): LocalDate? = intervalMonths?.takeIf { it > 0 }?.let { serviceDate.plusMonths(it.toLong()) }

    fun warrantyActive(warrantyUntil: LocalDate?, today: LocalDate) = warrantyUntil != null && !warrantyUntil.isBefore(today)
}
