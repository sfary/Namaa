package com.sfary.namaa.ui.goals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.data.db.dao.GoalRow
import com.sfary.namaa.data.db.entity.GoalProgressMode
import com.sfary.namaa.data.db.entity.GoalStatus
import com.sfary.namaa.data.db.entity.OwnerType
import com.sfary.namaa.data.db.entity.TxType
import com.sfary.namaa.data.repo.percent
import com.sfary.namaa.data.repo.progressInput
import com.sfary.namaa.domain.goals.GoalProgress
import com.sfary.namaa.domain.money.MoneyParser
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.appContainer
import com.sfary.namaa.ui.components.AttachmentsSection
import com.sfary.namaa.ui.components.ChipRow
import com.sfary.namaa.ui.components.EmptyState
import com.sfary.namaa.ui.components.LabeledValue
import com.sfary.namaa.ui.components.LinksSection
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.ProgressRow
import com.sfary.namaa.ui.components.SectionCard
import com.sfary.namaa.ui.components.ThinDivider
import com.sfary.namaa.ui.components.parsedMinor
import com.sfary.namaa.ui.finance.TransactionRowItem
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.planner.TaskRowItem
import com.sfary.namaa.ui.planner.activityLabel
import com.sfary.namaa.ui.planner.goalCategoryLabel
import com.sfary.namaa.ui.planner.goalStatusLabel
import com.sfary.namaa.ui.planner.priorityLabel
import com.sfary.namaa.ui.theme.LocalExtendedColors
import com.sfary.namaa.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private enum class GoalFilter { ACTIVE, DONE, ALL }

@Composable
fun GoalsScreen(nav: NavController) {
    val goals by appContainer().planningRepository.observeGoals().collectAsStateWithLifecycle(null)
    var filter by rememberSaveable { mutableStateOf(GoalFilter.ACTIVE) }
    Scaffold(
        topBar = { NamaaTopBar(stringResource(R.string.module_goals), onBack = { nav.popBackStack() }) },
        floatingActionButton = { FloatingActionButton(onClick = { nav.navigate(Routes.goalEditor(0)) }, modifier = Modifier.testTag("new_goal")) { Icon(Icons.Filled.Add, stringResource(R.string.goal_new)) } },
    ) { padding ->
        val list = goals ?: return@Scaffold
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            ChipRow(GoalFilter.entries, filter, {
                stringResource(when (it) { GoalFilter.ACTIVE -> R.string.goals_filter_active; GoalFilter.DONE -> R.string.goals_filter_done; GoalFilter.ALL -> R.string.goals_filter_all })
            }) { filter = it }
            val shown = list.filter {
                when (filter) {
                    GoalFilter.ACTIVE -> it.goal.status in setOf(GoalStatus.ACTIVE, GoalStatus.NOT_STARTED, GoalStatus.ON_HOLD)
                    GoalFilter.DONE -> it.goal.status == GoalStatus.COMPLETED
                    GoalFilter.ALL -> true
                }
            }
            if (shown.isEmpty()) EmptyState(Icons.Filled.Flag, stringResource(R.string.goals_empty), stringResource(R.string.goals_empty_body))
            shown.forEach { g -> GoalCard(g) { nav.navigate(Routes.goalDetail(g.goal.id)) } }
        }
    }
}

