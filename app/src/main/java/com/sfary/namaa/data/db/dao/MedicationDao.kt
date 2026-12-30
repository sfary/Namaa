package com.sfary.namaa.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.sfary.namaa.data.db.entity.MedicationDoseEntity
import com.sfary.namaa.data.db.entity.MedicationEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDateTime

@Dao
interface MedicationDao {
    @Query("SELECT * FROM medications ORDER BY isActive DESC, name COLLATE NOCASE") fun observeAll(): Flow<List<MedicationEntity>>
    @Query("SELECT * FROM medications WHERE isActive = 1") suspend fun active(): List<MedicationEntity>
    @Query("SELECT * FROM medications WHERE id = :id") suspend fun get(id: Long): MedicationEntity?
    @Insert suspend fun insert(m: MedicationEntity): Long
    @Update suspend fun update(m: MedicationEntity)
    @Query("DELETE FROM medications WHERE id = :id") suspend fun delete(id: Long)
    @Query("UPDATE medications SET stockUnits = :units, updatedAt = :now WHERE id = :id") suspend fun setStock(id: Long, units: Int, now: Long)

    @Query("SELECT * FROM medication_doses WHERE scheduledAt >= :from AND scheduledAt < :to") fun observeDoses(from: LocalDateTime, to: LocalDateTime): Flow<List<MedicationDoseEntity>>
    @Query("SELECT * FROM medication_doses WHERE scheduledAt >= :from AND scheduledAt < :to") suspend fun doses(from: LocalDateTime, to: LocalDateTime): List<MedicationDoseEntity>
    @Query("SELECT * FROM medication_doses WHERE medicationId = :id AND scheduledAt = :at") suspend fun dose(id: Long, at: LocalDateTime): MedicationDoseEntity?
    @Upsert suspend fun upsertDose(d: MedicationDoseEntity)
    @Query("DELETE FROM medication_doses WHERE medicationId = :id AND scheduledAt = :at") suspend fun deleteDose(id: Long, at: LocalDateTime)
}
