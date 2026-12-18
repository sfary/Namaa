package com.sfary.namaa.vault

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sfary.namaa.R
import com.sfary.namaa.data.db.entity.AccountEntity
import com.sfary.namaa.data.db.entity.AccountType
import com.sfary.namaa.data.db.entity.AssetEntity
import com.sfary.namaa.data.db.entity.AssetType
import com.sfary.namaa.data.db.entity.DocumentCategory
import com.sfary.namaa.data.db.entity.DocumentEntity
import com.sfary.namaa.data.db.entity.Level
import com.sfary.namaa.data.db.entity.OwnerType
import com.sfary.namaa.data.db.entity.ProjectEntity
import com.sfary.namaa.data.db.entity.ProjectRiskEntity
import com.sfary.namaa.data.db.entity.ProjectStatus
import com.sfary.namaa.data.db.entity.TaskEntity
import com.sfary.namaa.data.db.entity.TxType
import com.sfary.namaa.data.repo.Activity
import com.sfary.namaa.data.repo.TransactionInput
import com.sfary.namaa.data.repo.ValidationException
import com.sfary.namaa.data.repo.ownership
import com.sfary.namaa.data.repo.percent
import com.sfary.namaa.testing.TestNamaaApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@Config(application = TestNamaaApp::class)
class VaultRepositoryTest {
    private val c = ApplicationProvider.getApplicationContext<TestNamaaApp>().testContainer
    private val repo = c.vaultRepository
    private fun d(day: Int, month: Int = 12) = LocalDate.of(2026, month, day)
    private val today get() = c.time.today()

    @Test fun projectProgressBudgetRisksAndDeletion() = runBlocking {
        val bank = c.financeRepository.saveAccount(AccountEntity(name = "Bank", type = AccountType.BANK, currency = "USD", openingBalanceMinor = 1_000_000, createdAt = 0, updatedAt = 0))
        val p = repo.saveProject(ProjectEntity(name = "Kitchen renovation", budgetMinor = 500_000, currency = "USD", status = ProjectStatus.ACTIVE, createdAt = 0, updatedAt = 0))
        c.planningRepository.addMilestone(OwnerType.PROJECT, p, "Design", null)
        val m2 = c.planningRepository.addMilestone(OwnerType.PROJECT, p, "Build", null)
        c.planningRepository.toggleMilestone(m2)
        val t1 = c.planningRepository.saveTask(TaskEntity(title = "Order cabinets", projectId = p, dueDate = today.minusDays(2), createdAt = 0, updatedAt = 0))
        c.planningRepository.saveTask(TaskEntity(title = "Paint", projectId = p, dueDate = today.plusDays(5), createdAt = 0, updatedAt = 0))
        var row = repo.projectRow(p)!!
        assertEquals(1, row.overdueTasks)
        assertEquals(25, row.percent()) // 1 of 2 milestones + 0 of 2 tasks = 1/4
        c.planningRepository.completeTask(t1)
        row = repo.projectRow(p)!!
        assertEquals(0, row.overdueTasks)
        assertEquals(50, row.percent())

        val tx = c.financeRepository.saveTransaction(TransactionInput(type = TxType.EXPENSE, amountMinor = 175_000, accountId = bank, date = today, projectId = p))
        c.financeRepository.saveTransaction(TransactionInput(type = TxType.INCOME, amountMinor = 99_000, accountId = bank, date = today, projectId = p)) // income is not spending
        assertEquals(175_000L, repo.projectRow(p)!!.spent)

        val risk = repo.saveRisk(ProjectRiskEntity(projectId = p, title = "Supplier delay", impact = Level.HIGH, createdAt = 0, updatedAt = 0))
        assertEquals(1, repo.projectRow(p)!!.openRisks)
        repo.saveRisk(repo.observeRisks(p).first().single().copy(status = com.sfary.namaa.data.db.entity.RiskStatus.CLOSED))
        assertEquals(0, repo.projectRow(p)!!.openRisks)

        repo.saveProject(repo.project(p)!!.copy(status = ProjectStatus.COMPLETED))
        assertEquals(100, repo.projectRow(p)!!.percent())
        assertTrue(c.planningRepository.observeActivity(OwnerType.PROJECT, p).first().any { it.action == Activity.STATUS && it.detail == "COMPLETED" })

        repo.deleteProject(p)
        assertNull(repo.project(p))
        assertNull(c.financeRepository.transaction(tx)!!.projectId) // expense kept, unlinked
        assertEquals(2, c.database.planningDao().observeTasks(done = null).first().size) // tasks kept
        assertTrue(c.database.planningDao().observeMilestones(OwnerType.PROJECT, p).first().isEmpty())
        assertNull(c.database.vaultDao().risk(risk))
    }

