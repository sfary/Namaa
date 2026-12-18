package com.sfary.namaa.ui.planner

import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.sfary.namaa.R
import com.sfary.namaa.data.db.entity.GoalCategory
import com.sfary.namaa.data.db.entity.GoalProgressMode
import com.sfary.namaa.data.db.entity.GoalStatus
import com.sfary.namaa.data.db.entity.HabitFrequency
import com.sfary.namaa.data.db.entity.Priority
import com.sfary.namaa.data.db.entity.RepeatFreq
import com.sfary.namaa.data.repo.Activity
import com.sfary.namaa.ui.theme.LocalExtendedColors

@Composable fun priorityLabel(p: Priority) = stringResource(
    when (p) { Priority.LOW -> R.string.priority_low; Priority.MEDIUM -> R.string.priority_medium; Priority.HIGH -> R.string.priority_high; Priority.URGENT -> R.string.priority_urgent },
)

@Composable fun priorityColor(p: Priority): Color = when (p) {
    Priority.URGENT -> LocalExtendedColors.current.negative
    Priority.HIGH -> LocalExtendedColors.current.warning
    Priority.MEDIUM -> MaterialTheme.colorScheme.primary
    Priority.LOW -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable fun goalCategoryLabel(c: GoalCategory, custom: String? = null) = if (c == GoalCategory.CUSTOM && !custom.isNullOrBlank()) custom else stringResource(
    when (c) {
        GoalCategory.PERSONAL -> R.string.goalcat_personal; GoalCategory.FINANCIAL -> R.string.goalcat_financial
        GoalCategory.PROFESSIONAL -> R.string.goalcat_professional; GoalCategory.EDUCATIONAL -> R.string.goalcat_educational
        GoalCategory.FAMILY -> R.string.goalcat_family; GoalCategory.HEALTH -> R.string.goalcat_health; GoalCategory.CUSTOM -> R.string.goalcat_custom
    },
)

@Composable fun goalStatusLabel(s: GoalStatus) = stringResource(
    when (s) {
        GoalStatus.NOT_STARTED -> R.string.gstatus_not_started; GoalStatus.ACTIVE -> R.string.gstatus_active; GoalStatus.ON_HOLD -> R.string.gstatus_on_hold
        GoalStatus.COMPLETED -> R.string.gstatus_completed; GoalStatus.CANCELLED -> R.string.gstatus_cancelled
    },
)

@Composable fun progressModeLabel(m: GoalProgressMode) = stringResource(
    when (m) {
        GoalProgressMode.MANUAL -> R.string.gmode_manual; GoalProgressMode.TARGET_VALUE -> R.string.gmode_target; GoalProgressMode.FINANCIAL -> R.string.gmode_financial
        GoalProgressMode.MILESTONES -> R.string.gmode_milestones; GoalProgressMode.TASKS -> R.string.gmode_tasks
    },
)

@Composable fun repeatLabel(r: RepeatFreq) = stringResource(
    when (r) { RepeatFreq.NONE -> R.string.repeat_none; RepeatFreq.DAILY -> R.string.repeat_daily; RepeatFreq.WEEKLY -> R.string.repeat_weekly; RepeatFreq.MONTHLY -> R.string.repeat_monthly; RepeatFreq.YEARLY -> R.string.repeat_yearly },
)

@Composable fun habitFrequencyLabel(f: HabitFrequency) = stringResource(
    when (f) { HabitFrequency.DAILY -> R.string.habit_daily; HabitFrequency.WEEKLY -> R.string.habit_weekly; HabitFrequency.MONTHLY -> R.string.habit_monthly },
)

@Composable fun activityLabel(action: String, detail: String): String = when (action) {
    Activity.CREATED -> stringResource(R.string.act_created)
    Activity.STATUS -> stringResource(R.string.act_status, GoalStatus.entries.firstOrNull { it.name == detail }?.let { goalStatusLabel(it) } ?: detail)
    Activity.PROGRESS -> stringResource(R.string.act_progress, detail)
    Activity.MILESTONE_DONE -> stringResource(R.string.act_milestone_done, detail)
    Activity.MILESTONE_ADDED -> stringResource(R.string.act_milestone_added, detail)
    Activity.TASK_DONE -> stringResource(R.string.act_task_done, detail)
    else -> stringResource(R.string.act_updated)
}

@Composable fun PriorityChip(p: Priority) {
    AssistChip(onClick = {}, label = { Text(priorityLabel(p)) }, colors = AssistChipDefaults.assistChipColors(labelColor = priorityColor(p)))
}
