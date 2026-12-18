package com.sfary.namaa.ui.planner

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.db.dao.TaskRow
import com.sfary.namaa.data.db.entity.RepeatFreq
import com.sfary.namaa.data.db.entity.TaskEntity
import com.sfary.namaa.data.repo.PlanningRepository
import com.sfary.namaa.data.repo.TaskView
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.components.ChipRow
import com.sfary.namaa.ui.components.EmptyState
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.negativeColor
import com.sfary.namaa.ui.containerViewModel
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.theme.Spacing
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class PlannerTab { TODAY, UPCOMING, ALL, DONE, HABITS }

@OptIn(ExperimentalCoroutinesApi::class)
class PlannerViewModel(private val repo: PlanningRepository, private val time: TimeProvider) : ViewModel() {
    val tab = MutableStateFlow(PlannerTab.TODAY)
    val tasks: StateFlow<List<TaskRow>?> = tab.flatMapLatest { t ->
        repo.observeTasks(when (t) { PlannerTab.TODAY -> TaskView.TODAY; PlannerTab.UPCOMING -> TaskView.UPCOMING; PlannerTab.DONE -> TaskView.DONE; else -> TaskView.ALL }, time.today())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    fun today(): LocalDate = time.today()

    fun quickAdd(title: String) = viewModelScope.launch {
        if (title.isNotBlank()) repo.saveTask(TaskEntity(title = title, dueDate = if (tab.value == PlannerTab.TODAY) time.today() else null, createdAt = 0, updatedAt = 0))
    }
    fun toggle(id: Long) = viewModelScope.launch { repo.toggleTask(id) }
    fun postpone(id: Long, date: LocalDate) = viewModelScope.launch { repo.postponeTask(id, date) }
}

@Composable
fun PlannerScreen(nav: NavController) {
    val vm = containerViewModel { PlannerViewModel(it.planningRepository, it.time) }
    val tab by vm.tab.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    Scaffold(
        topBar = { NamaaTopBar(stringResource(R.string.nav_planner)) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { nav.navigate(if (tab == PlannerTab.HABITS) Routes.habitEditor(0) else Routes.taskEditor(0)) },
                modifier = Modifier.testTag("planner_add"),
            ) { Icon(Icons.Filled.Add, stringResource(if (tab == PlannerTab.HABITS) R.string.habit_new else R.string.task_new)) }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ChipRow(PlannerTab.entries, tab, { tabLabel(it) }, Modifier.padding(horizontal = Spacing.lg)) { vm.tab.value = it }
            if (tab == PlannerTab.HABITS) { HabitsTab(nav); return@Column }
            if (tab == PlannerTab.TODAY || tab == PlannerTab.ALL) QuickAdd { vm.quickAdd(it) }
            val list = tasks ?: return@Column
            if (list.isEmpty()) EmptyState(Icons.Filled.Checklist, stringResource(if (tab == PlannerTab.TODAY) R.string.task_empty_today else R.string.task_empty), stringResource(R.string.task_empty_body))
            else LazyColumn(contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = 88.dp), modifier = Modifier.testTag("task_list")) {
                items(list, key = { it.task.id }) { r ->
                    TaskRowItem(r, vm.today(), onToggle = { vm.toggle(r.task.id) }, onOpen = { nav.navigate(Routes.taskEditor(r.task.id)) }, onPostpone = { vm.postpone(r.task.id, it) })
                }
            }
        }
    }
}

@Composable
private fun tabLabel(t: PlannerTab) = stringResource(
    when (t) {
        PlannerTab.TODAY -> R.string.planner_today; PlannerTab.UPCOMING -> R.string.planner_upcoming; PlannerTab.ALL -> R.string.planner_all
        PlannerTab.DONE -> R.string.planner_done; PlannerTab.HABITS -> R.string.planner_habits
    },
)

@Composable
private fun QuickAdd(onAdd: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val submit = { if (text.isNotBlank()) { onAdd(text.trim()); text = "" } }
    OutlinedTextField(
        value = text, onValueChange = { text = it }, singleLine = true,
        placeholder = { Text(stringResource(R.string.task_quick_add)) },
        trailingIcon = { IconButton(onClick = submit) { Icon(Icons.AutoMirrored.Filled.Send, stringResource(R.string.action_add)) } },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { submit() }),
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.lg, vertical = Spacing.sm).testTag("quick_add"),
    )
}

@Composable
fun TaskRowItem(r: TaskRow, today: LocalDate, onToggle: () -> Unit, onOpen: () -> Unit, onPostpone: ((LocalDate) -> Unit)? = null) {
    val f = LocalFormatters.current
    val t = r.task
    var menu by remember { mutableStateOf(false) }
    var pick by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(vertical = Spacing.xs).testTag("task_${t.id}"), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = t.isDone, onCheckedChange = { onToggle() }, modifier = Modifier.testTag("task_check_${t.id}"))
        Column(Modifier.weight(1f)) {
            Text(t.title, maxLines = 2, overflow = TextOverflow.Ellipsis, textDecoration = if (t.isDone) TextDecoration.LineThrough else null,
                color = if (t.isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
            val parts = buildList {
                t.dueDate?.let { add(f.shortDay(it) + (t.dueTime?.let { m -> " " + f.time(m) } ?: "")) }
                if (r.subtaskTotal > 0) add("☑ ${f.number(r.subtaskDone.toLong())}/${f.number(r.subtaskTotal.toLong())}")
                r.goalTitle?.let { add("◎ $it") }
                r.projectName?.let { add("▣ $it") }
            }
            if (parts.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                if (t.repeatFreq != RepeatFreq.NONE) { Icon(Icons.Filled.Repeat, stringResource(R.string.task_repeats), Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(2.dp)) }
                Text(parts.joinToString(" · "), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (!t.isDone && t.dueDate != null && t.dueDate.isBefore(today)) negativeColor() else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text("●", color = priorityColor(t.priority), modifier = Modifier.padding(horizontal = Spacing.xs))
        if (onPostpone != null && !t.isDone) {
            IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, stringResource(R.string.task_postpone)) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.task_postpone_tomorrow)) }, leadingIcon = { Icon(Icons.Filled.Snooze, null) },
                    onClick = { menu = false; onPostpone(maxOf(today, t.dueDate ?: today).plusDays(1)) })
                DropdownMenuItem(text = { Text(stringResource(R.string.task_postpone_next_week)) }, onClick = { menu = false; onPostpone(maxOf(today, t.dueDate ?: today).plusWeeks(1)) })
                DropdownMenuItem(text = { Text(stringResource(R.string.task_postpone_pick)) }, onClick = { menu = false; pick = true })
            }
        }
    }
    if (pick) {
        // Reuse the date field's dialog by rendering it open.
        PostponeDatePicker(t.dueDate ?: today, onPick = { onPostpone?.invoke(it); pick = false }, onDismiss = { pick = false })
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun PostponeDatePicker(initial: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val state = androidx.compose.material3.rememberDatePickerState(initialSelectedDateMillis = initial.toEpochDay() * 86_400_000L)
    androidx.compose.material3.DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = { androidx.compose.material3.TextButton(onClick = { state.selectedDateMillis?.let { onPick(LocalDate.ofEpochDay(Math.floorDiv(it, 86_400_000L))) } ?: onDismiss() }) { Text(stringResource(R.string.action_ok)) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    ) { androidx.compose.material3.DatePicker(state) }
}

