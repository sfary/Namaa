package com.sfary.namaa.ui.calendar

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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.db.entity.EventEntity
import com.sfary.namaa.data.db.entity.EventKind
import com.sfary.namaa.data.db.entity.OwnerType
import com.sfary.namaa.data.db.entity.ReminderEntity
import com.sfary.namaa.data.db.entity.RepeatFreq
import com.sfary.namaa.data.repo.CalendarRepository
import com.sfary.namaa.data.repo.ValidationException
import com.sfary.namaa.domain.time.RepeatRule
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.components.ConfirmDialog
import com.sfary.namaa.ui.components.DateField
import com.sfary.namaa.ui.components.DropdownField
import com.sfary.namaa.ui.components.FormTextField
import com.sfary.namaa.ui.components.LinksSection
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.components.SegmentedChoice
import com.sfary.namaa.ui.components.SwitchRow
import com.sfary.namaa.ui.components.TimeField
import com.sfary.namaa.ui.containerViewModel
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.planner.repeatLabel
import com.sfary.namaa.ui.theme.Spacing
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.TextStyle

/** Reminder offsets offered for events (minutes before start; null = none). */
val REMINDER_OPTIONS: List<Int?> = listOf(null, 0, 5, 10, 15, 30, 60, 120, 1440, 2880)

@Composable
fun reminderOffsetLabel(m: Int?): String = when {
    m == null -> stringResource(R.string.cal_reminder_none)
    m == 0 -> stringResource(R.string.cal_reminder_at_time)
    m % 1440 == 0 -> stringResource(R.string.cal_reminder_days, m / 1440)
    m % 60 == 0 -> stringResource(R.string.cal_reminder_hours, m / 60)
    else -> stringResource(R.string.cal_reminder_minutes, m)
}

@Composable
fun RepeatFields(repeat: RepeatFreq, onRepeat: (RepeatFreq) -> Unit, interval: String, onInterval: (String) -> Unit,
                 weekdays: Set<DayOfWeek>, onWeekdays: (Set<DayOfWeek>) -> Unit, until: LocalDate?, onUntil: (LocalDate?) -> Unit) {
    val f = LocalFormatters.current
    DropdownField(stringResource(R.string.task_repeat), RepeatFreq.entries, repeat, { repeatLabel(it) }, onRepeat)
    if (repeat != RepeatFreq.NONE) {
        FormTextField(interval, onInterval, stringResource(R.string.repeat_every), keyboardType = KeyboardType.Number)
        if (repeat == RepeatFreq.WEEKLY) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            DayOfWeek.entries.forEach { d ->
                FilterChip(selected = d in weekdays, onClick = { onWeekdays(if (d in weekdays) weekdays - d else weekdays + d) }, label = { Text(d.getDisplayName(TextStyle.NARROW, f.locale)) })
            }
        }
        DateField(stringResource(R.string.repeat_until), until, onUntil, clearable = true)
    }
}

class EventEditorViewModel(private val repo: CalendarRepository, time: TimeProvider, val id: Long, date: LocalDate?) : ViewModel() {
    private val day = date ?: time.today()
    var title by mutableStateOf("")
    var kind by mutableStateOf(EventKind.EVENT)
    var allDay by mutableStateOf(false)
    var startDate by mutableStateOf(day)
    var startTime by mutableStateOf<LocalTime?>(LocalTime.of(9, 0))
    var endDate by mutableStateOf(day)
    var endTime by mutableStateOf<LocalTime?>(LocalTime.of(10, 0))
    var location by mutableStateOf("")
    var description by mutableStateOf("")
    var reminder by mutableStateOf<Int?>(30)
    var repeat by mutableStateOf(RepeatFreq.NONE)
    var interval by mutableStateOf("1")
    var weekdays by mutableStateOf(emptySet<DayOfWeek>())
    var until by mutableStateOf<LocalDate?>(null)
    var error by mutableStateOf<Int?>(null); private set
    private var original: EventEntity? = null

