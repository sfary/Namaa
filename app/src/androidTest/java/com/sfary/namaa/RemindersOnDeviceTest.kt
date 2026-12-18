package com.sfary.namaa

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.sfary.namaa.data.db.entity.ReminderEntity
import com.sfary.namaa.reminders.SystemEventsReceiver
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

/**
 * AT-012: a scheduled reminder is delivered as a real notification on the emulator.
 * AT-013: after alarms are lost (as on reboot), the boot receiver schedules them again.
 */
@RunWith(AndroidJUnit4::class)
class RemindersOnDeviceTest {
    @get:Rule val notifications: GrantPermissionRule =
        if (Build.VERSION.SDK_INT >= 33) GrantPermissionRule.grant(Manifest.permission.POST_NOTIFICATIONS) else GrantPermissionRule.grant()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext
    private val container get() = (context.applicationContext as NamaaApp).container

    @Before fun allowExactAlarms() {
        // Exact alarms are a user-granted special access on Android 12+; grant it for the test package.
        instrumentation.uiAutomation.executeShellCommand("appops set ${context.packageName} SCHEDULE_EXACT_ALARM allow").close()
        Thread.sleep(500)
    }

    @Test fun scheduledReminderIsDelivered() = runBlocking {
        val title = "Namaa test reminder ${System.nanoTime()}"
        val at = LocalDateTime.now().plusSeconds(8).withNano(0)
        container.calendarRepository.saveReminder(ReminderEntity(title = title, triggerAt = at, createdAt = 0, updatedAt = 0))
        container.reminderSync.syncNow()
        assertTrue("exact alarms should be allowed for this test", container.alarmScheduler.canScheduleExact())
        val nm = context.getSystemService(NotificationManager::class.java)
        val deadline = System.currentTimeMillis() + 60_000
        var delivered = false
        while (System.currentTimeMillis() < deadline && !delivered) {
            delivered = nm.activeNotifications.any { it.notification.extras.getString(android.app.Notification.EXTRA_TITLE) == title }
            if (!delivered) Thread.sleep(500)
        }
        assertTrue("reminder notification was not posted within 60 s", delivered)
    }

    @Test fun remindersAreRescheduledAfterBoot() = runBlocking {
        val at = LocalDateTime.now().plusHours(2).withNano(0)
        val id = container.calendarRepository.saveReminder(ReminderEntity(title = "Boot test", triggerAt = at, createdAt = 0, updatedAt = 0))
        container.reminderSync.syncNow()
        val key = "reminder:$id:${at.toLocalDate()}"
        assertTrue(container.alarmScheduler.isScheduled(key))

        container.alarmScheduler.cancelAll() // what a reboot does to alarms
        assertFalse(container.alarmScheduler.isScheduled(key))

        SystemEventsReceiver().onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        val deadline = System.currentTimeMillis() + 30_000
        while (System.currentTimeMillis() < deadline && !container.alarmScheduler.isScheduled(key)) Thread.sleep(250)
        assertTrue("reminder was not rescheduled after boot", container.alarmScheduler.isScheduled(key))
        container.calendarRepository.deleteReminder(id)
    }
}
