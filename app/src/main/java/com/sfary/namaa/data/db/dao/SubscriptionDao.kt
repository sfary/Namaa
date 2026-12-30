package com.sfary.namaa.data.db.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.sfary.namaa.data.db.entity.SubscriptionEntity
import com.sfary.namaa.data.db.entity.SubscriptionRenewalEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

data class SubscriptionRow(@Embedded val subscription: SubscriptionEntity, val accountName: String?, val renewals: Int)

private const val SUB_ROW = """
    SELECT s.*, (SELECT a.name FROM accounts a WHERE a.id = s.accountId) AS accountName,
           (SELECT COUNT(*) FROM subscription_renewals r WHERE r.subscriptionId = s.id) AS renewals
    FROM subscriptions s
"""

@Dao
interface SubscriptionDao {
    @Query("$SUB_ROW ORDER BY CASE s.status WHEN 'ACTIVE' THEN 0 WHEN 'PAUSED' THEN 1 ELSE 2 END, s.nextRenewal, s.name COLLATE NOCASE")
    fun observeAll(): Flow<List<SubscriptionRow>>
    @Query("$SUB_ROW WHERE s.id = :id") fun observe(id: Long): Flow<SubscriptionRow?>
    @Query("SELECT * FROM subscriptions WHERE id = :id") suspend fun get(id: Long): SubscriptionEntity?
    @Query("SELECT * FROM subscriptions WHERE status = 'ACTIVE'") suspend fun active(): List<SubscriptionEntity>
    @Query("SELECT * FROM subscriptions WHERE status = 'ACTIVE'") fun observeActive(): Flow<List<SubscriptionEntity>>
    @Query("SELECT * FROM subscriptions WHERE status = 'ACTIVE' AND nextRenewal <= :until ORDER BY nextRenewal LIMIT :limit")
    fun observeUpcoming(until: LocalDate, limit: Int): Flow<List<SubscriptionEntity>>
    @Insert suspend fun insert(s: SubscriptionEntity): Long
    @Update suspend fun update(s: SubscriptionEntity)
    @Query("DELETE FROM subscriptions WHERE id = :id") suspend fun delete(id: Long)

    @Query("SELECT * FROM subscription_renewals WHERE subscriptionId = :id ORDER BY date DESC, id DESC")
    fun observeRenewals(id: Long): Flow<List<SubscriptionRenewalEntity>>
    @Insert suspend fun insertRenewal(r: SubscriptionRenewalEntity): Long
}
