package com.sfary.namaa.data.repo

import androidx.room.withTransaction
import com.sfary.namaa.R
import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.db.NamaaDatabase
import com.sfary.namaa.data.db.entity.DoseStatus
import com.sfary.namaa.data.db.entity.MedicationDoseEntity
import com.sfary.namaa.data.db.entity.MedicationEntity
import com.sfary.namaa.domain.medications.DoseSchedule
import com.sfary.namaa.domain.medications.Stock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.LocalDateTime

fun MedicationEntity.schedule(): DoseSchedule =
    DoseSchedule(DoseSchedule.timesFromText(timesOfDay), DoseSchedule.daysFromMask(daysMask), startDate, endDate)

/** Stock summary of a medicine whose stock is tracked. */
data class StockView(val units: Int, val daysLeft: Int?, val low: Boolean)

fun MedicationEntity.stock(): StockView? = stockUnits?.let { units ->
    val perDay = runCatching { schedule().dosesPerDay }.getOrDefault(0.0)
    StockView(units, Stock.daysLeft(units, unitsPerDose, perDay), Stock.isLow(units, unitsPerDose, perDay, lowStockDays))
}

data class DoseView(val medication: MedicationEntity, val at: LocalDateTime, val status: DoseStatus?)

class MedicationRepository(
    private val dbProvider: () -> NamaaDatabase,
    private val time: TimeProvider,
    private val onChanged: () -> Unit = {},
) {
    private val db get() = dbProvider()
    private val dao get() = db.medicationDao()

    fun observeAll(): Flow<List<MedicationEntity>> = dao.observeAll()
    suspend fun get(id: Long) = dao.get(id)

    /** Today's doses of active medicines with what was done, in time order. */
    fun observeDay(date: LocalDate = time.today()): Flow<List<DoseView>> =
        combine(dao.observeAll(), dao.observeDoses(date.atStartOfDay(), date.plusDays(1).atStartOfDay())) { meds, doses ->
            val byKey = doses.associateBy { it.medicationId to it.scheduledAt }
            meds.filter { it.isActive }.flatMap { m ->
                runCatching { m.schedule().doses(date, date) }.getOrDefault(emptyList()).map { at -> DoseView(m, at, byKey[m.id to at]?.status) }
            }.sortedWith(compareBy({ it.at }, { it.medication.name }))
        }

    /** Medicines whose stock is low, for the dashboard and the stock alert. */
    fun observeLowStock(): Flow<List<MedicationEntity>> = dao.observeAll().map { list -> list.filter { it.isActive && it.stock()?.low == true } }

    suspend fun save(m: MedicationEntity): Long {
        if (m.name.isBlank()) throw ValidationException(R.string.error_required)
        val times = DoseSchedule.timesFromText(m.timesOfDay)
        if (times.isEmpty()) throw ValidationException(R.string.med_error_times)
        if (m.unitsPerDose !in 1..1000) throw ValidationException(R.string.med_error_units)
        if (m.stockUnits != null && m.stockUnits !in 0..100_000) throw ValidationException(R.string.med_error_units)
        if (m.lowStockDays !in 0..365) throw ValidationException(R.string.med_error_units)
        if (m.endDate != null && m.endDate.isBefore(m.startDate)) throw ValidationException(R.string.goal_error_dates)
        val now = time.nowMillis()
        val clean = m.copy(name = m.name.trim(), dose = m.dose.trim(), forWhom = m.forWhom.trim(), unitLabel = m.unitLabel.trim(), notes = m.notes.trim(),
            timesOfDay = DoseSchedule.timesToText(times))
        val id = if (m.id == 0L) dao.insert(clean.copy(createdAt = now, updatedAt = now))
        else { dao.update(clean.copy(createdAt = dao.get(m.id)?.createdAt ?: now, updatedAt = now)); m.id }
        onChanged()
        return id
    }

    suspend fun delete(id: Long) { dao.delete(id); onChanged() }

    /** Marks a dose as taken: its units come off the stock (never below zero). */
    suspend fun markTaken(medicationId: Long, at: LocalDateTime) = setStatus(medicationId, at, DoseStatus.TAKEN)

    suspend fun markSkipped(medicationId: Long, at: LocalDateTime) = setStatus(medicationId, at, DoseStatus.SKIPPED)

    private suspend fun setStatus(medicationId: Long, at: LocalDateTime, status: DoseStatus) {
        db.withTransaction {
            val m = dao.get(medicationId) ?: return@withTransaction
            val old = dao.dose(medicationId, at)
            if (old?.status == status) return@withTransaction
            dao.upsertDose(MedicationDoseEntity(id = old?.id ?: 0, medicationId = medicationId, scheduledAt = at, status = status, actedAt = time.nowMillis()))
            m.stockUnits?.let { units ->
                val next = when {
                    status == DoseStatus.TAKEN -> Stock.afterDose(units, m.unitsPerDose)
                    old?.status == DoseStatus.TAKEN -> Stock.afterUndo(units, m.unitsPerDose) // taken → skipped gives the units back
                    else -> units
                }
                dao.setStock(m.id, next, time.nowMillis())
            }
        }
        onChanged()
    }

    /** Undoes a taken or skipped dose; a taken dose's units go back into the stock. */
    suspend fun undo(medicationId: Long, at: LocalDateTime) {
        db.withTransaction {
            val old = dao.dose(medicationId, at) ?: return@withTransaction
            dao.deleteDose(medicationId, at)
            val m = dao.get(medicationId)
            if (old.status == DoseStatus.TAKEN && m?.stockUnits != null) dao.setStock(m.id, Stock.afterUndo(m.stockUnits, m.unitsPerDose), time.nowMillis())
        }
        onChanged()
    }

    /** Adds bought units to the stock. */
    suspend fun refill(medicationId: Long, units: Int) {
        if (units !in 1..100_000) throw ValidationException(R.string.med_error_units)
        val m = dao.get(medicationId) ?: return
        dao.setStock(m.id, ((m.stockUnits ?: 0) + units).coerceAtMost(100_000), time.nowMillis())
        onChanged()
    }

    /** Doses that already have a status in [from]..[to] (used by the reminder planner to skip them). */
    suspend fun handledDoses(from: LocalDateTime, to: LocalDateTime): Set<Pair<Long, LocalDateTime>> =
        dao.doses(from, to).map { it.medicationId to it.scheduledAt }.toSet()

    suspend fun active() = dao.active()
}
