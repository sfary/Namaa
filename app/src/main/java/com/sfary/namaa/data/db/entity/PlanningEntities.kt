package com.sfary.namaa.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.time.LocalDateTime

@Entity(
    tableName = "goals",
    foreignKeys = [ForeignKey(entity = AccountEntity::class, parentColumns = ["id"], childColumns = ["linkedAccountId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("linkedAccountId"), Index("status")],
)
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val category: GoalCategory,
    val customCategory: String? = null,
    val startDate: LocalDate,
    val targetDate: LocalDate? = null,
    val priority: Priority = Priority.MEDIUM,
    val status: GoalStatus = GoalStatus.ACTIVE,
    val progressMode: GoalProgressMode = GoalProgressMode.MANUAL,
    val manualProgress: Int = 0,
    /** Target for TARGET_VALUE (plain units) or FINANCIAL (minor units of [currency]). */
    val targetValue: Long? = null,
    val currentValue: Long = 0,
    val unit: String? = null,
    val currency: String? = null,
    val linkedAccountId: Long? = null,
    val completedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

/** Milestone of a goal or a project ([ownerType] GOAL / PROJECT). */
@Entity(tableName = "milestones", indices = [Index("ownerType", "ownerId")])
data class MilestoneEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerType: OwnerType,
    val ownerId: Long,
    val title: String,
    val dueDate: LocalDate? = null,
    val isDone: Boolean = false,
    val doneAt: Long? = null,
    val sortOrder: Int = 0,
)

@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(entity = TaskEntity::class, parentColumns = ["id"], childColumns = ["parentId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = GoalEntity::class, parentColumns = ["id"], childColumns = ["goalId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(entity = ProjectEntity::class, parentColumns = ["id"], childColumns = ["projectId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("dueDate"), Index("isDone"), Index("parentId"), Index("goalId"), Index("projectId"), Index("reminderAt")],
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String = "",
    val priority: Priority = Priority.MEDIUM,
    val category: String? = null,
    val isDone: Boolean = false,
    val doneAt: Long? = null,
    val dueDate: LocalDate? = null,
    /** Minutes after midnight, only meaningful with [dueDate]. */
    val dueTime: Int? = null,
    val reminderAt: LocalDateTime? = null,
    val parentId: Long? = null,
    val goalId: Long? = null,
    val projectId: Long? = null,
    val repeatFreq: RepeatFreq = RepeatFreq.NONE,
    val repeatInterval: Int = 1,
    /** Bitmask Monday=1 … Sunday=64 for weekly repetition. */
    val repeatWeekdays: Int = 0,
    val repeatUntil: LocalDate? = null,
    val seriesId: Long? = null,
    /** First due date of a recurring series (schema v2). */
    val repeatAnchor: LocalDate? = null,
    val postponeCount: Int = 0,
    val sortOrder: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val frequency: HabitFrequency,
    val targetPerPeriod: Int = 1,
    val reminderTime: Int? = null,
    val color: Int? = null,
    val startDate: LocalDate,
    val isArchived: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "habit_logs",
    primaryKeys = ["habitId", "date"],
    foreignKeys = [ForeignKey(entity = HabitEntity::class, parentColumns = ["id"], childColumns = ["habitId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("date")],
)
data class HabitLogEntity(val habitId: Long, val date: LocalDate, val count: Int)

@Entity(tableName = "events", indices = [Index("startAt")])
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val location: String = "",
    val kind: EventKind = EventKind.EVENT,
    val startAt: LocalDateTime,
    val endAt: LocalDateTime,
    val allDay: Boolean = false,
    val repeatFreq: RepeatFreq = RepeatFreq.NONE,
    val repeatInterval: Int = 1,
    val repeatWeekdays: Int = 0,
    val repeatUntil: LocalDate? = null,
    val reminderMinutesBefore: Int? = null,
    val color: Int? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "reminders", indices = [Index("triggerAt")])
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val message: String = "",
    val triggerAt: LocalDateTime,
    val repeatFreq: RepeatFreq = RepeatFreq.NONE,
    val repeatInterval: Int = 1,
    val repeatWeekdays: Int = 0,
    val repeatUntil: LocalDate? = null,
    val isActive: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "snoozes")
data class SnoozeEntity(
    @PrimaryKey val reminderKey: String,
    val untilEpochMs: Long,
    val title: String,
    val text: String,
    val deepLink: String,
)

@Entity(tableName = "scheduled_alarms")
data class ScheduledAlarmEntity(
    @PrimaryKey val reminderKey: String,
    val triggerEpochMs: Long,
    val requestCode: Int,
)
