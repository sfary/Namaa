package com.sfary.namaa.finance

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sfary.namaa.R
import com.sfary.namaa.data.db.dao.CurrencyTotals
import com.sfary.namaa.data.db.entity.AccountEntity
import com.sfary.namaa.data.db.entity.AccountType
import com.sfary.namaa.data.db.entity.AssetEntity
import com.sfary.namaa.data.db.entity.AssetType
import com.sfary.namaa.data.db.entity.BudgetEntity
import com.sfary.namaa.data.db.entity.BudgetPeriod
import com.sfary.namaa.data.db.entity.CategoryKind
import com.sfary.namaa.data.db.entity.DebtDirection
import com.sfary.namaa.data.db.entity.DebtEntity
import com.sfary.namaa.data.db.entity.Frequency
import com.sfary.namaa.data.db.entity.ScheduledTransactionEntity
import com.sfary.namaa.data.db.entity.TxType
import com.sfary.namaa.data.repo.FinanceRepository
import com.sfary.namaa.data.repo.TransactionInput
import com.sfary.namaa.data.repo.ValidationException
import com.sfary.namaa.domain.finance.BudgetLevel
import com.sfary.namaa.domain.finance.BudgetStatus
import com.sfary.namaa.domain.finance.Finance
import com.sfary.namaa.domain.finance.Tx
import com.sfary.namaa.domain.finance.TxKind
import com.sfary.namaa.domain.time.Periods
import com.sfary.namaa.testing.TestNamaaApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/**
 * AT-005..AT-008 through the real repository and SQL. The scenario and expected figures are the same
 * hand-computed ones as the domain FinanceTest, so the SQL path is checked against paper values and
 * against the independent domain implementation.
 */
@RunWith(AndroidJUnit4::class)
@Config(application = TestNamaaApp::class)
class FinanceRepositoryTest {
    private val container = ApplicationProvider.getApplicationContext<TestNamaaApp>().testContainer
    private val repo: FinanceRepository = container.financeRepository
    private fun d(day: Int, month: Int = 12, year: Int = 2026) = LocalDate.of(year, month, day)
    private var cash = 0L; private var bank = 0L; private var savings = 0L; private var wallet = 0L
    private var food = 0L; private var housing = 0L; private var salary = 0L; private var bonus = 0L

    private fun acct(name: String, type: AccountType, cur: String, opening: Long) = runBlocking {
        repo.saveAccount(AccountEntity(name = name, type = type, currency = cur, openingBalanceMinor = opening, createdAt = 0, updatedAt = 0))
    }
    private suspend fun cat(key: String) = container.database.financeDao().categoryByKey(key)!!.id
    private suspend fun balances() = repo.accounts().associate { it.account.id to it.balance }

    @Before fun scenario() = runBlocking {
        cash = acct("Cash", AccountType.CASH, "USD", 10_000)
        bank = acct("Bank", AccountType.BANK, "USD", 200_000)
        savings = acct("Savings", AccountType.SAVINGS, "USD", 0)
        wallet = acct("Wallet", AccountType.EWALLET, "SAR", 5_000)
        food = cat("food"); housing = cat("housing"); salary = cat("salary"); bonus = cat("bonus")
        fun i(type: TxType, amount: Long, account: Long, date: LocalDate, category: Long? = null, to: Long? = null, toAmount: Long? = null) =
            TransactionInput(type = type, amountMinor = amount, accountId = account, date = date, categoryId = category, toAccountId = to, toAmountMinor = toAmount)
        listOf(
            i(TxType.INCOME, 350_000, bank, d(1), salary),
            i(TxType.EXPENSE, 8_540, cash, d(2), food),
            i(TxType.TRANSFER, 30_000, bank, d(3), to = cash),
            i(TxType.EXPENSE, 120_000, bank, d(5), housing),
            i(TxType.TRANSFER, 50_000, bank, d(10), to = savings),
            i(TxType.EXPENSE, 1_460, cash, d(12), food),
            i(TxType.INCOME, 25_000, bank, d(15), bonus),
            i(TxType.EXPENSE, 2_000, wallet, d(20), food),
            i(TxType.EXPENSE, 4_000, cash, d(30, 11), food),
            i(TxType.TRANSFER, 10_000, bank, d(31), to = wallet, toAmount = 37_500),
        ).forEach { repo.saveTransaction(it) }
    }

