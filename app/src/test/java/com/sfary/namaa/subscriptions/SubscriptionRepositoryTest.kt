package com.sfary.namaa.subscriptions

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sfary.namaa.data.db.entity.AccountEntity
import com.sfary.namaa.data.db.entity.AccountType
import com.sfary.namaa.data.db.entity.CategoryKind
import com.sfary.namaa.data.db.entity.SubscriptionEntity
import com.sfary.namaa.data.db.entity.SubscriptionStatus
import com.sfary.namaa.data.repo.ValidationException
import com.sfary.namaa.data.settings.AppSettings
import com.sfary.namaa.domain.subscriptions.Cycle
import com.sfary.namaa.domain.subscriptions.SubscriptionCost
import com.sfary.namaa.reminders.ReminderPlanner
import com.sfary.namaa.testing.TestNamaaApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@Config(application = TestNamaaApp::class, qualifiers = "en")
class SubscriptionRepositoryTest {
    private val app = ApplicationProvider.getApplicationContext<TestNamaaApp>()
    private val c = app.testContainer
    private val repo = c.subscriptionRepository
    private val fin = c.financeRepository

    private fun sub(name: String, amount: Long, cycle: Cycle, next: LocalDate, account: Long? = null, currency: String = "USD", status: SubscriptionStatus = SubscriptionStatus.ACTIVE) =
        SubscriptionEntity(name = name, amountMinor = amount, currency = currency, cycle = cycle, anchorDate = next, nextRenewal = next, accountId = account, status = status, createdAt = 0, updatedAt = 0)

    @Test fun validationAndAccountCurrency() = runBlocking {
        val sar = fin.saveAccount(AccountEntity(name = "Al Rajhi", type = AccountType.BANK, currency = "SAR", createdAt = 0, updatedAt = 0))
        try { repo.save(sub(" ", 100, Cycle.MONTHLY, LocalDate.of(2027, 1, 5))); fail() } catch (_: ValidationException) {}
        try { repo.save(sub("App", 0, Cycle.MONTHLY, LocalDate.of(2027, 1, 5))); fail() } catch (_: ValidationException) {}
        try { repo.save(sub("App", 100, Cycle.MONTHLY, LocalDate.of(2027, 1, 5), currency = "XXQ")); fail() } catch (_: ValidationException) {}
        try { repo.save(sub("App", 100, Cycle.MONTHLY, LocalDate.of(2027, 1, 5)).copy(remindDaysBefore = 99)); fail() } catch (_: ValidationException) {}
        val income = fin.observeCategories(CategoryKind.INCOME).first().first().id
        try { repo.save(sub("App", 100, Cycle.MONTHLY, LocalDate.of(2027, 1, 5)).copy(categoryId = income)); fail() } catch (_: ValidationException) {}
        // Linking an account makes the subscription use that account's currency.
        val id = repo.save(sub("  Internet  ", 25_000, Cycle.MONTHLY, LocalDate.of(2027, 1, 5), account = sar, currency = "USD"))
        val saved = repo.get(id)!!
        assertEquals("Internet", saved.name)
        assertEquals("SAR", saved.currency)
        assertEquals(LocalDate.of(2027, 1, 5), saved.anchorDate)
    }

    @Test fun renewalRecordsAnExpenseAndMovesToTheNextDateWithoutDrift() = runBlocking {
        val acc = fin.saveAccount(AccountEntity(name = "Bank", type = AccountType.BANK, currency = "USD", openingBalanceMinor = 100_000, createdAt = 0, updatedAt = 0))
        val id = repo.save(sub("Music", 1_099, Cycle.MONTHLY, LocalDate.of(2027, 1, 31), account = acc))
        assertEquals(LocalDate.of(2027, 2, 28), repo.renew(id, recordExpense = true))
        assertEquals(LocalDate.of(2027, 3, 31), repo.renew(id, recordExpense = true)) // back to the 31st
        assertEquals(LocalDate.of(2027, 4, 30), repo.renew(id, recordExpense = false))
        assertEquals(100_000L - 2 * 1_099, fin.observeAccounts().first().single().balance)
        val history = repo.observeRenewals(id).first()
        assertEquals(3, history.size)
        assertEquals(listOf(false, true, true), history.map { it.transactionId != null }) // newest first
        assertEquals(LocalDate.of(2027, 3, 31), history.first().date)
        // Deleting the subscription keeps the expenses already recorded.
        repo.delete(id)
        assertNull(repo.get(id))
        assertEquals(100_000L - 2 * 1_099, fin.observeAccounts().first().single().balance)
    }

    @Test fun movingTheRenewalDateStartsANewSchedule() = runBlocking {
        val id = repo.save(sub("Cloud", 300, Cycle.MONTHLY, LocalDate.of(2027, 1, 31)))
        repo.save(repo.get(id)!!.copy(nextRenewal = LocalDate.of(2027, 2, 10)))
        assertEquals(LocalDate.of(2027, 2, 10), repo.get(id)!!.anchorDate)
        assertEquals(LocalDate.of(2027, 3, 10), repo.renew(id, recordExpense = false))
    }

    @Test fun totalsCountOnlyActiveSubscriptionsPerCurrency() = runBlocking {
        repo.save(sub("A", 1_000, Cycle.MONTHLY, LocalDate.of(2027, 1, 1)))
        repo.save(sub("B", 12_000, Cycle.YEARLY, LocalDate.of(2027, 6, 1)))
        repo.save(sub("C", 50_000, Cycle.QUARTERLY, LocalDate.of(2027, 2, 1), currency = "SAR"))
        val paused = repo.save(sub("D", 9_999, Cycle.MONTHLY, LocalDate.of(2027, 1, 1)))
        repo.setStatus(paused, SubscriptionStatus.PAUSED)
        repo.save(sub("E", 9_999, Cycle.MONTHLY, LocalDate.of(2027, 1, 1), status = SubscriptionStatus.CANCELLED))
        assertEquals(listOf(SubscriptionCost("SAR", 200_000, 16_667, 1), SubscriptionCost("USD", 24_000, 2_000, 2)), repo.observeTotals().first())
    }

    @Test fun remindersBeforeRenewalAndTrialEnd() = runBlocking {
        val today = c.time.today()
        val now = today.atTime(0, 1)
        val id = repo.save(sub("Video", 500, Cycle.WEEKLY, today.plusDays(4)).copy(remindDaysBefore = 2, trialEndsOn = today.plusDays(3)))
        repo.save(sub("Old", 500, Cycle.WEEKLY, today.plusDays(4), status = SubscriptionStatus.CANCELLED))
        val plan = ReminderPlanner(app) { c.database }.plan(now, AppSettings(defaultReminderMinutes = 9 * 60)).associateBy { it.key }
        assertEquals(today.plusDays(2).atTime(9, 0), plan.getValue("sub:$id:${today.plusDays(4)}").at)
        assertEquals(today.plusDays(9).atTime(9, 0), plan.getValue("sub:$id:${today.plusDays(11)}").at) // weekly: the next one too
        assertEquals(today.plusDays(2).atTime(9, 0), plan.getValue("trial:$id:${today.plusDays(3)}").at)
        assertTrue(plan.getValue("sub:$id:${today.plusDays(4)}").deepLink.endsWith("subscription/$id"))
        assertEquals(2, plan.keys.count { it.startsWith("sub:") }) // cancelled subscriptions are silent
        val silent = ReminderPlanner(app) { c.database }.plan(now, AppSettings(notifyFinance = false))
        assertFalse(silent.any { it.key.startsWith("sub:") || it.key.startsWith("trial:") })
    }
}
