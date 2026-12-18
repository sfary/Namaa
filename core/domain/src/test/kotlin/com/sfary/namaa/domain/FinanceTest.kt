package com.sfary.namaa.domain

import com.sfary.namaa.domain.finance.BudgetLevel
import com.sfary.namaa.domain.finance.BudgetStatus
import com.sfary.namaa.domain.finance.Finance
import com.sfary.namaa.domain.finance.Finance.NetWorthInput
import com.sfary.namaa.domain.finance.IncomeExpense
import com.sfary.namaa.domain.finance.Tx
import com.sfary.namaa.domain.finance.TxKind.EXPENSE
import com.sfary.namaa.domain.finance.TxKind.INCOME
import com.sfary.namaa.domain.finance.TxKind.TRANSFER
import com.sfary.namaa.domain.time.Periods
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

/**
 * Independent, hand-computed finance cases (AT-005..AT-008). Expected values below were worked out
 * on paper, not produced by the code under test.
 *
 * Accounts: 1 Cash USD (opening 100.00), 2 Bank USD (2,000.00), 3 Savings USD (0), 4 Wallet SAR (50.00)
 */
class FinanceTest {
    private fun d(day: Int, month: Int = 12) = LocalDate.of(2026, month, day)
    private val FOOD = 6L; private val HOUSING = 8L; private val SALARY = 1L; private val BONUS = 3L

    private val txs = listOf(
        Tx(INCOME, 350_000, "USD", 2, d(1), SALARY),                       // salary 3,500.00 → Bank
        Tx(EXPENSE, 8_540, "USD", 1, d(2), FOOD),                          // groceries 85.40 from Cash
        Tx(TRANSFER, 30_000, "USD", 2, d(3), toAccountId = 1),             // Bank → Cash 300.00
        Tx(EXPENSE, 120_000, "USD", 2, d(5), HOUSING),                     // rent 1,200.00
        Tx(TRANSFER, 50_000, "USD", 2, d(10), toAccountId = 3),            // Bank → Savings 500.00
        Tx(EXPENSE, 1_460, "USD", 1, d(12), FOOD),                         // food 14.60
        Tx(INCOME, 25_000, "USD", 2, d(15), BONUS),                        // bonus 250.00
        Tx(EXPENSE, 2_000, "SAR", 4, d(20), FOOD),                         // food 20.00 SAR
        Tx(EXPENSE, 4_000, "USD", 1, d(30, 11), FOOD),                     // November food 40.00
        Tx(TRANSFER, 10_000, "USD", 2, d(31), toAccountId = 4, toAmount = 37_500), // 100.00 USD → 375.00 SAR
    )
    private val december = Periods.month(d(1))

    @Test fun accountBalances() {
        // Cash: 100.00 − 85.40 + 300.00 − 14.60 − 40.00 = 260.00
        assertEquals(26_000, Finance.balance(1, 10_000, txs))
        // Bank: 2,000 + 3,500 − 300 − 1,200 − 500 + 250 − 100 = 3,650.00
        assertEquals(365_000, Finance.balance(2, 200_000, txs))
        // Savings: 0 + 500.00
        assertEquals(50_000, Finance.balance(3, 0, txs))
        // Wallet (SAR): 50.00 − 20.00 + 375.00 = 405.00
        assertEquals(40_500, Finance.balance(4, 5_000, txs))
        // As of Dec 4, Cash: 100.00 − 40.00 − 85.40 + 300.00 = 274.60
        assertEquals(27_460, Finance.balance(1, 10_000, txs, asOf = d(4)))
    }

    @Test fun transfersConserveMoneyAndAreNeitherIncomeNorExpense() {
        // Sum of USD balances = openings + USD income − USD expenses − USD sent to the SAR wallet.
        val usdTotal = Finance.balance(1, 10_000, txs) + Finance.balance(2, 200_000, txs) + Finance.balance(3, 0, txs)
        assertEquals(210_000 + 375_000 - 134_000 - 10_000, usdTotal)

        val onlyTransfers = txs.filter { it.kind == TRANSFER }
        assertEquals(emptyMap<String, IncomeExpense>(), Finance.incomeExpense(onlyTransfers, december))
        assertEquals(0L, Finance.budgetActual(onlyTransfers, december, "USD", null))
    }

