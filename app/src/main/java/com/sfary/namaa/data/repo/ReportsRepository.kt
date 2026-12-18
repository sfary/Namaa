package com.sfary.namaa.data.repo

import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.db.NamaaDatabase
import com.sfary.namaa.data.db.dao.Achievement
import com.sfary.namaa.data.db.dao.CurrencyTotals
import com.sfary.namaa.data.db.dao.HabitPeriodCount
import com.sfary.namaa.data.db.dao.StatusCount
import com.sfary.namaa.data.db.entity.ReviewEntity
import com.sfary.namaa.data.db.entity.ReviewPeriod
import com.sfary.namaa.domain.time.DateRange
import com.sfary.namaa.domain.time.PeriodType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.time.ZoneId

/** Everything a review shows about its period, computed from the database. */
data class PeriodSummary(
    val range: DateRange,
    val totals: List<CurrencyTotals>,
    val tasksCompleted: Int,
    val tasksDue: Int,
    val tasksDueDone: Int,
    val goalsCompleted: Int,
    val milestonesDone: Int,
    val projectsCompleted: Int,
    val notesWritten: Int,
    val habits: List<HabitPeriodCount>,
    val achievements: List<Achievement>,
) {
    /** Share of tasks due in the period that are done (null when none were due). */
    val taskCompletionRate: Int? get() = if (tasksDue == 0) null else tasksDueDone * 100 / tasksDue
}

fun ReviewPeriod.toPeriodType() = when (this) { ReviewPeriod.DAILY -> PeriodType.DAILY; ReviewPeriod.WEEKLY -> PeriodType.WEEKLY; ReviewPeriod.MONTHLY -> PeriodType.MONTHLY; ReviewPeriod.ANNUAL -> PeriodType.ANNUAL }

class ReportsRepository(private val dbProvider: () -> NamaaDatabase, private val time: TimeProvider) {
    private val db get() = dbProvider()
    private val dao get() = db.reportsDao()

    private fun ms(range: DateRange, zone: ZoneId = ZoneId.systemDefault()): Pair<Long, Long> =
        range.start.atStartOfDay(zone).toInstant().toEpochMilli() to range.end.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1

    fun observeSummary(range: DateRange): Flow<PeriodSummary> {
        val (from, to) = ms(range)
        val counts = combine(dao.tasksCompleted(from, to), dao.tasksDue(range.start, range.end), dao.tasksDueDone(range.start, range.end), dao.goalsCompleted(from, to), dao.milestonesDone(from, to)) { a, b, c, d, e -> listOf(a, b, c, d, e) }
        val more = combine(dao.projectsCompleted(from, to), dao.notesWritten(from, to)) { a, b -> a to b }
        return combine(db.financeDao().observeTotals(range.start, range.end), counts, more, dao.habitCheckIns(range.start, range.end), dao.achievements(from, to)) { totals, c, m, habits, ach ->
            PeriodSummary(range, totals, c[0], c[1], c[2], c[3], c[4], m.first, m.second, habits, ach)
        }
    }

    fun observeGoalStatus(): Flow<List<StatusCount>> = dao.goalStatus()
    fun observeProjectStatus(): Flow<List<StatusCount>> = dao.projectStatus()
    fun observeOverdue(): Flow<Int> = dao.tasksOverdue(time.today())
    fun observeOpenTasks(): Flow<Int> = dao.tasksOpen()

    fun observeReviews(): Flow<List<ReviewEntity>> = dao.observeReviews()
    suspend fun review(type: ReviewPeriod, start: LocalDate) = dao.review(type, start)

    /** Creates or updates the single review of a period. */
    suspend fun saveReview(r: ReviewEntity): Long {
        val now = time.nowMillis()
        val existing = dao.review(r.periodType, r.periodStart)
        val clean = r.copy(wins = r.wins.trim(), challenges = r.challenges.trim(), lessons = r.lessons.trim(), plans = r.plans.trim(), mood = r.mood?.coerceIn(1, 5))
        return if (existing == null) dao.insertReview(clean.copy(id = 0, createdAt = now, updatedAt = now))
        else { dao.updateReview(clean.copy(id = existing.id, createdAt = existing.createdAt, updatedAt = now)); existing.id }
    }

    suspend fun deleteReview(id: Long) = dao.deleteReview(id)
}
