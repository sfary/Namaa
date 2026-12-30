package com.sfary.namaa.reminders

import android.content.Context
import com.sfary.namaa.R
import com.sfary.namaa.data.db.NamaaDatabase
import com.sfary.namaa.data.repo.FinanceRepository
import com.sfary.namaa.data.repo.occurrences
import com.sfary.namaa.data.repo.rule
import com.sfary.namaa.data.repo.toPeriod
import com.sfary.namaa.data.repo.schedule
import com.sfary.namaa.data.repo.stock
import com.sfary.namaa.data.settings.AppSettings
import com.sfary.namaa.domain.habits.HabitStats
import com.sfary.namaa.domain.time.DateRange
import com.sfary.namaa.domain.time.Recurrence
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** What a reminder alarm should show. [key] identifies the occurrence and stays stable across re-planning. */
data class PlannedReminder(
    val key: String,
    val at: LocalDateTime,
    val channel: Channel,
    val title: String,
    val text: String,
    val deepLink: String,
    /** Id of the task (DONE completes it) or habit (DONE checks in), if the notification offers a Done action. */
    val doneTaskId: Long? = null,
    val doneHabitId: Long? = null,
    /** Medicine id: the notification offers "Taken", which marks the dose at [at] as taken. */
    val doneMedicationId: Long? = null,
)

/**
 * Collects every upcoming reminder (tasks, events, recurring bills and income, debts, document
 * expiries, maintenance, habits, custom reminders) inside a planning horizon. Times are local
 * wall-clock times; converting them to instants happens at scheduling time in the current zone.
 */
class ReminderPlanner(private val context: Context, private val db: () -> NamaaDatabase) {

