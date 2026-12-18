package com.sfary.namaa.data.repo

import com.sfary.namaa.R
import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.db.NamaaDatabase
import com.sfary.namaa.data.db.entity.EventEntity
import com.sfary.namaa.data.db.entity.OwnerType
import com.sfary.namaa.data.db.entity.ReminderEntity
import com.sfary.namaa.data.db.entity.RepeatFreq
import com.sfary.namaa.data.db.entity.TxType
import com.sfary.namaa.domain.time.DateRange
import com.sfary.namaa.domain.time.Freq
import com.sfary.namaa.domain.time.Recurrence
import com.sfary.namaa.domain.time.RepeatRule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

enum class AgendaType { EVENT, APPOINTMENT, TASK, BILL, INCOME, DEBT, DOCUMENT, MAINTENANCE, REMINDER }

/** One dated thing shown in the calendar. [time] is null for all-day items. */
data class AgendaItem(
    val type: AgendaType,
    val refId: Long,
    val date: LocalDate,
    val time: LocalTime?,
    val endTime: LocalTime?,
    val title: String,
    val detail: String = "",
    val amountMinor: Long? = null,
    val currency: String? = null,
) {
    val sortKey: String get() = "$date ${time ?: "00:00"}"
}

fun RepeatFreq.toFreq() = when (this) { RepeatFreq.NONE -> Freq.NONE; RepeatFreq.DAILY -> Freq.DAILY; RepeatFreq.WEEKLY -> Freq.WEEKLY; RepeatFreq.MONTHLY -> Freq.MONTHLY; RepeatFreq.YEARLY -> Freq.YEARLY }

fun EventEntity.rule() = RepeatRule(repeatFreq.toFreq(), repeatInterval.coerceAtLeast(1), RepeatRule.daysOf(repeatWeekdays), repeatUntil)
fun ReminderEntity.rule() = RepeatRule(repeatFreq.toFreq(), repeatInterval.coerceAtLeast(1), RepeatRule.daysOf(repeatWeekdays), repeatUntil)

/** Start date-times of an event series that overlap [range]. */
fun EventEntity.occurrences(range: DateRange): List<LocalDateTime> {
    val lengthDays = java.time.temporal.ChronoUnit.DAYS.between(startAt.toLocalDate(), endAt.toLocalDate())
    // Include series instances that started before the range but are still running into it.
    val from = range.start.minusDays(lengthDays.coerceAtLeast(0))
    return Recurrence.occurrences(startAt.toLocalDate(), rule(), from, range.end, 500).map { it.atTime(startAt.toLocalTime()) }
}

class CalendarRepository(private val dbProvider: () -> NamaaDatabase, private val links: LinkRepository, private val time: TimeProvider, private val onChanged: () -> Unit = {}) {
    private val db get() = dbProvider()
    private val dao get() = db.calendarDao()

    fun observeAgenda(range: DateRange): Flow<List<AgendaItem>> {
        val from = range.start.atStartOfDay(); val to = range.end.atTime(LocalTime.MAX)
        val events = dao.observeEventsTouching(from, to, range.start)
        val reminders = dao.observeReminders(from, to)
        val tasks = dao.observeTasksDue(range.start, range.end)
        val scheduled = dao.observeScheduled(range.end)
        val debts = dao.observeDebtsDue(range.end)
        val docs = dao.observeDocumentExpiries(range.start, range.end)
        val maint = dao.observeMaintenanceDue(range.start, range.end)
        return combine(events, reminders, tasks, scheduled, combine(debts, docs, maint) { a, b, c -> Triple(a, b, c) }) { ev, rem, ts, sch, (dbt, dc, mt) ->
            buildList {
                ev.forEach { e ->
                    val duration = Duration.between(e.startAt, e.endAt)
                    e.occurrences(range).forEach { start ->
                        val end = start.plus(duration)
                        // Multi-day events appear on each day they cover.
                        var day = maxOf(start.toLocalDate(), range.start)
                        while (!day.isAfter(minOf(end.toLocalDate(), range.end))) {
                            add(AgendaItem(if (e.kind.name == "APPOINTMENT") AgendaType.APPOINTMENT else AgendaType.EVENT, e.id, day,
                                if (e.allDay || day != start.toLocalDate()) null else start.toLocalTime(),
                                if (e.allDay || day != end.toLocalDate()) null else end.toLocalTime(), e.title, e.location))
                            day = day.plusDays(1)
                        }
                    }
                }
                rem.forEach { r ->
                    Recurrence.occurrences(r.triggerAt.toLocalDate(), r.rule(), range.start, range.end, 500).forEach { d ->
                        add(AgendaItem(AgendaType.REMINDER, r.id, d, r.triggerAt.toLocalTime(), null, r.title, r.message))
                    }
                }
                ts.forEach { t -> add(AgendaItem(AgendaType.TASK, t.id, t.dueDate!!, t.dueTime?.let { LocalTime.of(it / 60, it % 60) }, null, t.title)) }
                sch.forEach { s ->
                    val anchor = s.anchorDate ?: s.nextDueDate
                    val rule = FinanceRepository.scheduleRule(s)
                    var d: LocalDate? = s.nextDueDate
                    var n = 0
                    while (d != null && !d.isAfter(range.end) && n < 400) {
                        if (!d.isBefore(range.start)) add(AgendaItem(if (s.type == TxType.INCOME) AgendaType.INCOME else AgendaType.BILL, s.id, d, null, null, s.title, "", s.amountMinor, s.currency))
                        d = Recurrence.next(anchor, rule, d); n++
                    }
                }
                dbt.forEach { x -> if (!x.dueDate!!.isBefore(range.start)) add(AgendaItem(AgendaType.DEBT, x.id, x.dueDate, null, null, x.counterparty, x.title)) }
                dc.forEach { x -> add(AgendaItem(AgendaType.DOCUMENT, x.id, x.date, null, null, x.title)) }
                mt.forEach { x -> add(AgendaItem(AgendaType.MAINTENANCE, x.id, x.date, null, null, x.title)) }
            }.sortedBy { it.sortKey }
        }
    }

    suspend fun event(id: Long) = dao.event(id)
    suspend fun reminder(id: Long) = dao.reminder(id)

    suspend fun saveEvent(e: EventEntity): Long {
        if (e.title.isBlank()) throw ValidationException(R.string.error_required)
        if (e.endAt.isBefore(e.startAt)) throw ValidationException(R.string.cal_error_end_before_start)
        if (e.repeatInterval < 1) throw ValidationException(R.string.fin_error_interval)
        val now = time.nowMillis()
        val clean = e.copy(title = e.title.trim(), location = e.location.trim(), description = e.description.trim())
        val id = if (e.id == 0L) dao.insertEvent(clean.copy(createdAt = now, updatedAt = now)) else { dao.updateEvent(clean.copy(updatedAt = now)); e.id }
        onChanged()
        return id
    }

    suspend fun deleteEvent(id: Long) { links.removeAllFor(OwnerType.EVENT, id); dao.deleteEvent(id); onChanged() }

    suspend fun saveReminder(r: ReminderEntity): Long {
        if (r.title.isBlank()) throw ValidationException(R.string.error_required)
        val now = time.nowMillis()
        val id = if (r.id == 0L) dao.insertReminder(r.copy(title = r.title.trim(), createdAt = now, updatedAt = now)) else { dao.updateReminder(r.copy(title = r.title.trim(), updatedAt = now)); r.id }
        onChanged()
        return id
    }

    suspend fun deleteReminder(id: Long) { dao.deleteReminder(id); onChanged() }
}
