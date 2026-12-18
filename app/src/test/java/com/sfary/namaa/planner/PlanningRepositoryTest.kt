package com.sfary.namaa.planner

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sfary.namaa.R
import com.sfary.namaa.data.db.entity.AccountEntity
import com.sfary.namaa.data.db.entity.AccountType
import com.sfary.namaa.data.db.entity.GoalCategory
import com.sfary.namaa.data.db.entity.GoalEntity
import com.sfary.namaa.data.db.entity.GoalProgressMode
import com.sfary.namaa.data.db.entity.GoalStatus
import com.sfary.namaa.data.db.entity.HabitEntity
import com.sfary.namaa.data.db.entity.HabitFrequency
import com.sfary.namaa.data.db.entity.OwnerType
import com.sfary.namaa.data.db.entity.RepeatFreq
import com.sfary.namaa.data.db.entity.TaskEntity
import com.sfary.namaa.data.db.entity.TxType
import com.sfary.namaa.data.repo.Activity
import com.sfary.namaa.data.repo.PlanningRepository
import com.sfary.namaa.data.repo.TaskView
import com.sfary.namaa.data.repo.TransactionInput
import com.sfary.namaa.data.repo.ValidationException
import com.sfary.namaa.data.repo.percent
import com.sfary.namaa.domain.time.RepeatRule
import com.sfary.namaa.testing.TestNamaaApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

@RunWith(AndroidJUnit4::class)
@Config(application = TestNamaaApp::class)
class PlanningRepositoryTest {
    private val container = ApplicationProvider.getApplicationContext<TestNamaaApp>().testContainer
    private val repo: PlanningRepository = container.planningRepository
    private fun d(day: Int, month: Int = 12, year: Int = 2026) = LocalDate.of(year, month, day)
    private fun task(title: String, due: LocalDate? = null, goal: Long? = null, repeat: RepeatFreq = RepeatFreq.NONE, interval: Int = 1, weekdays: Set<DayOfWeek> = emptySet(),
                     until: LocalDate? = null, reminder: LocalDateTime? = null) =
        TaskEntity(title = title, dueDate = due, goalId = goal, repeatFreq = repeat, repeatInterval = interval, repeatWeekdays = RepeatRule.maskOf(weekdays),
            repeatUntil = until, reminderAt = reminder, createdAt = 0, updatedAt = 0)

    @Test fun goalWithRelatedTasks() = runBlocking {
        // AT-009
        val goal = repo.saveGoal(GoalEntity(title = "Learn Spanish", category = GoalCategory.EDUCATIONAL, startDate = d(1), progressMode = GoalProgressMode.TASKS, createdAt = 0, updatedAt = 0))
        val t1 = repo.saveTask(task("Buy course", d(2), goal))
        repo.saveTask(task("Lesson 1", d(3), goal))
        repo.saveTask(task("Lesson 2", d(4), goal))
        repo.saveTask(task("Unrelated", d(4)))
        assertEquals(3, repo.observeTasksFor(goalId = goal).first().size)
        repo.completeTask(t1, today = d(2))
        val row = repo.goalRow(goal)!!
        assertEquals(1, row.tasksDone); assertEquals(3, row.tasksTotal)
        assertEquals(33, row.percent()) // 1/3 floored
        assertTrue(repo.observeActivity(OwnerType.GOAL, goal).first().any { it.action == Activity.TASK_DONE && it.detail == "Buy course" })

        repo.deleteGoal(goal)
        assertNull(repo.goal(goal))
        assertEquals(4, container.database.planningDao().observeTasks(done = null).first().size) // tasks survive
        assertTrue(container.database.planningDao().observeTasks(done = null).first().all { it.task.goalId == null })
    }