    suspend fun plan(now: LocalDateTime, s: AppSettings, horizonDays: Long = HORIZON_DAYS): List<PlannedReminder> {
        val dao = db().calendarDao()
        val end = now.plusDays(horizonDays)
        val today = now.toLocalDate()
        val range = DateRange(today, end.toLocalDate())
        val defaultTime = LocalTime.of(s.defaultReminderMinutes / 60, s.defaultReminderMinutes % 60)
        val out = mutableListOf<PlannedReminder>()
        val f = com.sfary.namaa.core.Formatters(context.resources.configuration.locales[0], s)
        fun add(r: PlannedReminder) { if (r.at.isAfter(now) && !r.at.isAfter(end)) out += r }

        if (s.notifyTasks) dao.taskReminders(now, end).forEach { t ->
            val due = t.dueDate?.let { d -> " · " + f.date(d) + (t.dueTime?.let { m -> " " + f.time(m) } ?: "") } ?: ""
            add(PlannedReminder("task:${t.id}", t.reminderAt!!, Channel.TASKS, t.title, context.getString(R.string.rem_task_text) + due, "namaa://task/${t.id}", doneTaskId = t.id))
        }

        if (s.notifyCalendar) {
            dao.eventsTouching(now.minusDays(1), end.plusDays(1), today.minusDays(1)).forEach { e ->
                val minutes = e.reminderMinutesBefore ?: return@forEach
                e.occurrences(DateRange(today.minusDays(1), end.toLocalDate().plusDays(1))).forEach { start ->
                    val base = if (e.allDay) start.toLocalDate().atTime(defaultTime) else start
                    val text = if (e.allDay) e.location else f.time(start.toLocalTime()) + if (e.location.isNotBlank()) " · " + e.location else ""
                    add(PlannedReminder("event:${e.id}:${start.toLocalDate()}", base.minusMinutes(minutes.toLong()), Channel.CALENDAR, e.title, text, "namaa://event/${e.id}"))
                }
            }
            dao.reminders(now.minusDays(1), end).forEach { r ->
                Recurrence.occurrences(r.triggerAt.toLocalDate(), r.rule(), today, end.toLocalDate(), 200).forEach { d ->
                    add(PlannedReminder("reminder:${r.id}:$d", d.atTime(r.triggerAt.toLocalTime()), Channel.GENERAL, r.title, r.message, "namaa://calendar"))
                }
            }
        }

        if (s.notifyFinance) {
            dao.scheduled(end.toLocalDate().plusDays(60)).forEach { sch ->
                val days = sch.remindDaysBefore ?: return@forEach
                val rule = FinanceRepository.scheduleRule(sch)
                val anchor = sch.anchorDate ?: sch.nextDueDate
                var due: LocalDate? = sch.nextDueDate
                var n = 0
                while (due != null && due.minusDays(days.toLong()) <= end.toLocalDate() && n < 60) {
                    val text = context.getString(if (sch.type.name == "INCOME") R.string.rem_income_text else R.string.rem_bill_text, f.date(due))
                    add(PlannedReminder("bill:${sch.id}:$due", due.minusDays(days.toLong()).atTime(defaultTime), Channel.FINANCE, sch.title, text, "namaa://finance/recurring"))
                    due = Recurrence.next(anchor, rule, due); n++
                }
            }
            dao.debtsDue(end.toLocalDate().plusDays(60)).forEach { d ->
                val days = d.remindDaysBefore ?: return@forEach
                add(PlannedReminder("debt:${d.id}:${d.dueDate}", d.dueDate!!.minusDays(days.toLong()).atTime(defaultTime), Channel.FINANCE, d.counterparty,
                    context.getString(R.string.rem_debt_text, f.date(d.dueDate)), "namaa://finance/debt/${d.id}"))
            }
        }

        if (s.notifyDocuments) {
            dao.documentExpiries(today, end.toLocalDate().plusDays(366)).forEach { doc ->
                val days = (doc.remindDaysBefore ?: s.documentReminderDays).toLong()
                listOf(days, 0L).distinct().forEach { before ->
                    add(PlannedReminder("doc:${doc.id}:${doc.date}:$before", doc.date.minusDays(before).atTime(defaultTime), Channel.DOCUMENTS, doc.title,
                        context.getString(R.string.rem_document_text, f.date(doc.date)), "namaa://document/${doc.id}"))
                }
            }
            dao.maintenanceDue(today, end.toLocalDate().plusDays(30)).forEach { a ->
                listOf(7L, 0L).forEach { before ->
                    add(PlannedReminder("maint:${a.id}:${a.date}:$before", a.date.minusDays(before).atTime(defaultTime), Channel.DOCUMENTS, a.title,
                        context.getString(R.string.rem_maintenance_text, f.date(a.date)), "namaa://asset/${a.id}"))
                }
            }
        }

        if (s.notifyHabits) {
            val planning = db().planningDao()
            planning.observeHabitsOnce().forEach { h ->
                val minutes = h.reminderTime ?: return@forEach
                val logs = planning.logs(h.id).associate { it.date to it.count }
                range.dates().filter { !it.isBefore(h.startDate) }.forEach { d ->
                    // Skip a day when the period's target is already met.
                    val periodStart = HabitStats.periodStart(d, h.frequency.toPeriod(), s.weekStart)
                    val done = logs.filterKeys { !it.isBefore(periodStart) && !it.isAfter(d) }.values.sum()
                    if (done < h.targetPerPeriod) {
                        add(PlannedReminder("habit:${h.id}:$d", d.atTime(minutes / 60, minutes % 60), Channel.HABITS, h.title,
                            context.getString(R.string.rem_habit_text), "namaa://habit/${h.id}", doneHabitId = h.id))
                    }
                }
            }
        }

        if (s.notifyAdhkar) planAdhkar(range, s, ::add)
        if (s.notifyFinance) planSubscriptions(range, defaultTime, f, ::add)
        if (s.notifyMedications) planMedications(now, end, defaultTime, ::add)
        if (s.notifyFamily) planFamily(today, defaultTime, ::add)
        if (s.notifyHome) planChores(range, ::add)

        // Snoozed reminders survive restarts because they live in the database.
        dao.activeSnoozes(System.currentTimeMillis()).forEach { sn ->
            val at = java.time.Instant.ofEpochMilli(sn.untilEpochMs).atZone(java.time.ZoneId.systemDefault()).toLocalDateTime()
            out += PlannedReminder("snooze:${sn.reminderKey}", at, Channel.GENERAL, sn.title, sn.text, sn.deepLink)
        }
        return out.sortedBy { it.at }.take(MAX_ALARMS)
    }

