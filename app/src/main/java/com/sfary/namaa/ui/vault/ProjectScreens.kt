package com.sfary.namaa.ui.vault

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Work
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.db.dao.ProjectRow
import com.sfary.namaa.data.db.entity.Level
import com.sfary.namaa.data.db.entity.OwnerType
import com.sfary.namaa.data.db.entity.Priority
import com.sfary.namaa.data.db.entity.ProjectEntity
import com.sfary.namaa.data.db.entity.ProjectProgressMode
import com.sfary.namaa.data.db.entity.ProjectRiskEntity
import com.sfary.namaa.data.db.entity.ProjectStatus
import com.sfary.namaa.data.db.entity.RiskStatus
import com.sfary.namaa.data.db.entity.TxType
import com.sfary.namaa.data.repo.ValidationException
import com.sfary.namaa.data.repo.VaultRepository
import com.sfary.namaa.data.repo.percent
import com.sfary.namaa.domain.money.CurrencyRules
import com.sfary.namaa.domain.money.MoneyParser
import com.sfary.namaa.domain.projects.ProjectProgress
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.LocalSettings
import com.sfary.namaa.ui.appContainer
import com.sfary.namaa.ui.components.AttachmentsSection
import com.sfary.namaa.ui.components.ChipRow
import com.sfary.namaa.ui.components.ConfirmDialog
import com.sfary.namaa.ui.components.DateField
import com.sfary.namaa.ui.components.DropdownField
import com.sfary.namaa.ui.components.EmptyState
import com.sfary.namaa.ui.components.FormTextField
import com.sfary.namaa.ui.components.LabeledValue
import com.sfary.namaa.ui.components.LinksSection
import com.sfary.namaa.ui.components.MoneyField
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.ProgressRow
import com.sfary.namaa.ui.components.SectionCard
import com.sfary.namaa.ui.components.SegmentedChoice
import com.sfary.namaa.ui.components.ThinDivider
import com.sfary.namaa.ui.components.negativeColor
import com.sfary.namaa.ui.components.parsedMinor
import com.sfary.namaa.ui.containerViewModel
import com.sfary.namaa.ui.finance.RelationField
import com.sfary.namaa.ui.finance.TransactionRowItem
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.planner.TaskRowItem
import com.sfary.namaa.ui.planner.activityLabel
import com.sfary.namaa.ui.planner.priorityLabel
import com.sfary.namaa.ui.settings.currencyLabel
import com.sfary.namaa.ui.theme.LocalExtendedColors
import com.sfary.namaa.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

@Composable
fun ProjectsScreen(nav: NavController) {
    val projects by appContainer().vaultRepository.observeProjects().collectAsStateWithLifecycle(null)
    var showDone by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        topBar = { NamaaTopBar(stringResource(R.string.module_projects), onBack = { nav.popBackStack() }) },
        floatingActionButton = { FloatingActionButton(onClick = { nav.navigate(Routes.projectEditor(0)) }, modifier = Modifier.testTag("new_project")) { Icon(Icons.Filled.Add, stringResource(R.string.proj_new)) } },
    ) { padding ->
        val list = projects ?: return@Scaffold
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            ChipRow(listOf(false, true), showDone, { stringResource(if (it) R.string.goals_filter_all else R.string.goals_filter_active) }) { showDone = it }
            val shown = list.filter { showDone || it.project.status !in setOf(ProjectStatus.COMPLETED, ProjectStatus.CANCELLED) }
            if (shown.isEmpty()) EmptyState(Icons.Filled.Work, stringResource(R.string.proj_empty), stringResource(R.string.proj_empty_body))
            shown.forEach { p -> ProjectCard(p) { nav.navigate(Routes.projectDetail(p.project.id)) } }
        }
    }
}

