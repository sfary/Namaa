package com.sfary.namaa.data.db.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.sfary.namaa.data.db.entity.AccountEntity
import com.sfary.namaa.data.db.entity.BudgetEntity
import com.sfary.namaa.data.db.entity.CategoryEntity
import com.sfary.namaa.data.db.entity.CategoryKind
import com.sfary.namaa.data.db.entity.DebtEntity
import com.sfary.namaa.data.db.entity.DebtPaymentEntity
import com.sfary.namaa.data.db.entity.PaymentMethod
import com.sfary.namaa.data.db.entity.ScheduledTransactionEntity
import com.sfary.namaa.data.db.entity.TransactionEntity
import com.sfary.namaa.data.db.entity.TxType
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

data class AccountWithBalance(@Embedded val account: AccountEntity, val balance: Long)

data class TransactionRow(
    val id: Long,
    val type: TxType,
    val amountMinor: Long,
    val currency: String,
    val accountId: Long,
    val accountName: String,
    val toAccountId: Long?,
    val toAccountName: String?,
    val toAmountMinor: Long?,
    val toCurrency: String?,
    val categoryId: Long?,
    val categoryKey: String?,
    val categoryName: String?,
    val date: LocalDate,
    val description: String,
    val paymentMethod: PaymentMethod,
    val goalId: Long?,
    val projectId: Long?,
    val assetId: Long?,
    val attachmentCount: Int,
)

data class CurrencyTotals(val currency: String, val income: Long, val expense: Long)
data class CategoryTotal(val categoryId: Long?, val categoryKey: String?, val categoryName: String?, val total: Long)
data class MonthTotals(val month: String, val currency: String, val income: Long, val expense: Long)
data class BudgetWithActual(@Embedded val budget: BudgetEntity, val categoryKey: String?, val categoryName: String?, val actual: Long)
data class DebtWithOutstanding(@Embedded val debt: DebtEntity, val paid: Long) {
    val outstanding: Long get() = debt.principalMinor - paid
}
data class ScheduledRow(@Embedded val item: ScheduledTransactionEntity, val accountName: String, val categoryKey: String?, val categoryName: String?)
data class CurrencyAmount(val currency: String, val amount: Long)

private const val BALANCE_SQL = """
    a.openingBalanceMinor
    + COALESCE((SELECT SUM(CASE WHEN t.type = 'INCOME' THEN t.amountMinor ELSE -t.amountMinor END)
                FROM transactions t WHERE t.accountId = a.id AND t.date <= :asOf), 0)
    + COALESCE((SELECT SUM(COALESCE(t.toAmountMinor, t.amountMinor))
                FROM transactions t WHERE t.type = 'TRANSFER' AND t.toAccountId = a.id AND t.date <= :asOf), 0)
"""

private const val TX_ROW_SELECT = """
    SELECT t.id, t.type, t.amountMinor, t.currency, t.accountId, a.name AS accountName, t.toAccountId, ta.name AS toAccountName,
           t.toAmountMinor, ta.currency AS toCurrency, t.categoryId, c.systemKey AS categoryKey, c.name AS categoryName, t.date, t.description,
           t.paymentMethod, t.goalId, t.projectId, t.assetId,
           (SELECT COUNT(*) FROM attachments x WHERE x.ownerType = 'TRANSACTION' AND x.ownerId = t.id) AS attachmentCount
    FROM transactions t
    JOIN accounts a ON a.id = t.accountId
    LEFT JOIN accounts ta ON ta.id = t.toAccountId
    LEFT JOIN categories c ON c.id = t.categoryId
"""

@Dao
interface FinanceDao {
    // ---------- Accounts ----------
    /** Balances include every transaction up to [asOf] (pass a far-future date for "now"). */
    @Query("SELECT a.*, $BALANCE_SQL AS balance FROM accounts a WHERE (:includeArchived = 1 OR a.isArchived = 0) ORDER BY a.isArchived, a.sortOrder, a.name COLLATE NOCASE")
    fun observeAccounts(includeArchived: Boolean = false, asOf: LocalDate = LocalDate.of(9999, 12, 31)): Flow<List<AccountWithBalance>>

