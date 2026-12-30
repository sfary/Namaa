package com.sfary.namaa.reminders

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Intent
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sfary.namaa.data.db.entity.AccountEntity
import com.sfary.namaa.data.db.entity.AccountType
import com.sfary.namaa.data.db.entity.DebtDirection
import com.sfary.namaa.data.db.entity.DebtEntity
import com.sfary.namaa.data.db.entity.EventEntity
import com.sfary.namaa.data.db.entity.Frequency
import com.sfary.namaa.data.db.entity.HabitEntity
import com.sfary.namaa.data.db.entity.HabitFrequency
import com.sfary.namaa.data.db.entity.ReminderEntity
import com.sfary.namaa.data.db.entity.RepeatFreq
import com.sfary.namaa.data.db.entity.ScheduledTransactionEntity
import com.sfary.namaa.data.db.entity.TaskEntity
import com.sfary.namaa.data.db.entity.TxType
import com.sfary.namaa.data.settings.AppSettings
import com.sfary.namaa.domain.time.DateRange
import com.sfary.namaa.testing.TestNamaaApp
import com.sfary.namaa.data.repo.AgendaType
import com.sfary.namaa.ui.navigation.Routes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** AT-012 / AT-013 logic on the JVM: planning, scheduling, time zones and notification actions. */
@RunWith(AndroidJUnit4::class)
@Config(application = TestNamaaApp::class, qualifiers = "en")
class RemindersTest {
    private val app = ApplicationProvider.getApplicationContext<TestNamaaApp>()
    private val c = app.testContainer
    private val now = LocalDateTime.of(2026, 12, 18, 8, 0) // Friday
    private val planner = ReminderPlanner(app) { c.database }
    private fun d(day: Int, month: Int = 12) = LocalDate.of(2026, month, day)
    private fun at(day: Int, h: Int, m: Int = 0, month: Int = 12) = LocalDateTime.of(2026, month, day, h, m)
    private val alarmShadow get() = shadowOf(app.getSystemService(AlarmManager::class.java))

    private fun seed() = runBlocking {
        val p = c.planningRepository; val cal = c.calendarRepository; val fin = c.financeRepository
        p.saveTask(TaskEntity(title = "Call bank", dueDate = d(18), reminderAt = at(18, 10, 30), createdAt = 0, updatedAt = 0))
        p.saveTask(TaskEntity(title = "Done task", dueDate = d(18), reminderAt = at(18, 11), isDone = true, createdAt = 0, updatedAt = 0))
        cal.saveEvent(EventEntity(title = "Standup", startAt = at(21, 9), endAt = at(21, 9, 15), repeatFreq = RepeatFreq.WEEKLY, reminderMinutesBefore = 10, createdAt = 0, updatedAt = 0))
        cal.saveEvent(EventEntity(title = "Holiday", startAt = at(25, 0), endAt = at(25, 23, 59), allDay = true, reminderMinutesBefore = 0, createdAt = 0, updatedAt = 0))
        cal.saveReminder(ReminderEntity(title = "Vitamins", triggerAt = at(18, 20), repeatFreq = RepeatFreq.DAILY, createdAt = 0, updatedAt = 0))
        val acc = fin.saveAccount(AccountEntity(name = "Bank", type = AccountType.BANK, currency = "USD", createdAt = 0, updatedAt = 0))
        fin.saveScheduled(ScheduledTransactionEntity(title = "Rent", type = TxType.EXPENSE, amountMinor = 100, currency = "USD", accountId = acc, frequency = Frequency.MONTHLY,
            nextDueDate = d(31), remindDaysBefore = 2, createdAt = 0, updatedAt = 0))
        fin.saveDebt(DebtEntity(direction = DebtDirection.I_OWE, counterparty = "Ali", title = "", principalMinor = 100, currency = "USD", startDate = d(1), dueDate = d(24), remindDaysBefore = 1, createdAt = 0, updatedAt = 0))
        val h = p.saveHabit(HabitEntity(title = "Read", frequency = HabitFrequency.DAILY, reminderTime = 21 * 60, startDate = d(1), createdAt = 0, updatedAt = 0))
        p.checkIn(h, d(19)) // already done on the 19th → no reminder that day
        c.database.openHelper.writableDatabase.execSQL(
            "INSERT INTO documents (title, category, expiryDate, description, remindDaysBefore, isSensitive, createdAt, updatedAt) VALUES ('Passport', 'PERSONAL_ID', ${d(28, 12).toEpochDay()}, '', 10, 1, 0, 0)",
        )
    }

