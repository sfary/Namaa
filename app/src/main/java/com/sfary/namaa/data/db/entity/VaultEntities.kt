package com.sfary.namaa.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

@Entity(
    tableName = "projects",
    foreignKeys = [ForeignKey(entity = GoalEntity::class, parentColumns = ["id"], childColumns = ["goalId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("goalId"), Index("status")],
)
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val startDate: LocalDate? = null,
    val expectedEndDate: LocalDate? = null,
    val budgetMinor: Long? = null,
    val currency: String? = null,
    val priority: Priority = Priority.MEDIUM,
    val status: ProjectStatus = ProjectStatus.PLANNING,
    val progressMode: ProjectProgressMode = ProjectProgressMode.AUTO,
    val manualProgress: Int = 0,
    val goalId: Long? = null,
    val completedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "project_risks",
    foreignKeys = [ForeignKey(entity = ProjectEntity::class, parentColumns = ["id"], childColumns = ["projectId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("projectId")],
)
data class ProjectRiskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val title: String,
    val description: String = "",
    val probability: Level = Level.MEDIUM,
    val impact: Level = Level.MEDIUM,
    val mitigation: String = "",
    val status: RiskStatus = RiskStatus.OPEN,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "documents",
    foreignKeys = [
        ForeignKey(entity = ProjectEntity::class, parentColumns = ["id"], childColumns = ["projectId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(entity = AssetEntity::class, parentColumns = ["id"], childColumns = ["assetId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("projectId"), Index("assetId"), Index("expiryDate")],
)
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: DocumentCategory,
    val customCategory: String? = null,
    val issueDate: LocalDate? = null,
    val expiryDate: LocalDate? = null,
    val description: String = "",
    val projectId: Long? = null,
    val assetId: Long? = null,
    val remindDaysBefore: Int? = null,
    val isSensitive: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "assets", indices = [Index("nextMaintenanceDate")])
data class AssetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: AssetType,
    val purchaseDate: LocalDate? = null,
    val purchaseValueMinor: Long = 0,
    val currentValueMinor: Long? = null,
    val currency: String,
    val serialNumber: String? = null,
    val warrantyUntil: LocalDate? = null,
    val notes: String = "",
    val nextMaintenanceDate: LocalDate? = null,
    val maintenanceIntervalMonths: Int? = null,
    val includeInNetWorth: Boolean = true,
    val isDisposed: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "maintenance_records",
    foreignKeys = [
        ForeignKey(entity = AssetEntity::class, parentColumns = ["id"], childColumns = ["assetId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = TransactionEntity::class, parentColumns = ["id"], childColumns = ["transactionId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("assetId"), Index("transactionId"), Index("date")],
)
data class MaintenanceRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val assetId: Long,
    val date: LocalDate,
    val title: String,
    val description: String = "",
    val costMinor: Long = 0,
    val isRepair: Boolean = false,
    val transactionId: Long? = null,
    val createdAt: Long,
)

@Entity(tableName = "reviews", indices = [Index(value = ["periodType", "periodStart"], unique = true)])
data class ReviewEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val periodType: ReviewPeriod,
    val periodStart: LocalDate,
    val wins: String = "",
    val challenges: String = "",
    val lessons: String = "",
    val plans: String = "",
    val mood: Int? = null,
    val createdAt: Long,
    val updatedAt: Long,
)
