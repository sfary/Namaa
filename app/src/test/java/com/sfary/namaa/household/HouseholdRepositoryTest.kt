package com.sfary.namaa.household

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sfary.namaa.data.db.entity.AccountEntity
import com.sfary.namaa.data.db.entity.AccountType
import com.sfary.namaa.data.db.entity.ChoreEntity
import com.sfary.namaa.data.db.entity.FamilyMemberEntity
import com.sfary.namaa.data.repo.ValidationException
import com.sfary.namaa.data.settings.AppSettings
import com.sfary.namaa.domain.home.ChoreFreq
import com.sfary.namaa.reminders.ReminderPlanner
import com.sfary.namaa.testing.TestNamaaApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = TestNamaaApp::class, qualifiers = "en")
class HouseholdRepositoryTest {
    private val app = ApplicationProvider.getApplicationContext<TestNamaaApp>()
    private val c = app.testContainer
    private val repo = c.householdRepository
    private val today get() = c.time.today()

    @Test fun shoppingListItemsFavoritesAndClearing() = runBlocking {
        try { repo.createList(" "); fail() } catch (_: ValidationException) {}
        val list = repo.createList("Groceries")
        try { repo.addItem(list, " "); fail() } catch (_: ValidationException) {}
        try { repo.addItem(list, "Milk", priceMinor = 500, currency = null); fail() } catch (_: ValidationException) {}
        val milk = repo.addItem(list, "Milk", "2 L", 900, "SAR")
        val bread = repo.addItem(list, "Bread")
        val rice = repo.addItem(list, "Rice", "5 kg", 3_500, "SAR")
        repo.setFavorite(milk, true)
        repo.setChecked(milk, true); repo.setChecked(rice, true)
        assertEquals(listOf("Bread", "Milk", "Rice"), repo.observeItems(list).first().map { it.name }) // unticked first
        assertEquals(1, repo.observeLists().first().single().remaining)
        assertEquals(listOf("Milk"), repo.observeFavoriteNames().first())

        repo.clearBought(list)
        val left = repo.observeItems(list).first()
        assertEquals("the favorite stays, unticked; rice is gone", listOf("Bread", "Milk"), left.map { it.name }.sorted())
        assertTrue(left.none { it.isChecked })
        assertTrue(left.any { it.id == bread })
    }

    @Test fun recordingAPurchaseCreatesOneExpenseAndClearsBoughtItems() = runBlocking {
        val acc = c.financeRepository.saveAccount(AccountEntity(name = "Cash", type = AccountType.CASH, currency = "SAR", openingBalanceMinor = 100_000, createdAt = 0, updatedAt = 0))
        val list = repo.createList("Weekly")
        val a = repo.addItem(list, "Eggs", priceMinor = 1_200, currency = "SAR")
        repo.addItem(list, "Soap")
        repo.setChecked(a, true)
        repo.recordPurchase(list, acc, 1_350, categoryId = null)
        assertEquals(100_000L - 1_350, c.financeRepository.observeAccounts().first().single().balance)
        assertEquals(listOf("Soap"), repo.observeItems(list).first().map { it.name })
    }

    @Test fun choresRotateAndMoveToTheNextDate() = runBlocking {
        val f = c.familyRepository
        val ali = f.saveMember(FamilyMemberEntity(name = "Ali", createdAt = 0, updatedAt = 0))
        val sara = f.saveMember(FamilyMemberEntity(name = "Sara", createdAt = 0, updatedAt = 0))
        try { repo.saveChore(ChoreEntity(title = " ", anchorDate = today, nextDue = today, createdAt = 0, updatedAt = 0)); fail() } catch (_: ValidationException) {}
        val id = repo.saveChore(ChoreEntity(title = "Take out the bins", freq = ChoreFreq.WEEKLY, anchorDate = today, nextDue = today, assignees = "$sara,$ali,$sara", createdAt = 0, updatedAt = 0))
        assertEquals("$sara,$ali", repo.chore(id)!!.assignees)
        var v = repo.observeChores().first().single()
        assertEquals("Sara", v.assignee!!.name)

        assertEquals(today.plusDays(7), repo.markDone(id))
        v = repo.observeChores().first().single()
        assertEquals("Ali", v.assignee!!.name)
        assertEquals(today.plusDays(14), repo.markDone(id, doneOn = today.plusDays(7)))
        assertEquals("Sara", repo.observeChores().first().single().assignee!!.name)
        // Done late: missed weeks are skipped.
        assertEquals(today.plusDays(35), repo.markDone(id, doneOn = today.plusDays(30)))
        assertEquals(listOf(sara, ali, sara), repo.observeLogs(id).first().reversed().map { it.memberId })
    }

    @Test fun choreRemindersNameWhoseTurnItIs() = runBlocking {
        val f = c.familyRepository
        val ali = f.saveMember(FamilyMemberEntity(name = "Ali", createdAt = 0, updatedAt = 0))
        val sara = f.saveMember(FamilyMemberEntity(name = "Sara", createdAt = 0, updatedAt = 0))
        val id = repo.saveChore(ChoreEntity(title = "Water plants", freq = ChoreFreq.WEEKLY, anchorDate = today.plusDays(1), nextDue = today.plusDays(1),
            assignees = "$ali,$sara", remindMinutes = 18 * 60, createdAt = 0, updatedAt = 0))
        repo.saveChore(ChoreEntity(title = "No reminder", anchorDate = today.plusDays(1), nextDue = today.plusDays(1), createdAt = 0, updatedAt = 0))
        val plan = ReminderPlanner(app) { c.database }.plan(today.atTime(0, 1), AppSettings()).associateBy { it.key }
        val first = plan.getValue("chore:$id:${today.plusDays(1)}")
        assertEquals(today.plusDays(1).atTime(18, 0), first.at)
        assertEquals("Ali's turn today.", first.text)
        assertEquals("Sara's turn today.", plan.getValue("chore:$id:${today.plusDays(8)}").text)
        assertFalse(plan.values.any { it.title == "No reminder" })
        assertFalse(ReminderPlanner(app) { c.database }.plan(today.atTime(0, 1), AppSettings(notifyHome = false)).any { it.key.startsWith("chore:") })
    }
}