    /** Morning and evening adhkar (skipped on days already completed) and daily dhikr goals (skipped once met). */
    private suspend fun planAdhkar(range: DateRange, s: AppSettings, add: (PlannedReminder) -> Unit) {
        val repo = com.sfary.namaa.data.repo.AdhkarRepository(db, com.sfary.namaa.core.TimeProvider())
        listOf(
            Triple(com.sfary.namaa.adhkar.AdhkarSessionKind.MORNING, s.adhkarMorningMinutes, R.string.rem_adhkar_morning),
            Triple(com.sfary.namaa.adhkar.AdhkarSessionKind.EVENING, s.adhkarEveningMinutes, R.string.rem_adhkar_evening),
        ).forEach { (kind, minutes, title) ->
            range.dates().forEach { d ->
                if (!repo.session(kind, d).complete) {
                    add(PlannedReminder("adhkar:${kind.name}:$d", d.atTime(minutes / 60, minutes % 60), Channel.ADHKAR, context.getString(title),
                        context.getString(R.string.rem_adhkar_text), "namaa://adhkar/session/${kind.name}"))
                }
            }
        }
        db().adhkarDao().dailyGoalsWithReminder().forEach { g ->
            val minutes = g.reminderMinutes ?: return@forEach
            val text = db().adhkarDao().dhikr(g.dhikrId)?.let { com.sfary.namaa.data.repo.dhikrText(it.builtInKey, it.text) } ?: return@forEach
            range.dates().forEach { d ->
                if (repo.goalDone(g, d) < g.target) {
                    add(PlannedReminder("dhikrgoal:${g.id}:$d", d.atTime(minutes / 60, minutes % 60), Channel.ADHKAR,
                        context.getString(R.string.rem_dhikr_goal_title), text, "namaa://adhkar/counter"))
                }
            }
        }
    }

    /** Renewals of active subscriptions (N days before, or on the day) and the end of free trials (the day before). */
    private suspend fun planSubscriptions(range: DateRange, at: LocalTime, f: com.sfary.namaa.core.Formatters, add: (PlannedReminder) -> Unit) {
        db().subscriptionDao().active().forEach { sub ->
            val days = sub.remindDaysBefore.toLong()
            com.sfary.namaa.domain.subscriptions.SubscriptionMath.renewalsBetween(sub.anchorDate, sub.cycle, sub.nextRenewal, range.start.plusDays(days), range.end.plusDays(days))
                .forEach { due ->
                    add(PlannedReminder("sub:${sub.id}:$due", due.minusDays(days).atTime(at), Channel.FINANCE, sub.name,
                        context.getString(R.string.rem_subscription_text, f.money(sub.amountMinor, sub.currency), f.date(due)), "namaa://subscription/${sub.id}"))
                }
            sub.trialEndsOn?.let { end ->
                add(PlannedReminder("trial:${sub.id}:$end", end.minusDays(1).atTime(at), Channel.FINANCE, sub.name,
                    context.getString(R.string.rem_trial_text, f.date(end)), "namaa://subscription/${sub.id}"))
            }
        }
    }

