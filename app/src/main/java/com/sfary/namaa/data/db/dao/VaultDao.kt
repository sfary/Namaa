package com.sfary.namaa.data.db.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.sfary.namaa.data.db.entity.AssetEntity
import com.sfary.namaa.data.db.entity.DocumentCategory
import com.sfary.namaa.data.db.entity.DocumentEntity
import com.sfary.namaa.data.db.entity.MaintenanceRecordEntity
import com.sfary.namaa.data.db.entity.ProjectEntity
import com.sfary.namaa.data.db.entity.ProjectRiskEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

data class ProjectRow(
    @Embedded val project: ProjectEntity,
    val milestonesDone: Int,
    val milestonesTotal: Int,
    val tasksDone: Int,
    val tasksTotal: Int,
    val overdueTasks: Int,
    val spent: Long,
    val openRisks: Int,
    val goalTitle: String?,
)

data class DocumentRow(@Embedded val document: DocumentEntity, val attachmentCount: Int, val projectName: String?, val assetName: String?)

data class AssetRow(
    @Embedded val asset: AssetEntity,
    val maintenanceCost: Long,
    val repairCost: Long,
    /** Expenses linked to the asset that were not recorded through a maintenance entry. */
    val otherExpenses: Long,
    val documentCount: Int,
)

private const val PROJECT_ROW = """
    SELECT p.*,
      (SELECT COUNT(*) FROM milestones m WHERE m.ownerType = 'PROJECT' AND m.ownerId = p.id AND m.isDone = 1) AS milestonesDone,
      (SELECT COUNT(*) FROM milestones m WHERE m.ownerType = 'PROJECT' AND m.ownerId = p.id) AS milestonesTotal,
      (SELECT COUNT(*) FROM tasks t WHERE t.projectId = p.id AND t.parentId IS NULL AND t.isDone = 1) AS tasksDone,
      (SELECT COUNT(*) FROM tasks t WHERE t.projectId = p.id AND t.parentId IS NULL) AS tasksTotal,
      (SELECT COUNT(*) FROM tasks t WHERE t.projectId = p.id AND t.isDone = 0 AND t.dueDate < :today) AS overdueTasks,
      COALESCE((SELECT SUM(t.amountMinor) FROM transactions t WHERE t.projectId = p.id AND t.type = 'EXPENSE' AND (p.currency IS NULL OR t.currency = p.currency)), 0) AS spent,
      (SELECT COUNT(*) FROM project_risks r WHERE r.projectId = p.id AND r.status = 'OPEN') AS openRisks,
      (SELECT g.title FROM goals g WHERE g.id = p.goalId) AS goalTitle
    FROM projects p
"""

private const val ASSET_ROW = """
    SELECT a.*,
      COALESCE((SELECT SUM(m.costMinor) FROM maintenance_records m WHERE m.assetId = a.id AND m.isRepair = 0), 0) AS maintenanceCost,
      COALESCE((SELECT SUM(m.costMinor) FROM maintenance_records m WHERE m.assetId = a.id AND m.isRepair = 1), 0) AS repairCost,
      COALESCE((SELECT SUM(t.amountMinor) FROM transactions t WHERE t.assetId = a.id AND t.type = 'EXPENSE' AND t.currency = a.currency
                  AND t.id NOT IN (SELECT m.transactionId FROM maintenance_records m WHERE m.transactionId IS NOT NULL)), 0) AS otherExpenses,
      (SELECT COUNT(*) FROM documents d WHERE d.assetId = a.id) AS documentCount
    FROM assets a
"""

@Dao
interface VaultDao {
    // Projects
    @Query("$PROJECT_ROW ORDER BY CASE p.status WHEN 'ACTIVE' THEN 0 WHEN 'PLANNING' THEN 1 WHEN 'ON_HOLD' THEN 2 WHEN 'COMPLETED' THEN 3 ELSE 4 END, CASE WHEN p.expectedEndDate IS NULL THEN 1 ELSE 0 END, p.expectedEndDate, p.name COLLATE NOCASE")
    fun observeProjects(today: LocalDate): Flow<List<ProjectRow>>
    @Query("$PROJECT_ROW WHERE p.id = :id") fun observeProject(id: Long, today: LocalDate): Flow<ProjectRow?>
    @Query("$PROJECT_ROW WHERE p.id = :id") suspend fun projectRow(id: Long, today: LocalDate): ProjectRow?
    @Query("$PROJECT_ROW WHERE p.goalId = :goalId") fun observeProjectsForGoal(goalId: Long, today: LocalDate): Flow<List<ProjectRow>>
    @Query("SELECT * FROM projects WHERE id = :id") suspend fun project(id: Long): ProjectEntity?
    @Insert suspend fun insertProject(p: ProjectEntity): Long
    @Update suspend fun updateProject(p: ProjectEntity)
    @Query("DELETE FROM projects WHERE id = :id") suspend fun deleteProject(id: Long)

