package com.sfary.namaa.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.sfary.namaa.data.db.entity.ReviewEntity
import com.sfary.namaa.data.db.entity.ReviewPeriod
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

data class StatusCount(val status: String, val count: Int)
data class HabitPeriodCount(val habitId: Long, val title: String, val checkIns: Int)
data class Achievement(val kind: String, val title: String, val at: Long)

/** Period statistics for reports and reviews. Instants are epoch ms; dates are epoch days. */
@Dao
interface ReportsDao {
    @Query("SELECT COUNT(*) FROM tasks WHERE isDone = 1 AND doneAt BETWEEN :fromMs AND :toMs") fun tasksCompleted(fromMs: Long, toMs: Long): Flow<Int>
    @Query("SELECT COUNT(*) FROM tasks WHERE parentId IS NULL AND dueDate BETWEEN :from AND :to") fun tasksDue(from: LocalDate, to: LocalDate): Flow<Int>
    @Query("SELECT COUNT(*) FROM tasks WHERE parentId IS NULL AND dueDate BETWEEN :from AND :to AND isDone = 1") fun tasksDueDone(from: LocalDate, to: LocalDate): Flow<Int>
    @Query("SELECT COUNT(*) FROM tasks WHERE parentId IS NULL AND isDone = 0 AND dueDate < :today") fun tasksOverdue(today: LocalDate): Flow<Int>
    @Query("SELECT COUNT(*) FROM tasks WHERE parentId IS NULL AND isDone = 0") fun tasksOpen(): Flow<Int>

    @Query("SELECT status, COUNT(*) AS count FROM goals GROUP BY status") fun goalStatus(): Flow<List<StatusCount>>
    @Query("SELECT COUNT(*) FROM goals WHERE completedAt BETWEEN :fromMs AND :toMs") fun goalsCompleted(fromMs: Long, toMs: Long): Flow<Int>
    @Query("SELECT COUNT(*) FROM milestones WHERE isDone = 1 AND doneAt BETWEEN :fromMs AND :toMs") fun milestonesDone(fromMs: Long, toMs: Long): Flow<Int>

    @Query("SELECT status, COUNT(*) AS count FROM projects GROUP BY status") fun projectStatus(): Flow<List<StatusCount>>
    @Query("SELECT COUNT(*) FROM projects WHERE completedAt BETWEEN :fromMs AND :toMs") fun projectsCompleted(fromMs: Long, toMs: Long): Flow<Int>

    @Query(
        """
        SELECT h.id AS habitId, h.title AS title, COALESCE((SELECT SUM(l.count) FROM habit_logs l WHERE l.habitId = h.id AND l.date BETWEEN :from AND :to), 0) AS checkIns
        FROM habits h WHERE h.isArchived = 0 ORDER BY h.title COLLATE NOCASE
        """,
    )
    fun habitCheckIns(from: LocalDate, to: LocalDate): Flow<List<HabitPeriodCount>>

    @Query("SELECT COUNT(*) FROM notes WHERE deletedAt IS NULL AND createdAt BETWEEN :fromMs AND :toMs") fun notesWritten(fromMs: Long, toMs: Long): Flow<Int>

    @Query(
        """
        SELECT 'GOAL' AS kind, title, completedAt AS at FROM goals WHERE completedAt BETWEEN :fromMs AND :toMs
        UNION ALL SELECT 'MILESTONE' AS kind, title, doneAt AS at FROM milestones WHERE isDone = 1 AND doneAt BETWEEN :fromMs AND :toMs
        UNION ALL SELECT 'PROJECT' AS kind, name AS title, completedAt AS at FROM projects WHERE completedAt BETWEEN :fromMs AND :toMs
        UNION ALL SELECT 'DEBT' AS kind, counterparty AS title, updatedAt AS at FROM debts WHERE isClosed = 1 AND updatedAt BETWEEN :fromMs AND :toMs
        ORDER BY at DESC LIMIT 100
        """,
    )
    fun achievements(fromMs: Long, toMs: Long): Flow<List<Achievement>>

    // Reviews
    @Query("SELECT * FROM reviews ORDER BY periodStart DESC, periodType") fun observeReviews(): Flow<List<ReviewEntity>>
    @Query("SELECT * FROM reviews WHERE periodType = :type AND periodStart = :start") suspend fun review(type: ReviewPeriod, start: LocalDate): ReviewEntity?
    @Insert suspend fun insertReview(r: ReviewEntity): Long
    @Update suspend fun updateReview(r: ReviewEntity)
    @Query("DELETE FROM reviews WHERE id = :id") suspend fun deleteReview(id: Long)
}