    @Test fun financialGoalFollowsLinkedSavingsAccount() = runBlocking {
        // AT-010: car fund of 60,000.00 linked to a savings account
        val fin = container.financeRepository
        val bank = fin.saveAccount(AccountEntity(name = "Bank", type = AccountType.BANK, currency = "USD", openingBalanceMinor = 5_000_000, createdAt = 0, updatedAt = 0))
        val savings = fin.saveAccount(AccountEntity(name = "Car fund", type = AccountType.SAVINGS, currency = "USD", openingBalanceMinor = 1_000_000, createdAt = 0, updatedAt = 0))
        val goal = repo.saveGoal(GoalEntity(title = "Car", category = GoalCategory.FINANCIAL, startDate = d(1), progressMode = GoalProgressMode.FINANCIAL,
            targetValue = 6_000_000, linkedAccountId = savings, createdAt = 0, updatedAt = 0))
        assertEquals("USD", repo.goal(goal)!!.currency) // taken from the account
        assertEquals(16, repo.goalRow(goal)!!.percent()) // 10,000 / 60,000 = 16.67 → 16
        fin.saveTransaction(TransactionInput(type = TxType.TRANSFER, amountMinor = 2_000_000, accountId = bank, toAccountId = savings, date = d(5), goalId = goal))
        assertEquals(50, repo.goalRow(goal)!!.percent()) // 30,000 / 60,000
        assertEquals(1, fin.observeTransactions(goalId = goal).first().size)
        // A goal-related expense from another account does not change progress (it is shown in the goal history).
        fin.saveTransaction(TransactionInput(type = TxType.EXPENSE, amountMinor = 50_000, accountId = bank, date = d(6), goalId = goal))
        assertEquals(50, repo.goalRow(goal)!!.percent())
        repo.setGoalStatus(goal, GoalStatus.COMPLETED)
        assertEquals(100, repo.goalRow(goal)!!.percent())
        assertNotNull(repo.goal(goal)!!.completedAt)
        repo.setGoalStatus(goal, GoalStatus.ACTIVE)
        assertNull(repo.goal(goal)!!.completedAt)
    }

    @Test fun targetValueManualAndMilestoneProgress() = runBlocking {
        val books = repo.saveGoal(GoalEntity(title = "Read 24 books", category = GoalCategory.PERSONAL, startDate = d(1), progressMode = GoalProgressMode.TARGET_VALUE, targetValue = 24, unit = "books", createdAt = 0, updatedAt = 0))
        repo.updateGoalProgress(books, 6)
        assertEquals(25, repo.goalRow(books)!!.percent())
        assertTrue(repo.observeActivity(OwnerType.GOAL, books).first().any { it.action == Activity.PROGRESS && it.detail == "6" })

        val manual = repo.saveGoal(GoalEntity(title = "Fitness", category = GoalCategory.HEALTH, startDate = d(1), progressMode = GoalProgressMode.MANUAL, createdAt = 0, updatedAt = 0))
        repo.updateGoalProgress(manual, 140)
        assertEquals(100, repo.goal(manual)!!.manualProgress)

        val ms = repo.saveGoal(GoalEntity(title = "House", category = GoalCategory.FAMILY, startDate = d(1), progressMode = GoalProgressMode.MILESTONES, createdAt = 0, updatedAt = 0))
        val m1 = repo.addMilestone(OwnerType.GOAL, ms, "Deposit", d(1, 3, 2027))
        repo.addMilestone(OwnerType.GOAL, ms, "Mortgage", null)
        repo.addMilestone(OwnerType.GOAL, ms, "Move in", null)
        repo.toggleMilestone(m1)
        assertEquals(33, repo.goalRow(ms)!!.percent())
        repo.toggleMilestone(m1)
        assertEquals(0, repo.goalRow(ms)!!.percent())
    }

    @Test fun goalValidation() = runBlocking {
        suspend fun err(res: Int, g: GoalEntity) = try { repo.saveGoal(g); fail() } catch (e: ValidationException) { assertEquals(res, e.messageRes) }
        val base = GoalEntity(title = "X", category = GoalCategory.PERSONAL, startDate = d(10), createdAt = 0, updatedAt = 0)
        err(R.string.error_required, base.copy(title = " "))
        err(R.string.goal_error_dates, base.copy(targetDate = d(9)))
        err(R.string.goal_error_target, base.copy(progressMode = GoalProgressMode.TARGET_VALUE, targetValue = null))
        err(R.string.goal_error_target, base.copy(progressMode = GoalProgressMode.FINANCIAL, targetValue = 0, currency = "USD"))
    }

    @Test fun recurringTaskCreatesNextOccurrenceOnSchedule() = runBlocking {
        // AT-011: monthly on the 31st with a reminder at 09:00 the day before and two subtasks
        val id = repo.saveTask(task("Pay card", d(31, 1, 2027), repeat = RepeatFreq.MONTHLY, reminder = LocalDateTime.of(2027, 1, 30, 9, 0)))
        repo.addSubtask(id, "Check statement"); repo.addSubtask(id, "Transfer money")
        val next = repo.completeTask(id, today = d(31, 1, 2027))!!
        val n = repo.task(next)!!
        assertTrue(repo.task(id)!!.isDone)
        assertEquals(d(28, 2, 2027), n.dueDate)
        assertEquals(LocalDateTime.of(2027, 2, 27, 9, 0), n.reminderAt) // same offset before the due date
        assertEquals(id, n.seriesId)
        assertEquals(2, container.database.planningDao().subtasks(next).size)
        assertFalse(container.database.planningDao().subtasks(next).any { it.isDone })
        val third = repo.completeTask(next, today = d(28, 2, 2027))!!
        assertEquals(d(31, 3, 2027), repo.task(third)!!.dueDate) // anchored, no drift to the 28th
    }