    @Test fun balancesMatchHandComputedValues() = runBlocking {
        val b = balances()
        assertEquals(26_000L, b[cash]); assertEquals(365_000L, b[bank]); assertEquals(50_000L, b[savings]); assertEquals(40_500L, b[wallet])
        // Balance as of a past date (Dec 4) for Cash: 274.60
        val asOf = container.database.financeDao().accounts(asOf = d(4)).associate { it.account.id to it.balance }
        assertEquals(27_460L, asOf[cash])
    }

    @Test fun sqlAgreesWithDomainReference() = runBlocking {
        val rows = repo.observeTransactions().first()
        val txs = rows.map { Tx(TxKind.valueOf(it.type.name), it.amountMinor, it.currency, it.accountId, it.date, it.categoryId, it.toAccountId, it.toAmountMinor) }
        repo.accounts().forEach { a -> assertEquals(a.account.name, Finance.balance(a.account.id, a.account.openingBalanceMinor, txs), a.balance) }
        val dec = Periods.month(d(1))
        val domainTotals = Finance.incomeExpense(txs, dec)
        repo.totals(dec).forEach { t -> assertEquals(domainTotals[t.currency]!!.income, t.income); assertEquals(domainTotals[t.currency]!!.expense, t.expense) }
    }

    @Test fun monthlyTotalsExcludeTransfersAndOtherMonths() = runBlocking {
        assertEquals(listOf(CurrencyTotals("SAR", 0, 2_000), CurrencyTotals("USD", 375_000, 130_000)), repo.totals(Periods.month(d(1))))
        assertEquals(listOf(CurrencyTotals("USD", 0, 4_000)), repo.totals(Periods.month(d(1, 11))))
        val byCat = repo.observeByCategory(TxType.EXPENSE, "USD", Periods.month(d(1))).first().associate { it.categoryId to it.total }
        assertEquals(mapOf(housing to 120_000L, food to 10_000L), byCat)
        // Monthly trend buckets
        val months = repo.observeMonthly(Periods.year(d(1))).first().filter { it.currency == "USD" }.associate { it.month to (it.income to it.expense) }
        assertEquals(mapOf("2026-11" to (0L to 4_000L), "2026-12" to (375_000L to 130_000L)), months)
    }

    @Test fun budgetsUseOnlyExpensesOfTheirCurrencyCategoryAndPeriod() = runBlocking {
        val foodBudget = repo.saveBudget(BudgetEntity(name = "Food", period = BudgetPeriod.MONTHLY, categoryId = food, amountMinor = 12_000, currency = "USD", alertPercent = 80, createdAt = 0, updatedAt = 0))
        val all = repo.saveBudget(BudgetEntity(name = "All", period = BudgetPeriod.MONTHLY, amountMinor = 100_000, currency = "USD", createdAt = 0, updatedAt = 0))
        val annualFood = repo.saveBudget(BudgetEntity(name = "Food year", period = BudgetPeriod.ANNUAL, categoryId = food, amountMinor = 100_000, currency = "USD", createdAt = 0, updatedAt = 0))
        val budgets = repo.activeBudgets(d(18)).associateBy { it.budget.id }
        assertEquals(10_000L, budgets[foodBudget]!!.actual)       // 85.40 + 14.60, SAR and November excluded
        assertEquals(130_000L, budgets[all]!!.actual)             // all USD December expenses, transfers excluded
        assertEquals(14_000L, budgets[annualFood]!!.actual)       // November 40.00 + December 100.00
        assertEquals(BudgetLevel.WARNING, BudgetStatus(12_000, 10_000, 80).level)
        assertEquals(BudgetLevel.EXCEEDED, BudgetStatus(100_000, budgets[all]!!.actual, 80).level)
    }

