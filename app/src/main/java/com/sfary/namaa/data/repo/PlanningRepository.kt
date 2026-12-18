package com.sfary.namaa.data.repo

import androidx.room.withTransaction
import com.sfary.namaa.R
import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.db.NamaaDatabase
import com.sfary.namaa.data.db.dao.GoalRow
import com.sfary.namaa.data.db.dao.TaskRow
import com.sfary.namaa.data.db.entity.ActivityEntity
import com.sfary.namaa.data.db.entity.GoalEntity
import com.sfary.namaa.data.db.entity.GoalProgressMode
import com.sfary.namaa.data.db.entity.GoalStatus
import com.sfary.namaa.data.db.entity.HabitEntity
import com.sfary.namaa.data.db.entity.HabitFrequency
import com.sfary.namaa.data.db.entity.HabitLogEntity
import com.sfary.namaa.data.db.entity.MilestoneEntity
import com.sfary.namaa.data.db.entity.OwnerType
import com.sfary.namaa.data.db.entity.RepeatFreq
import com.sfary.namaa.data.db.entity.TaskEntity
import com.sfary.namaa.domain.goals.GoalProgress
import com.sfary.namaa.domain.goals.ProgressInput
import com.sfary.namaa.domain.goals.ProgressMode
import com.sfary.namaa.domain.habits.HabitPeriod
import com.sfary.namaa.domain.habits.HabitStats
import com.sfary.namaa.domain.habits.HabitStatsResult
import com.sfary.namaa.domain.time.Freq
import com.sfary.namaa.domain.time.Recurrence
import com.sfary.namaa.domain.time.RepeatRule
import kotlinx.coroutines.flow.Flow
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class TaskView { TODAY, UPCOMING, ALL, NO_DATE, DONE }

object Activity {
    const val CREATED = "CREATED"
    const val UPDATED = "UPDATED"
    const val STATUS = "STATUS"
    const val PROGRESS = "PROGRESS"
    const val MILESTONE_DONE = "MILESTONE_DONE"
    const val MILESTONE_ADDED = "MILESTONE_ADDED"
    const val TASK_DONE = "TASK_DONE"
    const val COMPLETED = "COMPLETED"
}

fun GoalRow.progressInput() = ProgressInput(
    mode = ProgressMode.valueOf(goal.progressMode.name), manualPercent = goal.manualProgress, targetValue = goal.targetValue,
    currentValue = goal.currentValue, linkedBalance = linkedBalance, milestonesDone = milestonesDone, milestonesTotal = milestonesTotal,
    tasksDone = tasksDone, tasksTotal = tasksTotal, completed = goal.status == GoalStatus.COMPLETED,
)

fun GoalRow.percent(): Int = GoalProgress.percent(progressInput())

fun TaskEntity.repeatRule(): RepeatRule = RepeatRule(
    when (repeatFreq) { RepeatFreq.NONE -> Freq.NONE; RepeatFreq.DAILY -> Freq.DAILY; RepeatFreq.WEEKLY -> Freq.WEEKLY; RepeatFreq.MONTHLY -> Freq.MONTHLY; RepeatFreq.YEARLY -> Freq.YEARLY },
    repeatInterval.coerceAtLeast(1), RepeatRule.daysOf(repeatWeekdays), repeatUntil,
)

