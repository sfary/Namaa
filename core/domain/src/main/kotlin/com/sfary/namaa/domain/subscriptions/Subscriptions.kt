package com.sfary.namaa.domain.subscriptions

import com.sfary.namaa.domain.time.Freq
import com.sfary.namaa.domain.time.Recurrence
import com.sfary.namaa.domain.time.RepeatRule
import java.time.LocalDate

/** How often a subscription renews. [perYear] renewals happen in a year. */
enum class Cycle(val perYear: Int, val rule: RepeatRule) {
    WEEKLY(52, RepeatRule(Freq.WEEKLY)),
    MONTHLY(12, RepeatRule(Freq.MONTHLY)),
    QUARTERLY(4, RepeatRule(Freq.MONTHLY, interval = 3)),
    SEMIANNUAL(2, RepeatRule(Freq.MONTHLY, interval = 6)),
    YEARLY(1, RepeatRule(Freq.YEARLY)),
}

/** Yearly and average monthly cost of active subscriptions in one currency (minor units, never converted). */
data class SubscriptionCost(val currency: String, val yearly: Long, val monthly: Long, val count: Int)

object SubscriptionMath {
    /** Cost over a year: the renewal amount times renewals per year. A weekly plan is counted as 52 renewals. */
    fun yearly(amountMinor: Long, cycle: Cycle): Long = Math.multiplyExact(amountMinor, cycle.perYear.toLong())

    /** Average monthly cost: the yearly cost divided by 12, rounded half up to a whole minor unit. */
    fun monthly(amountMinor: Long, cycle: Cycle): Long = (yearly(amountMinor, cycle) * 2 + 12) / 24

    /** Totals per currency, sorted by currency code. Each currency is summed on its own. */
    fun totals(items: List<Triple<Long, String, Cycle>>): List<SubscriptionCost> =
        items.groupBy { it.second }.map { (currency, list) ->
            val yearly = list.sumOf { yearly(it.first, it.third) }
            SubscriptionCost(currency, yearly, list.sumOf { monthly(it.first, it.third) }, list.size)
        }.sortedBy { it.currency }

    /**
     * The renewal after [current]. Dates are computed from the [anchor] (first renewal), so a plan
     * that renews on the 31st falls on the last day of short months and returns to the 31st.
     */
    fun nextRenewal(anchor: LocalDate, cycle: Cycle, current: LocalDate): LocalDate =
        Recurrence.next(anchor, cycle.rule, current) ?: error("subscriptions always repeat")

    /** Every renewal date in [from]..[to]. */
    fun renewalsBetween(anchor: LocalDate, cycle: Cycle, next: LocalDate, from: LocalDate, to: LocalDate, limit: Int = 60): List<LocalDate> {
        val out = mutableListOf<LocalDate>()
        var d = next
        while (!d.isAfter(to) && out.size < limit) {
            if (!d.isBefore(from)) out += d
            d = nextRenewal(anchor, cycle, d)
        }
        return out
    }
}