    init {
        if (id != 0L) viewModelScope.launch {
            repo.event(id)?.let { e ->
                original = e; title = e.title; kind = e.kind; allDay = e.allDay; startDate = e.startAt.toLocalDate(); startTime = e.startAt.toLocalTime()
                endDate = e.endAt.toLocalDate(); endTime = e.endAt.toLocalTime(); location = e.location; description = e.description
                reminder = e.reminderMinutesBefore; repeat = e.repeatFreq; interval = e.repeatInterval.toString(); weekdays = RepeatRule.daysOf(e.repeatWeekdays); until = e.repeatUntil
            }
        }
    }

    suspend fun save(): Long? {
        error = null
        val start = LocalDateTime.of(startDate, if (allDay) LocalTime.MIDNIGHT else startTime ?: LocalTime.of(9, 0))
        val end = LocalDateTime.of(endDate, if (allDay) LocalTime.of(23, 59) else endTime ?: start.toLocalTime().plusHours(1))
        val every = interval.trim().toIntOrNull() ?: run { error = R.string.fin_error_interval; return null }
        val base = original ?: EventEntity(title = "", startAt = start, endAt = end, createdAt = 0, updatedAt = 0)
        return try {
            repo.saveEvent(base.copy(title = title, kind = kind, allDay = allDay, startAt = start, endAt = end, location = location, description = description,
                reminderMinutesBefore = reminder, repeatFreq = repeat, repeatInterval = every, repeatWeekdays = RepeatRule.maskOf(weekdays), repeatUntil = until))
        } catch (e: ValidationException) { error = e.messageRes; null }
    }

    fun delete(done: () -> Unit) = viewModelScope.launch { repo.deleteEvent(id); done() }
}

@Composable
fun EventEditorScreen(nav: NavController, id: Long, date: LocalDate?) {
    val vm = containerViewModel(key = "event-$id-$date") { EventEditorViewModel(it.calendarRepository, it.time, id, date) }
    val scope = rememberCoroutineScope()
    var confirm by rememberSaveable { mutableStateOf(false) }
    Scaffold(topBar = {
        NamaaTopBar(stringResource(if (id == 0L) R.string.cal_new_event else R.string.cal_edit_event), onBack = { nav.popBackStack() }) {
            if (id != 0L) IconButton(onClick = { confirm = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) }
            TextButton(onClick = { scope.launch { if (vm.save() != null) nav.popBackStack() } }, modifier = Modifier.testTag("save_event")) { Text(stringResource(R.string.action_save)) }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            FormTextField(vm.title, { vm.title = it }, stringResource(R.string.cal_event_title), Modifier.testTag("event_title"))
            SegmentedChoice(EventKind.entries, vm.kind, { stringResource(if (it == EventKind.EVENT) R.string.cal_kind_event else R.string.cal_kind_appointment) }, { vm.kind = it })
            SwitchRow(stringResource(R.string.cal_all_day), vm.allDay, { vm.allDay = it })
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                DateField(stringResource(R.string.cal_start), vm.startDate, { d -> d?.let { if (vm.endDate.isBefore(it) || vm.endDate == vm.startDate) vm.endDate = it; vm.startDate = it } }, Modifier.weight(1f))
                if (!vm.allDay) TimeField(stringResource(R.string.task_due_time), vm.startTime, { vm.startTime = it }, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                DateField(stringResource(R.string.cal_end), vm.endDate, { vm.endDate = it ?: vm.endDate }, Modifier.weight(1f))
                if (!vm.allDay) TimeField(stringResource(R.string.task_due_time), vm.endTime, { vm.endTime = it }, Modifier.weight(1f))
            }
            FormTextField(vm.location, { vm.location = it }, stringResource(R.string.cal_location))
            FormTextField(vm.description, { vm.description = it }, stringResource(R.string.cal_description), singleLine = false, minLines = 2)
            DropdownField(stringResource(R.string.cal_reminder_before), REMINDER_OPTIONS, vm.reminder, { reminderOffsetLabel(it) }, { vm.reminder = it })
            RepeatFields(vm.repeat, { vm.repeat = it }, vm.interval, { vm.interval = it }, vm.weekdays, { vm.weekdays = it }, vm.until, { vm.until = it })
            vm.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("event_error")) }
            if (id != 0L) LinksSection(OwnerType.EVENT, id, onOpen = { nav.navigate(Routes.open(it.type, it.id)) })
        }
    }
    if (confirm) ConfirmDialog(stringResource(R.string.confirm_delete_title), stringResource(R.string.cal_delete_event_confirm), stringResource(R.string.action_delete), true,
        { vm.delete { nav.popBackStack() } }, { confirm = false })
}