class PlanningRepository(
    private val dbProvider: () -> NamaaDatabase,
    private val links: LinkRepository,
    private val attachments: AttachmentRepository,
    private val time: TimeProvider,
    private val onChanged: () -> Unit = {},
) {
    private val db get() = dbProvider()
    private val dao get() = db.planningDao()

    private suspend fun log(type: OwnerType, id: Long, action: String, detail: String = "") =
        db.activityDao().insert(ActivityEntity(ownerType = type, ownerId = id, action = action, detail = detail, at = time.nowMillis()))

    // ---------------- Goals ----------------
    fun observeGoals(): Flow<List<GoalRow>> = dao.observeGoals()
    fun observeGoal(id: Long): Flow<GoalRow?> = dao.observeGoal(id)
    fun observeMilestones(type: OwnerType, id: Long) = dao.observeMilestones(type, id)
    fun observeActivity(type: OwnerType, id: Long) = db.activityDao().observeFor(type, id)
    suspend fun goal(id: Long) = dao.goal(id)
    suspend fun goalRow(id: Long) = dao.goalRow(id)

    suspend fun saveGoal(g: GoalEntity): Long {
        if (g.title.isBlank()) throw ValidationException(R.string.error_required)
        if (g.targetDate != null && g.targetDate.isBefore(g.startDate)) throw ValidationException(R.string.goal_error_dates)
        if (g.progressMode in setOf(GoalProgressMode.TARGET_VALUE, GoalProgressMode.FINANCIAL) && (g.targetValue == null || g.targetValue <= 0)) {
            throw ValidationException(R.string.goal_error_target)
        }
        if (g.progressMode == GoalProgressMode.FINANCIAL && g.currency == null && g.linkedAccountId == null) throw ValidationException(R.string.fin_error_currency)
        if (g.linkedAccountId != null) {
            val acc = db.financeDao().account(g.linkedAccountId) ?: throw ValidationException(R.string.fin_error_account)
            if (g.currency != null && acc.currency != g.currency) throw ValidationException(R.string.goal_error_account_currency)
        }
        val now = time.nowMillis()
        val clean = g.copy(title = g.title.trim(), description = g.description.trim(), manualProgress = g.manualProgress.coerceIn(0, 100),
            currency = if (g.progressMode == GoalProgressMode.FINANCIAL) g.currency ?: g.linkedAccountId?.let { db.financeDao().account(it)?.currency } else g.currency)
        val id = db.withTransaction {
            if (g.id == 0L) dao.insertGoal(clean.copy(createdAt = now, updatedAt = now)).also { log(OwnerType.GOAL, it, Activity.CREATED) }
            else {
                val old = dao.goal(g.id) ?: throw ValidationException(R.string.error_generic)
                dao.updateGoal(clean.copy(createdAt = old.createdAt, updatedAt = now, completedAt = completedAt(old, clean, now)))
                if (old.status != clean.status) log(OwnerType.GOAL, g.id, Activity.STATUS, clean.status.name)
                else if (old.currentValue != clean.currentValue || old.manualProgress != clean.manualProgress) log(OwnerType.GOAL, g.id, Activity.PROGRESS, progressDetail(clean))
                else log(OwnerType.GOAL, g.id, Activity.UPDATED)
                g.id
            }
        }
        onChanged()
        return id
    }

    private fun completedAt(old: GoalEntity, new: GoalEntity, now: Long) = when {
        new.status == GoalStatus.COMPLETED && old.status != GoalStatus.COMPLETED -> now
        new.status == GoalStatus.COMPLETED -> old.completedAt
        else -> null
    }

    private fun progressDetail(g: GoalEntity) = if (g.progressMode == GoalProgressMode.MANUAL) "${g.manualProgress}%" else g.currentValue.toString()

    suspend fun setGoalStatus(id: Long, status: GoalStatus) {
        val g = dao.goal(id) ?: return
        saveGoal(g.copy(status = status))
    }

    /** Records progress for TARGET_VALUE (plain units) / FINANCIAL without account (minor units) / MANUAL (percent). */
    suspend fun updateGoalProgress(id: Long, value: Long) {
        val g = dao.goal(id) ?: return
        saveGoal(if (g.progressMode == GoalProgressMode.MANUAL) g.copy(manualProgress = value.toInt().coerceIn(0, 100)) else g.copy(currentValue = value))
    }

    /** Deleting a goal keeps its tasks and transactions (unlinked) but removes milestones, links and history. */
    suspend fun deleteGoal(id: Long) {
        attachments.deleteAllFor(OwnerType.GOAL, id)
        db.withTransaction {
            dao.deleteMilestonesFor(OwnerType.GOAL, id)
            links.removeAllFor(OwnerType.GOAL, id)
            db.activityDao().deleteFor(OwnerType.GOAL, id)
            dao.deleteGoal(id)
        }
        onChanged()
    }

    // ---------------- Milestones (goals and projects) ----------------
    suspend fun addMilestone(type: OwnerType, ownerId: Long, title: String, due: LocalDate?): Long {
        if (title.isBlank()) throw ValidationException(R.string.error_required)
        return db.withTransaction {
            dao.insertMilestone(MilestoneEntity(ownerType = type, ownerId = ownerId, title = title.trim(), dueDate = due, sortOrder = dao.nextMilestoneOrder(type, ownerId)))
                .also { log(type, ownerId, Activity.MILESTONE_ADDED, title.trim()) }
        }.also { onChanged() }
    }

    suspend fun toggleMilestone(id: Long) {
        db.withTransaction {
            val m = dao.milestone(id) ?: return@withTransaction
            val done = !m.isDone
            dao.updateMilestone(m.copy(isDone = done, doneAt = if (done) time.nowMillis() else null))
            if (done) log(m.ownerType, m.ownerId, Activity.MILESTONE_DONE, m.title)
        }
        onChanged()
    }

    suspend fun updateMilestone(m: MilestoneEntity) { if (m.title.isBlank()) throw ValidationException(R.string.error_required); dao.updateMilestone(m.copy(title = m.title.trim())); onChanged() }
    suspend fun deleteMilestone(id: Long) { dao.deleteMilestone(id); onChanged() }

    // ---------------- Tasks ----------------
    fun observeTasks(view: TaskView, today: LocalDate, goalId: Long? = null, projectId: Long? = null, search: String = ""): Flow<List<TaskRow>> = when (view) {
        TaskView.TODAY -> dao.observeTasks(done = false, dueTo = today, goalId = goalId, projectId = projectId, search = search)
        TaskView.UPCOMING -> dao.observeTasks(done = false, dueFrom = today.plusDays(1), goalId = goalId, projectId = projectId, search = search)
        TaskView.ALL -> dao.observeTasks(done = false, goalId = goalId, projectId = projectId, search = search)
        TaskView.NO_DATE -> dao.observeTasks(done = false, noDate = true, goalId = goalId, projectId = projectId, search = search)
        TaskView.DONE -> if (goalId == null && projectId == null && search.isBlank()) dao.observeDone() else dao.observeTasks(done = true, goalId = goalId, projectId = projectId, search = search)
    }
    fun observeTasksFor(goalId: Long? = null, projectId: Long? = null) = dao.observeTasks(done = null, goalId = goalId, projectId = projectId)
    fun observeTask(id: Long) = dao.observeTask(id)
    fun observeSubtasks(id: Long) = dao.observeSubtasks(id)
    fun observeDueCount(today: LocalDate) = dao.observeDueCount(today)
    suspend fun task(id: Long) = dao.task(id)

    suspend fun saveTask(t: TaskEntity): Long {
        if (t.title.isBlank()) throw ValidationException(R.string.error_required)
        if (t.repeatFreq != RepeatFreq.NONE && t.dueDate == null) throw ValidationException(R.string.task_error_repeat_needs_date)
        if (t.repeatInterval < 1) throw ValidationException(R.string.fin_error_interval)
        if (t.repeatFreq == RepeatFreq.WEEKLY && t.repeatWeekdays == 0 && t.dueDate == null) throw ValidationException(R.string.task_error_repeat_needs_date)
        t.parentId?.let { pid -> if (pid == t.id || dao.task(pid)?.parentId != null) throw ValidationException(R.string.error_generic) }
        val now = time.nowMillis()
        val old = if (t.id == 0L) null else dao.task(t.id)
        // A recurring series is anchored at its due date; moving the date or changing the rule re-anchors it.
        val anchor = when {
            t.repeatFreq == RepeatFreq.NONE -> null
            old == null || old.repeatFreq != t.repeatFreq || old.dueDate != t.dueDate -> t.dueDate
            else -> old.repeatAnchor ?: t.dueDate
        }
        val clean = t.copy(title = t.title.trim(), notes = t.notes.trim(), category = t.category?.trim()?.ifBlank { null }, repeatAnchor = anchor)
        val id = if (old == null) dao.insertTask(clean.copy(sortOrder = dao.nextTaskOrder(), createdAt = now, updatedAt = now))
        else { dao.updateTask(clean.copy(createdAt = old.createdAt, updatedAt = now)); t.id }
        onChanged()
        return id
    }

    /**
     * Completes a task. For a recurring task the next occurrence is created on schedule (from the
     * series anchor), skipping dates already in the past; its reminder keeps the same offset.
     * Returns the id of the next occurrence, if one was created.
     */
    suspend fun completeTask(id: Long, today: LocalDate = time.today()): Long? {
        val next = db.withTransaction {
            val t = dao.task(id) ?: return@withTransaction null
            if (t.isDone) return@withTransaction null
            val now = time.nowMillis()
            dao.updateTask(t.copy(isDone = true, doneAt = now, updatedAt = now))
            t.goalId?.let { log(OwnerType.GOAL, it, Activity.TASK_DONE, t.title) }
            t.projectId?.let { log(OwnerType.PROJECT, it, Activity.TASK_DONE, t.title) }
            if (t.repeatFreq == RepeatFreq.NONE || t.dueDate == null || t.parentId != null) return@withTransaction null
            val rule = t.repeatRule()
            val anchor = t.repeatAnchor ?: t.dueDate
            var nextDate = Recurrence.next(anchor, rule, t.dueDate)
            while (nextDate != null && nextDate.isBefore(today)) nextDate = Recurrence.next(anchor, rule, nextDate)
            if (nextDate == null) return@withTransaction null
            val shift = ChronoUnit.DAYS.between(t.dueDate, nextDate)
            val newId = dao.insertTask(
                t.copy(id = 0, isDone = false, doneAt = null, dueDate = nextDate, reminderAt = t.reminderAt?.plusDays(shift),
                    seriesId = t.seriesId ?: t.id, repeatAnchor = anchor, postponeCount = 0, createdAt = now, updatedAt = now),
            )
            dao.subtasks(t.id).forEach { s -> dao.insertTask(s.copy(id = 0, parentId = newId, isDone = false, doneAt = null, createdAt = now, updatedAt = now)) }
            newId
        }
        onChanged()
        return next
    }

    suspend fun reopenTask(id: Long) {
        dao.task(id)?.let { dao.updateTask(it.copy(isDone = false, doneAt = null, updatedAt = time.nowMillis())) }
        onChanged()
    }

    suspend fun toggleTask(id: Long) {
        val t = dao.task(id) ?: return
        if (t.isDone) reopenTask(id) else completeTask(id)
    }

    /** Moves a task to [date] (its reminder moves by the same number of days). */
    suspend fun postponeTask(id: Long, date: LocalDate) {
        val t = dao.task(id) ?: return
        val shift = t.dueDate?.let { ChronoUnit.DAYS.between(it, date) } ?: 0
        dao.updateTask(t.copy(dueDate = date, reminderAt = t.reminderAt?.plusDays(shift), postponeCount = t.postponeCount + 1, updatedAt = time.nowMillis()))
        onChanged()
    }

    suspend fun addSubtask(parentId: Long, title: String): Long {
        val parent = dao.task(parentId) ?: throw ValidationException(R.string.error_generic)
        return saveTask(TaskEntity(title = title, parentId = parentId, goalId = parent.goalId, projectId = parent.projectId, priority = parent.priority, createdAt = 0, updatedAt = 0))
    }

    suspend fun deleteTask(id: Long) {
        attachments.deleteAllFor(OwnerType.TASK, id)
        db.withTransaction { links.removeAllFor(OwnerType.TASK, id); dao.deleteTask(id) } // subtasks cascade
        onChanged()
    }

    // ---------------- Habits ----------------
    fun observeHabits(includeArchived: Boolean = false) = dao.observeHabits(includeArchived)
    fun observeHabit(id: Long) = dao.observeHabit(id)
    fun observeLogs(habitId: Long, from: LocalDate, to: LocalDate) = dao.observeLogs(habitId, from, to)
    fun observeAllLogs(from: LocalDate, to: LocalDate) = dao.observeAllLogs(from, to)
    suspend fun habit(id: Long) = dao.habit(id)

    suspend fun saveHabit(h: HabitEntity): Long {
        if (h.title.isBlank()) throw ValidationException(R.string.error_required)
        if (h.targetPerPeriod < 1) throw ValidationException(R.string.habit_error_target)
        val now = time.nowMillis()
        val clean = h.copy(title = h.title.trim(), description = h.description.trim())
        return (if (h.id == 0L) dao.insertHabit(clean.copy(createdAt = now, updatedAt = now))
        else { dao.updateHabit(clean.copy(updatedAt = now)); h.id }).also { onChanged() }
    }

    suspend fun deleteHabit(id: Long) { db.withTransaction { links.removeAllFor(OwnerType.HABIT, id); dao.deleteHabit(id) }; onChanged() }

    /** Adds [delta] check-ins for [date] (negative to undo); never below zero. */
    suspend fun checkIn(habitId: Long, date: LocalDate, delta: Int = 1) {
        db.withTransaction {
            val current = dao.log(habitId, date)?.count ?: 0
            val next = (current + delta).coerceAtLeast(0)
            if (next == 0) dao.deleteLog(habitId, date) else dao.upsertLog(HabitLogEntity(habitId, date, next))
        }
        onChanged()
    }

    suspend fun habitStats(habit: HabitEntity, today: LocalDate, weekStart: DayOfWeek): HabitStatsResult =
        HabitStats.compute(dao.logs(habit.id).associate { it.date to it.count }, habit.frequency.toPeriod(), habit.targetPerPeriod, habit.startDate, today, weekStart)
}

fun HabitFrequency.toPeriod() = when (this) { HabitFrequency.DAILY -> HabitPeriod.DAILY; HabitFrequency.WEEKLY -> HabitPeriod.WEEKLY; HabitFrequency.MONTHLY -> HabitPeriod.MONTHLY }
