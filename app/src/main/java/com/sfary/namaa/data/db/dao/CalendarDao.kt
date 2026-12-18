package com.sfary.namaa.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sfary.namaa.data.db.entity.DebtEntity
import com.sfary.namaa.data.db.entity.EventEntity
import com.sfary.namaa.data.db.entity.ReminderEntity
import com.sfary.namaa.data.db.entity.ScheduledAlarmEntity
import com.sfary.namaa.data.db.entity.ScheduledTransactionEntity
import com.sfary.namaa.data.db.entity.SnoozeEntity
import com.sfary.namaa.data.db.entity.TaskEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalDateTime

data class DatedTitle(val id: Long, val title: String, val date: LocalDate, val remindDaysBefore: Int?)

@Dao
interface CalendarDao {
    // Events: one row per series; occurrences are expanded in code.
    @Query("SELECT * FROM events WHERE startAt <= :to AND (repeatFreq != 'NONE' AND (repeatUntil IS NULL OR repeatUntil >= :fromDate) OR endAt >= :from) ORDER BY startAt")
    fun observeEventsTouching(from: LocalDateTime, to: LocalDateTime, fromDate: LocalDate): Flow<List<EventEntity>>

    @Query("SELECT * FROM events WHERE startAt <= :to AND (repeatFreq != 'NONE' AND (repeatUntil IS NULL OR repeatUntil >= :fromDate) OR endAt >= :from) ORDER BY startAt")
    suspend fun eventsTouching(from: LocalDateTime, to: LocalDateTime, fromDate: LocalDate): List<EventEntity>

    @Query("SELECT * FROM events WHERE id = :id") suspend fun event(id: Long): EventEntity?
    @Insert suspend fun insertEvent(e: EventEntity): Long
    @Update suspend fun updateEvent(e: EventEntity)
    @Query("DELETE FROM events WHERE id = :id") suspend fun deleteEvent(id: Long)

    @Query("SELECT * FROM reminders WHERE isActive = 1 AND triggerAt <= :to AND (repeatFreq != 'NONE' OR triggerAt >= :from)")
    fun observeReminders(from: LocalDateTime, to: LocalDateTime): Flow<List<ReminderEntity>>
    @Query("SELECT * FROM reminders WHERE isActive = 1 AND triggerAt <= :to AND (repeatFreq != 'NONE' OR triggerAt >= :from)")
    suspend fun reminders(from: LocalDateTime, to: LocalDateTime): List<ReminderEntity>
    @Query("SELECT * FROM reminders WHERE id = :id") suspend fun reminder(id: Long): ReminderEntity?
    @Insert suspend fun insertReminder(r: ReminderEntity): Long
    @Update suspend fun updateReminder(r: ReminderEntity)
    @Query("DELETE FROM reminders WHERE id = :id") suspend fun deleteReminder(id: Long)

    // Other modules' dated items shown in the calendar and used for reminders.
    @Query("SELECT * FROM tasks WHERE isDone = 0 AND dueDate BETWEEN :from AND :to ORDER BY dueDate, dueTime")
    fun observeTasksDue(from: LocalDate, to: LocalDate): Flow<List<TaskEntity>>
    @Query("SELECT * FROM tasks WHERE isDone = 0 AND reminderAt IS NOT NULL AND reminderAt BETWEEN :from AND :to")
    suspend fun taskReminders(from: LocalDateTime, to: LocalDateTime): List<TaskEntity>

    @Query("SELECT * FROM scheduled_transactions WHERE isActive = 1 AND nextDueDate <= :to")
    fun observeScheduled(to: LocalDate): Flow<List<ScheduledTransactionEntity>>
    @Query("SELECT * FROM scheduled_transactions WHERE isActive = 1 AND nextDueDate <= :to")
    suspend fun scheduled(to: LocalDate): List<ScheduledTransactionEntity>

    @Query("SELECT * FROM debts WHERE isClosed = 0 AND dueDate IS NOT NULL AND dueDate <= :to")
    fun observeDebtsDue(to: LocalDate): Flow<List<DebtEntity>>
    @Query("SELECT * FROM debts WHERE isClosed = 0 AND dueDate IS NOT NULL AND dueDate <= :to")
    suspend fun debtsDue(to: LocalDate): List<DebtEntity>

    @Query("SELECT id, title, expiryDate AS date, remindDaysBefore FROM documents WHERE expiryDate IS NOT NULL AND expiryDate BETWEEN :from AND :to")
    fun observeDocumentExpiries(from: LocalDate, to: LocalDate): Flow<List<DatedTitle>>
    @Query("SELECT id, title, expiryDate AS date, remindDaysBefore FROM documents WHERE expiryDate IS NOT NULL AND expiryDate BETWEEN :from AND :to")
    suspend fun documentExpiries(from: LocalDate, to: LocalDate): List<DatedTitle>

    @Query("SELECT id, name AS title, nextMaintenanceDate AS date, NULL AS remindDaysBefore FROM assets WHERE isDisposed = 0 AND nextMaintenanceDate IS NOT NULL AND nextMaintenanceDate BETWEEN :from AND :to")
    fun observeMaintenanceDue(from: LocalDate, to: LocalDate): Flow<List<DatedTitle>>
    @Query("SELECT id, name AS title, nextMaintenanceDate AS date, NULL AS remindDaysBefore FROM assets WHERE isDisposed = 0 AND nextMaintenanceDate IS NOT NULL AND nextMaintenanceDate BETWEEN :from AND :to")
    suspend fun maintenanceDue(from: LocalDate, to: LocalDate): List<DatedTitle>

    // Alarm bookkeeping and snoozes
    @Query("SELECT * FROM scheduled_alarms") suspend fun scheduledAlarms(): List<ScheduledAlarmEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertAlarm(a: ScheduledAlarmEntity)
    @Query("DELETE FROM scheduled_alarms WHERE reminderKey = :key") suspend fun deleteAlarm(key: String)
    @Query("DELETE FROM scheduled_alarms") suspend fun clearAlarms()

    @Query("SELECT * FROM snoozes WHERE untilEpochMs > :now") suspend fun activeSnoozes(now: Long): List<SnoozeEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertSnooze(s: SnoozeEntity)
    @Query("DELETE FROM snoozes WHERE untilEpochMs <= :now") suspend fun purgeSnoozes(now: Long)
    @Query("DELETE FROM snoozes WHERE reminderKey = :key") suspend fun deleteSnooze(key: String)
}