@Composable
fun ProjectCard(p: ProjectRow, onClick: () -> Unit) {
    val f = LocalFormatters.current
    val today = appContainer().time.today()
    val pct = p.percent()
    val overdue = ProjectProgress.isOverdue(p.project.expectedEndDate, p.project.status == ProjectStatus.COMPLETED, today)
    SectionCard(onClick = onClick, modifier = Modifier.testTag("project_${p.project.id}")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(p.project.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(listOfNotNull(projectStatusLabel(p.project.status), p.project.expectedEndDate?.let { f.date(it) },
                    if (p.overdueTasks > 0) stringResource(R.string.proj_overdue_tasks, p.overdueTasks) else null).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = if (overdue || p.overdueTasks > 0) negativeColor() else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(f.percent(pct), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(Spacing.sm))
        ProgressRow(pct)
    }
}

@Composable
fun ProjectDetailScreen(nav: NavController, id: Long) {
    val c = appContainer()
    val repo = c.vaultRepository
    val row by repo.observeProject(id).collectAsStateWithLifecycle(null)
    val milestones by c.planningRepository.observeMilestones(OwnerType.PROJECT, id).collectAsStateWithLifecycle(emptyList())
    val tasks by c.planningRepository.observeTasksFor(projectId = id).collectAsStateWithLifecycle(emptyList())
    val expenses by c.financeRepository.observeTransactions(projectId = id, type = TxType.EXPENSE).collectAsStateWithLifecycle(emptyList())
    val risks by repo.observeRisks(id).collectAsStateWithLifecycle(emptyList())
    val documents by repo.observeDocuments(projectId = id).collectAsStateWithLifecycle(emptyList())
    val history by c.planningRepository.observeActivity(OwnerType.PROJECT, id).collectAsStateWithLifecycle(emptyList())
    val f = LocalFormatters.current
    val scope = rememberCoroutineScope()
    val today = c.time.today()
    var newMilestone by rememberSaveable { mutableStateOf("") }
    var editingRisk by remember { mutableStateOf<ProjectRiskEntity?>(null) }
    val p = row
    Scaffold(topBar = {
        NamaaTopBar(p?.project?.name ?: "", onBack = { nav.popBackStack() }) {
            IconButton(onClick = { nav.navigate(Routes.projectEditor(id)) }) { Icon(Icons.Filled.Edit, stringResource(R.string.action_edit)) }
        }
    }) { padding ->
        if (p == null) return@Scaffold
        val pr = p.project
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            SectionCard {
                Text(projectStatusLabel(pr.status) + " · " + priorityLabel(pr.priority), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                if (pr.description.isNotBlank()) Text(pr.description, Modifier.padding(vertical = Spacing.xs))
                Text(f.percent(p.percent()), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("project_percent"))
                ProgressRow(p.percent())
                pr.startDate?.let { LabeledValue(stringResource(R.string.proj_start), f.date(it)) }
                pr.expectedEndDate?.let {
                    val overdue = ProjectProgress.isOverdue(it, pr.status == ProjectStatus.COMPLETED, today)
                    LabeledValue(stringResource(R.string.proj_end), f.date(it) + if (overdue) " · " + stringResource(R.string.proj_overdue) else "", valueColor = if (overdue) negativeColor() else androidx.compose.ui.graphics.Color.Unspecified)
                }
                if (p.overdueTasks > 0) Text(stringResource(R.string.proj_overdue_tasks, p.overdueTasks), color = negativeColor())
                p.goalTitle?.let { LabeledValue(stringResource(R.string.proj_goal), it) }
                if (pr.budgetMinor != null && pr.currency != null) {
                    LabeledValue(stringResource(R.string.proj_budget), f.money(pr.budgetMinor, pr.currency))
                    LabeledValue(stringResource(R.string.proj_spent), f.money(p.spent, pr.currency), Modifier.testTag("project_spent"))
                    val used = ProjectProgress.budgetUsed(p.spent, pr.budgetMinor) ?: 0
                    ProgressRow(used, color = if (used > 100) LocalExtendedColors.current.negative else MaterialTheme.colorScheme.primary, label = stringResource(R.string.proj_budget_use) + " · " + f.percent(used))
                }
            }

            SectionCard(title = stringResource(R.string.proj_milestones)) {
                milestones.forEach { m ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = m.isDone, onCheckedChange = { scope.launch { c.planningRepository.toggleMilestone(m.id) } })
                        Text(m.title, Modifier.weight(1f), textDecoration = if (m.isDone) TextDecoration.LineThrough else null)
                        IconButton(onClick = { scope.launch { c.planningRepository.deleteMilestone(m.id) } }) { Icon(Icons.Filled.Close, stringResource(R.string.action_delete)) }
                    }
                }
                OutlinedTextField(newMilestone, { newMilestone = it }, placeholder = { Text(stringResource(R.string.goal_milestone_title)) }, singleLine = true,
                    trailingIcon = { IconButton(onClick = { if (newMilestone.isNotBlank()) { val t = newMilestone; newMilestone = ""; scope.launch { c.planningRepository.addMilestone(OwnerType.PROJECT, id, t, null) } } }) {
                        Icon(Icons.Filled.Add, stringResource(R.string.goal_add_milestone)) } }, modifier = Modifier.fillMaxWidth())
            }
            SectionCard(title = stringResource(R.string.proj_tasks), action = { TextButton(onClick = { nav.navigate(Routes.taskEditor(0, projectId = id)) }) { Text(stringResource(R.string.goal_add_task)) } }) {
                if (tasks.isEmpty()) Text(stringResource(R.string.goal_no_tasks), color = MaterialTheme.colorScheme.onSurfaceVariant)
                tasks.forEach { t -> TaskRowItem(t, today, onToggle = { scope.launch { c.planningRepository.toggleTask(t.task.id) } }, onOpen = { nav.navigate(Routes.taskEditor(t.task.id)) }) }
            }
            SectionCard(title = stringResource(R.string.proj_expenses), action = { TextButton(onClick = { nav.navigate(Routes.transactionEditor(0, TxType.EXPENSE, projectId = id)) }) { Text(stringResource(R.string.proj_add_expense)) } }) {
                if (expenses.isEmpty()) Text(stringResource(R.string.proj_no_expenses), color = MaterialTheme.colorScheme.onSurfaceVariant)
                expenses.forEach { t -> TransactionRowItem(t) { nav.navigate(Routes.transactionEditor(t.id, t.type)) } }
            }
            SectionCard(title = stringResource(R.string.proj_risks), action = { TextButton(onClick = { editingRisk = ProjectRiskEntity(projectId = id, title = "", createdAt = 0, updatedAt = 0) }) { Text(stringResource(R.string.proj_add_risk)) } }) {
                if (risks.isEmpty()) Text(stringResource(R.string.proj_no_risks), color = MaterialTheme.colorScheme.onSurfaceVariant)
                risks.forEachIndexed { i, r ->
                    if (i > 0) ThinDivider()
                    Column(Modifier.fillMaxWidth().clickable { editingRisk = r }.padding(vertical = Spacing.xs)) {
                        Text(r.title, fontWeight = FontWeight.Medium)
                        Text(stringResource(R.string.risk_probability) + ": " + levelLabel(r.probability) + " · " + stringResource(R.string.risk_impact) + ": " + levelLabel(r.impact) + " · " + riskStatusLabel(r.status),
                            style = MaterialTheme.typography.bodySmall, color = if (r.status == RiskStatus.OPEN && r.impact == Level.HIGH) negativeColor() else MaterialTheme.colorScheme.onSurfaceVariant)
                        if (r.mitigation.isNotBlank()) Text(r.mitigation, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            SectionCard(title = stringResource(R.string.proj_documents), action = { TextButton(onClick = { nav.navigate(Routes.documentEditor(0, projectId = id)) }) { Text(stringResource(R.string.proj_add_document)) } }) {
                documents.forEach { d -> Text(d.document.title, Modifier.fillMaxWidth().clickable { nav.navigate(Routes.documentDetail(d.document.id)) }.padding(vertical = Spacing.sm)) }
            }
            LinksSection(OwnerType.PROJECT, id, onOpen = { nav.navigate(Routes.open(it.type, it.id)) })
            AttachmentsSection(OwnerType.PROJECT, id)
            SectionCard(title = stringResource(R.string.proj_history)) {
                history.take(30).forEach { a ->
                    Row(Modifier.padding(vertical = Spacing.xs)) {
                        Text(activityLabel(a.action, a.detail), Modifier.weight(1f))
                        Text(f.date(Instant.ofEpochMilli(a.at).atZone(ZoneId.systemDefault()).toLocalDate()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
    editingRisk?.let { r -> RiskDialog(r, onSave = { scope.launch { runCatching { repo.saveRisk(it) } } }, onDelete = { scope.launch { repo.deleteRisk(r.id) } }, onDismiss = { editingRisk = null }) }
}

@Composable
private fun RiskDialog(r: ProjectRiskEntity, onSave: (ProjectRiskEntity) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    var title by remember { mutableStateOf(r.title) }
    var probability by remember { mutableStateOf(r.probability) }
    var impact by remember { mutableStateOf(r.impact) }
    var mitigation by remember { mutableStateOf(r.mitigation) }
    var status by remember { mutableStateOf(r.status) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.risk_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedTextField(title, { title = it }, label = { Text(stringResource(R.string.risk_title)) }, singleLine = true, modifier = Modifier.testTag("risk_title"))
                Text(stringResource(R.string.risk_probability), style = MaterialTheme.typography.labelMedium)
                ChipRow(Level.entries, probability, { levelLabel(it) }) { probability = it }
                Text(stringResource(R.string.risk_impact), style = MaterialTheme.typography.labelMedium)
                ChipRow(Level.entries, impact, { levelLabel(it) }) { impact = it }
                OutlinedTextField(mitigation, { mitigation = it }, label = { Text(stringResource(R.string.risk_mitigation)) })
                ChipRow(RiskStatus.entries, status, { riskStatusLabel(it) }) { status = it }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(r.copy(title = title, probability = probability, impact = impact, mitigation = mitigation, status = status)); onDismiss() }) { Text(stringResource(R.string.action_save)) } },
        dismissButton = {
            Row {
                if (r.id != 0L) TextButton(onClick = { onDelete(); onDismiss() }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
            }
        },
    )
}

class ProjectEditorViewModel(private val repo: VaultRepository, time: TimeProvider, val id: Long, defaultCurrency: String) : ViewModel() {
    var name by mutableStateOf("")
    var description by mutableStateOf("")
    var start by mutableStateOf<java.time.LocalDate?>(time.today())
    var end by mutableStateOf<java.time.LocalDate?>(null)
    var budget by mutableStateOf("")
    var currency by mutableStateOf(defaultCurrency)
    var priority by mutableStateOf(Priority.MEDIUM)
    var status by mutableStateOf(ProjectStatus.PLANNING)
    var mode by mutableStateOf(ProjectProgressMode.AUTO)
    var manual by mutableStateOf("0")
    var goalId by mutableStateOf<Long?>(null)
    var error by mutableStateOf<Int?>(null); private set
    private var original: ProjectEntity? = null

    init {
        if (id != 0L) viewModelScope.launch {
            repo.project(id)?.let { p ->
                original = p; name = p.name; description = p.description; start = p.startDate; end = p.expectedEndDate; currency = p.currency ?: currency
                budget = p.budgetMinor?.let { MoneyParser.toEditable(it, currency) } ?: ""; priority = p.priority; status = p.status; mode = p.progressMode
                manual = p.manualProgress.toString(); goalId = p.goalId
            }
        }
    }

    suspend fun save(): Long? {
        error = null
        val b = if (budget.isBlank()) null else parsedMinor(budget, currency) ?: run { error = R.string.fin_error_amount; return null }
        val base = original ?: ProjectEntity(name = "", createdAt = 0, updatedAt = 0)
        return try {
            repo.saveProject(base.copy(name = name, description = description, startDate = start, expectedEndDate = end, budgetMinor = b, currency = if (b != null) currency else null,
                priority = priority, status = status, progressMode = mode, manualProgress = MoneyParser.normalizeDigits(manual).trim().toIntOrNull() ?: 0, goalId = goalId))
        } catch (e: ValidationException) { error = e.messageRes; null }
    }

    fun delete(done: () -> Unit) = viewModelScope.launch { repo.deleteProject(id); done() }
}

@Composable
fun ProjectEditorScreen(nav: NavController, id: Long) {
    val primary = LocalSettings.current.primaryCurrency
    val vm = containerViewModel(key = "project-$id") { ProjectEditorViewModel(it.vaultRepository, it.time, id, primary) }
    val goals by appContainer().relationOptions().goals.collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    var confirm by rememberSaveable { mutableStateOf(false) }
    Scaffold(topBar = {
        NamaaTopBar(stringResource(if (id == 0L) R.string.proj_new else R.string.proj_edit), onBack = { nav.popBackStack() }) {
            if (id != 0L) IconButton(onClick = { confirm = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) }
            TextButton(onClick = { scope.launch { vm.save()?.let { newId -> nav.popBackStack(); if (id == 0L) nav.navigate(Routes.projectDetail(newId)) } } }, modifier = Modifier.testTag("save_project")) { Text(stringResource(R.string.action_save)) }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            FormTextField(vm.name, { vm.name = it }, stringResource(R.string.proj_name), Modifier.testTag("project_name"))
            FormTextField(vm.description, { vm.description = it }, stringResource(R.string.proj_description), singleLine = false, minLines = 2)
            DropdownField(stringResource(R.string.status), ProjectStatus.entries, vm.status, { projectStatusLabel(it) }, { vm.status = it })
            Text(stringResource(R.string.priority), style = MaterialTheme.typography.labelLarge)
            ChipRow(Priority.entries, vm.priority, { priorityLabel(it) }) { vm.priority = it }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                DateField(stringResource(R.string.proj_start), vm.start, { vm.start = it }, Modifier.weight(1f), clearable = true)
                DateField(stringResource(R.string.proj_end), vm.end, { vm.end = it }, Modifier.weight(1f), clearable = true)
            }
            DropdownField(stringResource(R.string.fin_currency), CurrencyRules.allCodes(), vm.currency, { currencyLabel(it) }, { vm.currency = it }, searchable = true, searchText = { currencyLabel(it) })
            MoneyField(stringResource(R.string.proj_budget), vm.budget, { vm.budget = it }, vm.currency, testTag = "project_budget")
            SegmentedChoice(ProjectProgressMode.entries, vm.mode, { stringResource(if (it == ProjectProgressMode.AUTO) R.string.proj_progress_auto else R.string.proj_progress_manual) }, { vm.mode = it })
            if (vm.mode == ProjectProgressMode.MANUAL) FormTextField(vm.manual, { vm.manual = it }, stringResource(R.string.goal_progress), keyboardType = KeyboardType.Number, suffix = "%")
            if (goals.isNotEmpty() || vm.goalId != null) RelationField(stringResource(R.string.proj_goal), goals, vm.goalId) { vm.goalId = it }
            vm.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
        }
    }
    if (confirm) ConfirmDialog(stringResource(R.string.confirm_delete_title), stringResource(R.string.proj_delete_confirm), stringResource(R.string.action_delete), true,
        { vm.delete { nav.popBackStack(Routes.PROJECTS, inclusive = false) } }, { confirm = false })
}
