package com.sfary.namaa.ui.reports

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.data.db.dao.StatusCount
import com.sfary.namaa.data.db.entity.DebtDirection
import com.sfary.namaa.data.db.entity.GoalStatus
import com.sfary.namaa.data.db.entity.ProjectStatus
import com.sfary.namaa.data.db.entity.ReviewEntity
import com.sfary.namaa.data.db.entity.ReviewPeriod
import com.sfary.namaa.data.repo.PeriodSummary
import com.sfary.namaa.data.repo.ownership
import com.sfary.namaa.data.repo.toPeriodType
import com.sfary.namaa.domain.time.PeriodType
import com.sfary.namaa.domain.time.Periods
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.LocalSettings
import com.sfary.namaa.ui.appContainer
import com.sfary.namaa.ui.components.ChipRow
import com.sfary.namaa.ui.components.ConfirmDialog
import com.sfary.namaa.ui.components.EmptyState
import com.sfary.namaa.ui.components.FormTextField
import com.sfary.namaa.ui.components.HorizontalBars
import com.sfary.namaa.ui.components.LabeledValue
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.SectionCard
import com.sfary.namaa.ui.components.ThinDivider
import com.sfary.namaa.ui.components.negativeColor
import com.sfary.namaa.ui.components.positiveColor
import com.sfary.namaa.ui.finance.debtDirectionLabel
import com.sfary.namaa.ui.finance.periodLabel
import com.sfary.namaa.ui.finance.periodTypeLabel
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.planner.goalStatusLabel
import com.sfary.namaa.ui.theme.Spacing
import com.sfary.namaa.ui.vault.projectStatusLabel
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun ReportsScreen(nav: NavController) {
    val c = appContainer()
    val settings = LocalSettings.current
    val f = LocalFormatters.current
    var type by rememberSaveable { mutableStateOf(PeriodType.MONTHLY) }
    var anchor by rememberSaveable { mutableLongStateOf(c.time.today().toEpochDay()) }
    val range = Periods.of(type, LocalDate.ofEpochDay(anchor), settings.weekStart)
    val summary by remember(range) { c.reportsRepository.observeSummary(range) }.collectAsStateWithLifecycle(null)
    val goalStatus by c.reportsRepository.observeGoalStatus().collectAsStateWithLifecycle(emptyList())
    val projectStatus by c.reportsRepository.observeProjectStatus().collectAsStateWithLifecycle(emptyList())
    val overdue by c.reportsRepository.observeOverdue().collectAsStateWithLifecycle(0)
    val open by c.reportsRepository.observeOpenTasks().collectAsStateWithLifecycle(0)
    val assets by c.vaultRepository.observeAssets(includeDisposed = false).collectAsStateWithLifecycle(emptyList())
    val debts by c.financeRepository.observeDebts(includeClosed = false).collectAsStateWithLifecycle(emptyList())
    val bills by c.financeRepository.observeScheduled(activeOnly = true, until = range.end).collectAsStateWithLifecycle(emptyList())

    Scaffold(topBar = { NamaaTopBar(stringResource(R.string.rep_title), onBack = { nav.popBackStack() }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            SectionCard(title = stringResource(R.string.rep_reviews), onClick = { nav.navigate(Routes.REVIEWS) }) {
                Text(stringResource(R.string.rev_new), color = MaterialTheme.colorScheme.primary)
            }
            ChipRow(listOf(PeriodType.WEEKLY, PeriodType.MONTHLY, PeriodType.ANNUAL), type, { periodTypeLabel(it) }) { type = it }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { anchor = Periods.shift(type, LocalDate.ofEpochDay(anchor), settings.weekStart, -1).start.toEpochDay() }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.fin_previous)) }
                Text(periodLabel(type, range), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleSmall)
                IconButton(onClick = { anchor = Periods.shift(type, LocalDate.ofEpochDay(anchor), settings.weekStart, 1).start.toEpochDay() }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.fin_next)) }
            }
            val s = summary ?: return@Column
            SectionCard(title = stringResource(R.string.rep_finance), action = { TextButton(onClick = { nav.navigate(Routes.FINANCE_REPORTS) }) { Text(stringResource(R.string.rep_open_finance)) } }) {
                if (s.totals.isEmpty()) Text(stringResource(R.string.fin_no_data), color = MaterialTheme.colorScheme.onSurfaceVariant)
                s.totals.forEach { t ->
                    LabeledValue(stringResource(R.string.fin_income) + " · " + t.currency, f.money(t.income, t.currency), valueColor = positiveColor())
                    LabeledValue(stringResource(R.string.fin_expenses) + " · " + t.currency, f.money(t.expense, t.currency), valueColor = negativeColor())
                }
            }
            SectionCard(title = stringResource(R.string.rep_tasks), modifier = Modifier.testTag("rep_tasks")) {
                LabeledValue(stringResource(R.string.rep_tasks_completed), f.number(s.tasksCompleted.toLong()))
                LabeledValue(stringResource(R.string.rep_tasks_due), f.number(s.tasksDue.toLong()))
                s.taskCompletionRate?.let { LabeledValue(stringResource(R.string.rep_task_rate), f.percent(it)) }
                LabeledValue(stringResource(R.string.rep_tasks_overdue), f.number(overdue.toLong()), valueColor = if (overdue > 0) negativeColor() else androidx.compose.ui.graphics.Color.Unspecified)
                LabeledValue(stringResource(R.string.rep_tasks_open), f.number(open.toLong()))
            }
            SectionCard(title = stringResource(R.string.rep_goals)) {
                LabeledValue(stringResource(R.string.rep_goals_completed), f.number(s.goalsCompleted.toLong()))
                LabeledValue(stringResource(R.string.rep_milestones_done), f.number(s.milestonesDone.toLong()))
                StatusRows(goalStatus) { st -> GoalStatus.entries.firstOrNull { it.name == st }?.let { goalStatusLabel(it) } ?: st }
            }
            SectionCard(title = stringResource(R.string.rep_habits)) {
                if (s.habits.isEmpty()) Text(stringResource(R.string.home_no_habits), color = MaterialTheme.colorScheme.onSurfaceVariant)
                HorizontalBars(s.habits.map { Triple(it.title, it.checkIns.toLong(), stringResource(R.string.rep_checkins, it.checkIns)) })
            }
            SectionCard(title = stringResource(R.string.rep_projects)) {
                LabeledValue(stringResource(R.string.rep_projects_completed), f.number(s.projectsCompleted.toLong()))
                StatusRows(projectStatus) { st -> ProjectStatus.entries.firstOrNull { it.name == st }?.let { projectStatusLabel(it) } ?: st }
            }
            SectionCard(title = stringResource(R.string.rep_assets), onClick = { nav.navigate(Routes.ASSETS) }) {
                assets.groupBy { it.asset.currency }.forEach { (cur, list) -> LabeledValue(stringResource(R.string.asset_cost_total) + " · " + cur, f.money(list.sumOf { it.ownership().total }, cur)) }
                if (assets.isEmpty()) Text(stringResource(R.string.asset_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            SectionCard(title = stringResource(R.string.rep_obligations), onClick = { nav.navigate(Routes.DEBTS) }) {
                debts.groupBy { it.debt.direction to it.debt.currency }.forEach { (k, l) ->
                    LabeledValue(debtDirectionLabel(k.first) + " · " + k.second, f.money(l.sumOf { it.outstanding }, k.second), valueColor = if (k.first == DebtDirection.OWED_TO_ME) positiveColor() else negativeColor())
                }
                bills.filter { it.item.type.name == "EXPENSE" }.groupBy { it.item.currency }.forEach { (cur, l) -> LabeledValue(stringResource(R.string.fin_upcoming) + " · " + cur, f.money(l.sumOf { it.item.amountMinor }, cur)) }
            }
            SectionCard(title = stringResource(R.string.rep_achievements), modifier = Modifier.testTag("rep_achievements")) {
                if (s.achievements.isEmpty()) Text(stringResource(R.string.rep_no_achievements), color = MaterialTheme.colorScheme.onSurfaceVariant)
                s.achievements.forEach { a ->
                    LabeledValue(a.title, stringResource(when (a.kind) { "GOAL" -> R.string.ach_goal; "MILESTONE" -> R.string.ach_milestone; "PROJECT" -> R.string.ach_project; else -> R.string.ach_debt }))
                }
            }
        }
    }
}