    @Test fun plannerCollectsEverySource() = runBlocking {
        seed()
        val plan = planner.plan(now, AppSettings(defaultReminderMinutes = 9 * 60))
        val byKey = plan.associateBy { it.key }
        assertEquals(at(18, 10, 30), byKey.getValue("task:1").at)
        assertTrue(byKey.getValue("task:1").doneTaskId == 1L)
        assertFalse(plan.any { it.title == "Done task" })
        assertEquals(at(21, 8, 50), byKey.getValue("event:1:2026-12-21").at)              // 10 min before
        assertEquals(at(28, 8, 50), byKey.getValue("event:1:2026-12-28").at)              // next weekly occurrence
        assertEquals(at(25, 9), byKey.getValue("event:2:2026-12-25").at)                 // all-day → default time
        assertEquals(at(18, 20), byKey.getValue("reminder:1:2026-12-18").at)
        assertEquals(at(29, 9), byKey.getValue("bill:1:2026-12-31").at)                  // 2 days before at 09:00
        assertEquals(at(23, 9), byKey.getValue("debt:1:2026-12-24").at)
        assertEquals(at(18, 9), byKey.getValue("doc:1:2026-12-28:10").at)                // 10 days before
        assertEquals(at(28, 9), byKey.getValue("doc:1:2026-12-28:0").at)                 // and on the day
        assertTrue("habit:1:2026-12-18" in byKey)
        assertFalse("habit done on the 19th", "habit:1:2026-12-19" in byKey)
        assertTrue(plan.all { it.at.isAfter(now) && !it.at.isAfter(now.plusDays(14)) })
        assertEquals(plan.sortedBy { it.at }, plan)
    }

    @Test fun settingsTogglesSilenceCategories() = runBlocking {
        seed()
        val plan = planner.plan(now, AppSettings(notifyTasks = false, notifyCalendar = false, notifyFinance = false, notifyDocuments = false, notifyHabits = false, notifyAdhkar = false))
        assertTrue(plan.isEmpty())
    }

    @Test fun schedulerUsesExactAlarmsWhenAllowedAndCancelsStaleOnes() = runBlocking {
        val scheduler = AlarmScheduler(app) { c.database }
        val zone = ZoneId.of("Asia/Riyadh")
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val a = PlannedReminder("k1", at(20, 9), Channel.GENERAL, "A", "", "namaa://home")
        val b = PlannedReminder("k2", at(21, 9), Channel.GENERAL, "B", "", "namaa://home")
        assertEquals(2, scheduler.apply(listOf(a, b), zone))
        val alarms = alarmShadow.scheduledAlarms
        assertEquals(2, alarms.size)
        assertEquals(at(20, 9).atZone(zone).toInstant().toEpochMilli(), alarms.minOf { it.triggerAtMs })
        assertTrue(scheduler.isScheduled("k1"))
        scheduler.apply(listOf(b), zone)
        assertFalse(scheduler.isScheduled("k1"))
        assertEquals(listOf("k2"), c.database.calendarDao().scheduledAlarms().map { it.reminderKey })

        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        assertFalse(scheduler.canScheduleExact())
        scheduler.apply(listOf(a), zone) // falls back to inexact alarms instead of failing
        assertTrue(scheduler.isScheduled("k1"))
    }

    @Test fun localClockTimeIsKeptAcrossTimeZonesAndDst() = runBlocking {
        val scheduler = AlarmScheduler(app) { c.database }
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val r = PlannedReminder("tz", LocalDateTime.of(2027, 3, 29, 9, 0), Channel.GENERAL, "Meeting", "", "namaa://home")
        scheduler.apply(listOf(r), ZoneId.of("Europe/Berlin"))
        val berlin = c.database.calendarDao().scheduledAlarms().single().triggerEpochMs
        // 29 Mar 2027 is after the DST switch (UTC+2): 09:00 local = 07:00 UTC
        assertEquals(LocalDateTime.of(2027, 3, 29, 7, 0).atZone(ZoneId.of("UTC")).toInstant().toEpochMilli(), berlin)
        // After travelling to Riyadh (UTC+3), the same reminder fires at 09:00 Riyadh time.
        scheduler.apply(listOf(r), ZoneId.of("Asia/Riyadh"))
        val riyadh = c.database.calendarDao().scheduledAlarms().single().triggerEpochMs
        assertEquals(LocalDateTime.of(2027, 3, 29, 6, 0).atZone(ZoneId.of("UTC")).toInstant().toEpochMilli(), riyadh)
    }