    @Query("SELECT * FROM project_risks WHERE projectId = :projectId ORDER BY CASE status WHEN 'OPEN' THEN 0 WHEN 'MITIGATED' THEN 1 ELSE 2 END, CASE impact WHEN 'HIGH' THEN 0 WHEN 'MEDIUM' THEN 1 ELSE 2 END, id")
    fun observeRisks(projectId: Long): Flow<List<ProjectRiskEntity>>
    @Query("SELECT * FROM project_risks WHERE id = :id") suspend fun risk(id: Long): ProjectRiskEntity?
    @Insert suspend fun insertRisk(r: ProjectRiskEntity): Long
    @Update suspend fun updateRisk(r: ProjectRiskEntity)
    @Query("DELETE FROM project_risks WHERE id = :id") suspend fun deleteRisk(id: Long)

    // Documents
    @Query(
        """
        SELECT d.*, (SELECT COUNT(*) FROM attachments x WHERE x.ownerType = 'DOCUMENT' AND x.ownerId = d.id) AS attachmentCount,
               (SELECT p.name FROM projects p WHERE p.id = d.projectId) AS projectName, (SELECT a.name FROM assets a WHERE a.id = d.assetId) AS assetName
        FROM documents d
        WHERE (:category IS NULL OR d.category = :category)
          AND (:projectId IS NULL OR d.projectId = :projectId)
          AND (:assetId IS NULL OR d.assetId = :assetId)
          AND (:expiringBefore IS NULL OR (d.expiryDate IS NOT NULL AND d.expiryDate <= :expiringBefore))
          AND (:search = '' OR d.title LIKE '%' || :search || '%' OR d.description LIKE '%' || :search || '%' OR d.customCategory LIKE '%' || :search || '%')
        ORDER BY CASE WHEN d.expiryDate IS NULL THEN 1 ELSE 0 END, d.expiryDate, d.title COLLATE NOCASE
        """,
    )
    fun observeDocuments(category: DocumentCategory? = null, projectId: Long? = null, assetId: Long? = null, expiringBefore: LocalDate? = null, search: String = ""): Flow<List<DocumentRow>>
    @Query("SELECT * FROM documents WHERE id = :id") fun observeDocument(id: Long): Flow<DocumentEntity?>
    @Query("SELECT * FROM documents WHERE id = :id") suspend fun document(id: Long): DocumentEntity?
    @Insert suspend fun insertDocument(d: DocumentEntity): Long
    @Update suspend fun updateDocument(d: DocumentEntity)
    @Query("DELETE FROM documents WHERE id = :id") suspend fun deleteDocument(id: Long)

    // Assets
    @Query("$ASSET_ROW WHERE (:includeDisposed = 1 OR a.isDisposed = 0) ORDER BY a.isDisposed, a.name COLLATE NOCASE")
    fun observeAssets(includeDisposed: Boolean = true): Flow<List<AssetRow>>
    @Query("$ASSET_ROW WHERE a.id = :id") fun observeAsset(id: Long): Flow<AssetRow?>
    @Query("$ASSET_ROW WHERE a.id = :id") suspend fun assetRow(id: Long): AssetRow?
    @Query("SELECT * FROM assets WHERE id = :id") suspend fun asset(id: Long): AssetEntity?
    @Insert suspend fun insertAsset(a: AssetEntity): Long
    @Update suspend fun updateAsset(a: AssetEntity)
    @Query("DELETE FROM assets WHERE id = :id") suspend fun deleteAsset(id: Long)

    @Query("SELECT * FROM maintenance_records WHERE assetId = :assetId ORDER BY date DESC, id DESC")
    fun observeMaintenance(assetId: Long): Flow<List<MaintenanceRecordEntity>>
    @Query("SELECT * FROM maintenance_records WHERE id = :id") suspend fun maintenance(id: Long): MaintenanceRecordEntity?
    @Insert suspend fun insertMaintenance(m: MaintenanceRecordEntity): Long
    @Query("DELETE FROM maintenance_records WHERE id = :id") suspend fun deleteMaintenance(id: Long)
}
