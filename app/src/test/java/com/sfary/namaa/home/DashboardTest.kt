package com.sfary.namaa.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sfary.namaa.data.db.entity.AccountEntity
import com.sfary.namaa.data.db.entity.AccountType
import com.sfary.namaa.data.db.entity.DocumentCategory
import com.sfary.namaa.data.db.entity.DocumentEntity
import com.sfary.namaa.data.db.entity.Frequency
import com.sfary.namaa.data.db.entity.GoalCategory
import com.sfary.namaa.data.db.entity.GoalEntity
import com.sfary.namaa.data.db.entity.GoalStatus
import com.sfary.namaa.data.db.entity.ReviewEntity
import com.sfary.namaa.data.db.entity.ReviewPeriod
import com.sfary.namaa.data.db.entity.ScheduledTransactionEntity
import com.sfary.namaa.data.db.entity.TaskEntity
import com.sfary.namaa.data.db.entity.TxType
import com.sfary.namaa.data.repo.TransactionInput
import com.sfary.namaa.domain.time.Periods
import com.sfary.namaa.testing.TestNamaaApp
import com.sfary.namaa.testing.waitForTag
import com.sfary.namaa.testing.TestRoot
import com.sfary.namaa.ui.home.dashboardFlow
import com.sfary.namaa.ui.navigation.NamaaRoot
import com.sfary.namaa.ui.theme.NamaaTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** AT-021: every dashboard figure equals an independent SQL query over the same database. */
@RunWith(AndroidJUnit4::class)
@Config(application = TestNamaaApp::class, qualifiers = "en")
class DashboardTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val c = ApplicationProvider.getApplicationContext<TestNamaaApp>().testContainer
    private val today = LocalDate.now()

    private fun sqlLong(q: String, vararg args: Any): Long = c.database.openHelper.readableDatabase.query(q, args).use { it.moveToFirst(); it.getLong(0) }

    private fun seed() = runBlocking {
        c.settingsRepository.update { it.copy(primaryCurrency = "USD", currencyInitialized = true) }
        val fin = c.financeRepository
        val cash = fin.saveAccount(AccountEntity(name = "Cash", type = AccountType.CASH, currency = "USD", openingBalanceMinor = 50_000, createdAt = 0, updatedAt = 0))
        val bank = fin.saveAccount(AccountEntity(name = "Bank", type = AccountType.BANK, currency = "USD", openingBalanceMinor = 300_000, createdAt = 0, updatedAt = 0))
        val wallet = fin.saveAccount(AccountEntity(name = "Wallet", type = AccountType.EWALLET, currency = "EUR", openingBalanceMinor = 10_000, createdAt = 0, updatedAt = 0))
        val food = c.database.financeDao().categoryByKey("food")!!.id
        fin.saveTransaction(TransactionInput(type = TxType.INCOME, amountMinor = 420_000, accountId = bank, date = today.withDayOfMonth(1)))
        fin.saveTransaction(TransactionInput(type = TxType.EXPENSE, amountMinor = 12_345, accountId = cash, date = today, categoryId = food))
        fin.saveTransaction(TransactionInput(type = TxType.TRANSFER, amountMinor = 40_000, accountId = bank, toAccountId = cash, date = today))
        fin.saveTransaction(TransactionInput(type = TxType.EXPENSE, amountMinor = 2_500, accountId = wallet, date = today))
        fin.saveTransaction(TransactionInput(type = TxType.EXPENSE, amountMinor = 7_000, accountId = cash, date = today.minusMonths(1))) // last month
        fin.saveScheduled(ScheduledTransactionEntity(title = "Internet", type = TxType.EXPENSE, amountMinor = 3_000, currency = "USD", accountId = bank, frequency = Frequency.MONTHLY,
            nextDueDate = today.plusDays(3), createdAt = 0, updatedAt = 0))
        val p = c.planningRepository
        p.saveGoal(GoalEntity(title = "Emergency fund", category = GoalCategory.FINANCIAL, startDate = today, createdAt = 0, updatedAt = 0))
        p.saveGoal(GoalEntity(title = "Done goal", category = GoalCategory.PERSONAL, startDate = today, status = GoalStatus.COMPLETED, createdAt = 0, updatedAt = 0))
        p.saveTask(TaskEntity(title = "Overdue", dueDate = today.minusDays(1), createdAt = 0, updatedAt = 0))
        p.saveTask(TaskEntity(title = "Today", dueDate = today, createdAt = 0, updatedAt = 0))
        p.saveTask(TaskEntity(title = "Later", dueDate = today.plusDays(4), createdAt = 0, updatedAt = 0))
        c.vaultRepository.saveDocument(DocumentEntity(title = "Passport", category = DocumentCategory.PERSONAL_ID, expiryDate = today.plusDays(10), createdAt = 0, updatedAt = 0))
        c.vaultRepository.saveDocument(DocumentEntity(title = "Old ID", category = DocumentCategory.PERSONAL_ID, expiryDate = today.plusDays(90), createdAt = 0, updatedAt = 0))
    }

    @Test fun dashboardMatchesIndependentSql() = runBlocking {
        seed()
        val s = dashboardFlow(c, today).first()
        val month = Periods.month(today)
        val balanceSql = """SELECT SUM(a.openingBalanceMinor
            + COALESCE((SELECT SUM(CASE WHEN t.type='INCOME' THEN t.amountMinor ELSE -t.amountMinor END) FROM transactions t WHERE t.accountId=a.id),0)
            + COALESCE((SELECT SUM(COALESCE(t.toAmountMinor,t.amountMinor)) FROM transactions t WHERE t.type='TRANSFER' AND t.toAccountId=a.id),0)) FROM accounts a WHERE a.currency=?"""
        assertEquals(sqlLong(balanceSql, "USD"), s.balances.getValue("USD"))
        assertEquals(sqlLong(balanceSql, "EUR"), s.balances.getValue("EUR"))
        // Hand check: USD = 500 + 3,000 + 4,200 − 123.45 − 70 = 7,506.55
        assertEquals(750_655L, s.balances.getValue("USD"))
        val incomeSql = "SELECT COALESCE(SUM(amountMinor),0) FROM transactions WHERE type='INCOME' AND currency=? AND date BETWEEN ? AND ?"
        val expenseSql = "SELECT COALESCE(SUM(amountMinor),0) FROM transactions WHERE type='EXPENSE' AND currency=? AND date BETWEEN ? AND ?"
        val usd = s.monthTotals.single { it.currency == "USD" }
        assertEquals(sqlLong(incomeSql, "USD", month.start.toEpochDay(), month.end.toEpochDay()), usd.income)
        assertEquals(sqlLong(expenseSql, "USD", month.start.toEpochDay(), month.end.toEpochDay()), usd.expense)
        assertEquals(12_345L, usd.expense) // transfer and last month excluded
        assertEquals(sqlLong("SELECT COUNT(*) FROM goals WHERE status IN ('ACTIVE','NOT_STARTED')"), s.goals.size.toLong())
        assertEquals(sqlLong("SELECT COUNT(*) FROM tasks WHERE isDone=0 AND parentId IS NULL AND dueDate <= ?", today.toEpochDay()), s.tasksToday.size.toLong())
        assertEquals(listOf("Overdue", "Today"), s.tasksToday.map { it.task.title })
        assertEquals(sqlLong("SELECT COUNT(*) FROM scheduled_transactions WHERE isActive=1 AND type='EXPENSE' AND nextDueDate <= ?", today.plusDays(14).toEpochDay()), s.bills.size.toLong())
        assertEquals(sqlLong("SELECT COUNT(*) FROM documents WHERE expiryDate <= ?", today.plusDays(30).toEpochDay()), s.documents.size.toLong())
        assertEquals(listOf("Passport"), s.documents.map { it.document.title })
    }

    @Test fun dashboardShowsTheSameFiguresOnScreen() {
        seed()
        rule.setContent { TestRoot() }
        rule.waitForTag("dash_balance_USD")
        rule.onNodeWithText("7,506.55 USD").performScrollTo().assertIsDisplayed()
        rule.onNodeWithTag("dash_expense_USD", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("123.45 USD").performScrollTo().assertIsDisplayed()
    }

    @Test fun hiddenCardsAreNotShown() {
        seed()
        runBlocking { c.settingsRepository.update { it.copy(hiddenDashboardCards = setOf(com.sfary.namaa.data.settings.DashboardCard.FINANCE)) } }
        rule.setContent { TestRoot() }
        rule.waitForTag("card_goals")
        assertEquals(0, rule.onAllNodes(androidx.compose.ui.test.hasTestTag("card_finance")).fetchSemanticsNodes().size)
    }

    @Test fun periodSummaryAndReviewUpsert() = runBlocking {
        seed()
        val t = c.planningRepository.observeTasksFor().first().first { it.task.title == "Today" }.task.id
        c.planningRepository.completeTask(t)
        val week = Periods.week(today, java.time.DayOfWeek.MONDAY)
        val summary = c.reportsRepository.observeSummary(week).first()
        assertEquals(1, summary.tasksCompleted)
        val start = Periods.month(today).start
        val id1 = c.reportsRepository.saveReview(ReviewEntity(periodType = ReviewPeriod.MONTHLY, periodStart = start, wins = "Saved money", mood = 9, createdAt = 0, updatedAt = 0))
        val id2 = c.reportsRepository.saveReview(ReviewEntity(periodType = ReviewPeriod.MONTHLY, periodStart = start, wins = "Saved more", createdAt = 0, updatedAt = 0))
        assertEquals(id1, id2) // one review per period
        val r = c.reportsRepository.review(ReviewPeriod.MONTHLY, start)!!
        assertEquals("Saved more", r.wins)
        assertEquals(1, c.reportsRepository.observeReviews().first().size)
    }
}
