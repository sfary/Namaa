package com.sfary.namaa.adhkar

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sfary.namaa.data.db.entity.DhikrCountEntity
import com.sfary.namaa.data.db.entity.DhikrGoalEntity
import com.sfary.namaa.data.db.entity.DhikrPeriod
import com.sfary.namaa.data.repo.ValidationException
import com.sfary.namaa.data.repo.text
import com.sfary.namaa.data.settings.AppSettings
import com.sfary.namaa.reminders.ReminderPlanner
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
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@Config(application = TestNamaaApp::class, qualifiers = "ar")
class AdhkarRepositoryTest {
    private val app = ApplicationProvider.getApplicationContext<TestNamaaApp>()
    private val c = app.testContainer
    private val repo = c.adhkarRepository
    private val dao get() = c.database.adhkarDao()

    private suspend fun idOf(text: String) = repo.observeDhikrs().first().first { it.text() == text }.dhikr.id

    @Test fun builtInDhikrsAreSeededInOrder() = runBlocking {
        val list = repo.observeDhikrs().first()
        assertEquals(AdhkarContent.counter.size, list.size)
        assertEquals("أستغفر الله", list.first().text())
        assertTrue(list.all { it.dhikr.builtInKey != null && it.dhikr.text == null })
    }

    @Test fun counterCountsCompletesOnceAndKeepsStatistics() = runBlocking {
        repo.setTarget(10)
        repeat(9) { assertFalse(repo.tap()) }
        assertTrue("the 10th tap completes the wird", repo.tap())
        var v = repo.observeCounter().first()
        assertEquals(10, v.state.count)
        assertEquals(10, v.todayCount)

        repo.continuePastTarget()
        repeat(2) { assertFalse(repo.tap()) }
        assertEquals(12, repo.observeCounter().first().state.count)

        repo.restart()
        v = repo.observeCounter().first()
        assertEquals(0, v.state.count)
        assertEquals("restarting keeps what was said", 12, v.todayCount)

        repo.undo() // nothing to undo in a new round
        assertEquals(12, repo.observeCounter().first().todayCount)
        repo.tap(); repo.undo()
        v = repo.observeCounter().first()
        assertEquals(0, v.state.count)
        assertEquals(12, v.todayCount)
        assertEquals(12L, repo.observeTotals().first().today)
    }

    @Test fun switchingDhikrStartsANewRoundWithTheSameTarget() = runBlocking {
        repo.setTarget(33)
        repeat(5) { repo.tap() }
        val other = idOf("سبحان الله")
        repo.selectDhikr(other)
        val v = repo.observeCounter().first()
        assertEquals(other, v.dhikrId)
        assertEquals(0, v.state.count)
        assertEquals(33, v.state.target)
        try { repo.setTarget(0); fail() } catch (_: ValidationException) {}
    }

    @Test fun customDhikrsCanBeAddedAndDeletedButBuiltInsCannot() = runBlocking {
        try { repo.addCustomDhikr("   "); fail() } catch (_: ValidationException) {}
        val id = repo.addCustomDhikr("  يا رب  ")
        assertEquals("يا رب", repo.observeDhikrs().first().last().text())
        repo.selectDhikr(id); repo.tap()
        assertTrue(repo.deleteCustomDhikr(id))
        assertNull(dao.dhikr(id))
        assertFalse(repo.deleteCustomDhikr(idOf("الحمد لله")))
        // The counter falls back to the first dhikr when its dhikr was deleted.
        assertEquals("أستغفر الله", repo.observeCounter().first().text)
    }

    @Test fun goalsMeasureTheirOwnPeriodAndStreak() = runBlocking {
        val today = c.time.today()
        val id = idOf("أستغفر الله العظيم وأتوب إليه")
        val counts = mapOf(today to 30, today.minusDays(1) to 100, today.minusDays(2) to 100, today.minusDays(40) to 7, today.minusDays(400) to 9)
        counts.forEach { (d, n) -> dao.upsertCount(DhikrCountEntity(id, d, n)) }
        fun sum(from: LocalDate) = counts.filterKeys { !it.isBefore(from) && !it.isAfter(today) }.values.sum().toLong()

        repo.saveGoal(DhikrGoalEntity(dhikrId = id, period = DhikrPeriod.DAILY, target = 100, reminderMinutes = 20 * 60, createdAt = 0))
        repo.saveGoal(DhikrGoalEntity(dhikrId = id, period = DhikrPeriod.MONTHLY, target = 1000, reminderMinutes = 8 * 60, createdAt = 0))
        repo.saveGoal(DhikrGoalEntity(dhikrId = id, period = DhikrPeriod.YEARLY, target = 100_000, createdAt = 0))
        val goals = repo.observeGoals().first().associateBy { it.row.goal.period }

        assertEquals(30L, goals.getValue(DhikrPeriod.DAILY).row.done)
        assertEquals(30, goals.getValue(DhikrPeriod.DAILY).percent)
        assertEquals("yesterday and the day before met the target", 2, goals.getValue(DhikrPeriod.DAILY).streak)
        assertEquals(sum(today.withDayOfMonth(1)), goals.getValue(DhikrPeriod.MONTHLY).row.done)
        assertEquals(sum(today.withDayOfYear(1)), goals.getValue(DhikrPeriod.YEARLY).row.done)
        assertNull("only daily goals have reminders", goals.getValue(DhikrPeriod.MONTHLY).row.goal.reminderMinutes)
        assertNull(goals.getValue(DhikrPeriod.YEARLY).streak)

        repo.saveGoal(goals.getValue(DhikrPeriod.DAILY).row.goal.copy(target = 30))
        assertTrue(repo.observeGoals().first().first { it.row.goal.period == DhikrPeriod.DAILY }.reached)
        try { repo.saveGoal(DhikrGoalEntity(dhikrId = id, period = DhikrPeriod.DAILY, target = 0, createdAt = 0)); fail() } catch (_: ValidationException) {}
    }