    @Test fun validationRules() = runBlocking {
        suspend fun expectError(res: Int, block: suspend () -> Unit) {
            try { block(); fail("expected validation error") } catch (e: ValidationException) { assertEquals(res, e.messageRes) }
        }
        expectError(R.string.fin_error_amount) { repo.saveTransaction(TransactionInput(type = TxType.EXPENSE, amountMinor = 0, accountId = cash, date = d(1))) }
        expectError(R.string.fin_error_same_account) { repo.saveTransaction(TransactionInput(type = TxType.TRANSFER, amountMinor = 100, accountId = cash, toAccountId = cash, date = d(1))) }
        expectError(R.string.fin_error_to_amount) { repo.saveTransaction(TransactionInput(type = TxType.TRANSFER, amountMinor = 100, accountId = cash, toAccountId = wallet, date = d(1))) }
        expectError(R.string.fin_error_category) { repo.saveTransaction(TransactionInput(type = TxType.INCOME, amountMinor = 100, accountId = cash, categoryId = food, date = d(1))) }
        expectError(R.string.fin_error_account_has_tx) { repo.deleteAccount(cash) }
        expectError(R.string.fin_error_currency_locked) { repo.saveAccount(repo.account(cash)!!.copy(currency = "EUR")) }
        // An empty account can be deleted; currency of a used account stays.
        val empty = acct("Empty", AccountType.CUSTOM, "EUR", 0)
        repo.deleteAccount(empty)
        assertNull(repo.account(empty))
        // Transaction currency always comes from the account.
        val id = repo.saveTransaction(TransactionInput(type = TxType.EXPENSE, amountMinor = 500, accountId = wallet, date = d(18), categoryId = food))
        assertEquals("SAR", repo.transaction(id)!!.currency)
    }

    @Test fun editingAndDeletingRecalculateBalances() = runBlocking {
        val id = repo.saveTransaction(TransactionInput(type = TxType.EXPENSE, amountMinor = 1_000, accountId = cash, date = d(18), categoryId = food))
        assertEquals(25_000L, balances()[cash])
        repo.saveTransaction(TransactionInput(id = id, type = TxType.EXPENSE, amountMinor = 2_500, accountId = cash, date = d(18), categoryId = food))
        assertEquals(23_500L, balances()[cash])
        // Changing an expense into a transfer to savings: no longer an expense, savings receives it.
        repo.saveTransaction(TransactionInput(id = id, type = TxType.TRANSFER, amountMinor = 2_500, accountId = cash, toAccountId = savings, date = d(18)))
        assertEquals(23_500L, balances()[cash]); assertEquals(52_500L, balances()[savings])
        assertEquals(130_000L, repo.totals(Periods.month(d(1))).first { it.currency == "USD" }.expense)
        repo.deleteTransaction(id)
        assertEquals(26_000L, balances()[cash]); assertEquals(50_000L, balances()[savings])
    }

    @Test fun recurringBillsPostTransactionsAndKeepTheirDayOfMonth() = runBlocking {
        val rent = repo.saveScheduled(ScheduledTransactionEntity(title = "Rent", type = TxType.EXPENSE, amountMinor = 120_000, currency = "XXX", accountId = bank,
            categoryId = housing, frequency = Frequency.MONTHLY, nextDueDate = d(31, 1, 2027), isBill = true, createdAt = 0, updatedAt = 0))
        assertEquals("USD", repo.scheduled(rent)!!.currency) // currency taken from the account
        val before = balances()[bank]!!
        val tx = repo.markScheduledDone(rent, d(31, 1, 2027))
        assertEquals(rent, repo.transaction(tx)!!.scheduledId)
        assertEquals(before - 120_000, balances()[bank])
        assertEquals(d(28, 2, 2027), repo.scheduled(rent)!!.nextDueDate)
        repo.skipScheduled(rent)
        assertEquals(d(31, 3, 2027), repo.scheduled(rent)!!.nextDueDate) // back on the 31st, no drift
        assertEquals(before - 120_000, balances()[bank])                  // skipping records no money

        val sub = repo.saveScheduled(ScheduledTransactionEntity(title = "Sub", type = TxType.EXPENSE, amountMinor = 1_000, currency = "USD", accountId = bank,
            frequency = Frequency.MONTHLY, nextDueDate = d(1, 1, 2027), endDate = d(15, 1, 2027), createdAt = 0, updatedAt = 0))
        repo.markScheduledDone(sub, d(1, 1, 2027))
        assertFalse(repo.scheduled(sub)!!.isActive) // next date is after the end date
    }

