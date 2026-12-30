package com.sfary.namaa.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate
import java.time.LocalDateTime

enum class DoseStatus { TAKEN, SKIPPED }

/**
 * A medicine to be reminded of. Only reminders and home stock are kept: no measurements,
 * diagnoses or health records.
 * [timesOfDay] holds minutes of the day ("480,1200"); [daysMask] 0 means every day.
 * [stockUnits] is null when the stock is not tracked.
 */
@Entity(tableName = "medications", indices = [Index("isActive")])
data class MedicationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val dose: String = "",
    val unitsPerDose: Int = 1,
    val timesOfDay: String,
    val daysMask: Int = 0,
    val startDate: LocalDate,
    val endDate: LocalDate? = null,
    val forWhom: String = "",
    val stockUnits: Int? = null,
    val unitLabel: String = "",
    val lowStockDays: Int = 5,
    val notes: String = "",
    val isActive: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long,
)

/** What happened to one scheduled dose. A dose without a row is still pending. */
@Entity(
    tableName = "medication_doses",
    foreignKeys = [ForeignKey(entity = MedicationEntity::class, parentColumns = ["id"], childColumns = ["medicationId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["medicationId", "scheduledAt"], unique = true)],
)
data class MedicationDoseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val medicationId: Long,
    val scheduledAt: LocalDateTime,
    val status: DoseStatus,
    val actedAt: Long,
)
