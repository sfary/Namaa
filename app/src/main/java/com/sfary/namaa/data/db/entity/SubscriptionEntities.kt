package com.sfary.namaa.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.sfary.namaa.domain.subscriptions.Cycle
import java.time.LocalDate

enum class SubscriptionStatus { ACTIVE, PAUSED, CANCELLED }

/**
 * Something paid on a regular cycle (an app, the internet, insurance…). [anchorDate] is the first
 * renewal and keeps month-end renewals from drifting; [nextRenewal] moves on each confirmed renewal.
 * When an [accountId] is set, the amount is in that account's currency.
 */
@Entity(
    tableName = "subscriptions",
    foreignKeys = [
        ForeignKey(entity = AccountEntity::class, parentColumns = ["id"], childColumns = ["accountId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(entity = CategoryEntity::class, parentColumns = ["id"], childColumns = ["categoryId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("accountId"), Index("categoryId"), Index("nextRenewal")],
)
data class SubscriptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val amountMinor: Long,
    val currency: String,
    val cycle: Cycle,
    val anchorDate: LocalDate,
    val nextRenewal: LocalDate,
    val accountId: Long? = null,
    val categoryId: Long? = null,
    val trialEndsOn: LocalDate? = null,
    val remindDaysBefore: Int = 3,
    val status: SubscriptionStatus = SubscriptionStatus.ACTIVE,
    val notes: String = "",
    val createdAt: Long,
    val updatedAt: Long,
)

/** A confirmed renewal; [transactionId] is the expense recorded for it, if any. */
@Entity(
    tableName = "subscription_renewals",
    foreignKeys = [
        ForeignKey(entity = SubscriptionEntity::class, parentColumns = ["id"], childColumns = ["subscriptionId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = TransactionEntity::class, parentColumns = ["id"], childColumns = ["transactionId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("subscriptionId"), Index("transactionId")],
)
data class SubscriptionRenewalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subscriptionId: Long,
    val date: LocalDate,
    val amountMinor: Long,
    val currency: String,
    val transactionId: Long? = null,
    val createdAt: Long,
)
