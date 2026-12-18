package com.sfary.namaa.ui.planner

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.db.entity.OwnerType
import com.sfary.namaa.data.db.entity.Priority
import com.sfary.namaa.data.db.entity.RepeatFreq
import com.sfary.namaa.data.db.entity.TaskEntity
import com.sfary.namaa.data.repo.PlanningRepository
import com.sfary.namaa.data.repo.ValidationException
import com.sfary.namaa.domain.time.RepeatRule
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.appContainer
import com.sfary.namaa.ui.components.AttachmentsSection
import com.sfary.namaa.ui.components.ChipRow
import com.sfary.namaa.ui.components.ConfirmDialog
import com.sfary.namaa.ui.components.DateField
import com.sfary.namaa.ui.components.DropdownField
import com.sfary.namaa.ui.components.FormTextField
import com.sfary.namaa.ui.components.LinksSection
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.SectionCard
import com.sfary.namaa.ui.components.SwitchRow
import com.sfary.namaa.ui.components.TimeField
import com.sfary.namaa.ui.containerViewModel
import com.sfary.namaa.ui.finance.RelationField
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.theme.Spacing
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.TextStyle

class TaskEditorViewModel(private val repo: PlanningRepository, private val time: TimeProvider, initialId: Long, presetGoal: Long?, presetProject: Long?, presetDue: LocalDate?) : ViewModel() {
    var id by mutableStateOf(initialId); private set
    var title by mutableStateOf("")
    var notes by mutableStateOf("")
    var priority by mutableStateOf(Priority.MEDIUM)
    var category by mutableStateOf("")
    var dueDate by mutableStateOf(presetDue)
    var dueTime by mutableStateOf<LocalTime?>(null)
    var reminderOn by mutableStateOf(false)
    var reminderDate by mutableStateOf<LocalDate?>(null)
    var reminderTime by mutableStateOf<LocalTime?>(LocalTime.of(9, 0))
    var repeat by mutableStateOf(RepeatFreq.NONE)
    var interval by mutableStateOf("1")
    var weekdays by mutableStateOf(emptySet<DayOfWeek>())
    var until by mutableStateOf<LocalDate?>(null)
    var goalId by mutableStateOf(presetGoal)
    var projectId by mutableStateOf(presetProject)
    var parentId by mutableStateOf<Long?>(null)
    var isDone by mutableStateOf(false); private set
    var error by mutableStateOf<Int?>(null); private set
    var loaded by mutableStateOf(initialId == 0L); private set
    private var original: TaskEntity? = null

    init {
        if (initialId != 0L) viewModelScope.launch {
            repo.task(initialId)?.let { t ->
                original = t; title = t.title; notes = t.notes; priority = t.priority; category = t.category ?: ""; dueDate = t.dueDate
                dueTime = t.dueTime?.let { LocalTime.of(it / 60, it % 60) }; reminderOn = t.reminderAt != null
                reminderDate = t.reminderAt?.toLocalDate(); reminderTime = t.reminderAt?.toLocalTime() ?: LocalTime.of(9, 0)
                repeat = t.repeatFreq; interval = t.repeatInterval.toString(); weekdays = RepeatRule.daysOf(t.repeatWeekdays); until = t.repeatUntil
                goalId = t.goalId; projectId = t.projectId; parentId = t.parentId; isDone = t.isDone
            }
            loaded = true
        }
    }

    suspend fun save(): Long? {
        error = null
        val every = interval.trim().toIntOrNull() ?: run { error = R.string.fin_error_interval; return null }
        val reminder = if (reminderOn) LocalDateTime.of(reminderDate ?: dueDate ?: time.today(), reminderTime ?: LocalTime.of(9, 0)) else null
        val base = original ?: TaskEntity(title = "", createdAt = 0, updatedAt = 0)
        return try {
            repo.saveTask(base.copy(title = title, notes = notes, priority = priority, category = category, dueDate = dueDate,
                dueTime = if (dueDate != null) dueTime?.let { it.hour * 60 + it.minute } else null, reminderAt = reminder,
                repeatFreq = repeat, repeatInterval = every, repeatWeekdays = RepeatRule.maskOf(weekdays), repeatUntil = until,
                goalId = goalId, projectId = projectId, parentId = parentId)).also { id = it; original = repo.task(it) }
        } catch (e: ValidationException) { error = e.messageRes; null }
    }

    fun delete(done: () -> Unit) = viewModelScope.launch { if (id != 0L) repo.deleteTask(id); done() }
    fun toggleDone() = viewModelScope.launch { if (id != 0L) { repo.toggleTask(id); isDone = repo.task(id)?.isDone ?: false } }
    fun addSubtask(t: String) = viewModelScope.launch { val pid = if (id == 0L) save() ?: return@launch else id; runCatching { repo.addSubtask(pid, t) } }
    fun toggleSub(sid: Long) = viewModelScope.launch { repo.toggleTask(sid) }
    fun deleteSub(sid: Long) = viewModelScope.launch { repo.deleteTask(sid) }
}

