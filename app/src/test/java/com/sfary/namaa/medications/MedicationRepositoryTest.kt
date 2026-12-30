package com.sfary.namaa.medications

import android.app.NotificationManager
import android.content.Intent
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sfary.namaa.data.db.entity.DoseStatus
import com.sfary.namaa.data.db.entity.MedicationEntity
import com.sfary.namaa.data.repo.ValidationException
import com.sfary.namaa.data.repo.stock
import com.sfary.namaa.data.settings.AppSettings
import com.sfary.namaa.reminders.Channel
import com.sfary.namaa.reminders.PlannedReminder
import com.sfary.namaa.reminders.ReminderPlanner
import com.sfary.namaa.reminders.ReminderReceiver
import com.sfary.namaa.testing.TestNamaaApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = TestNamaaApp::class, qualifiers = "en")
class MedicationRepositoryTest {
    private val app = ApplicationProvider.getApplicationContext<TestNamaaApp>()
    private val c = app.testContainer
    private val repo = c.medicationRepository
    private val today get() = c.time.today()

    private fun med(name: String = "Vitamin D", times: String = "480,1200", stock: Int? = null, perDose: Int = 1, low: Int = 5) =
        MedicationEntity(name = name, dose = "1 tablet", unitsPerDose = perDose, timesOfDay = times, startDate = today, stockUnits = stock, unitLabel = "tablets", lowStockDays = low, createdAt = 0, updatedAt = 0)

    @Test fun validation() = runBlocking {
        try { repo.save(med(name = " ")); fail() } catch (_: ValidationException) {}
        try { repo.save(med(times = "")); fail() } catch (_: ValidationException) {}
        try { repo.save(med(perDose = 0)); fail() } catch (_: ValidationException) {}
        try { repo.save(med().copy(endDate = today.minusDays(1))); fail() } catch (_: ValidationException) {}
        val id = repo.save(med(times = "1200, 480, 480"))
        assertEquals("480,1200", repo.get(id)!!.timesOfDay)
    }

    @Test fun todaysDosesTakenSkippedAndUndoneAdjustTheStock() = runBlocking {
        val id = repo.save(med(stock = 20, perDose = 2))
        var day = repo.observeDay().first()
        assertEquals(listOf(today.atTime(8, 0), today.atTime(20, 0)), day.map { it.at })
        assertTrue(day.all { it.status == null })

        repo.markTaken(id, today.atTime(8, 0))
        repo.markTaken(id, today.atTime(8, 0)) // a second tap changes nothing
        assertEquals(18, repo.get(id)!!.stockUnits)
        repo.markSkipped(id, today.atTime(20, 0))
        day = repo.observeDay().first()
        assertEquals(listOf(DoseStatus.TAKEN, DoseStatus.SKIPPED), day.map { it.status })
        assertEquals(18, repo.get(id)!!.stockUnits)

        repo.markSkipped(id, today.atTime(8, 0)) // taken → skipped gives the units back
        assertEquals(20, repo.get(id)!!.stockUnits)
        repo.markTaken(id, today.atTime(8, 0))
        repo.undo(id, today.atTime(8, 0))
        assertEquals(20, repo.get(id)!!.stockUnits)
        assertNull(repo.observeDay().first().first { it.at.hour == 8 }.status)
    }

    @Test fun stockNeverGoesNegativeAndLowStockIsDetected() = runBlocking {
        val id = repo.save(med(stock = 1, perDose = 2, low = 0))
        assertTrue("less than one dose left", repo.get(id)!!.stock()!!.low)
        repo.markTaken(id, today.atTime(8, 0))
        assertEquals(0, repo.get(id)!!.stockUnits)
        repo.refill(id, 30)
        val s = repo.get(id)!!.stock()!!
        assertEquals(30, s.units)
        assertEquals(7, s.daysLeft) // 2 doses a day × 2 units = 4 a day → 7.5 days
        assertFalse(s.low)
        try { repo.refill(id, 0); fail() } catch (_: ValidationException) {}
        val other = repo.save(med(name = "Iron", stock = 6)) // 2 a day → 3 days < 5
        assertEquals(listOf(other), repo.observeLowStock().first().map { it.id })
    }

    @Test fun remindersForPendingDosesAndLowStock() = runBlocking {
        val now = today.atTime(0, 1)
        val id = repo.save(med(stock = 4))
        repo.save(med(name = "Stopped").copy(isActive = false))
        repo.markTaken(id, today.atTime(8, 0))
        val plan = ReminderPlanner(app) { c.database }.plan(now, AppSettings(defaultReminderMinutes = 9 * 60)).associateBy { it.key }
        assertFalse("already taken", "med:$id:${today.atTime(8, 0)}" in plan)
        val evening = plan.getValue("med:$id:${today.atTime(20, 0)}")
        assertEquals(today.atTime(20, 0), evening.at)
        assertEquals(id, evening.doneMedicationId)
        assertEquals(Channel.MEDICATIONS, evening.channel)
        assertTrue("tomorrow morning", "med:$id:${today.plusDays(1).atTime(8, 0)}" in plan)
        assertTrue("stock of 3 tablets is low", "medstock:$id:$today" in plan)
        assertFalse(plan.values.any { it.title == "Stopped" })
        val silent = ReminderPlanner(app) { c.database }.plan(now, AppSettings(notifyMedications = false))
        assertFalse(silent.any { it.key.startsWith("med") })
    }

    @Test fun takenButtonOnTheNotificationMarksTheDose() = runBlocking {
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val id = repo.save(med(stock = 10))
        val at = today.atTime(20, 0)
        val r = PlannedReminder("med:$id:$at", at, Channel.MEDICATIONS, "Vitamin D", "1 tablet", "namaa://medications", doneMedicationId = id)
        app.sendBroadcast(Intent(app, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_FIRE).putExtras(ReminderReceiver.extras(r)))
        shadowOf(Looper.getMainLooper()).idle()
        val n = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.single()
        assertEquals(2, n.actions.size) // Taken + Snooze
        n.actions[0].actionIntent.send()
        shadowOf(Looper.getMainLooper()).idle()
        val deadline = System.currentTimeMillis() + 10_000
        while (repo.get(id)!!.stockUnits != 9 && System.currentTimeMillis() < deadline) { Thread.sleep(50); shadowOf(Looper.getMainLooper()).idle() }
        assertEquals(9, repo.get(id)!!.stockUnits)
        assertEquals(DoseStatus.TAKEN, repo.observeDay().first().first { it.at == at }.status)
    }
}
