package com.sfary.namaa.data.db.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.sfary.namaa.adhkar.AdhkarSessionKind
import com.sfary.namaa.data.db.entity.AdhkarProgressEntity
import com.sfary.namaa.data.db.entity.DhikrCountEntity
import com.sfary.namaa.data.db.entity.DhikrCounterEntity
import com.sfary.namaa.data.db.entity.DhikrEntity
import com.sfary.namaa.data.db.entity.DhikrGoalEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

data class DhikrRow(@Embedded val dhikr: DhikrEntity, val todayCount: Int)

data class DhikrGoalRow(@Embedded val goal: DhikrGoalEntity, val builtInKey: String?, val text: String?, val done: Long)

data class DhikrTotals(val today: Long, val month: Long, val year: Long)

data class DayCount(val date: LocalDate, val count: Int)

@Dao
interface AdhkarDao {
    @Query(
        """
        SELECT d.*, COALESCE((SELECT c.count FROM dhikr_counts c WHERE c.dhikrId = d.id AND c.date = :today), 0) AS todayCount
        FROM dhikrs d WHERE d.isArchived = 0 ORDER BY d.sortOrder, d.id
        """,
    )
    fun observeDhikrs(today: LocalDate): Flow<List<DhikrRow>>
    @Query("SELECT * FROM dhikrs WHERE id = :id") suspend fun dhikr(id: Long): DhikrEntity?
    @Query("SELECT * FROM dhikrs WHERE isArchived = 0 ORDER BY sortOrder, id LIMIT 1") suspend fun firstDhikr(): DhikrEntity?
    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM dhikrs") suspend fun maxSortOrder(): Int
    @Insert suspend fun insertDhikr(d: DhikrEntity): Long
    @Query("DELETE FROM dhikrs WHERE id = :id AND builtInKey IS NULL") suspend fun deleteCustomDhikr(id: Long): Int

    @Query("SELECT count FROM dhikr_counts WHERE dhikrId = :dhikrId AND date = :date") suspend fun countOn(dhikrId: Long, date: LocalDate): Int?
    @Upsert suspend fun upsertCount(c: DhikrCountEntity)
    @Query("SELECT date, count FROM dhikr_counts WHERE dhikrId = :dhikrId AND date >= :from ORDER BY date")
    suspend fun dailyCounts(dhikrId: Long, from: LocalDate): List<DayCount>
    @Query("SELECT COALESCE(SUM(count), 0) FROM dhikr_counts WHERE dhikrId = :dhikrId AND date BETWEEN :from AND :to")
    suspend fun sum(dhikrId: Long, from: LocalDate, to: LocalDate): Long

    @Query(
        """
        SELECT COALESCE((SELECT SUM(count) FROM dhikr_counts WHERE date = :today), 0) AS today,
               COALESCE((SELECT SUM(count) FROM dhikr_counts WHERE date BETWEEN :monthStart AND :today), 0) AS month,
               COALESCE((SELECT SUM(count) FROM dhikr_counts WHERE date BETWEEN :yearStart AND :today), 0) AS year
        """,
    )
    fun observeTotals(today: LocalDate, monthStart: LocalDate, yearStart: LocalDate): Flow<DhikrTotals>

    @Query(
        """
        SELECT g.*, d.builtInKey AS builtInKey, d.text AS text,
          COALESCE((SELECT SUM(c.count) FROM dhikr_counts c WHERE c.dhikrId = g.dhikrId AND c.date <= :today
             AND c.date >= CASE g.period WHEN 'DAILY' THEN :today WHEN 'MONTHLY' THEN :monthStart ELSE :yearStart END), 0) AS done
        FROM dhikr_goals g JOIN dhikrs d ON d.id = g.dhikrId
        ORDER BY CASE g.period WHEN 'DAILY' THEN 0 WHEN 'MONTHLY' THEN 1 ELSE 2 END, g.id
        """,
    )
    fun observeGoals(today: LocalDate, monthStart: LocalDate, yearStart: LocalDate): Flow<List<DhikrGoalRow>>
    @Query("SELECT * FROM dhikr_goals WHERE period = 'DAILY' AND reminderMinutes IS NOT NULL") suspend fun dailyGoalsWithReminder(): List<DhikrGoalEntity>
    @Query("SELECT * FROM dhikr_goals WHERE id = :id") suspend fun goal(id: Long): DhikrGoalEntity?
    @Insert suspend fun insertGoal(g: DhikrGoalEntity): Long
    @Update suspend fun updateGoal(g: DhikrGoalEntity)
    @Query("DELETE FROM dhikr_goals WHERE id = :id") suspend fun deleteGoal(id: Long)

    @Query("SELECT * FROM dhikr_counter WHERE id = 1") fun observeCounter(): Flow<DhikrCounterEntity?>
    @Query("SELECT * FROM dhikr_counter WHERE id = 1") suspend fun counter(): DhikrCounterEntity?
    @Upsert suspend fun upsertCounter(c: DhikrCounterEntity)

    @Query("SELECT * FROM adhkar_progress WHERE date = :date AND session = :session")
    fun observeProgress(date: LocalDate, session: AdhkarSessionKind): Flow<List<AdhkarProgressEntity>>
    @Query("SELECT * FROM adhkar_progress WHERE date = :date AND session = :session")
    suspend fun progress(date: LocalDate, session: AdhkarSessionKind): List<AdhkarProgressEntity>
    @Upsert suspend fun upsertProgress(p: AdhkarProgressEntity)
    @Query("DELETE FROM adhkar_progress WHERE date = :date AND session = :session") suspend fun clearProgress(date: LocalDate, session: AdhkarSessionKind)
}
