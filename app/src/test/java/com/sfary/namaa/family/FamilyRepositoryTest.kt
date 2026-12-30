package com.sfary.namaa.family

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sfary.namaa.data.db.entity.DocumentCategory
import com.sfary.namaa.data.db.entity.DocumentEntity
import com.sfary.namaa.data.db.entity.FamilyMemberEntity
import com.sfary.namaa.data.db.entity.OccasionEntity
import com.sfary.namaa.data.db.entity.OccasionType
import com.sfary.namaa.data.db.entity.OwnerType
import com.sfary.namaa.data.db.entity.Relation
import com.sfary.namaa.data.repo.UpcomingKind
import com.sfary.namaa.data.repo.ValidationException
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

@RunWith(AndroidJUnit4::class)
@Config(application = TestNamaaApp::class, qualifiers = "en")
class FamilyRepositoryTest {
    private val app = ApplicationProvider.getApplicationContext<TestNamaaApp>()
    private val c = app.testContainer
    private val repo = c.familyRepository
    private val today get() = c.time.today()

    private fun member(name: String, birth: java.time.LocalDate? = null) = FamilyMemberEntity(name = name, relation = Relation.SON, birthDate = birth, createdAt = 0, updatedAt = 0)

    @Test fun upcomingMergesBirthdaysAndOccasionsSoonestFirst() = runBlocking {
        val sara = repo.saveMember(member("Sara", today.plusDays(10).minusYears(8)))
        repo.saveMember(member("Ali", today.plusDays(100).minusYears(30))) // outside 60 days
        repo.saveMember(member("No birthday"))
        repo.saveOccasion(OccasionEntity(title = "Wedding anniversary", type = OccasionType.ANNIVERSARY, date = today.plusDays(3).minusYears(12), createdAt = 0, updatedAt = 0))
        repo.saveOccasion(OccasionEntity(title = "Graduation", date = today.plusDays(20), yearly = false, memberId = sara, createdAt = 0, updatedAt = 0))
        repo.saveOccasion(OccasionEntity(title = "Past one-time", date = today.minusDays(1), yearly = false, createdAt = 0, updatedAt = 0))
        val up = repo.observeUpcoming(60).first()
        assertEquals(listOf("Wedding anniversary", "Sara", "Graduation"), up.map { it.title })
        assertEquals(UpcomingKind.ANNIVERSARY, up[0].kind)
        assertEquals(12, up[0].years)
        assertEquals(UpcomingKind.BIRTHDAY, up[1].kind)
        assertEquals(8, up[1].years)
        assertEquals(10L, up[1].daysUntil)
        assertEquals("Sara", up[2].memberName)
        assertNull("one-time occasions have no anniversary number", up[2].years)
    }

    @Test fun validation() = runBlocking {
        try { repo.saveMember(member(" ")); fail() } catch (_: ValidationException) {}
        try { repo.saveMember(member("Baby", today.plusDays(1))); fail() } catch (_: ValidationException) {}
        try { repo.saveOccasion(OccasionEntity(title = " ", date = today, createdAt = 0, updatedAt = 0)); fail() } catch (_: ValidationException) {}
        try { repo.saveOccasion(OccasionEntity(title = "Eid", date = today, budgetMinor = 100, currency = null, createdAt = 0, updatedAt = 0)); fail() } catch (_: ValidationException) {}
        try { repo.addGift("Book", null, null); fail() } catch (_: ValidationException) {}
    }

    @Test fun giftIdeasBelongToTheirMemberAndGoWithThem() = runBlocking {
        val id = repo.saveMember(member("Omar"))
        val g = repo.addGift("Bicycle", id, null, 45_000, "SAR")
        repo.addGift("Book", id, null)
        repo.setBought(g, true)
        val gifts = repo.observeGifts(memberId = id).first()
        assertEquals(listOf("Book", "Bicycle"), gifts.map { it.title }) // not bought first
        assertTrue(gifts.last().isBought)
        repo.deleteMember(id)
        assertTrue(repo.observeGifts(memberId = id).first().isEmpty())
    }

    @Test fun membersCanBeLinkedToTheirDocuments() = runBlocking {
        val id = repo.saveMember(member("Mona"))
        val doc = c.vaultRepository.saveDocument(DocumentEntity(title = "Passport", category = DocumentCategory.PERSONAL_ID, expiryDate = today.plusYears(2), createdAt = 0, updatedAt = 0))
        c.linkRepository.link(OwnerType.MEMBER, id, OwnerType.DOCUMENT, doc)
        assertEquals(listOf("Passport"), c.linkRepository.observeLinked(OwnerType.MEMBER, id).first().map { it.title })
        assertEquals(listOf("Mona"), c.linkRepository.observeLinked(OwnerType.DOCUMENT, doc).first().map { it.title })
        assertEquals(listOf("Mona"), c.linkRepository.search(OwnerType.MEMBER, "mo").map { it.title })
        repo.deleteMember(id)
        assertTrue(c.linkRepository.observeLinked(OwnerType.DOCUMENT, doc).first().isEmpty())
    }

    @Test fun remindersBeforeAndOnTheDay() = runBlocking {
        val now = today.atTime(0, 1)
        val m = repo.saveMember(member("Huda", today.plusDays(5).minusYears(40)))
        val o = repo.saveOccasion(OccasionEntity(title = "Anniversary", type = OccasionType.ANNIVERSARY, date = today.plusDays(2).minusYears(1), remindDaysBefore = 1, createdAt = 0, updatedAt = 0))
        val plan = ReminderPlanner(app) { c.database }.plan(now, AppSettings(defaultReminderMinutes = 9 * 60)).associateBy { it.key }
        val bDay = today.plusDays(5)
        assertEquals(bDay.minusDays(3).atTime(9, 0), plan.getValue("fam:BIRTHDAY:$m:$bDay:3").at)
        assertEquals(bDay.atTime(9, 0), plan.getValue("fam:BIRTHDAY:$m:$bDay:0").at)
        assertEquals("Huda's birthday", plan.getValue("fam:BIRTHDAY:$m:$bDay:0").title)
        val oDay = today.plusDays(2)
        assertEquals(oDay.minusDays(1).atTime(9, 0), plan.getValue("fam:ANNIVERSARY:$o:$oDay:1").at)
        assertTrue("fam:ANNIVERSARY:$o:$oDay:0" in plan)
        assertFalse(ReminderPlanner(app) { c.database }.plan(now, AppSettings(notifyFamily = false)).any { it.key.startsWith("fam:") })
    }
}