    @Query("SELECT a.*, $BALANCE_SQL AS balance FROM accounts a WHERE (:includeArchived = 1 OR a.isArchived = 0) ORDER BY a.sortOrder, a.name COLLATE NOCASE")
    suspend fun accounts(includeArchived: Boolean = true, asOf: LocalDate = LocalDate.of(9999, 12, 31)): List<AccountWithBalance>

    @Query("SELECT a.*, $BALANCE_SQL AS balance FROM accounts a WHERE a.id = :id")
    fun observeAccount(id: Long, asOf: LocalDate = LocalDate.of(9999, 12, 31)): Flow<AccountWithBalance?>

    @Query("SELECT * FROM accounts WHERE id = :id") suspend fun account(id: Long): AccountEntity?
    @Insert suspend fun insertAccount(a: AccountEntity): Long
    @Update suspend fun updateAccount(a: AccountEntity)
    @Query("DELETE FROM accounts WHERE id = :id") suspend fun deleteAccount(id: Long)
    @Query("SELECT COUNT(*) FROM transactions WHERE accountId = :id OR toAccountId = :id") suspend fun transactionCountForAccount(id: Long): Int

    // ---------- Categories ----------
    @Query("SELECT * FROM categories WHERE (:kind IS NULL OR kind = :kind) AND (:includeArchived = 1 OR isArchived = 0) ORDER BY kind, sortOrder, name COLLATE NOCASE")
    fun observeCategories(kind: CategoryKind? = null, includeArchived: Boolean = false): Flow<List<CategoryEntity>>
    @Query("SELECT * FROM categories WHERE id = :id") suspend fun category(id: Long): CategoryEntity?
    @Query("SELECT * FROM categories WHERE systemKey = :key") suspend fun categoryByKey(key: String): CategoryEntity?
    @Insert suspend fun insertCategory(c: CategoryEntity): Long
    @Update suspend fun updateCategory(c: CategoryEntity)
    @Query("DELETE FROM categories WHERE id = :id") suspend fun deleteCategory(id: Long)
    @Query("SELECT COALESCE(MAX(sortOrder), 0) + 1 FROM categories") suspend fun nextCategoryOrder(): Int

    // ---------- Transactions ----------
    @Query(
        TX_ROW_SELECT + """
        WHERE t.date BETWEEN :from AND :to
          AND (:accountId IS NULL OR t.accountId = :accountId OR t.toAccountId = :accountId)
          AND (:categoryId IS NULL OR t.categoryId = :categoryId)
          AND (:type IS NULL OR t.type = :type)
          AND (:goalId IS NULL OR t.goalId = :goalId)
          AND (:projectId IS NULL OR t.projectId = :projectId)
          AND (:assetId IS NULL OR t.assetId = :assetId)
          AND (:search = '' OR t.description LIKE '%' || :search || '%' OR a.name LIKE '%' || :search || '%' OR c.name LIKE '%' || :search || '%')
        ORDER BY t.date DESC, t.id DESC
        LIMIT :limit
        """,
    )
    fun observeTransactions(
        from: LocalDate = LocalDate.of(1900, 1, 1), to: LocalDate = LocalDate.of(9999, 12, 31),
        accountId: Long? = null, categoryId: Long? = null, type: TxType? = null,
        goalId: Long? = null, projectId: Long? = null, assetId: Long? = null, search: String = "", limit: Int = 5000,
    ): Flow<List<TransactionRow>>

    @Query("SELECT * FROM transactions WHERE id = :id") suspend fun transaction(id: Long): TransactionEntity?
    @Insert suspend fun insertTransaction(t: TransactionEntity): Long
    @Update suspend fun updateTransaction(t: TransactionEntity)
    @Query("DELETE FROM transactions WHERE id = :id") suspend fun deleteTransaction(id: Long)

    /** Income/expense per currency in a date range. Transfers are excluded by definition. */
    @Query(
        """
        SELECT currency, SUM(CASE WHEN type = 'INCOME' THEN amountMinor ELSE 0 END) AS income,
               SUM(CASE WHEN type = 'EXPENSE' THEN amountMinor ELSE 0 END) AS expense
        FROM transactions WHERE type != 'TRANSFER' AND date BETWEEN :from AND :to GROUP BY currency ORDER BY currency
        """,
    )
    fun observeTotals(from: LocalDate, to: LocalDate): Flow<List<CurrencyTotals>>