    @Test fun monthlyIncomeExpenseAndSavingsRatePerCurrency() {
        val totals = Finance.incomeExpense(txs, december)
        // USD: income 3,500 + 250 = 3,750.00; expense 85.40 + 1,200 + 14.60 = 1,300.00 (November excluded)
        assertEquals(IncomeExpense(375_000, 130_000), totals["USD"])
        assertEquals(245_000, totals["USD"]!!.net)
        // 2,450 / 3,750 = 0.65333… → 0.6533
        assertEquals(BigDecimal("0.6533"), totals["USD"]!!.savingsRate)
        // SAR: only a 20.00 expense; no income → savings rate undefined
        assertEquals(IncomeExpense(0, 2_000), totals["SAR"])
        assertNull(totals["SAR"]!!.savingsRate)
    }

    @Test fun expenseDistribution() {
        assertEquals(mapOf(FOOD to 10_000L, HOUSING to 120_000L), Finance.expenseByCategory(txs, december, "USD"))
        assertEquals(mapOf(FOOD to 2_000L), Finance.expenseByCategory(txs, december, "SAR"))
    }

    @Test fun budgets() {
        // Food budget 150.00: spent 100.00 → remaining 50.00, 67 %, OK
        val food = BudgetStatus(15_000, Finance.budgetActual(txs, december, "USD", FOOD), 80)
        assertEquals(10_000, food.actual); assertEquals(5_000, food.remaining); assertEquals(67, food.percentUsed); assertEquals(BudgetLevel.OK, food.level)
        // Food budget 120.00: 100/120 = 83 % ≥ 80 % alert → WARNING
        assertEquals(BudgetLevel.WARNING, BudgetStatus(12_000, 10_000, 80).level)
        // All-expenses budget 1,300.00: exactly used → 100 %, remaining 0, WARNING (not exceeded)
        val all = BudgetStatus(130_000, Finance.budgetActual(txs, december, "USD", null), 80)
        assertEquals(0, all.remaining); assertEquals(100, all.percentUsed); assertEquals(BudgetLevel.WARNING, all.level)
        // All-expenses budget 1,000.00 → EXCEEDED by 300.00
        val over = BudgetStatus(100_000, 130_000, 80)
        assertEquals(-30_000, over.remaining); assertEquals(130, over.percentUsed); assertEquals(BudgetLevel.EXCEEDED, over.level)
        // Annual budget uses the whole year: Nov 40.00 + Dec 100.00 food = 140.00
        assertEquals(14_000, Finance.budgetActual(txs, Periods.year(d(1)), "USD", FOOD))
    }

    @Test fun debtsAndNetWorth() {
        assertEquals(350_000, Finance.debtOutstanding(500_000, listOf(100_000, 50_000)))
        val nw = Finance.netWorth(
            balances = listOf(NetWorthInput("USD", 441_000), NetWorthInput("SAR", 40_500)),
            assets = listOf(NetWorthInput("USD", 1_500_000)),          // car 15,000.00
            receivables = listOf(NetWorthInput("USD", 20_000)),        // a friend owes 200.00
            liabilities = listOf(NetWorthInput("USD", 500_000)),       // loan 5,000.00
        )
        // 4,410 + 15,000 + 200 − 5,000 = 14,610.00 USD ; SAR 405.00
        assertEquals(mapOf("SAR" to 40_500L, "USD" to 1_461_000L), nw)
    }

    @Test fun invalidTransactionsRejected() {
        assertThrows(IllegalArgumentException::class.java) { Tx(EXPENSE, 0, "USD", 1, d(1)) }
        assertThrows(IllegalArgumentException::class.java) { Tx(TRANSFER, 100, "USD", 1, d(1), toAccountId = 1) }
        assertThrows(IllegalArgumentException::class.java) { Tx(TRANSFER, 100, "USD", 1, d(1)) }
        assertThrows(IllegalArgumentException::class.java) { Tx(INCOME, 100, "USD", 1, d(1), toAccountId = 2) }
    }
}
