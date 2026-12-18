package com.sfary.namaa.data.db.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sfary.namaa.data.db.entity.GoalEntity
import com.sfary.namaa.data.db.entity.HabitEntity
import com.sfary.namaa.data.db.entity.HabitLogEntity
import com.sfary.namaa.data.db.entity.MilestoneEntity
import com.sfary.namaa.data.db.entity.OwnerType
import com.sfary.namaa.data.db.entity.TaskEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

data class GoalRow(
    @Embedded val goal: GoalEntity,
    val milestonesDone: Int,
    val milestonesTotal: Int,
    val tasksDone: Int,
    val tasksTotal: Int,
    val linkedBalance: Long?,
    val linkedAccountName: String?,
    val linkedCurrency: String?,
)

data class TaskRow(
    @Embedded val task: TaskEntity,
    val subtaskTotal: Int,
    val subtaskDone: Int,
    val goalTitle: String?,
    val projectName: String?,
)

private const val GOAL_ROW = """
    SELECT g.*,
      (SELECT COUNT(*) FROM milestones m WHERE m.ownerType = 'GOAL' AND m.ownerId = g.id AND m.isDone = 1) AS milestonesDone,
      (SELECT COUNT(*) FROM milestones m WHERE m.ownerType = 'GOAL' AND m.ownerId = g.id) AS milestonesTotal,
      (SELECT COUNT(*) FROM tasks t WHERE t.goalId = g.id AND t.isDone = 1) AS tasksDone,
      (SELECT COUNT(*) FROM tasks t WHERE t.goalId = g.id) AS tasksTotal,
      CASE WHEN g.linkedAccountId IS NULL THEN NULL ELSE
        (SELECT a.openingBalanceMinor
           + COALESCE((SELECT SUM(CASE WHEN t.type = 'INCOME' THEN t.amountMinor ELSE -t.amountMinor END) FROM transactions t WHERE t.accountId = a.id), 0)
           + COALESCE((SELECT SUM(COALESCE(t.toAmountMinor, t.amountMinor)) FROM transactions t WHERE t.type = 'TRANSFER' AND t.toAccountId = a.id), 0)
         FROM accounts a WHERE a.id = g.linkedAccountId) END AS linkedBalance,
      (SELECT a.name FROM accounts a WHERE a.id = g.linkedAccountId) AS linkedAccountName,
      (SELECT a.currency FROM accounts a WHERE a.id = g.linkedAccountId) AS linkedCurrency
    FROM goals g
"""

private const val TASK_ROW = """
    SELECT t.*,
      (SELECT COUNT(*) FROM tasks s WHERE s.parentId = t.id) AS subtaskTotal,
      (SELECT COUNT(*) FROM tasks s WHERE s.parentId = t.id AND s.isDone = 1) AS subtaskDone,
      (SELECT g.title FROM goals g WHERE g.id = t.goalId) AS goalTitle,
      (SELECT p.name FROM projects p WHERE p.id = t.projectId) AS projectName
    FROM tasks t
"""

@Dao
interface PlanningDao {
    // ---------- Goals ----------
    @Query("$GOAL_ROW ORDER BY CASE g.status WHEN 'ACTIVE' THEN 0 WHEN 'NOT_STARTED' THEN 1 WHEN 'ON_HOLD' THEN 2 WHEN 'COMPLETED' THEN 3 ELSE 4 END, CASE WHEN g.targetDate IS NULL THEN 1 ELSE 0 END, g.targetDate, g.title COLLATE NOCASE")
    fun observeGoals(): Flow<List<GoalRow>>

    @Query("$GOAL_ROW WHERE g.id = :id") fun observeGoal(id: Long): Flow<GoalRow?>
    @Query("$GOAL_ROW WHERE g.id = :id") suspend fun goalRow(id: Long): GoalRow?
    @Query("SELECT * FROM goals WHERE id = :id") suspend fun goal(id: Long): GoalEntity?
    @Insert suspend fun insertGoal(g: GoalEntity): Long
    @Update suspend fun updateGoal(g: GoalEntity)
    @Query("DELETE FROM goals WHERE id = :id") suspend fun deleteGoal(id: Long)

    // ---------- Milestones ----------
    @Query("SELECT * FROM milestones WHERE ownerType = :type AND ownerId = :id ORDER BY sortOrder, id")
    fun observeMilestones(type: OwnerType, id: Long): Flow<List<MilestoneEntity>>
    @Query("SELECT * FROM milestones WHERE id = :id") suspend fun milestone(id: Long): MilestoneEntity?
    @Query("SELECT COALESCE(MAX(sortOrder), 0) + 1 FROM milestones WHERE ownerType = :type AND ownerId = :id") suspend fun nextMilestoneOrder(type: OwnerType, id: Long): Int
    @Insert suspend fun insertMilestone(m: MilestoneEntity): Long
    @Update suspend fun updateMilestone(m: MilestoneEntity)
    @Query("DELETE FROM milestones WHERE id = :id") suspend fun deleteMilestone(id: Long)
    @Query("DELETE FROM milestones WHERE ownerType = :type AND ownerId = :id") suspend fun deleteMilestonesFor(type: OwnerType, id: Long)