    /** Each pending dose of an active medicine, and one low-stock alert a day while the stock is low. */
    private suspend fun planMedications(now: LocalDateTime, end: LocalDateTime, at: LocalTime, add: (PlannedReminder) -> Unit) {
        val repo = com.sfary.namaa.data.repo.MedicationRepository(db, com.sfary.namaa.core.TimeProvider())
        val handled = repo.handledDoses(now.toLocalDate().atStartOfDay(), end.plusDays(1))
        repo.active().forEach { m ->
            val schedule = runCatching { m.schedule() }.getOrNull() ?: return@forEach
            val text = listOf(m.dose, m.forWhom.takeIf { it.isNotBlank() }?.let { context.getString(R.string.med_for, it) }).filterNotNull().filter { it.isNotBlank() }
                .joinToString(" · ").ifBlank { context.getString(R.string.rem_medication_text) }
            schedule.doses(now.toLocalDate(), end.toLocalDate()).filter { (m.id to it) !in handled }.forEach { dose ->
                add(PlannedReminder("med:${m.id}:$dose", dose, Channel.MEDICATIONS, m.name, text, "namaa://medications", doneMedicationId = m.id))
            }
            if (m.stock()?.low == true) {
                DateRange(now.toLocalDate(), end.toLocalDate()).dates().forEach { d ->
                    add(PlannedReminder("medstock:${m.id}:$d", d.atTime(at), Channel.MEDICATIONS, context.getString(R.string.rem_stock_title, m.name),
                        context.getString(R.string.rem_stock_text), "namaa://medications"))
                }
            }
        }
    }

    /** Birthdays and occasions: N days before and on the day, at the default reminder time. */
    private suspend fun planFamily(today: LocalDate, at: LocalTime, add: (PlannedReminder) -> Unit) {
        com.sfary.namaa.data.repo.FamilyRepository.upcoming(db().familyDao().members(), db().familyDao().occasions(), today, HORIZON_DAYS + 61).forEach { o ->
            val title = when (o.kind) {
                com.sfary.namaa.data.repo.UpcomingKind.BIRTHDAY -> context.getString(R.string.fam_birthday_of, o.title)
                else -> o.title
            }
            val link = if (o.kind == com.sfary.namaa.data.repo.UpcomingKind.BIRTHDAY) "namaa://family/member/${o.sourceId}" else "namaa://family/occasion/${o.sourceId}"
            listOf(o.remindDaysBefore.toLong(), 0L).distinct().forEach { before ->
                val text = if (before == 0L) context.getString(R.string.rem_occasion_today) else context.getString(R.string.rem_occasion_soon, before.toInt())
                add(PlannedReminder("fam:${o.kind.name}:${o.sourceId}:${o.next}:$before", o.next.minusDays(before).atTime(at), Channel.FAMILY, title, text, link))
            }
        }
    }

    /** Chores with a reminder time: on each due date in the horizon, naming whose turn it is. */
    private suspend fun planChores(range: DateRange, add: (PlannedReminder) -> Unit) {
        val members = db().familyDao().members().associateBy { it.id }
        db().householdDao().activeChores().forEach { c ->
            val minutes = c.remindMinutes ?: return@forEach
            val people = com.sfary.namaa.domain.home.Chores.idsFromText(c.assignees).mapNotNull(members::get)
            var due = c.nextDue
            var turn = c.rotationIndex
            var n = 0
            while (!due.isAfter(range.end) && n < 60) {
                if (!due.isBefore(range.start)) {
                    val who = com.sfary.namaa.domain.home.Chores.assignee(people, turn)?.name
                    val text = who?.let { context.getString(R.string.rem_chore_turn, it) } ?: context.getString(R.string.rem_chore_text)
                    add(PlannedReminder("chore:${c.id}:$due", due.atTime(minutes / 60, minutes % 60), Channel.HOME, c.title, text, "namaa://household"))
                }
                due = com.sfary.namaa.domain.home.Chores.nextDue(c.anchorDate, c.freq, c.interval, due, due)
                turn = com.sfary.namaa.domain.home.Chores.nextInRotation(turn, people.size) ?: 0
                n++
            }
        }
    }

    companion object {
        const val HORIZON_DAYS = 14L
        /** Android limits pending alarms per app; stay far below the limit. */
        const val MAX_ALARMS = 150
    }
}
