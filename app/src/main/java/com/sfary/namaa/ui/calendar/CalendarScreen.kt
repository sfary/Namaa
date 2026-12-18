package com.sfary.namaa.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AlarmAdd
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.sfary.namaa.R
import com.sfary.namaa.data.repo.AgendaItem
import com.sfary.namaa.data.repo.AgendaType
import com.sfary.namaa.domain.time.DateRange
import com.sfary.namaa.domain.time.Periods
import com.sfary.namaa.ui.LocalFormatters
import com.sfary.namaa.ui.LocalSettings
import com.sfary.namaa.ui.appContainer
import com.sfary.namaa.ui.components.ChipRow
import com.sfary.namaa.ui.components.NamaaTopBar
import com.sfary.namaa.ui.navigation.Routes
import com.sfary.namaa.ui.theme.LocalExtendedColors
import com.sfary.namaa.ui.theme.Spacing
import java.time.LocalDate
import java.time.format.TextStyle

enum class CalendarMode { MONTH, WEEK, DAY }

@Composable
fun CalendarScreen(nav: NavController) {
    val c = appContainer()
    val settings = LocalSettings.current
    val f = LocalFormatters.current
    var mode by rememberSaveable { mutableStateOf(CalendarMode.MONTH) }
    var selectedDay by rememberSaveable { mutableLongStateOf(c.time.today().toEpochDay()) }
    val selected = LocalDate.ofEpochDay(selectedDay)
    val today = c.time.today()
    val range: DateRange = when (mode) {
        CalendarMode.MONTH -> Periods.month(selected).let { m -> DateRange(Periods.week(m.start, settings.weekStart).start, Periods.week(m.end, settings.weekStart).end) }
        CalendarMode.WEEK -> Periods.week(selected, settings.weekStart)
        CalendarMode.DAY -> Periods.day(selected)
    }
    val agenda by remember(range) { c.calendarRepository.observeAgenda(range) }.collectAsStateWithLifecycle(emptyList())
    val byDay = agenda.groupBy { it.date }

    Scaffold(
        topBar = {
            NamaaTopBar(stringResource(R.string.nav_calendar)) {
                IconButton(onClick = { selectedDay = today.toEpochDay() }) { Icon(Icons.Filled.Today, stringResource(R.string.cal_today)) }
                IconButton(onClick = { nav.navigate(Routes.reminderEditor(0)) }) { Icon(Icons.Filled.AlarmAdd, stringResource(R.string.cal_new_reminder)) }
            }
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { nav.navigate(Routes.eventEditor(0, selected)) }, modifier = Modifier.testTag("new_event")) { Icon(Icons.Filled.Add, stringResource(R.string.cal_new_event)) }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ChipRow(CalendarMode.entries, mode, {
                stringResource(when (it) { CalendarMode.MONTH -> R.string.cal_month; CalendarMode.WEEK -> R.string.cal_week; CalendarMode.DAY -> R.string.cal_day })
            }, Modifier.padding(horizontal = Spacing.lg)) { mode = it }
            Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { selectedDay = shift(selected, mode, -1).toEpochDay() }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.fin_previous)) }
                Text(
                    when (mode) { CalendarMode.MONTH -> f.month(selected); CalendarMode.WEEK -> f.date(range.start) + " – " + f.date(range.end); CalendarMode.DAY -> f.longDate(selected) },
                    Modifier.weight(1f).testTag("cal_title"), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium,
                )
                IconButton(onClick = { selectedDay = shift(selected, mode, 1).toEpochDay() }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.fin_next)) }
            }
            if (mode == CalendarMode.MONTH) MonthGrid(selected, today, range, byDay, settings.weekStart) { selectedDay = it.toEpochDay() }
            val days = if (mode == CalendarMode.WEEK) range.dates().toList() else listOf(selected)
            LazyColumn(contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, top = Spacing.sm, bottom = 88.dp), modifier = Modifier.testTag("agenda")) {
                days.forEach { day ->
                    val items = byDay[day].orEmpty()
                    item(key = "d$day") {
                        Text(f.longDate(day), style = MaterialTheme.typography.labelLarge,
                            color = if (day == today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = Spacing.md, bottom = Spacing.xs))
                    }
                    if (items.isEmpty()) item(key = "e$day") { Text(stringResource(R.string.cal_nothing), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    items.forEachIndexed { i, it -> item(key = "$day-${it.type}-${it.refId}-$i") { AgendaRow(it) { openItem(nav, it) } } }
                }
            }
        }
    }
}