    // ---------- Tasks ----------
    @Query(
        TASK_ROW + """
        WHERE t.parentId IS NULL
          AND (:done IS NULL OR t.isDone = :done)
          AND (:dueFrom IS NULL OR t.dueDate >= :dueFrom)
          AND (:dueTo IS NULL OR t.dueDate <= :dueTo)
          AND (:noDate = 0 OR t.dueDate IS NULL)
          AND (:goalId IS NULL OR t.goalId = :goalId)
          AND (:projectId IS NULL OR t.projectId = :projectId)
          AND (:search = '' OR t.title LIKE '%' || :search || '%' OR t.notes LIKE '%' || :search || '%')
        ORDER BY t.isDone, CASE WHEN t.dueDate IS NULL THEN 1 ELSE 0 END, t.dueDate, COALESCE(t.dueTime, 1440),
                 CASE t.priority WHEN 'URGENT' THEN 0 WHEN 'HIGH' THEN 1 WHEN 'MEDIUM' THEN 2 ELSE 3 END, t.sortOrder, t.id
        LIMIT :limit
        """,
    )
    fun observeTasks(
        done: Boolean? = false, dueFrom: LocalDate? = null, dueTo: LocalDate? = null, noDate: Boolean = false,
        goalId: Long? = null, projectId: Long? = null, search: String = "", limit: Int = 2000,
    ): Flow<List<TaskRow>>

    @Query("$TASK_ROW WHERE t.parentId IS NULL AND t.isDone = 1 ORDER BY t.doneAt DESC LIMIT :limit")
    fun observeDone(limit: Int = 500): Flow<List<TaskRow>>

    @Query("SELECT * FROM tasks WHERE parentId = :parentId ORDER BY sortOrder, id") fun observeSubtasks(parentId: Long): Flow<List<TaskEntity>>
    @Query("SELECT * FROM tasks WHERE parentId = :parentId ORDER BY sortOrder, id") suspend fun subtasks(parentId: Long): List<TaskEntity>
    @Query("SELECT * FROM tasks WHERE id = :id") suspend fun task(id: Long): TaskEntity?
    @Query("SELECT * FROM tasks WHERE id = :id") fun observeTask(id: Long): Flow<TaskEntity?>
    @Insert suspend fun insertTask(t: TaskEntity): Long
    @Update suspend fun updateTask(t: TaskEntity)
    @Query("DELETE FROM tasks WHERE id = :id") suspend fun deleteTask(id: Long)
    @Query("SELECT COALESCE(MAX(sortOrder), 0) + 1 FROM tasks") suspend fun nextTaskOrder(): Int
    @Query("SELECT COUNT(*) FROM tasks WHERE parentId IS NULL AND isDone = 0 AND dueDate <= :today") fun observeDueCount(today: LocalDate): Flow<Int>

    // ---------- Habits ----------
    @Query("SELECT * FROM habits WHERE (:includeArchived = 1 OR isArchived = 0) ORDER BY isArchived, title COLLATE NOCASE")
    fun observeHabits(includeArchived: Boolean = false): Flow<List<HabitEntity>>
    @Query("SELECT * FROM habits WHERE isArchived = 0") suspend fun observeHabitsOnce(): List<HabitEntity>
    @Query("SELECT * FROM habits WHERE id = :id") fun observeHabit(id: Long): Flow<HabitEntity?>
    @Query("SELECT * FROM habits WHERE id = :id") suspend fun habit(id: Long): HabitEntity?
    @Insert suspend fun insertHabit(h: HabitEntity): Long
    @Update suspend fun updateHabit(h: HabitEntity)
    @Query("DELETE FROM habits WHERE id = :id") suspend fun deleteHabit(id: Long)

    @Query("SELECT * FROM habit_logs WHERE habitId = :habitId AND date BETWEEN :from AND :to")
    fun observeLogs(habitId: Long, from: LocalDate, to: LocalDate): Flow<List<HabitLogEntity>>
    @Query("SELECT * FROM habit_logs WHERE date BETWEEN :from AND :to")
    fun observeAllLogs(from: LocalDate, to: LocalDate): Flow<List<HabitLogEntity>>
    @Query("SELECT * FROM habit_logs WHERE habitId = :habitId") suspend fun logs(habitId: Long): List<HabitLogEntity>
    @Query("SELECT * FROM habit_logs WHERE habitId = :habitId AND date = :date") suspend fun log(habitId: Long, date: LocalDate): HabitLogEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertLog(l: HabitLogEntity)
    @Query("DELETE FROM habit_logs WHERE habitId = :habitId AND date = :date") suspend fun deleteLog(habitId: Long, date: LocalDate)
}
