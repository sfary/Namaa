package com.sfary.namaa.domain

import com.sfary.namaa.domain.subscriptions.Cycle
import com.sfary.namaa.domain.subscriptions.SubscriptionCost
import com.sfary.namaa.domain.subscriptions.SubscriptionMath
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class SubscriptionsTest {
    private fun d(day: Int, month: Int, year: Int = 2027) = LocalDate.of(year, month, day)

    @Test fun yearlyCostUsesRenewalsPerYear() {
        assertEquals(11_988, SubscriptionMath.yearly(999, Cycle.MONTHLY))
        assertEquals(5_200, SubscriptionMath.yearly(100, Cycle.WEEKLY))
        assertEquals(12_000, SubscriptionMath.yearly(3_000, Cycle.QUARTERLY))
        assertEquals(10_000, SubscriptionMath.yearly(5_000, Cycle.SEMIANNUAL))
        assertEquals(4_999, SubscriptionMath.yearly(4_999, Cycle.YEARLY))
    }

    @Test fun monthlyCostIsTheYearlyCostOverTwelveRoundedHalfUp() {
        assertEquals(999, SubscriptionMath.monthly(999, Cycle.MONTHLY))
        assertEquals(417, SubscriptionMath.monthly(5_000, Cycle.YEARLY))   // 416.67
        assertEquals(433, SubscriptionMath.monthly(100, Cycle.WEEKLY))     // 5200 / 12 = 433.33
        assertEquals(1, SubscriptionMath.monthly(6, Cycle.YEARLY))         // 0.5 → 1
        assertEquals(0, SubscriptionMath.monthly(5, Cycle.YEARLY))         // 0.42 → 0
    }

    @Test fun totalsNeverMixCurrencies() {
        val totals = SubscriptionMath.totals(
            listOf(Triple(1_000L, "USD", Cycle.MONTHLY), Triple(12_000L, "USD", Cycle.YEARLY), Triple(50_000L, "SAR", Cycle.QUARTERLY)),
        )
        assertEquals(listOf(SubscriptionCost("SAR", 200_000, 16_667, 1), SubscriptionCost("USD", 24_000, 2_000, 2)), totals)
    }

    @Test fun monthEndRenewalsDoNotDrift() {
        val anchor = d(31, 1)
        val feb = SubscriptionMath.nextRenewal(anchor, Cycle.MONTHLY, anchor)
        assertEquals(d(28, 2), feb)
        assertEquals(d(31, 3), SubscriptionMath.nextRenewal(anchor, Cycle.MONTHLY, feb))
        assertEquals(d(30, 4), SubscriptionMath.nextRenewal(anchor, Cycle.QUARTERLY, anchor))
        assertEquals(d(28, 2, 2029), SubscriptionMath.nextRenewal(d(29, 2, 2028), Cycle.YEARLY, d(29, 2, 2028)))
        assertEquals(d(14, 1), SubscriptionMath.nextRenewal(d(7, 1), Cycle.WEEKLY, d(7, 1)))
    }

    @Test fun renewalsBetweenListsEveryDateInTheWindow() {
        val dates = SubscriptionMath.renewalsBetween(d(1, 1), Cycle.WEEKLY, d(8, 1), d(10, 1), d(31, 1))
        assertEquals(listOf(d(15, 1), d(22, 1), d(29, 1)), dates)
    }
}