private fun shift(d: LocalDate, mode: CalendarMode, by: Long) = when (mode) {
    CalendarMode.MONTH -> d.plusMonths(by); CalendarMode.WEEK -> d.plusWeeks(by); CalendarMode.DAY -> d.plusDays(by)
}

private fun openItem(nav: NavController, a: AgendaItem) = nav.navigate(
    when (a.type) {
        AgendaType.EVENT, AgendaType.APPOINTMENT -> Routes.eventEditor(a.refId, null)
        AgendaType.REMINDER -> Routes.reminderEditor(a.refId)
        AgendaType.TASK -> Routes.taskEditor(a.refId)
        AgendaType.BILL, AgendaType.INCOME -> Routes.recurringEditor(a.refId)
        AgendaType.DEBT -> Routes.debtDetail(a.refId)
        AgendaType.DOCUMENT -> Routes.documentDetail(a.refId)
        AgendaType.MAINTENANCE -> Routes.assetDetail(a.refId)
    },
)

@Composable
fun agendaColor(t: AgendaType): Color {
    val ext = LocalExtendedColors.current
    return when (t) {
        AgendaType.EVENT, AgendaType.APPOINTMENT -> MaterialTheme.colorScheme.primary
        AgendaType.TASK -> MaterialTheme.colorScheme.secondary
        AgendaType.BILL, AgendaType.DEBT -> ext.negative
        AgendaType.INCOME -> ext.positive
        AgendaType.DOCUMENT, AgendaType.MAINTENANCE -> ext.warning
        AgendaType.REMINDER -> MaterialTheme.colorScheme.tertiary
    }
}

@Composable
fun agendaTypeLabel(t: AgendaType) = stringResource(
    when (t) {
        AgendaType.EVENT -> R.string.agenda_event; AgendaType.APPOINTMENT -> R.string.agenda_appointment; AgendaType.TASK -> R.string.agenda_task
        AgendaType.BILL -> R.string.agenda_bill; AgendaType.INCOME -> R.string.agenda_income; AgendaType.DEBT -> R.string.agenda_debt
        AgendaType.DOCUMENT -> R.string.agenda_document; AgendaType.MAINTENANCE -> R.string.agenda_maintenance; AgendaType.REMINDER -> R.string.agenda_reminder
    },
)

@Composable
fun AgendaRow(a: AgendaItem, onClick: () -> Unit) {
    val f = LocalFormatters.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = Spacing.sm).testTag("agenda_${a.type}_${a.refId}"), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(4.dp).height(36.dp).background(agendaColor(a.type), RoundedCornerShape(2.dp)))
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.width(56.dp)) {
            Text(a.time?.let { f.time(it) } ?: "—", style = MaterialTheme.typography.labelMedium)
            a.endTime?.let { Text(f.time(it), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Column(Modifier.weight(1f)) {
            Text(a.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            Text(agendaTypeLabel(a.type) + if (a.detail.isNotBlank()) " · " + a.detail else "", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (a.amountMinor != null && a.currency != null) Text(f.money(a.amountMinor, a.currency), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun MonthGrid(selected: LocalDate, today: LocalDate, range: DateRange, byDay: Map<LocalDate, List<AgendaItem>>, weekStart: java.time.DayOfWeek, onSelect: (LocalDate) -> Unit) {
    val f = LocalFormatters.current
    Column(Modifier.padding(horizontal = Spacing.sm)) {
        Row(Modifier.fillMaxWidth()) {
            (0 until 7).forEach { i ->
                Text(weekStart.plus(i.toLong()).getDisplayName(TextStyle.SHORT, f.locale), Modifier.weight(1f), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        range.dates().chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { day ->
                    val items = byDay[day].orEmpty()
                    val inMonth = day.month == selected.month
                    val isSel = day == selected
                    Column(
                        Modifier.weight(1f).aspectRatio(1f).padding(2.dp)
                            .background(if (isSel) MaterialTheme.colorScheme.primaryContainer else Color.Transparent, RoundedCornerShape(10.dp))
                            .then(if (day == today) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp)) else Modifier)
                            .clickable { onSelect(day) }
                            .semantics { contentDescription = f.longDate(day) + ": " + items.size }
                            .testTag("day_$day"),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        Text(f.pattern("d", day), style = MaterialTheme.typography.bodyMedium,
                            color = if (inMonth) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline)
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            items.map { it.type }.distinct().take(3).forEach { t -> Box(Modifier.size(5.dp).background(agendaColor(t), CircleShape)) }
                        }
                    }
                }
            }
        }
    }
}