class ReminderEditorViewModel(private val repo: CalendarRepository, time: TimeProvider, val id: Long) : ViewModel() {
    var title by mutableStateOf("")
    var message by mutableStateOf("")
    var date by mutableStateOf(time.today())
    var time by mutableStateOf<LocalTime?>(time.now().toLocalTime().plusHours(1).withMinute(0).withSecond(0).withNano(0))
    var repeat by mutableStateOf(RepeatFreq.NONE)
    var interval by mutableStateOf("1")
    var weekdays by mutableStateOf(emptySet<DayOfWeek>())
    var until by mutableStateOf<LocalDate?>(null)
    var error by mutableStateOf<Int?>(null); private set
    private var original: ReminderEntity? = null

    init {
        if (id != 0L) viewModelScope.launch {
            repo.reminder(id)?.let { r ->
                original = r; title = r.title; message = r.message; date = r.triggerAt.toLocalDate(); this@ReminderEditorViewModel.time = r.triggerAt.toLocalTime()
                repeat = r.repeatFreq; interval = r.repeatInterval.toString(); weekdays = RepeatRule.daysOf(r.repeatWeekdays); until = r.repeatUntil
            }
        }
    }

    suspend fun save(): Long? {
        error = null
        val every = interval.trim().toIntOrNull() ?: run { error = R.string.fin_error_interval; return null }
        val at = LocalDateTime.of(date, time ?: LocalTime.of(9, 0))
        val base = original ?: ReminderEntity(title = "", triggerAt = at, createdAt = 0, updatedAt = 0)
        return try {
            repo.saveReminder(base.copy(title = title, message = message, triggerAt = at, repeatFreq = repeat, repeatInterval = every,
                repeatWeekdays = RepeatRule.maskOf(weekdays), repeatUntil = until))
        } catch (e: ValidationException) { error = e.messageRes; null }
    }

    fun delete(done: () -> Unit) = viewModelScope.launch { repo.deleteReminder(id); done() }
}

@Composable
fun ReminderEditorScreen(nav: NavController, id: Long) {
    val vm = containerViewModel(key = "reminder-$id") { ReminderEditorViewModel(it.calendarRepository, it.time, id) }
    val scope = rememberCoroutineScope()
    var confirm by rememberSaveable { mutableStateOf(false) }
    Scaffold(topBar = {
        NamaaTopBar(stringResource(if (id == 0L) R.string.cal_new_reminder else R.string.cal_edit_reminder), onBack = { nav.popBackStack() }) {
            if (id != 0L) IconButton(onClick = { confirm = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) }
            TextButton(onClick = { scope.launch { if (vm.save() != null) nav.popBackStack() } }, modifier = Modifier.testTag("save_reminder")) { Text(stringResource(R.string.action_save)) }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            FormTextField(vm.title, { vm.title = it }, stringResource(R.string.cal_event_title), Modifier.testTag("reminder_title"))
            FormTextField(vm.message, { vm.message = it }, stringResource(R.string.cal_reminder_message))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                DateField(stringResource(R.string.cal_reminder_when), vm.date, { vm.date = it ?: vm.date }, Modifier.weight(1f))
                TimeField(stringResource(R.string.cal_reminder_time), vm.time, { vm.time = it }, Modifier.weight(1f))
            }
            RepeatFields(vm.repeat, { vm.repeat = it }, vm.interval, { vm.interval = it }, vm.weekdays, { vm.weekdays = it }, vm.until, { vm.until = it })
            vm.error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
        }
    }
    if (confirm) ConfirmDialog(stringResource(R.string.confirm_delete_title), stringResource(R.string.confirm_delete_body), stringResource(R.string.action_delete), true,
        { vm.delete { nav.popBackStack() } }, { confirm = false })
}