    @Test fun recurringTaskSkipsMissedDatesAndRespectsWeekdaysAndUntil() = runBlocking {
        // Daily task due Dec 1, completed on Dec 10: next is Dec 10 (today), not Dec 2.
        val daily = repo.saveTask(task("Water plants", d(1), repeat = RepeatFreq.DAILY))
        assertEquals(d(10), repo.task(repo.completeTask(daily, today = d(10))!!)!!.dueDate)
        // Weekly on Mon/Thu: due Monday Dec 14 → Thursday Dec 17
        val weekly = repo.saveTask(task("Gym", d(14), repeat = RepeatFreq.WEEKLY, weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY)))
        assertEquals(d(17), repo.task(repo.completeTask(weekly, today = d(14))!!)!!.dueDate)
        // Series ending Dec 20: completing the Dec 20 occurrence creates nothing
        val ending = repo.saveTask(task("Course", d(20), repeat = RepeatFreq.DAILY, until = d(20)))
        assertNull(repo.completeTask(ending, today = d(20)))
        // Non-repeating tasks never spawn, and completing twice is a no-op
        val once = repo.saveTask(task("Once", d(5)))
        assertNull(repo.completeTask(once, today = d(5)))
        assertNull(repo.completeTask(once, today = d(5)))
        try { repo.saveTask(task("No date", repeat = RepeatFreq.DAILY)); fail() } catch (e: ValidationException) { assertEquals(R.string.task_error_repeat_needs_date, e.messageRes) }
    }

    @Test fun viewsPostponeAndReopen() = runBlocking {
        val today = d(18)
        val overdue = repo.saveTask(task("Overdue", d(15)))
        repo.saveTask(task("Today", today)); repo.saveTask(task("Later", d(25))); repo.saveTask(task("Someday"))
        assertEquals(listOf("Overdue", "Today"), repo.observeTasks(TaskView.TODAY, today).first().map { it.task.title })
        assertEquals(listOf("Later"), repo.observeTasks(TaskView.UPCOMING, today).first().map { it.task.title })
        assertEquals(listOf("Someday"), repo.observeTasks(TaskView.NO_DATE, today).first().map { it.task.title })
        assertEquals(4, repo.observeTasks(TaskView.ALL, today).first().size)

        repo.saveTask(repo.task(overdue)!!.copy(reminderAt = LocalDateTime.of(2026, 12, 15, 8, 0)))
        repo.postponeTask(overdue, d(19))
        val p = repo.task(overdue)!!
        assertEquals(d(19), p.dueDate); assertEquals(LocalDateTime.of(2026, 12, 19, 8, 0), p.reminderAt); assertEquals(1, p.postponeCount)

        repo.completeTask(overdue, today)
        assertEquals(listOf("Overdue"), repo.observeTasks(TaskView.DONE, today).first().map { it.task.title })
        repo.reopenTask(overdue)
        assertFalse(repo.task(overdue)!!.isDone)
    }

    @Test fun habitsCheckInsAndStats() = runBlocking {
        val h = repo.saveHabit(HabitEntity(title = "Read", frequency = HabitFrequency.DAILY, startDate = d(10), createdAt = 0, updatedAt = 0))
        listOf(10, 11, 12, 14, 15, 16).forEach { repo.checkIn(h, d(it)) }
        repo.checkIn(h, d(16)); repo.checkIn(h, d(16), -1) // add then undo extra
        val stats = repo.habitStats(repo.habit(h)!!, d(17), DayOfWeek.SATURDAY)
        assertEquals(3, stats.currentStreak) // 14,15,16 (today open)
        assertEquals(3, stats.bestStreak)
        assertEquals(6, stats.totalCompletions)
        repo.checkIn(h, d(12), -5) // cannot go below zero; removes the log
        assertNull(container.database.planningDao().log(h, d(12)))
        try { repo.saveHabit(HabitEntity(title = "Bad", frequency = HabitFrequency.WEEKLY, targetPerPeriod = 0, startDate = d(1), createdAt = 0, updatedAt = 0)); fail() }
        catch (e: ValidationException) { assertEquals(R.string.habit_error_target, e.messageRes) }
    }
}
