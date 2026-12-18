package com.sfary.namaa.data.repo

import androidx.room.withTransaction
import com.sfary.namaa.R
import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.db.NamaaDatabase
import com.sfary.namaa.data.db.dao.AccountWithBalance
import com.sfary.namaa.data.db.dao.BudgetWithActual
import com.sfary.namaa.data.db.dao.CategoryTotal
import com.sfary.namaa.data.db.dao.CurrencyAmount
import com.sfary.namaa.data.db.dao.CurrencyTotals
import com.sfary.namaa.data.db.dao.DebtWithOutstanding
import com.sfary.namaa.data.db.dao.MonthTotals
import com.sfary.namaa.data.db.dao.ScheduledRow
import com.sfary.namaa.data.db.dao.TransactionRow
import com.sfary.namaa.data.db.entity.AccountEntity
import com.sfary.namaa.data.db.entity.BudgetEntity
import com.sfary.namaa.data.db.entity.CategoryEntity
import com.sfary.namaa.data.db.entity.CategoryKind
import com.sfary.namaa.data.db.entity.DebtDirection
import com.sfary.namaa.data.db.entity.DebtEntity
import com.sfary.namaa.data.db.entity.DebtPaymentEntity
import com.sfary.namaa.data.db.entity.Frequency
import com.sfary.namaa.data.db.entity.OwnerType
import com.sfary.namaa.data.db.entity.PaymentMethod
import com.sfary.namaa.data.db.entity.ScheduledTransactionEntity
import com.sfary.namaa.data.db.entity.TransactionEntity
import com.sfary.namaa.data.db.entity.TxType
import com.sfary.namaa.domain.money.CurrencyRules
import com.sfary.namaa.domain.money.MoneyParser
import com.sfary.namaa.domain.time.DateRange
import com.sfary.namaa.domain.time.Freq
import com.sfary.namaa.domain.time.Periods
import com.sfary.namaa.domain.time.Recurrence
import com.sfary.namaa.domain.time.RepeatRule
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

/** Everything needed to save a transaction; the currency always comes from the account. */
data class TransactionInput(
    val id: Long = 0,
    val type: TxType,
    val amountMinor: Long,
    val accountId: Long,
    val date: LocalDate,
    val toAccountId: Long? = null,
    val toAmountMinor: Long? = null,
    val categoryId: Long? = null,
    val description: String = "",
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val goalId: Long? = null,
    val projectId: Long? = null,
    val assetId: Long? = null,
    val scheduledId: Long? = null,
)

