package com.sfary.namaa.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: AccountType,
    val currency: String,
    val openingBalanceMinor: Long = 0,
    val color: Int? = null,
    val includeInNetWorth: Boolean = true,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "categories", indices = [Index("kind"), Index(value = ["systemKey"], unique = true)])
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Key of a seeded category; its display name comes from resources unless [name] overrides it. */
    val systemKey: String? = null,
    val name: String? = null,
    val kind: CategoryKind,
    val costType: CostType? = null,
    val iconKey: String = "category",
    val color: Int? = null,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(entity = AccountEntity::class, parentColumns = ["id"], childColumns = ["accountId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = AccountEntity::class, parentColumns = ["id"], childColumns = ["toAccountId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = CategoryEntity::class, parentColumns = ["id"], childColumns = ["categoryId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(entity = GoalEntity::class, parentColumns = ["id"], childColumns = ["goalId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(entity = ProjectEntity::class, parentColumns = ["id"], childColumns = ["projectId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(entity = AssetEntity::class, parentColumns = ["id"], childColumns = ["assetId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(entity = ScheduledTransactionEntity::class, parentColumns = ["id"], childColumns = ["scheduledId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [
        Index("date"), Index("accountId"), Index("toAccountId"), Index("categoryId"), Index("goalId"),
        Index("projectId"), Index("assetId"), Index("scheduledId"), Index("type", "date"),
    ],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: TxType,
    /** Always positive; the [type] gives the direction. */
    val amountMinor: Long,
    val currency: String,
    val accountId: Long,
    val toAccountId: Long? = null,
    val toAmountMinor: Long? = null,
    val categoryId: Long? = null,
    val date: LocalDate,
    val description: String = "",
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val goalId: Long? = null,
    val projectId: Long? = null,
    val assetId: Long? = null,
    val scheduledId: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "scheduled_transactions",
    foreignKeys = [
        ForeignKey(entity = AccountEntity::class, parentColumns = ["id"], childColumns = ["accountId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = CategoryEntity::class, parentColumns = ["id"], childColumns = ["categoryId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("accountId"), Index("categoryId"), Index("nextDueDate")],
)
data class ScheduledTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: TxType,
    val amountMinor: Long,
    val currency: String,
    val accountId: Long,
    val categoryId: Long? = null,
    val frequency: Frequency,
    val interval: Int = 1,
    val nextDueDate: LocalDate,
    /** First due date of the series; occurrences are computed from it (schema v2). */
    val anchorDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    val remindDaysBefore: Int? = null,
    val isBill: Boolean = false,
    val isActive: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "budgets",
    foreignKeys = [ForeignKey(entity = CategoryEntity::class, parentColumns = ["id"], childColumns = ["categoryId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("categoryId")],
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val period: BudgetPeriod,
    /** null = all expenses in [currency]. */
    val categoryId: Long? = null,
    val amountMinor: Long,
    val currency: String,
    val alertPercent: Int = 80,
    val isActive: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "debts", indices = [Index("dueDate")])
data class DebtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val direction: DebtDirection,
    val counterparty: String,
    val title: String,
    val principalMinor: Long,
    val currency: String,
    val startDate: LocalDate,
    val dueDate: LocalDate? = null,
    val installmentAmountMinor: Long? = null,
    val installmentFrequency: Frequency? = null,
    val remindDaysBefore: Int? = null,
    val notes: String = "",
    val isClosed: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "debt_payments",
    foreignKeys = [
        ForeignKey(entity = DebtEntity::class, parentColumns = ["id"], childColumns = ["debtId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = TransactionEntity::class, parentColumns = ["id"], childColumns = ["transactionId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("debtId"), Index("transactionId")],
)
data class DebtPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val debtId: Long,
    val amountMinor: Long,
    val date: LocalDate,
    val transactionId: Long? = null,
    val note: String = "",
    val createdAt: Long,
)