    @Query(
        """
        SELECT currency, SUM(CASE WHEN type = 'INCOME' THEN amountMinor ELSE 0 END) AS income,
               SUM(CASE WHEN type = 'EXPENSE' THEN amountMinor ELSE 0 END) AS expense
        FROM transactions WHERE type != 'TRANSFER' AND date BETWEEN :from AND :to GROUP BY currency ORDER BY currency
        """,
    )
    suspend fun totals(from: LocalDate, to: LocalDate): List<CurrencyTotals>

    @Query(
        """
        SELECT t.categoryId, c.systemKey AS categoryKey, c.name AS categoryName, SUM(t.amountMinor) AS total
        FROM transactions t LEFT JOIN categories c ON c.id = t.categoryId
        WHERE t.type = :type AND t.currency = :currency AND t.date BETWEEN :from AND :to
        GROUP BY t.categoryId ORDER BY total DESC
        """,
    )
    fun observeByCategory(type: TxType, currency: String, from: LocalDate, to: LocalDate): Flow<List<CategoryTotal>>

    /** Monthly income/expense (month as yyyy-MM) for trend charts. */
    @Query(
        """
        SELECT strftime('%Y-%m', date * 86400, 'unixepoch') AS month, currency,
               SUM(CASE WHEN type = 'INCOME' THEN amountMinor ELSE 0 END) AS income,
               SUM(CASE WHEN type = 'EXPENSE' THEN amountMinor ELSE 0 END) AS expense
        FROM transactions WHERE type != 'TRANSFER' AND date BETWEEN :from AND :to
        GROUP BY month, currency ORDER BY month
        """,
    )
    fun observeMonthly(from: LocalDate, to: LocalDate): Flow<List<MonthTotals>>

    @Query("SELECT DISTINCT currency FROM accounts ORDER BY currency")
    fun observeCurrencies(): Flow<List<String>>

    // ---------- Budgets ----------
    @Query(
        """
        SELECT b.*, c.systemKey AS categoryKey, c.name AS categoryName,
          (SELECT COALESCE(SUM(t.amountMinor), 0) FROM transactions t
           WHERE t.type = 'EXPENSE' AND t.currency = b.currency AND (b.categoryId IS NULL OR t.categoryId = b.categoryId)
             AND t.date BETWEEN (CASE WHEN b.period = 'MONTHLY' THEN :monthFrom ELSE :yearFrom END)
                            AND (CASE WHEN b.period = 'MONTHLY' THEN :monthTo ELSE :yearTo END)) AS actual
        FROM budgets b LEFT JOIN categories c ON c.id = b.categoryId
        WHERE (:activeOnly = 0 OR b.isActive = 1)
        ORDER BY b.period, b.name COLLATE NOCASE
        """,
    )
    fun observeBudgets(monthFrom: LocalDate, monthTo: LocalDate, yearFrom: LocalDate, yearTo: LocalDate, activeOnly: Boolean = false): Flow<List<BudgetWithActual>>

    @Query(
        """
        SELECT b.*, c.systemKey AS categoryKey, c.name AS categoryName,
          (SELECT COALESCE(SUM(t.amountMinor), 0) FROM transactions t
           WHERE t.type = 'EXPENSE' AND t.currency = b.currency AND (b.categoryId IS NULL OR t.categoryId = b.categoryId)
             AND t.date BETWEEN (CASE WHEN b.period = 'MONTHLY' THEN :monthFrom ELSE :yearFrom END)
                            AND (CASE WHEN b.period = 'MONTHLY' THEN :monthTo ELSE :yearTo END)) AS actual
        FROM budgets b LEFT JOIN categories c ON c.id = b.categoryId WHERE b.isActive = 1
        """,
    )
    suspend fun activeBudgets(monthFrom: LocalDate, monthTo: LocalDate, yearFrom: LocalDate, yearTo: LocalDate): List<BudgetWithActual>

    @Query("SELECT * FROM budgets WHERE id = :id") suspend fun budget(id: Long): BudgetEntity?
    @Insert suspend fun insertBudget(b: BudgetEntity): Long
    @Update suspend fun updateBudget(b: BudgetEntity)
    @Query("DELETE FROM budgets WHERE id = :id") suspend fun deleteBudget(id: Long)