    @Test fun debtPartialPaymentsAndClosing() = runBlocking {
        val loan = repo.saveDebt(DebtEntity(direction = DebtDirection.I_OWE, counterparty = "Bank loan", title = "Car", principalMinor = 300_000, currency = "USD", startDate = d(1), createdAt = 0, updatedAt = 0))
        val bankBefore = balances()[bank]!!
        repo.addDebtPayment(loan, 100_000, d(5), accountId = bank)
        repo.addDebtPayment(loan, 50_000, d(6))
        assertEquals(150_000L, container.database.financeDao().debtWithOutstanding(loan)!!.outstanding)
        assertEquals(bankBefore - 100_000, balances()[bank]) // only the payment recorded against an account moves money
        try { repo.addDebtPayment(loan, 150_001, d(7)); fail() } catch (e: ValidationException) { assertEquals(R.string.fin_error_overpay, e.messageRes) }
        try { repo.addDebtPayment(loan, 10, d(7), accountId = wallet); fail() } catch (e: ValidationException) { assertEquals(R.string.fin_error_debt_currency, e.messageRes) }

        val last = repo.addDebtPayment(loan, 150_000, d(8), accountId = bank)
        assertTrue(repo.debt(loan)!!.isClosed)
        assertEquals(listOf(com.sfary.namaa.data.db.dao.CurrencyAmount("USD", 0)), repo.observeOutstanding(DebtDirection.I_OWE).first().ifEmpty { listOf(com.sfary.namaa.data.db.dao.CurrencyAmount("USD", 0)) })
        repo.deleteDebtPayment(last)
        assertFalse(repo.debt(loan)!!.isClosed)
        assertEquals(bankBefore - 100_000, balances()[bank]) // the payment's transaction was removed too

        val lent = repo.saveDebt(DebtEntity(direction = DebtDirection.OWED_TO_ME, counterparty = "Ali", title = "", principalMinor = 20_000, currency = "USD", startDate = d(1), createdAt = 0, updatedAt = 0))
        assertEquals(20_000L, repo.observeOutstanding(DebtDirection.OWED_TO_ME).first().single { it.currency == "USD" }.amount)
        repo.addDebtPayment(lent, 5_000, d(9), accountId = cash) // repaid to me → income
        assertEquals(TxType.INCOME, repo.observeTransactions(range = Periods.day(d(9))).first().single().type)
    }

    @Test fun netWorthInputs() = runBlocking {
        container.database.openHelper.writableDatabase.execSQL(
            "INSERT INTO assets (name, type, purchaseValueMinor, currentValueMinor, currency, notes, includeInNetWorth, isDisposed, createdAt, updatedAt) VALUES ('Car', 'CAR', 2000000, 1500000, 'USD', '', 1, 0, 0, 0)",
        )
        assertEquals(listOf(com.sfary.namaa.data.db.dao.CurrencyAmount("USD", 1_500_000)), repo.observeAssetValues().first())
        repo.saveDebt(DebtEntity(direction = DebtDirection.I_OWE, counterparty = "Loan", title = "", principalMinor = 500_000, currency = "USD", startDate = d(1), createdAt = 0, updatedAt = 0))
        val balancesIn = repo.accounts().filter { it.account.includeInNetWorth }.map { Finance.NetWorthInput(it.account.currency, it.balance) }
        val nw = Finance.netWorth(balancesIn, repo.observeAssetValues().first().map { Finance.NetWorthInput(it.currency, it.amount) }, emptyList(),
            repo.observeOutstanding(DebtDirection.I_OWE).first().map { Finance.NetWorthInput(it.currency, it.amount) })
        // 4,410.00 + 15,000.00 − 5,000.00 = 14,410.00 USD; 405.00 SAR
        assertEquals(mapOf("SAR" to 40_500L, "USD" to 1_441_000L), nw)
    }

    @Test fun categoriesCanBeAddedRenamedAndDeleted() = runBlocking {
        val id = repo.saveCategory(com.sfary.namaa.data.db.entity.CategoryEntity(name = "Pets", kind = CategoryKind.EXPENSE))
        val tx = repo.saveTransaction(TransactionInput(type = TxType.EXPENSE, amountMinor = 700, accountId = cash, date = d(18), categoryId = id))
        repo.deleteCategory(id)
        assertNull(repo.transaction(tx)!!.categoryId) // transaction kept, uncategorised
    }
}