    @Test fun morningListCountsEachItemUpToItsRepetitionsAndCompletes() = runBlocking {
        val kind = AdhkarSessionKind.MORNING
        assertFalse(repo.tapItem(kind, "kursi"))
        assertFalse(repo.tapItem(kind, "kursi")) // already done: stays at 1
        assertEquals(1, repo.session(kind).items.first { it.item.key == "kursi" }.count)
        var completed = false
        AdhkarContent.morning.forEach { item -> repeat(item.repeat) { if (repo.tapItem(kind, item.key)) completed = true } }
        assertTrue("the last repetition completes the list", completed)
        val s = repo.session(kind)
        assertTrue(s.complete)
        assertEquals(100, s.percent)
        assertFalse("evening is separate", repo.session(AdhkarSessionKind.EVENING).complete)
        repo.resetSession(kind)
        assertEquals(0, repo.session(kind).percent)
    }

    @Test fun remindersSkipCompletedListsAndMetGoals() = runBlocking {
        val today = c.time.today()
        val now = today.atTime(5, 0)
        val planner = ReminderPlanner(app) { c.database }
        val s = AppSettings(adhkarMorningMinutes = 6 * 60, adhkarEveningMinutes = 17 * 60 + 30)
        val id = idOf("أستغفر الله")
        repo.saveGoal(DhikrGoalEntity(dhikrId = id, period = DhikrPeriod.DAILY, target = 3, reminderMinutes = 21 * 60, createdAt = 0))

        var keys = planner.plan(now, s).associateBy { it.key }
        assertEquals(today.atTime(6, 0), keys.getValue("adhkar:MORNING:$today").at)
        assertEquals(today.atTime(17, 30), keys.getValue("adhkar:EVENING:$today").at)
        assertTrue(keys.keys.any { it.startsWith("dhikrgoal:") && it.endsWith(":$today") })

        AdhkarContent.morning.forEach { item -> repeat(item.repeat) { repo.tapItem(AdhkarSessionKind.MORNING, item.key) } }
        repo.selectDhikr(id); repeat(3) { repo.tap() }
        keys = planner.plan(now, s).associateBy { it.key }
        assertFalse("morning already completed today", "adhkar:MORNING:$today" in keys)
        assertTrue("adhkar:MORNING:${today.plusDays(1)}" in keys)
        assertFalse("goal met today", keys.keys.any { it.startsWith("dhikrgoal:") && it.endsWith(":$today") })
        assertTrue(keys.keys.any { it.startsWith("dhikrgoal:") && it.endsWith(":${today.plusDays(1)}") })
        assertTrue(planner.plan(now, s.copy(notifyAdhkar = false)).none { it.key.startsWith("adhkar:") || it.key.startsWith("dhikrgoal:") })
    }
}

/** The fixed texts: completeness and the dhikrs the owner asked for. */
class AdhkarContentTest {
    @Test fun morningAndEveningListsAreCompleteAndConsistent() {
        assertEquals(24, AdhkarContent.morning.size)
        assertEquals(22, AdhkarContent.evening.size)
        listOf(AdhkarContent.morning, AdhkarContent.evening).forEach { list ->
            assertEquals("keys are unique", list.size, list.map { it.key }.toSet().size)
            assertTrue(list.all { it.repeat > 0 && it.text.isNotBlank() })
        }
        assertEquals(7, AdhkarContent.morning.first { it.key == "hasbiya" }.repeat)
        assertEquals(4, AdhkarContent.evening.first { it.key == "e_ushhiduk" }.repeat)
        assertTrue(AdhkarContent.evening.first { it.key == "e_bika" }.text.endsWith("وإليك المصير"))
        assertTrue(AdhkarContent.morning.first { it.key == "m_bika" }.text.endsWith("وإليك النشور"))
    }

    @Test fun counterOffersTheRequestedDhikrs() {
        val texts = AdhkarContent.counter.map { it.text }
        listOf(
            "أستغفر الله", "أستغفر الله العظيم وأتوب إليه", "سبحان الله", "الحمد لله", "لا إله إلا الله", "الله أكبر",
            "سبحان الله وبحمده، سبحان الله العظيم",
        ).forEach { assertTrue("missing: $it", it in texts) }
        val ibrahimiya = AdhkarContent.counterText("salat_ibrahimiya")!!
        assertTrue(ibrahimiya.startsWith("اللهم صل على محمد وعلى آل محمد"))
        assertTrue(ibrahimiya.contains("اللهم بارك على محمد"))
        assertEquals(AdhkarContent.counter.size, AdhkarContent.counter.map { it.key }.toSet().size)
    }
}
