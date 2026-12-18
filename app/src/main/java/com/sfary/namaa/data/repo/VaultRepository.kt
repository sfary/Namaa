package com.sfary.namaa.data.repo

import androidx.room.withTransaction
import com.sfary.namaa.R
import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.db.NamaaDatabase
import com.sfary.namaa.data.db.dao.AssetRow
import com.sfary.namaa.data.db.dao.ProjectRow
import com.sfary.namaa.data.db.entity.ActivityEntity
import com.sfary.namaa.data.db.entity.AssetEntity
import com.sfary.namaa.data.db.entity.DocumentCategory
import com.sfary.namaa.data.db.entity.DocumentEntity
import com.sfary.namaa.data.db.entity.MaintenanceRecordEntity
import com.sfary.namaa.data.db.entity.OwnerType
import com.sfary.namaa.data.db.entity.PaymentMethod
import com.sfary.namaa.data.db.entity.ProjectEntity
import com.sfary.namaa.data.db.entity.ProjectProgressMode
import com.sfary.namaa.data.db.entity.ProjectRiskEntity
import com.sfary.namaa.data.db.entity.ProjectStatus
import com.sfary.namaa.data.db.entity.TxType
import com.sfary.namaa.domain.money.CurrencyRules
import com.sfary.namaa.domain.projects.Ownership
import com.sfary.namaa.domain.projects.OwnershipCost
import com.sfary.namaa.domain.projects.ProjectProgress
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

fun ProjectRow.percent(): Int = ProjectProgress.percent(
    project.progressMode == ProjectProgressMode.MANUAL, project.manualProgress, milestonesDone, milestonesTotal, tasksDone, tasksTotal,
    project.status == ProjectStatus.COMPLETED,
)

fun AssetRow.ownership(): OwnershipCost = OwnershipCost(asset.purchaseValueMinor, maintenanceCost, repairCost, otherExpenses)