    @Test fun firedReminderPostsNotificationAndActionsWork() = runBlocking {
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val taskId = c.planningRepository.saveTask(TaskEntity(title = "Pay bill", dueDate = LocalDate.now(), createdAt = 0, updatedAt = 0))
        val r = PlannedReminder("task:$taskId", LocalDateTime.now().plusMinutes(1), Channel.TASKS, "Pay bill", "Task reminder", "namaa://task/$taskId", doneTaskId = taskId)
        app.sendBroadcast(Intent(app, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_FIRE).putExtras(ReminderReceiver.extras(r)))
        shadowOf(Looper.getMainLooper()).idle()
        val nm = shadowOf(app.getSystemService(NotificationManager::class.java))
        val n = nm.allNotifications.single()
        assertEquals("Pay bill", n.extras.getString(android.app.Notification.EXTRA_TITLE))
        assertEquals(2, n.actions.size) // Done + Snooze
        // Tap "Done": the task is completed.
        n.actions[0].actionIntent.send()
        shadowOf(Looper.getMainLooper()).idle()
        waitFor { runBlocking { c.planningRepository.task(taskId)!!.isDone } }
        // Tap "Snooze": a snooze is stored and becomes a planned reminder (survives restarts).
        n.actions[1].actionIntent.send()
        shadowOf(Looper.getMainLooper()).idle()
        waitFor { runBlocking { c.database.calendarDao().activeSnoozes(System.currentTimeMillis()).isNotEmpty() } }
        val plan = planner.plan(LocalDateTime.now(), AppSettings())
        assertNotNull(plan.firstOrNull { it.key == "snooze:task:$taskId" })
    }

    @Test fun agendaMergesModules() = runBlocking {
        seed()
        val agenda = c.calendarRepository.observeAgenda(DateRange(d(18), d(31))).first()
        val types = agenda.groupBy { it.type }
        assertEquals(listOf(d(21), d(28)), types.getValue(AgendaType.EVENT).filter { it.title == "Standup" }.map { it.date })
        assertTrue(types.getValue(AgendaType.EVENT).any { it.title == "Holiday" && it.time == null })
        assertEquals(listOf(d(18)), types.getValue(AgendaType.TASK).map { it.date })
        assertEquals(listOf(d(31)), types.getValue(AgendaType.BILL).map { it.date })
        assertEquals(listOf(d(24)), types.getValue(AgendaType.DEBT).map { it.date })
        assertEquals(listOf(d(28)), types.getValue(AgendaType.DOCUMENT).map { it.date })
        assertEquals(14, types.getValue(AgendaType.REMINDER).size) // daily Vitamins 18..31
        assertEquals(agenda.sortedBy { it.sortKey }, agenda)
    }

    @Test fun multiDayEventAppearsOnEachDay() = runBlocking {
        c.calendarRepository.saveEvent(EventEntity(title = "Conference", startAt = at(20, 9), endAt = at(22, 17), createdAt = 0, updatedAt = 0))
        val agenda = c.calendarRepository.observeAgenda(DateRange(d(19), d(23))).first()
        assertEquals(listOf(d(20), d(21), d(22)), agenda.map { it.date })
        assertNull(agenda[1].time) // middle day shown as all-day
    }

    @Test fun deepLinksMapToRoutes() {
        assertEquals("task/5?goal=0&project=0&due=", Routes.fromDeepLink("namaa://task/5"))
        assertEquals("finance/debt/3", Routes.fromDeepLink("namaa://finance/debt/3"))
        assertEquals("habit/2", Routes.fromDeepLink("namaa://habit/2"))
        assertEquals(Routes.HOME, Routes.fromDeepLink("namaa://unknown/../../x"))
        assertNull(Routes.fromDeepLink(null))
    }

    private fun waitFor(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 5000
        while (!condition()) {
            check(System.currentTimeMillis() < end) { "condition not met" }
            shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(50)
        }
    }

}