@Composable
private fun StatusRows(list: List<StatusCount>, label: @Composable (String) -> String) {
    list.forEach { LabeledValue(label(it.status), LocalFormatters.current.number(it.count.toLong())) }
}

@Composable
fun reviewPeriodLabel(p: ReviewPeriod) = stringResource(
    when (p) { ReviewPeriod.DAILY -> R.string.rev_daily; ReviewPeriod.WEEKLY -> R.string.rev_weekly; ReviewPeriod.MONTHLY -> R.string.rev_monthly; ReviewPeriod.ANNUAL -> R.string.rev_annual },
)

@Composable
fun ReviewsScreen(nav: NavController) {
    val c = appContainer()
    val reviews by c.reportsRepository.observeReviews().collectAsStateWithLifecycle(null)
    val settings = LocalSettings.current
    val today = c.time.today()
    Scaffold(topBar = { NamaaTopBar(stringResource(R.string.rep_reviews), onBack = { nav.popBackStack() }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            SectionCard(title = stringResource(R.string.rev_new)) {
                ReviewPeriod.entries.forEach { p ->
                    val start = Periods.of(p.toPeriodType(), today, settings.weekStart).start
                    Row(Modifier.fillMaxWidth().clickable { nav.navigate(Routes.reviewEditor(p, start)) }.padding(vertical = Spacing.sm).testTag("new_review_$p"), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.EditNote, null, tint = MaterialTheme.colorScheme.primary)
                        Text(reviewPeriodLabel(p), Modifier.padding(start = Spacing.md))
                    }
                }
            }
            val list = reviews ?: return@Column
            if (list.isEmpty()) EmptyState(Icons.Filled.EditNote, stringResource(R.string.rev_none))
            list.forEach { r ->
                val range = Periods.of(r.periodType.toPeriodType(), r.periodStart, settings.weekStart)
                SectionCard(onClick = { nav.navigate(Routes.reviewEditor(r.periodType, r.periodStart)) }) {
                    Text(reviewPeriodLabel(r.periodType) + " · " + periodLabel(r.periodType.toPeriodType(), range), fontWeight = FontWeight.SemiBold)
                    if (r.wins.isNotBlank()) Text(r.wins, maxLines = 2, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun ReviewEditorScreen(nav: NavController, type: ReviewPeriod, start: LocalDate) {
    val c = appContainer()
    val settings = LocalSettings.current
    val f = LocalFormatters.current
    val range = Periods.of(type.toPeriodType(), start, settings.weekStart)
    val summary by remember(range) { c.reportsRepository.observeSummary(range) }.collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()
    var existing by remember { mutableStateOf<ReviewEntity?>(null) }
    var wins by rememberSaveable { mutableStateOf("") }
    var challenges by rememberSaveable { mutableStateOf("") }
    var lessons by rememberSaveable { mutableStateOf("") }
    var plans by rememberSaveable { mutableStateOf("") }
    var mood by rememberSaveable { mutableStateOf<Int?>(null) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(type, start) {
        c.reportsRepository.review(type, start)?.let { r -> existing = r; wins = r.wins; challenges = r.challenges; lessons = r.lessons; plans = r.plans; mood = r.mood }
    }
    Scaffold(topBar = {
        NamaaTopBar(reviewPeriodLabel(type), onBack = { nav.popBackStack() }) {
            if (existing != null) IconButton(onClick = { confirm = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) }
            TextButton(onClick = {
                scope.launch {
                    c.reportsRepository.saveReview((existing ?: ReviewEntity(periodType = type, periodStart = start, createdAt = 0, updatedAt = 0))
                        .copy(wins = wins, challenges = challenges, lessons = lessons, plans = plans, mood = mood))
                    nav.popBackStack()
                }
            }, modifier = Modifier.testTag("save_review")) { Text(stringResource(R.string.action_save)) }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Text(periodLabel(type.toPeriodType(), range), style = MaterialTheme.typography.titleMedium)
            summary?.let { SummaryCard(it) }
            FormTextField(wins, { wins = it }, stringResource(R.string.rev_wins), Modifier.testTag("review_wins"), singleLine = false, minLines = 3)
            FormTextField(challenges, { challenges = it }, stringResource(R.string.rev_challenges), singleLine = false, minLines = 2)
            FormTextField(lessons, { lessons = it }, stringResource(R.string.rev_lessons), singleLine = false, minLines = 2)
            FormTextField(plans, { plans = it }, stringResource(R.string.rev_plans), singleLine = false, minLines = 3)
            Text(stringResource(R.string.rev_mood), style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                (1..5).forEach { n -> FilterChip(selected = mood == n, onClick = { mood = if (mood == n) null else n }, label = { Text(f.number(n.toLong())) }) }
            }
        }
    }
    if (confirm) ConfirmDialog(stringResource(R.string.confirm_delete_title), stringResource(R.string.rev_delete_confirm), stringResource(R.string.action_delete), true,
        { scope.launch { existing?.let { c.reportsRepository.deleteReview(it.id) }; nav.popBackStack() } }, { confirm = false })
}

@Composable
private fun SummaryCard(s: PeriodSummary) {
    val f = LocalFormatters.current
    SectionCard(title = stringResource(R.string.rev_period_stats), modifier = Modifier.testTag("review_summary")) {
        s.totals.forEach { t ->
            LabeledValue(stringResource(R.string.fin_income) + " · " + t.currency, f.money(t.income, t.currency), valueColor = positiveColor())
            LabeledValue(stringResource(R.string.fin_expenses) + " · " + t.currency, f.money(t.expense, t.currency), valueColor = negativeColor())
        }
        if (s.totals.isNotEmpty()) ThinDivider()
        LabeledValue(stringResource(R.string.rep_tasks_completed), f.number(s.tasksCompleted.toLong()))
        LabeledValue(stringResource(R.string.rep_goals_completed), f.number(s.goalsCompleted.toLong()))
        LabeledValue(stringResource(R.string.rep_milestones_done), f.number(s.milestonesDone.toLong()))
        LabeledValue(stringResource(R.string.rep_notes_written), f.number(s.notesWritten.toLong()))
        val checkIns = s.habits.sumOf { it.checkIns }
        if (checkIns > 0) LabeledValue(stringResource(R.string.rep_habits), stringResource(R.string.rep_checkins, checkIns))
    }
}
