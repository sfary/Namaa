package com.sfary.namaa.domain.finance

import com.sfary.namaa.domain.money.MoneyMath
import com.sfary.namaa.domain.time.DateRange
import java.math.BigDecimal
import java.time.LocalDate

enum class TxKind { INCOME, EXPENSE, TRANSFER }

/** Minimal transaction view used by the reference calculations (mirrors the transactions table). */
data class Tx(
    val kind: TxKind,
    val amount: Long,
    val currency: String,
    val accountId: Long,
    val date: LocalDate,
    val categoryId: Long? = null,
    val toAccountId: Long? = null,
    val toAmount: Long? = null,
) {
    init {
        require(amount > 0) { "amount must be positive" }
        if (kind == TxKind.TRANSFER) {
            require(toAccountId != null && toAccountId != accountId) { "transfer needs a different destination account" }
            require((toAmount ?: amount) > 0)
        } else require(toAccountId == null) { "only transfers have a destination" }
    }
}

data class IncomeExpense(val income: Long, val expense: Long) {
    val net: Long get() = Math.subtractExact(income, expense)
    /** (income − expense) / income, or null when there was no income. */
    val savingsRate: BigDecimal? get() = MoneyMath.ratio(net, income)
}

enum class BudgetLevel { OK, WARNING, EXCEEDED }

data class BudgetStatus(val planned: Long, val actual: Long, val alertPercent: Int) {
    val remaining: Long get() = Math.subtractExact(planned, actual)
    val percentUsed: Int get() = MoneyMath.percent(actual, planned) ?: if (actual > 0) 100 else 0
    val level: BudgetLevel get() = when {
        actual > planned -> BudgetLevel.EXCEEDED
        planned > 0 && actual.toBigInteger().multiply(100.toBigInteger()) >= planned.toBigInteger().multiply(alertPercent.toBigInteger()) -> BudgetLevel.WARNING
        else -> BudgetLevel.OK
    }
}

/**
 * Reference implementation of Namaa's financial rules. The app computes the same figures in SQL
 * for speed; tests check both against hand-computed expectations and against each other.
 *
 * Rules:
 * - Balance = opening + income − expense − transfers out + transfers in (received amount).
 * - Transfers are never income or expense, and never count towards budgets or savings rate.
 * - Amounts in different currencies are never added together.
 */
object Finance {
    fun balance(accountId: Long, opening: Long, txs: Iterable<Tx>, asOf: LocalDate? = null): Long =
        txs.filter { asOf == null || !it.date.isAfter(asOf) }.fold(opening) { acc, t ->
            when {
                t.kind == TxKind.INCOME && t.accountId == accountId -> Math.addExact(acc, t.amount)
                t.kind == TxKind.EXPENSE && t.accountId == accountId -> Math.subtractExact(acc, t.amount)
                t.kind == TxKind.TRANSFER && t.accountId == accountId -> Math.subtractExact(acc, t.amount)
                t.kind == TxKind.TRANSFER && t.toAccountId == accountId -> Math.addExact(acc, t.toAmount ?: t.amount)
                else -> acc
            }
        }

    /** Income and expense per currency inside [range]. Transfers are ignored. */
    fun incomeExpense(txs: Iterable<Tx>, range: DateRange): Map<String, IncomeExpense> =
        txs.filter { it.date in range && it.kind != TxKind.TRANSFER }.groupBy { it.currency }.mapValues { (_, list) ->
            IncomeExpense(
                income = MoneyMath.sum(list.filter { it.kind == TxKind.INCOME }.map { it.amount }),
                expense = MoneyMath.sum(list.filter { it.kind == TxKind.EXPENSE }.map { it.amount }),
            )
        }

    /** Expense per category for one currency inside [range]. */
    fun expenseByCategory(txs: Iterable<Tx>, range: DateRange, currency: String): Map<Long?, Long> =
        txs.filter { it.kind == TxKind.EXPENSE && it.currency == currency && it.date in range }
            .groupBy { it.categoryId }.mapValues { (_, l) -> MoneyMath.sum(l.map { it.amount }) }

    /** Actual spending for a budget: expenses in its currency and period, optionally one category. */
    fun budgetActual(txs: Iterable<Tx>, range: DateRange, currency: String, categoryId: Long?): Long =
        MoneyMath.sum(
            txs.filter { it.kind == TxKind.EXPENSE && it.currency == currency && it.date in range && (categoryId == null || it.categoryId == categoryId) }
                .map { it.amount },
        )

    fun debtOutstanding(principal: Long, payments: Iterable<Long>): Long = Math.subtractExact(principal, MoneyMath.sum(payments))

    data class NetWorthInput(val currency: String, val amount: Long)

    /**
     * Net worth per currency = Σ account balances + Σ asset values + Σ owed to me − Σ I owe.
     * Pass liabilities as positive numbers.
     */
    fun netWorth(
        balances: List<NetWorthInput>,
        assets: List<NetWorthInput>,
        receivables: List<NetWorthInput>,
        liabilities: List<NetWorthInput>,
    ): Map<String, Long> {
        val result = sortedMapOf<String, Long>()
        fun add(list: List<NetWorthInput>, sign: Int) = list.forEach {
            result[it.currency] = Math.addExact(result[it.currency] ?: 0L, if (sign > 0) it.amount else Math.negateExact(it.amount))
        }
        add(balances, 1); add(assets, 1); add(receivables, 1); add(liabilities, -1)
        return result
    }
}