class FinanceRepository(
    private val dbProvider: () -> NamaaDatabase,
    private val attachments: AttachmentRepository,
    private val links: LinkRepository,
    private val time: TimeProvider,
    private val onChanged: () -> Unit = {},
) {
    private val db get() = dbProvider()
    private val dao get() = db.financeDao()

    // ---------- Observation ----------
    fun observeAccounts(includeArchived: Boolean = false): Flow<List<AccountWithBalance>> = dao.observeAccounts(includeArchived)
    fun observeAccount(id: Long): Flow<AccountWithBalance?> = dao.observeAccount(id)
    fun observeCategories(kind: CategoryKind? = null, includeArchived: Boolean = false): Flow<List<CategoryEntity>> = dao.observeCategories(kind, includeArchived)
    fun observeTransactions(
        range: DateRange? = null, accountId: Long? = null, categoryId: Long? = null, type: TxType? = null,
        goalId: Long? = null, projectId: Long? = null, assetId: Long? = null, search: String = "", limit: Int = 5000,
    ): Flow<List<TransactionRow>> = dao.observeTransactions(
        range?.start ?: LocalDate.of(1900, 1, 1), range?.end ?: LocalDate.of(9999, 12, 31),
        accountId, categoryId, type, goalId, projectId, assetId, search.trim(), limit,
    )
    fun observeTotals(range: DateRange): Flow<List<CurrencyTotals>> = dao.observeTotals(range.start, range.end)
    fun observeByCategory(type: TxType, currency: String, range: DateRange): Flow<List<CategoryTotal>> = dao.observeByCategory(type, currency, range.start, range.end)
    fun observeMonthly(range: DateRange): Flow<List<MonthTotals>> = dao.observeMonthly(range.start, range.end)
    fun observeBudgets(date: LocalDate, activeOnly: Boolean = false): Flow<List<BudgetWithActual>> {
        val m = Periods.month(date); val y = Periods.year(date)
        return dao.observeBudgets(m.start, m.end, y.start, y.end, activeOnly)
    }
    fun observeScheduled(activeOnly: Boolean = false, until: LocalDate = LocalDate.of(9999, 12, 31)): Flow<List<ScheduledRow>> = dao.observeScheduled(activeOnly, until)
    fun observeDebts(includeClosed: Boolean = true): Flow<List<DebtWithOutstanding>> = dao.observeDebts(includeClosed)
    fun observeDebt(id: Long): Flow<DebtWithOutstanding?> = dao.observeDebt(id)
    fun observePayments(debtId: Long) = dao.observePayments(debtId)
    fun observeAssetValues(): Flow<List<CurrencyAmount>> = dao.observeAssetValues()
    fun observeOutstanding(direction: DebtDirection): Flow<List<CurrencyAmount>> = dao.observeOutstanding(direction)
    fun observeCurrencies(): Flow<List<String>> = dao.observeCurrencies()

    suspend fun transaction(id: Long) = dao.transaction(id)
    suspend fun account(id: Long) = dao.account(id)
    suspend fun accounts() = dao.accounts()
    suspend fun budget(id: Long) = dao.budget(id)
    suspend fun scheduled(id: Long) = dao.scheduled(id)
    suspend fun debt(id: Long) = dao.debt(id)
    suspend fun category(id: Long) = dao.category(id)
    suspend fun totals(range: DateRange) = dao.totals(range.start, range.end)
    suspend fun activeBudgets(date: LocalDate): List<BudgetWithActual> {
        val m = Periods.month(date); val y = Periods.year(date)
        return dao.activeBudgets(m.start, m.end, y.start, y.end)
    }

    // ---------- Accounts ----------
    suspend fun saveAccount(a: AccountEntity): Long {
        if (a.name.isBlank()) throw ValidationException(R.string.error_required)
        if (!CurrencyRules.isKnown(a.currency)) throw ValidationException(R.string.fin_error_currency)
        if (kotlin.math.abs(a.openingBalanceMinor) > MoneyParser.MAX_MINOR) throw ValidationException(R.string.fin_error_amount)
        val now = time.nowMillis()
        return if (a.id == 0L) {
            dao.insertAccount(a.copy(name = a.name.trim(), createdAt = now, updatedAt = now))
        } else {
            val old = dao.account(a.id) ?: throw ValidationException(R.string.error_generic)
            // The currency of an account with transactions cannot change: its history is in that currency.
            if (old.currency != a.currency && dao.transactionCountForAccount(a.id) > 0) throw ValidationException(R.string.fin_error_currency_locked)
            dao.updateAccount(a.copy(name = a.name.trim(), createdAt = old.createdAt, updatedAt = now))
            a.id
        }.also { onChanged() }
    }

    /** Accounts with transactions cannot be deleted (history would be lost); archive them instead. */
    suspend fun deleteAccount(id: Long) {
        if (dao.transactionCountForAccount(id) > 0) throw ValidationException(R.string.fin_error_account_has_tx)
        dao.deleteAccount(id)
        onChanged()
    }

    // ---------- Categories ----------
    suspend fun saveCategory(c: CategoryEntity): Long {
        if (c.systemKey == null && c.name.isNullOrBlank()) throw ValidationException(R.string.error_required)
        return if (c.id == 0L) dao.insertCategory(c.copy(name = c.name?.trim(), sortOrder = dao.nextCategoryOrder()))
        else { dao.updateCategory(c.copy(name = c.name?.trim()?.ifBlank { null })); c.id }
    }
    /** Transactions of a deleted category stay, uncategorised. */
    suspend fun deleteCategory(id: Long) = dao.deleteCategory(id)

    // ---------- Transactions ----------
    suspend fun saveTransaction(input: TransactionInput): Long {
        val tx = validate(input)
        val id = db.withTransaction {
            if (input.id == 0L) dao.insertTransaction(tx) else { dao.updateTransaction(tx); input.id }
        }
        onChanged()
        return id
    }

    private suspend fun validate(i: TransactionInput): TransactionEntity {
        if (i.amountMinor <= 0 || i.amountMinor > MoneyParser.MAX_MINOR) throw ValidationException(R.string.fin_error_amount)
        val account = dao.account(i.accountId) ?: throw ValidationException(R.string.fin_error_account)
        var toAmount: Long? = null
        var categoryId = i.categoryId
        if (i.type == TxType.TRANSFER) {
            val to = i.toAccountId?.let { dao.account(it) } ?: throw ValidationException(R.string.fin_error_to_account)
            if (to.id == account.id) throw ValidationException(R.string.fin_error_same_account)
            toAmount = if (to.currency == account.currency) i.amountMinor
            else i.toAmountMinor?.takeIf { it > 0 && it <= MoneyParser.MAX_MINOR } ?: throw ValidationException(R.string.fin_error_to_amount)
            categoryId = null
        } else if (categoryId != null) {
            val cat = dao.category(categoryId) ?: throw ValidationException(R.string.fin_error_category)
            val expected = if (i.type == TxType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
            if (cat.kind != expected) throw ValidationException(R.string.fin_error_category)
        }
        val now = time.nowMillis()
        val created = if (i.id == 0L) now else dao.transaction(i.id)?.createdAt ?: throw ValidationException(R.string.error_generic)
        return TransactionEntity(
            id = i.id, type = i.type, amountMinor = i.amountMinor, currency = account.currency, accountId = account.id,
            toAccountId = if (i.type == TxType.TRANSFER) i.toAccountId else null, toAmountMinor = toAmount, categoryId = categoryId,
            date = i.date, description = i.description.trim(), paymentMethod = i.paymentMethod,
            goalId = i.goalId, projectId = i.projectId, assetId = i.assetId, scheduledId = i.scheduledId,
            createdAt = created, updatedAt = now,
        )
    }

    suspend fun deleteTransaction(id: Long) {
        attachments.deleteAllFor(OwnerType.TRANSACTION, id)
        db.withTransaction {
            links.removeAllFor(OwnerType.TRANSACTION, id)
            dao.deleteTransaction(id)
        }
        onChanged()
    }

    // ---------- Budgets ----------
    suspend fun saveBudget(b: BudgetEntity): Long {
        if (b.amountMinor <= 0) throw ValidationException(R.string.fin_error_amount)
        if (!CurrencyRules.isKnown(b.currency)) throw ValidationException(R.string.fin_error_currency)
        if (b.alertPercent !in 1..100) throw ValidationException(R.string.fin_error_alert)
        b.categoryId?.let { dao.category(it) }?.let { if (it.kind != CategoryKind.EXPENSE) throw ValidationException(R.string.fin_error_category) }
        val now = time.nowMillis()
        return (if (b.id == 0L) dao.insertBudget(b.copy(name = b.name.trim(), createdAt = now, updatedAt = now))
        else { dao.updateBudget(b.copy(name = b.name.trim(), updatedAt = now)); b.id }).also { onChanged() }
    }
    suspend fun deleteBudget(id: Long) = dao.deleteBudget(id).also { onChanged() }

    // ---------- Recurring income and bills ----------
    suspend fun saveScheduled(s: ScheduledTransactionEntity): Long {
        if (s.title.isBlank()) throw ValidationException(R.string.error_required)
        if (s.amountMinor <= 0) throw ValidationException(R.string.fin_error_amount)
        if (s.type == TxType.TRANSFER) throw ValidationException(R.string.error_generic)
        val account = dao.account(s.accountId) ?: throw ValidationException(R.string.fin_error_account)
        if (s.interval < 1) throw ValidationException(R.string.fin_error_interval)
        val now = time.nowMillis()
        val old = if (s.id == 0L) null else dao.scheduled(s.id)
        // Re-anchor when the user picks a different due date; keep the anchor otherwise.
        val anchor = if (old == null || old.nextDueDate != s.nextDueDate) s.nextDueDate else old.anchorDate ?: old.nextDueDate
        val e = s.copy(title = s.title.trim(), currency = account.currency, anchorDate = anchor, updatedAt = now)
        return (if (s.id == 0L) dao.insertScheduled(e.copy(createdAt = now)) else { dao.updateScheduled(e.copy(createdAt = old!!.createdAt)); s.id }).also { onChanged() }
    }
    suspend fun deleteScheduled(id: Long) = dao.deleteScheduled(id).also { onChanged() }

    /**
     * Records the due occurrence as a real transaction and moves the schedule to its next date.
     * The schedule is deactivated after its end date.
     */
    suspend fun markScheduledDone(id: Long, date: LocalDate = time.today(), amountMinor: Long? = null): Long {
        val txId = db.withTransaction {
            val s = dao.scheduled(id) ?: throw ValidationException(R.string.error_generic)
            val txId = dao.insertTransaction(
                validate(
                    TransactionInput(
                        type = s.type, amountMinor = amountMinor ?: s.amountMinor, accountId = s.accountId, date = date,
                        categoryId = s.categoryId, description = s.title, scheduledId = s.id,
                        paymentMethod = PaymentMethod.BANK_TRANSFER,
                    ),
                ),
            )
            advance(s)
            txId
        }
        onChanged()
        return txId
    }

    /** Skips the current occurrence without recording money. */
    suspend fun skipScheduled(id: Long) {
        db.withTransaction { dao.scheduled(id)?.let { advance(it) } }
        onChanged()
    }

    private suspend fun advance(s: ScheduledTransactionEntity) {
        val next = Recurrence.next(s.anchorDate ?: s.nextDueDate, scheduleRule(s), s.nextDueDate)
        val active = next != null && (s.endDate == null || !next.isAfter(s.endDate))
        dao.updateScheduled(s.copy(nextDueDate = next ?: s.nextDueDate, isActive = active, updatedAt = time.nowMillis()))
    }

    // ---------- Debts ----------
    suspend fun saveDebt(d: DebtEntity): Long {
        if (d.counterparty.isBlank()) throw ValidationException(R.string.error_required)
        if (d.principalMinor <= 0) throw ValidationException(R.string.fin_error_amount)
        if (!CurrencyRules.isKnown(d.currency)) throw ValidationException(R.string.fin_error_currency)
        val now = time.nowMillis()
        val e = d.copy(counterparty = d.counterparty.trim(), title = d.title.trim(), updatedAt = now)
        return (if (d.id == 0L) dao.insertDebt(e.copy(createdAt = now)) else { dao.updateDebt(e); d.id }).also { onChanged() }
    }

    suspend fun deleteDebt(id: Long) {
        db.withTransaction { links.removeAllFor(OwnerType.DEBT, id); dao.deleteDebt(id) }
        onChanged()
    }

    /**
     * Records a (partial) payment. With [accountId], the money movement is also recorded as a
     * transaction (expense when I repay, income when I am repaid). The debt closes automatically
     * once fully paid.
     */
    suspend fun addDebtPayment(debtId: Long, amountMinor: Long, date: LocalDate, accountId: Long? = null, note: String = ""): Long {
        val id = db.withTransaction {
            val d = dao.debtWithOutstanding(debtId) ?: throw ValidationException(R.string.error_generic)
            if (amountMinor <= 0) throw ValidationException(R.string.fin_error_amount)
            if (amountMinor > d.outstanding) throw ValidationException(R.string.fin_error_overpay)
            var txId: Long? = null
            if (accountId != null) {
                val acc = dao.account(accountId) ?: throw ValidationException(R.string.fin_error_account)
                if (acc.currency != d.debt.currency) throw ValidationException(R.string.fin_error_debt_currency)
                val iOwe = d.debt.direction == DebtDirection.I_OWE
                val cat = dao.categoryByKey(if (iOwe) "debt_payment" else "debt_received")
                txId = dao.insertTransaction(
                    validate(
                        TransactionInput(
                            type = if (iOwe) TxType.EXPENSE else TxType.INCOME, amountMinor = amountMinor, accountId = accountId,
                            date = date, categoryId = cat?.id, description = d.debt.counterparty + if (d.debt.title.isNotBlank()) " · " + d.debt.title else "",
                            paymentMethod = PaymentMethod.CASH,
                        ),
                    ),
                )
            }
            val pid = dao.insertPayment(DebtPaymentEntity(debtId = debtId, amountMinor = amountMinor, date = date, transactionId = txId, note = note.trim(), createdAt = time.nowMillis()))
            if (amountMinor == d.outstanding) dao.updateDebt(d.debt.copy(isClosed = true, updatedAt = time.nowMillis()))
            pid
        }
        onChanged()
        return id
    }

    /** Removes a payment (and the transaction it created, if any); reopens the debt. */
    suspend fun deleteDebtPayment(paymentId: Long) {
        db.withTransaction {
            val p = dao.payment(paymentId) ?: return@withTransaction
            dao.deletePayment(paymentId)
            p.transactionId?.let { dao.deleteTransaction(it) }
            dao.debt(p.debtId)?.let { if (it.isClosed) dao.updateDebt(it.copy(isClosed = false, updatedAt = time.nowMillis())) }
        }
        onChanged()
    }

    suspend fun setDebtClosed(id: Long, closed: Boolean) {
        dao.debt(id)?.let { dao.updateDebt(it.copy(isClosed = closed, updatedAt = time.nowMillis())) }
        onChanged()
    }

    companion object {
        fun scheduleRule(s: ScheduledTransactionEntity) = RepeatRule(
            when (s.frequency) { Frequency.DAILY -> Freq.DAILY; Frequency.WEEKLY -> Freq.WEEKLY; Frequency.MONTHLY -> Freq.MONTHLY; Frequency.YEARLY -> Freq.YEARLY },
            s.interval.coerceAtLeast(1), until = s.endDate,
        )
    }
}