    @Test fun documentsFiltersAttachmentsAndValidation() = runBlocking {
        val passport = repo.saveDocument(DocumentEntity(title = "Passport", category = DocumentCategory.PERSONAL_ID, expiryDate = today.plusDays(20), isSensitive = true, createdAt = 0, updatedAt = 0))
        repo.saveDocument(DocumentEntity(title = "TV warranty", category = DocumentCategory.WARRANTY, expiryDate = today.plusDays(400), createdAt = 0, updatedAt = 0))
        repo.saveDocument(DocumentEntity(title = "Lease", category = DocumentCategory.CONTRACT, createdAt = 0, updatedAt = 0))
        assertEquals(listOf("Passport", "TV warranty", "Lease"), repo.observeDocuments().first().map { it.document.title })
        assertEquals(listOf("Passport"), repo.observeDocuments(expiringBefore = today.plusDays(60)).first().map { it.document.title })
        assertEquals(listOf("Lease"), repo.observeDocuments(category = DocumentCategory.CONTRACT).first().map { it.document.title })
        assertEquals(listOf("TV warranty"), repo.observeDocuments(search = "warr").first().map { it.document.title })

        // AT-016: attach a scan and retrieve the exact bytes
        val scan = ByteArray(250_000) { (it * 7 % 256).toByte() }
        val att = c.attachmentRepository.add(OwnerType.DOCUMENT, passport, "passport.jpg", "image/jpeg", scan.inputStream())
        assertArrayEquals(scan, c.attachmentRepository.readBytes(att))
        assertEquals(1, repo.observeDocuments().first().first { it.document.id == passport }.attachmentCount)
        val files = c.attachmentStore.storedNames().size
        repo.deleteDocument(passport)
        assertEquals(files - 1, c.attachmentStore.storedNames().size)

        try { repo.saveDocument(DocumentEntity(title = "Bad", category = DocumentCategory.OTHER, issueDate = d(10), expiryDate = d(9), createdAt = 0, updatedAt = 0)); fail() }
        catch (e: ValidationException) { assertEquals(R.string.doc_error_dates, e.messageRes) }
    }

    @Test fun assetMaintenanceOwnershipCostAndDeletion() = runBlocking {
        val bank = c.financeRepository.saveAccount(AccountEntity(name = "Bank", type = AccountType.BANK, currency = "USD", openingBalanceMinor = 2_000_000, createdAt = 0, updatedAt = 0))
        val car = repo.saveAsset(AssetEntity(name = "Car", type = AssetType.CAR, purchaseValueMinor = 1_500_000, currentValueMinor = 1_200_000, currency = "USD",
            nextMaintenanceDate = d(1), maintenanceIntervalMonths = 6, createdAt = 0, updatedAt = 0))
        // Service 300.00 paid from the bank → expense recorded and linked; next maintenance moves to 6 months after the service.
        val service = repo.addMaintenance(car, d(5), "Oil change", "", 30_000, isRepair = false, accountId = bank)
        repo.addMaintenance(car, d(8), "Brake repair", "", 120_000, isRepair = true, accountId = null)
        c.financeRepository.saveTransaction(TransactionInput(type = TxType.EXPENSE, amountMinor = 90_000, accountId = bank, date = d(9), assetId = car, description = "Insurance"))
        val row = repo.assetRow(car)!!
        assertEquals(LocalDate.of(2027, 6, 5), repo.asset(car)!!.nextMaintenanceDate)
        assertEquals(30_000L, row.maintenanceCost); assertEquals(120_000L, row.repairCost); assertEquals(90_000L, row.otherExpenses)
        assertEquals(1_740_000L, row.ownership().total) // 15,000 + 300 + 1,200 + 900 — the 300 expense is not counted twice
        assertEquals(2_000_000L - 30_000 - 90_000, c.financeRepository.accounts().single().balance)
        val maintenanceTx = c.financeRepository.observeTransactions(assetId = car).first().first { it.amountMinor == 30_000L }
        assertEquals("maintenance", maintenanceTx.categoryKey)

        repo.deleteMaintenance(service) // removes its expense too
        assertEquals(2_000_000L - 90_000, c.financeRepository.accounts().single().balance)
        try { repo.addMaintenance(car, d(10), " ", "", 0, false, null); fail() } catch (e: ValidationException) { assertEquals(R.string.error_required, e.messageRes) }

        val warranty = repo.saveDocument(DocumentEntity(title = "Car insurance", category = DocumentCategory.INSURANCE, assetId = car, createdAt = 0, updatedAt = 0))
        repo.deleteAsset(car)
        assertNull(repo.document(warranty)!!.assetId)
        assertEquals(1, c.financeRepository.observeTransactions().first().size) // insurance expense kept
        assertNull(c.financeRepository.observeTransactions().first().single().assetId)
    }
}