class VaultRepository(
    private val dbProvider: () -> NamaaDatabase,
    private val finance: FinanceRepository,
    private val attachments: AttachmentRepository,
    private val links: LinkRepository,
    private val time: TimeProvider,
    private val onChanged: () -> Unit = {},
) {
    private val db get() = dbProvider()
    private val dao get() = db.vaultDao()
    private suspend fun log(type: OwnerType, id: Long, action: String, detail: String = "") =
        db.activityDao().insert(ActivityEntity(ownerType = type, ownerId = id, action = action, detail = detail, at = time.nowMillis()))

    // ---------------- Projects ----------------
    fun observeProjects(): Flow<List<ProjectRow>> = dao.observeProjects(time.today())
    fun observeProject(id: Long) = dao.observeProject(id, time.today())
    fun observeProjectsForGoal(goalId: Long) = dao.observeProjectsForGoal(goalId, time.today())
    fun observeRisks(projectId: Long) = dao.observeRisks(projectId)
    suspend fun project(id: Long) = dao.project(id)
    suspend fun projectRow(id: Long) = dao.projectRow(id, time.today())

    suspend fun saveProject(p: ProjectEntity): Long {
        if (p.name.isBlank()) throw ValidationException(R.string.error_required)
        if (p.startDate != null && p.expectedEndDate != null && p.expectedEndDate.isBefore(p.startDate)) throw ValidationException(R.string.goal_error_dates)
        if (p.budgetMinor != null && (p.budgetMinor < 0 || p.currency == null || !CurrencyRules.isKnown(p.currency))) throw ValidationException(R.string.fin_error_currency)
        val now = time.nowMillis()
        val clean = p.copy(name = p.name.trim(), description = p.description.trim(), manualProgress = p.manualProgress.coerceIn(0, 100))
        val id = db.withTransaction {
            if (p.id == 0L) dao.insertProject(clean.copy(createdAt = now, updatedAt = now)).also { log(OwnerType.PROJECT, it, Activity.CREATED) }
            else {
                val old = dao.project(p.id) ?: throw ValidationException(R.string.error_generic)
                val completedAt = when {
                    clean.status == ProjectStatus.COMPLETED && old.status != ProjectStatus.COMPLETED -> now
                    clean.status == ProjectStatus.COMPLETED -> old.completedAt
                    else -> null
                }
                dao.updateProject(clean.copy(createdAt = old.createdAt, updatedAt = now, completedAt = completedAt))
                if (old.status != clean.status) log(OwnerType.PROJECT, p.id, Activity.STATUS, clean.status.name) else log(OwnerType.PROJECT, p.id, Activity.UPDATED)
                p.id
            }
        }
        onChanged()
        return id
    }

    /** Tasks, expenses and documents of a deleted project are kept, unlinked. */
    suspend fun deleteProject(id: Long) {
        attachments.deleteAllFor(OwnerType.PROJECT, id)
        db.withTransaction {
            db.planningDao().deleteMilestonesFor(OwnerType.PROJECT, id)
            links.removeAllFor(OwnerType.PROJECT, id)
            db.activityDao().deleteFor(OwnerType.PROJECT, id)
            dao.deleteProject(id) // risks cascade
        }
        onChanged()
    }

    suspend fun saveRisk(r: ProjectRiskEntity): Long {
        if (r.title.isBlank()) throw ValidationException(R.string.error_required)
        val now = time.nowMillis()
        return if (r.id == 0L) dao.insertRisk(r.copy(title = r.title.trim(), createdAt = now, updatedAt = now))
        else { dao.updateRisk(r.copy(title = r.title.trim(), updatedAt = now)); r.id }
    }
    suspend fun deleteRisk(id: Long) = dao.deleteRisk(id)

    // ---------------- Documents ----------------
    fun observeDocuments(category: DocumentCategory? = null, projectId: Long? = null, assetId: Long? = null, expiringBefore: LocalDate? = null, search: String = "") =
        dao.observeDocuments(category, projectId, assetId, expiringBefore, search.trim())
    fun observeDocument(id: Long) = dao.observeDocument(id)
    suspend fun document(id: Long) = dao.document(id)

    suspend fun saveDocument(d: DocumentEntity): Long {
        if (d.title.isBlank()) throw ValidationException(R.string.error_required)
        if (d.issueDate != null && d.expiryDate != null && d.expiryDate.isBefore(d.issueDate)) throw ValidationException(R.string.doc_error_dates)
        val now = time.nowMillis()
        val clean = d.copy(title = d.title.trim(), description = d.description.trim(), customCategory = d.customCategory?.trim()?.ifBlank { null })
        val id = if (d.id == 0L) dao.insertDocument(clean.copy(createdAt = now, updatedAt = now)) else { dao.updateDocument(clean.copy(updatedAt = now)); d.id }
        onChanged()
        return id
    }

    suspend fun deleteDocument(id: Long) {
        attachments.deleteAllFor(OwnerType.DOCUMENT, id)
        db.withTransaction { links.removeAllFor(OwnerType.DOCUMENT, id); dao.deleteDocument(id) }
        onChanged()
    }

    // ---------------- Assets ----------------
    fun observeAssets(includeDisposed: Boolean = true) = dao.observeAssets(includeDisposed)
    fun observeAsset(id: Long) = dao.observeAsset(id)
    fun observeMaintenance(assetId: Long) = dao.observeMaintenance(assetId)
    suspend fun asset(id: Long) = dao.asset(id)
    suspend fun assetRow(id: Long) = dao.assetRow(id)

    suspend fun saveAsset(a: AssetEntity): Long {
        if (a.name.isBlank()) throw ValidationException(R.string.error_required)
        if (!CurrencyRules.isKnown(a.currency)) throw ValidationException(R.string.fin_error_currency)
        if (a.purchaseValueMinor < 0 || (a.currentValueMinor ?: 0) < 0) throw ValidationException(R.string.fin_error_amount)
        val now = time.nowMillis()
        val clean = a.copy(name = a.name.trim(), notes = a.notes.trim(), serialNumber = a.serialNumber?.trim()?.ifBlank { null })
        val id = if (a.id == 0L) dao.insertAsset(clean.copy(createdAt = now, updatedAt = now)) else { dao.updateAsset(clean.copy(updatedAt = now)); a.id }
        onChanged()
        return id
    }

    /** Expenses, documents and maintenance links survive (unlinked); maintenance history is deleted with the asset. */
    suspend fun deleteAsset(id: Long) {
        attachments.deleteAllFor(OwnerType.ASSET, id)
        db.withTransaction { links.removeAllFor(OwnerType.ASSET, id); dao.deleteAsset(id) }
        onChanged()
    }

    /**
     * Records maintenance or a repair. With [accountId] the cost is also recorded as an expense
     * (category "Maintenance & repairs", linked to the asset). If the asset has a maintenance
     * interval, its next maintenance date moves forward from this service.
     */
    suspend fun addMaintenance(assetId: Long, date: LocalDate, title: String, description: String, costMinor: Long, isRepair: Boolean, accountId: Long?): Long {
        if (title.isBlank()) throw ValidationException(R.string.error_required)
        if (costMinor < 0) throw ValidationException(R.string.fin_error_amount)
        val asset = dao.asset(assetId) ?: throw ValidationException(R.string.error_generic)
        val id = db.withTransaction {
            var txId: Long? = null
            if (accountId != null && costMinor > 0) {
                val acc = db.financeDao().account(accountId) ?: throw ValidationException(R.string.fin_error_account)
                if (acc.currency != asset.currency) throw ValidationException(R.string.asset_error_currency)
                txId = finance.saveTransaction(
                    TransactionInput(type = TxType.EXPENSE, amountMinor = costMinor, accountId = accountId, date = date,
                        categoryId = db.financeDao().categoryByKey("maintenance")?.id, description = asset.name + " · " + title.trim(),
                        paymentMethod = PaymentMethod.CASH, assetId = assetId),
                )
            }
            val mid = dao.insertMaintenance(MaintenanceRecordEntity(assetId = assetId, date = date, title = title.trim(), description = description.trim(),
                costMinor = costMinor, isRepair = isRepair, transactionId = txId, createdAt = time.nowMillis()))
            if (!isRepair) Ownership.nextMaintenance(date, asset.maintenanceIntervalMonths)?.let { next ->
                if (asset.nextMaintenanceDate == null || next.isAfter(asset.nextMaintenanceDate)) dao.updateAsset(asset.copy(nextMaintenanceDate = next, updatedAt = time.nowMillis()))
            }
            mid
        }
        onChanged()
        return id
    }

    suspend fun deleteMaintenance(id: Long) {
        db.withTransaction {
            val m = dao.maintenance(id) ?: return@withTransaction
            dao.deleteMaintenance(id)
            m.transactionId?.let { db.financeDao().deleteTransaction(it) }
        }
        onChanged()
    }
}