    // ---------- Recurring ----------
    @Query(
        """
        SELECT s.*, a.name AS accountName, c.systemKey AS categoryKey, c.name AS categoryName
        FROM scheduled_transactions s JOIN accounts a ON a.id = s.accountId LEFT JOIN categories c ON c.id = s.categoryId
        WHERE (:activeOnly = 0 OR s.isActive = 1) AND s.nextDueDate <= :until
        ORDER BY s.isActive DESC, s.nextDueDate
        """,
    )
    fun observeScheduled(activeOnly: Boolean = false, until: LocalDate = LocalDate.of(9999, 12, 31)): Flow<List<ScheduledRow>>

    @Query("SELECT * FROM scheduled_transactions WHERE isActive = 1 AND nextDueDate <= :until")
    suspend fun dueScheduled(until: LocalDate): List<ScheduledTransactionEntity>

    @Query("SELECT * FROM scheduled_transactions WHERE id = :id") suspend fun scheduled(id: Long): ScheduledTransactionEntity?
    @Insert suspend fun insertScheduled(s: ScheduledTransactionEntity): Long
    @Update suspend fun updateScheduled(s: ScheduledTransactionEntity)
    @Query("DELETE FROM scheduled_transactions WHERE id = :id") suspend fun deleteScheduled(id: Long)

    // ---------- Debts ----------
    @Query(
        """
        SELECT d.*, COALESCE((SELECT SUM(p.amountMinor) FROM debt_payments p WHERE p.debtId = d.id), 0) AS paid
        FROM debts d WHERE (:includeClosed = 1 OR d.isClosed = 0)
        ORDER BY d.isClosed, CASE WHEN d.dueDate IS NULL THEN 1 ELSE 0 END, d.dueDate, d.createdAt DESC
        """,
    )
    fun observeDebts(includeClosed: Boolean = true): Flow<List<DebtWithOutstanding>>

    @Query("SELECT d.*, COALESCE((SELECT SUM(p.amountMinor) FROM debt_payments p WHERE p.debtId = d.id), 0) AS paid FROM debts d WHERE d.id = :id")
    fun observeDebt(id: Long): Flow<DebtWithOutstanding?>

    @Query("SELECT d.*, COALESCE((SELECT SUM(p.amountMinor) FROM debt_payments p WHERE p.debtId = d.id), 0) AS paid FROM debts d WHERE d.id = :id")
    suspend fun debtWithOutstanding(id: Long): DebtWithOutstanding?

    @Query("SELECT * FROM debts WHERE id = :id") suspend fun debt(id: Long): DebtEntity?
    @Insert suspend fun insertDebt(d: DebtEntity): Long
    @Update suspend fun updateDebt(d: DebtEntity)
    @Query("DELETE FROM debts WHERE id = :id") suspend fun deleteDebt(id: Long)

    @Query("SELECT * FROM debt_payments WHERE debtId = :debtId ORDER BY date DESC, id DESC")
    fun observePayments(debtId: Long): Flow<List<DebtPaymentEntity>>
    @Query("SELECT * FROM debt_payments WHERE id = :id") suspend fun payment(id: Long): DebtPaymentEntity?
    @Insert suspend fun insertPayment(p: DebtPaymentEntity): Long
    @Query("DELETE FROM debt_payments WHERE id = :id") suspend fun deletePayment(id: Long)

    // ---------- Net worth inputs ----------
    @Query("SELECT currency, COALESCE(currentValueMinor, purchaseValueMinor) AS amount FROM assets WHERE includeInNetWorth = 1 AND isDisposed = 0")
    fun observeAssetValues(): Flow<List<CurrencyAmount>>

    @Query(
        """
        SELECT d.currency AS currency, SUM(d.principalMinor - COALESCE((SELECT SUM(p.amountMinor) FROM debt_payments p WHERE p.debtId = d.id), 0)) AS amount
        FROM debts d WHERE d.isClosed = 0 AND d.direction = :direction GROUP BY d.currency
        """,
    )
    fun observeOutstanding(direction: com.sfary.namaa.data.db.entity.DebtDirection): Flow<List<CurrencyAmount>>
}
