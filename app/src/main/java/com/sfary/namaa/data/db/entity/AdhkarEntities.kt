package com.sfary.namaa.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.sfary.namaa.adhkar.AdhkarSessionKind
import java.time.LocalDate

enum class DhikrPeriod { DAILY, MONTHLY, YEARLY }

/**
 * A dhikr of the tasbeeh counter. Built-in dhikrs store only [builtInKey]; their text comes from
 * AdhkarContent, so text corrections in an update reach existing installations. Custom dhikrs
 * store their own [text].
 */
@Entity(tableName = "dhikrs", indices = [Index(value = ["builtInKey"], unique = true)])
data class DhikrEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val builtInKey: String? = null,
    val text: String? = null,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long,
)

/** How many times a dhikr was said on a day (all counter rounds of that day added together). */
@Entity(
    tableName = "dhikr_counts",
    primaryKeys = ["dhikrId", "date"],
    foreignKeys = [ForeignKey(entity = DhikrEntity::class, parentColumns = ["id"], childColumns = ["dhikrId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("date")],
)
data class DhikrCountEntity(val dhikrId: Long, val date: LocalDate, val count: Int)

@Entity(
    tableName = "dhikr_goals",
    foreignKeys = [ForeignKey(entity = DhikrEntity::class, parentColumns = ["id"], childColumns = ["dhikrId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("dhikrId")],
)
data class DhikrGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dhikrId: Long,
    val period: DhikrPeriod,
    val target: Int,
    /** Daily goals only: remind at this minute of the day while the goal is not met. */
    val reminderMinutes: Int? = null,
    val createdAt: Long,
)

/** The tasbeeh counter's current round (a single row, id = 1), kept so nothing is lost when the app closes. */
@Entity(
    tableName = "dhikr_counter",
    foreignKeys = [ForeignKey(entity = DhikrEntity::class, parentColumns = ["id"], childColumns = ["dhikrId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("dhikrId")],
)
data class DhikrCounterEntity(
    @PrimaryKey val id: Int = 1,
    val dhikrId: Long?,
    val target: Int,
    val count: Int,
    val continued: Boolean,
)

/** Progress through the morning or evening adhkar on a given day. */
@Entity(tableName = "adhkar_progress", primaryKeys = ["date", "session", "itemKey"])
data class AdhkarProgressEntity(val date: LocalDate, val session: AdhkarSessionKind, val itemKey: String, val count: Int)
