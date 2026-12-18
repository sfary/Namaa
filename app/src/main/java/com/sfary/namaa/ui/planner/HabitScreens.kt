package com.sfary.namaa.ui.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.db.entity.HabitEntity
import com.sfary.namaa.data.db.entity.HabitFrequency
import com.sfary.namaa.data.repo.PlanningRepository
import com.sfary.namaa.data.repo.ValidationException
import com.sfary.namaa.data.repo.toPeriod
import com.sfary.namaa.domain.habits.HabitStats
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.LocalSettings
import com.sfary.namaa.ui.appContainer
import com.sfary.namaa.ui.components.ConfirmDialog
import com.sfary.namaa.ui.components.DateField
import com.sfary.namaa.ui.components.EmptyState
import com.sfary.namaa.ui.components.FormTextField
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.SectionCard
import com.sfary.namaa.ui.components.SegmentedChoice
import com.sfary.namaa.ui.components.StatTile
import com.sfary.namaa.ui.components.SwitchRow
import com.sfary.namaa.ui.components.TimeField
import com.sfary.namaa.ui.containerViewModel
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

/** Habits list inside the planner, with one-tap check-in for today. */
@Composable
fun HabitsTab(nav: NavController) {
    val c = appContainer()
    val habits by c.planningRepository.observeHabits().collectAsStateWithLifecycle(null)
    val today = c.time.today()
    val weekStart = LocalSettings.current.weekStart
    val logs by c.planningRepository.observeAllLogs(today.minusDays(40), today).collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    val list = habits ?: return
    if (list.isEmpty()) { EmptyState(Icons.Filled.LocalFireDepartment, stringResource(R.string.habit_empty), stringResource(R.string.habit_empty_body)); return }
    LazyColumn(contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, top = Spacing.sm, bottom = 88.dp), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        items(list, key = { it.id }) { h ->
            val periodStart = HabitStats.periodStart(today, h.frequency.toPeriod(), weekStart)
            val done = logs.filter { it.habitId == h.id && !it.date.isBefore(periodStart) }.sumOf { it.count }
            val todayCount = logs.firstOrNull { it.habitId == h.id && it.date == today }?.count ?: 0
            val stats by produceState<com.sfary.namaa.domain.habits.HabitStatsResult?>(null, logs) { value = c.planningRepository.habitStats(h, today, weekStart) }
            SectionCard(onClick = { nav.navigate(Routes.habitDetail(h.id)) }, modifier = Modifier.testTag("habit_${h.id}")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(h.title, fontWeight = FontWeight.SemiBold)
                        Text(habitFrequencyLabel(h.frequency) + " · " + stringResource(R.string.habit_this_period, done, h.targetPerPeriod),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    stats?.let { s ->
                        Icon(Icons.Filled.LocalFireDepartment, stringResource(R.string.habit_streak), tint = if (s.currentStreak > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                        Text(LocalFormatters.current.number(s.currentStreak.toLong()), Modifier.padding(end = Spacing.sm))
                    }
                    if (todayCount > 0) IconButton(onClick = { scope.launch { c.planningRepository.checkIn(h.id, today, -1) } }) { Icon(Icons.AutoMirrored.Filled.Undo, stringResource(R.string.habit_undo)) }
                    FilledTonalButton(onClick = { scope.launch { c.planningRepository.checkIn(h.id, today, 1) } }, modifier = Modifier.testTag("checkin_${h.id}")) {
                        Icon(Icons.Filled.Check, null); Text(" " + LocalFormatters.current.number(todayCount.toLong()))
                    }
                }
            }
        }
    }
}

@Composable
fun HabitDetailScreen(nav: NavController, id: Long) {
    val c = appContainer()
    val habit by c.planningRepository.observeHabit(id).collectAsStateWithLifecycle(null)
    val today = c.time.today()
    val weekStart = LocalSettings.current.weekStart
    val from = today.minusDays(34)
    val logs by c.planningRepository.observeLogs(id, from, today).collectAsStateWithLifecycle(emptyList())
    val f = LocalFormatters.current
    val scope = rememberCoroutineScope()
    val h = habit
    val stats by produceState<com.sfary.namaa.domain.habits.HabitStatsResult?>(null, logs, h) { value = h?.let { c.planningRepository.habitStats(it, today, weekStart) } }
    Scaffold(topBar = {
        NamaaTopBar(h?.title ?: "", onBack = { nav.popBackStack() }) {
            IconButton(onClick = { nav.navigate(Routes.habitEditor(id)) }) { Icon(Icons.Filled.Edit, stringResource(R.string.action_edit)) }
        }
    }) { padding ->
        if (h == null) return@Scaffold
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            if (h.description.isNotBlank()) Text(h.description)
            stats?.let { s ->
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    StatTile(stringResource(R.string.habit_streak), f.number(s.currentStreak.toLong()), Modifier.weight(1f).testTag("habit_streak"))
                    StatTile(stringResource(R.string.habit_best), f.number(s.bestStreak.toLong()), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    StatTile(stringResource(R.string.habit_rate), f.percent(s.completionRate), Modifier.weight(1f))
                    StatTile(stringResource(R.string.habit_total), f.number(s.totalCompletions.toLong()), Modifier.weight(1f))
                }
                Text(stringResource(R.string.habit_this_period, s.doneThisPeriod, h.targetPerPeriod), style = MaterialTheme.typography.bodyMedium)
            }
            SectionCard(title = stringResource(R.string.habit_last_days)) {
                val counts = logs.associate { it.date to it.count }
                // 5 rows × 7 days, oldest first; tap a day to add a check-in, long history stays editable here.
                (0 until 5).forEach { week ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        (0 until 7).forEach { day ->
                            val date = from.plusDays((week * 7 + day).toLong())
                            val n = counts[date] ?: 0
                            val target = if (h.frequency == HabitFrequency.DAILY) h.targetPerPeriod else 1
                            val label = f.shortDay(date) + ": " + f.number(n.toLong())
                            Box(
                                Modifier.weight(1f).aspectRatio(1f)
                                    .background(
                                        when { n >= target -> MaterialTheme.colorScheme.primary; n > 0 -> MaterialTheme.colorScheme.primaryContainer; else -> MaterialTheme.colorScheme.surfaceVariant },
                                        RoundedCornerShape(6.dp),
                                    )
                                    .then(if (date == today) Modifier.border(2.dp, MaterialTheme.colorScheme.secondary, RoundedCornerShape(6.dp)) else Modifier)
                                    .clickable(enabled = !date.isAfter(today) && !date.isBefore(h.startDate)) { scope.launch { c.planningRepository.checkIn(id, date, if (n >= target) -n else 1) } }
                                    .semantics { contentDescription = label },
                                contentAlignment = Alignment.Center,
                            ) { Text(f.pattern("d", date), style = MaterialTheme.typography.labelSmall, color = if (n >= target) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                    androidx.compose.foundation.layout.Spacer(Modifier.padding(2.dp))
                }
            }
        }
    }
}

class HabitEditorViewModel(private val repo: PlanningRepository, time: TimeProvider, val id: Long) : ViewModel() {
    var title by mutableStateOf("")
    var description by mutableStateOf("")
    var frequency by mutableStateOf(HabitFrequency.DAILY)
    var target by mutableStateOf("1")
    var reminder by mutableStateOf<LocalTime?>(null)
    var start by mutableStateOf(time.today())
    var archived by mutableStateOf(false)
    var error by mutableStateOf<Int?>(null); private set
    private var original: HabitEntity? = null

    init {
        if (id != 0L) viewModelScope.launch {
            repo.habit(id)?.let { h ->
                original = h; title = h.title; description = h.description; frequency = h.frequency; target = h.targetPerPeriod.toString()
                reminder = h.reminderTime?.let { LocalTime.of(it / 60, it % 60) }; start = h.startDate; archived = h.isArchived
            }
        }
    }

    suspend fun save(): Boolean {
        error = null
        val n = target.trim().toIntOrNull() ?: run { error = R.string.habit_error_target; return false }
        val base = original ?: HabitEntity(title = "", frequency = frequency, startDate = start, createdAt = 0, updatedAt = 0)
        return try {
            repo.saveHabit(base.copy(title = title, description = description, frequency = frequency, targetPerPeriod = n,
                reminderTime = reminder?.let { it.hour * 60 + it.minute }, startDate = start, isArchived = archived)); true
        } catch (e: ValidationException) { error = e.messageRes; false }
    }

    fun delete(done: () -> Unit) = viewModelScope.launch { repo.deleteHabit(id); done() }
}

@Composable
fun HabitEditorScreen(nav: NavController, id: Long) {
    val vm = containerViewModel(key = "habit-$id") { HabitEditorViewModel(it.planningRepository, it.time, id) }
    val scope = rememberCoroutineScope()
    var confirm by rememberSaveable { mutableStateOf(false) }
    Scaffold(topBar = {
        NamaaTopBar(stringResource(if (id == 0L) R.string.habit_new else R.string.habit_edit), onBack = { nav.popBackStack() }) {
            if (id != 0L) IconButton(onClick = { confirm = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) }
            TextButton(onClick = { scope.launch { if (vm.save()) nav.popBackStack() } }, modifier = Modifier.testTag("save_habit")) { Text(stringResource(R.string.action_save)) }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            FormTextField(vm.title, { vm.title = it }, stringResource(R.string.habit_title), Modifier.testTag("habit_title"))
            FormTextField(vm.description, { vm.description = it }, stringResource(R.string.goal_description), singleLine = false, minLines = 2)
            SegmentedChoice(HabitFrequency.entries, vm.frequency, { habitFrequencyLabel(it) }, { vm.frequency = it })
            FormTextField(vm.target, { vm.target = it }, stringResource(R.string.habit_target), keyboardType = KeyboardType.Number)
            TimeField(stringResource(R.string.habit_reminder_time), vm.reminder, { vm.reminder = it }, clearable = true)
            DateField(stringResource(R.string.habit_start), vm.start, { vm.start = it ?: vm.start })
            if (id != 0L) SwitchRow(stringResource(R.string.habit_archived), vm.archived, { vm.archived = it })
            vm.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
        }
    }
    if (confirm) ConfirmDialog(stringResource(R.string.confirm_delete_title), stringResource(R.string.habit_delete_confirm), stringResource(R.string.action_delete), true,
        { vm.delete { nav.popBackStack(Routes.PLANNER, inclusive = false) } }, { confirm = false })
}

