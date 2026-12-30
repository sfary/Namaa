package com.sfary.namaa.data.repo

import androidx.room.withTransaction
import com.sfary.namaa.R
import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.db.NamaaDatabase
import com.sfary.namaa.data.db.dao.SubscriptionRow
import com.sfary.namaa.data.db.entity.CategoryKind
import com.sfary.namaa.data.db.entity.SubscriptionEntity
import com.sfary.namaa.data.db.entity.SubscriptionRenewalEntity
import com.sfary.namaa.data.db.entity.SubscriptionStatus
import com.sfary.namaa.data.db.entity.TxType
import com.sfary.namaa.domain.money.CurrencyRules
import com.sfary.namaa.domain.money.MoneyParser
import com.sfary.namaa.domain.subscriptions.SubscriptionCost
import com.sfary.namaa.domain.subscriptions.SubscriptionMath
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class SubscriptionRepository(
    private val dbProvider: () -> NamaaDatabase,
    private val finance: FinanceRepository,
    private val time: TimeProvider,
    private val onChanged: () -> Unit = {},
) {
    private val db get() = dbProvider()
    private val dao get() = db.subscriptionDao()

    fun observeAll(): Flow<List<SubscriptionRow>> = dao.observeAll()
    fun observe(id: Long): Flow<SubscriptionRow?> = dao.observe(id)
    fun observeRenewals(id: Long) = dao.observeRenewals(id)
    suspend fun get(id: Long) = dao.get(id)

    /** Yearly and monthly cost of active subscriptions, per currency. */
    fun observeTotals(): Flow<List<SubscriptionCost>> = dao.observeActive().map { list ->
        SubscriptionMath.totals(list.map { Triple(it.amountMinor, it.currency, it.cycle) })
    }

    /** Active subscriptions renewing within [days] days (or already due). */
    fun observeUpcoming(days: Long = 7, limit: Int = 5) = dao.observeUpcoming(time.today().plusDays(days), limit)

    suspend fun save(s: SubscriptionEntity): Long {
        if (s.name.isBlank()) throw ValidationException(R.string.error_required)
        if (s.amountMinor <= 0 || s.amountMinor > MoneyParser.MAX_MINOR) throw ValidationException(R.string.fin_error_amount)
        if (s.remindDaysBefore !in 0..60) throw ValidationException(R.string.sub_error_remind_days)
        // An account fixes the currency: renewals are recorded as expenses in that account.
        val account = s.accountId?.let { finance.account(it) ?: throw ValidationException(R.string.fin_error_account) }
        val currency = account?.currency ?: s.currency
        if (!CurrencyRules.isKnown(currency)) throw ValidationException(R.string.fin_error_currency)
        s.categoryId?.let { id ->
            if (finance.category(id)?.kind != CategoryKind.EXPENSE) throw ValidationException(R.string.fin_error_category)
        }
        val now = time.nowMillis()
        val clean = s.copy(name = s.name.trim(), notes = s.notes.trim(), currency = currency)
        val id = if (s.id == 0L) dao.insert(clean.copy(anchorDate = clean.nextRenewal, createdAt = now, updatedAt = now))
        else {
            val old = dao.get(s.id) ?: throw ValidationException(R.string.error_generic)
            // Moving the renewal date or the cycle starts a new schedule from the chosen date.
            val anchor = if (old.nextRenewal != clean.nextRenewal || old.cycle != clean.cycle) clean.nextRenewal else old.anchorDate
            dao.update(clean.copy(anchorDate = anchor, createdAt = old.createdAt, updatedAt = now)); s.id
        }
        onChanged()
        return id
    }

    suspend fun delete(id: Long) { dao.delete(id); onChanged() }

    /**
     * Confirms the current renewal: with [recordExpense] and an account, an expense is recorded on
     * the renewal date; either way the renewal is logged and the next renewal date is set.
     * Returns the new renewal date.
     */
    suspend fun renew(id: Long, recordExpense: Boolean): LocalDate {
        val next = db.withTransaction {
            val s = dao.get(id) ?: throw ValidationException(R.string.error_generic)
            val txId = if (recordExpense && s.accountId != null) {
                finance.saveTransaction(
                    TransactionInput(type = TxType.EXPENSE, amountMinor = s.amountMinor, accountId = s.accountId, date = s.nextRenewal, categoryId = s.categoryId, description = s.name),
                )
            } else null
            dao.insertRenewal(SubscriptionRenewalEntity(subscriptionId = s.id, date = s.nextRenewal, amountMinor = s.amountMinor, currency = s.currency, transactionId = txId, createdAt = time.nowMillis()))
            val next = SubscriptionMath.nextRenewal(s.anchorDate, s.cycle, s.nextRenewal)
            dao.update(s.copy(nextRenewal = next, updatedAt = time.nowMillis()))
            next
        }
        onChanged()
        return next
    }

    suspend fun setStatus(id: Long, status: SubscriptionStatus) {
        val s = dao.get(id) ?: return
        dao.update(s.copy(status = status, updatedAt = time.nowMillis()))
        onChanged()
    }
}