@Composable
fun TaskEditorScreen(nav: NavController, taskId: Long, presetGoal: Long?, presetProject: Long?, presetDue: LocalDate?) {
    val vm = containerViewModel(key = "task-$taskId-$presetGoal-$presetProject") { TaskEditorViewModel(it.planningRepository, it.time, taskId, presetGoal, presetProject, presetDue) }
    val c = appContainer()
    val options = c.relationOptions()
    val goals by options.goals.collectAsStateWithLifecycle(emptyList())
    val projects by options.projects.collectAsStateWithLifecycle(emptyList())
    val subtasks by (if (vm.id == 0L) flowOf(emptyList()) else c.planningRepository.observeSubtasks(vm.id)).collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    var confirm by rememberSaveable { mutableStateOf(false) }
    val f = LocalFormatters.current

    Scaffold(topBar = {
        NamaaTopBar(stringResource(if (taskId == 0L) R.string.task_new else R.string.task_edit), onBack = { nav.popBackStack() }) {
            if (vm.id != 0L) IconButton(onClick = { confirm = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) }
            TextButton(onClick = { scope.launch { if (vm.save() != null) nav.popBackStack() } }, modifier = Modifier.testTag("save_task")) { Text(stringResource(R.string.action_save)) }
        }
    }) { padding ->
        if (!vm.loaded) return@Scaffold
        Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (vm.id != 0L) Checkbox(checked = vm.isDone, onCheckedChange = { vm.toggleDone() })
                FormTextField(vm.title, { vm.title = it }, stringResource(R.string.task_title), Modifier.weight(1f).testTag("task_title"))
            }
            FormTextField(vm.notes, { vm.notes = it }, stringResource(R.string.task_notes), singleLine = false, minLines = 2)
            Text(stringResource(R.string.priority), style = MaterialTheme.typography.labelLarge)
            ChipRow(Priority.entries, vm.priority, { priorityLabel(it) }) { vm.priority = it }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                DateField(stringResource(R.string.task_due_date), vm.dueDate, { vm.dueDate = it }, Modifier.weight(1f), clearable = true)
                if (vm.dueDate != null) TimeField(stringResource(R.string.task_due_time), vm.dueTime, { vm.dueTime = it }, Modifier.weight(1f), clearable = true)
            }
            SwitchRow(stringResource(R.string.task_reminder), vm.reminderOn, { vm.reminderOn = it }, Modifier.testTag("task_reminder_switch"))
            if (vm.reminderOn) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                DateField(stringResource(R.string.task_reminder_date), vm.reminderDate ?: vm.dueDate, { vm.reminderDate = it }, Modifier.weight(1f))
                TimeField(stringResource(R.string.task_reminder_time), vm.reminderTime, { vm.reminderTime = it }, Modifier.weight(1f))
            }
            DropdownField(stringResource(R.string.task_repeat), RepeatFreq.entries, vm.repeat, { repeatLabel(it) }, { vm.repeat = it })
            if (vm.repeat != RepeatFreq.NONE) {
                FormTextField(vm.interval, { vm.interval = it }, stringResource(R.string.repeat_every), keyboardType = KeyboardType.Number)
                if (vm.repeat == RepeatFreq.WEEKLY) {
                    Text(stringResource(R.string.repeat_on_days), style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        DayOfWeek.entries.forEach { d ->
                            FilterChip(selected = d in vm.weekdays, onClick = { vm.weekdays = if (d in vm.weekdays) vm.weekdays - d else vm.weekdays + d },
                                label = { Text(d.getDisplayName(TextStyle.NARROW, f.locale)) })
                        }
                    }
                }
                DateField(stringResource(R.string.repeat_until), vm.until, { vm.until = it }, clearable = true)
            }
            FormTextField(vm.category, { vm.category = it }, stringResource(R.string.task_category))
            if (goals.isNotEmpty() || vm.goalId != null) RelationField(stringResource(R.string.task_goal), goals, vm.goalId) { vm.goalId = it }
            if (projects.isNotEmpty() || vm.projectId != null) RelationField(stringResource(R.string.task_project), projects, vm.projectId) { vm.projectId = it }
            vm.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("task_error")) }

            if (vm.parentId == null) SectionCard(title = stringResource(R.string.task_subtasks)) {
                subtasks.forEach { s ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = s.isDone, onCheckedChange = { vm.toggleSub(s.id) })
                        Text(s.title, Modifier.weight(1f), textDecoration = if (s.isDone) TextDecoration.LineThrough else null)
                        IconButton(onClick = { vm.deleteSub(s.id) }) { Icon(Icons.Filled.Close, stringResource(R.string.action_delete)) }
                    }
                }
                var newSub by rememberSaveable { mutableStateOf("") }
                OutlinedTextField(newSub, { newSub = it }, placeholder = { Text(stringResource(R.string.task_subtask_hint)) }, singleLine = true,
                    trailingIcon = { IconButton(onClick = { if (newSub.isNotBlank()) { vm.addSubtask(newSub); newSub = "" } }) { Icon(Icons.Filled.Add, stringResource(R.string.task_add_subtask)) } },
                    modifier = Modifier.fillMaxWidth().testTag("subtask_input"))
            }
            AttachmentsSection(OwnerType.TASK, vm.id, ensureOwner = { vm.save() ?: 0L })
            LinksSection(OwnerType.TASK, vm.id, onOpen = { nav.navigate(Routes.open(it.type, it.id)) }, ensureOwner = { vm.save() ?: 0L })
        }
    }
    if (confirm) ConfirmDialog(stringResource(R.string.confirm_delete_title), stringResource(R.string.task_delete_confirm), stringResource(R.string.action_delete), true,
        { vm.delete { nav.popBackStack() } }, { confirm = false })
}