@Composable
fun GoalCard(g: GoalRow, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val f = LocalFormatters.current
    val pct = g.percent()
    SectionCard(onClick = onClick, modifier = modifier.testTag("goal_${g.goal.id}")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(g.goal.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(goalCategoryLabel(g.goal.category, g.goal.customCategory) + " · " + goalStatusLabel(g.goal.status) +
                    (g.goal.targetDate?.let { " · " + f.date(it) } ?: ""), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(f.percent(pct), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("goal_pct_${g.goal.id}"))
        }
        Spacer(Modifier.height(Spacing.sm))
        ProgressRow(pct, color = if (g.goal.status == GoalStatus.COMPLETED) LocalExtendedColors.current.positive else MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun GoalDetailScreen(nav: NavController, id: Long) {
    val c = appContainer()
    val repo = c.planningRepository
    val row by repo.observeGoal(id).collectAsStateWithLifecycle(null)
    val milestones by repo.observeMilestones(OwnerType.GOAL, id).collectAsStateWithLifecycle(emptyList())
    val tasks by repo.observeTasksFor(goalId = id).collectAsStateWithLifecycle(emptyList())
    val transactions by c.financeRepository.observeTransactions(goalId = id).collectAsStateWithLifecycle(emptyList())
    val history by repo.observeActivity(OwnerType.GOAL, id).collectAsStateWithLifecycle(emptyList())
    val f = LocalFormatters.current
    val scope = rememberCoroutineScope()
    var progressDialog by rememberSaveable { mutableStateOf(false) }
    var newMilestone by rememberSaveable { mutableStateOf("") }
    val today = c.time.today()
    val g = row
    Scaffold(topBar = {
        NamaaTopBar(g?.goal?.title ?: "", onBack = { nav.popBackStack() }) {
            IconButton(onClick = { nav.navigate(Routes.goalEditor(id)) }) { Icon(Icons.Filled.Edit, stringResource(R.string.action_edit)) }
        }
    }) { padding ->
        if (g == null) return@Scaffold
        val goal = g.goal
        val input = g.progressInput()
        val pct = GoalProgress.percent(input)
        val money = goal.progressMode == GoalProgressMode.FINANCIAL
        val cur = goal.currency ?: g.linkedCurrency ?: "USD"
        fun value(v: Long) = if (money) f.money(v, cur) else f.number(v) + (goal.unit?.let { " $it" } ?: "")
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            SectionCard {
                Text(goalCategoryLabel(goal.category, goal.customCategory) + " · " + goalStatusLabel(goal.status) + " · " + priorityLabel(goal.priority),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                if (goal.description.isNotBlank()) Text(goal.description, Modifier.padding(vertical = Spacing.xs))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(f.percent(pct), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("goal_percent"))
                    Text("  " + stringResource(R.string.goal_progress), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = Spacing.xs))
                }
                ProgressRow(pct)
                Spacer(Modifier.height(Spacing.sm))
                if (goal.targetValue != null && (money || goal.progressMode == GoalProgressMode.TARGET_VALUE)) {
                    val current = if (money) g.linkedBalance ?: goal.currentValue else goal.currentValue
                    LabeledValue(stringResource(R.string.goal_current_value), value(current))
                    LabeledValue(stringResource(R.string.goal_target_value), value(goal.targetValue))
                    val remaining = GoalProgress.remaining(input)
                    remaining?.let { LabeledValue(stringResource(R.string.goal_remaining), value(it), Modifier.testTag("goal_remaining")) }
                    if (money && goal.targetDate != null && goal.status != GoalStatus.COMPLETED) {
                        val months = ChronoUnit.MONTHS.between(today.withDayOfMonth(1), goal.targetDate.withDayOfMonth(1))
                        GoalProgress.monthlyNeeded(remaining, months)?.let { LabeledValue(stringResource(R.string.goal_monthly_needed), f.money(it, cur)) }
                    }
                    g.linkedAccountName?.let { LabeledValue(stringResource(R.string.goal_linked_account), it) }
                }
                LabeledValue(stringResource(R.string.goal_start_date), f.date(goal.startDate))
                goal.targetDate?.let { td ->
                    val days = ChronoUnit.DAYS.between(today, td).toInt()
                    LabeledValue(stringResource(R.string.goal_target_date), f.date(td) + " · " +
                        if (days >= 0) stringResource(R.string.goal_days_left, days) else stringResource(R.string.goal_overdue))
                }
                Row {
                    if (goal.progressMode in setOf(GoalProgressMode.MANUAL, GoalProgressMode.TARGET_VALUE) || (money && goal.linkedAccountId == null)) {
                        TextButton(onClick = { progressDialog = true }, modifier = Modifier.testTag("update_progress")) { Text(stringResource(R.string.goal_update_progress)) }
                    }
                    TextButton(onClick = { scope.launch { repo.setGoalStatus(id, if (goal.status == GoalStatus.COMPLETED) GoalStatus.ACTIVE else GoalStatus.COMPLETED) } }) {
                        Text(stringResource(if (goal.status == GoalStatus.COMPLETED) R.string.goal_reopen else R.string.goal_mark_complete))
                    }
                }
            }

            SectionCard(title = stringResource(R.string.goal_milestones)) {
                if (milestones.isEmpty()) Text(stringResource(R.string.goal_no_milestones), color = MaterialTheme.colorScheme.onSurfaceVariant)
                milestones.forEach { m ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = m.isDone, onCheckedChange = { scope.launch { repo.toggleMilestone(m.id) } })
                        Column(Modifier.weight(1f)) {
                            Text(m.title, textDecoration = if (m.isDone) TextDecoration.LineThrough else null)
                            m.dueDate?.let { Text(f.date(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                        IconButton(onClick = { scope.launch { repo.deleteMilestone(m.id) } }) { Icon(Icons.Filled.Close, stringResource(R.string.action_delete)) }
                    }
                }
                OutlinedTextField(newMilestone, { newMilestone = it }, placeholder = { Text(stringResource(R.string.goal_milestone_title)) }, singleLine = true,
                    trailingIcon = { IconButton(onClick = { if (newMilestone.isNotBlank()) { val t = newMilestone; newMilestone = ""; scope.launch { repo.addMilestone(OwnerType.GOAL, id, t, null) } } }) {
                        Icon(Icons.Filled.Add, stringResource(R.string.goal_add_milestone)) } },
                    modifier = Modifier.fillMaxWidth().testTag("milestone_input"))
            }

            SectionCard(title = stringResource(R.string.goal_tasks), action = {
                TextButton(onClick = { nav.navigate(Routes.taskEditor(0, goalId = id)) }) { Text(stringResource(R.string.goal_add_task)) }
            }) {
                if (tasks.isEmpty()) Text(stringResource(R.string.goal_no_tasks), color = MaterialTheme.colorScheme.onSurfaceVariant)
                tasks.forEach { t -> TaskRowItem(t, today, onToggle = { scope.launch { repo.toggleTask(t.task.id) } }, onOpen = { nav.navigate(Routes.taskEditor(t.task.id)) }) }
            }

            SectionCard(title = stringResource(R.string.goal_finance)) {
                Row {
                    TextButton(onClick = { nav.navigate(Routes.transactionEditor(0, TxType.TRANSFER, accountId = null, goalId = id)) }) { Text(stringResource(R.string.goal_add_contribution)) }
                    TextButton(onClick = { nav.navigate(Routes.transactionEditor(0, TxType.EXPENSE, goalId = id)) }) { Text(stringResource(R.string.goal_add_expense)) }
                }
                if (transactions.isEmpty()) Text(stringResource(R.string.goal_no_transactions), color = MaterialTheme.colorScheme.onSurfaceVariant)
                transactions.forEach { t -> TransactionRowItem(t, perspectiveAccountId = goal.linkedAccountId) { nav.navigate(Routes.transactionEditor(t.id, t.type)) } }
            }

            LinksSection(OwnerType.GOAL, id, onOpen = { nav.navigate(Routes.open(it.type, it.id)) })
            AttachmentsSection(OwnerType.GOAL, id)

            SectionCard(title = stringResource(R.string.goal_history)) {
                history.take(30).forEachIndexed { i, a ->
                    if (i > 0) ThinDivider()
                    Row(Modifier.padding(vertical = Spacing.xs)) {
                        Text(activityLabel(a.action, a.detail), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text(f.date(Instant.ofEpochMilli(a.at).atZone(ZoneId.systemDefault()).toLocalDate()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
    if (progressDialog && g != null) {
        val goal = g.goal
        val money = goal.progressMode == GoalProgressMode.FINANCIAL
        val cur = goal.currency ?: "USD"
        var text by remember {
            mutableStateOf(when {
                goal.progressMode == GoalProgressMode.MANUAL -> goal.manualProgress.toString()
                money -> MoneyParser.toEditable(goal.currentValue, cur)
                else -> goal.currentValue.toString()
            })
        }
        AlertDialog(
            onDismissRequest = { progressDialog = false },
            title = { Text(stringResource(R.string.goal_update_progress)) },
            text = { OutlinedTextField(text, { text = it }, singleLine = true, suffix = { Text(if (money) cur else if (goal.progressMode == GoalProgressMode.MANUAL) "%" else goal.unit ?: "") },
                modifier = Modifier.testTag("progress_input")) },
            confirmButton = {
                TextButton(onClick = {
                    val v = if (money) parsedMinor(text, cur) else MoneyParser.normalizeDigits(text).trim().toLongOrNull()
                    if (v != null) { scope.launch { repo.updateGoalProgress(goal.id, v) }; progressDialog = false }
                }, modifier = Modifier.testTag("progress_ok")) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = { TextButton(onClick = { progressDialog = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

