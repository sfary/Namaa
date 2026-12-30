package com.sfary.namaa.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.sfary.namaa.domain.home.ChoreFreq
import java.time.LocalDate

@Entity(tableName = "shopping_lists")
data class ShoppingListEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val sortOrder: Int = 0,
    val createdAt: Long,
)

/** An item to buy. [isFavorite] items stay in the list (unticked) after a purchase is recorded. */
@Entity(
    tableName = "shopping_items",
    foreignKeys = [ForeignKey(entity = ShoppingListEntity::class, parentColumns = ["id"], childColumns = ["listId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("listId")],
)
data class ShoppingItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val listId: Long,
    val name: String,
    val quantity: String = "",
    val priceMinor: Long? = null,
    val currency: String? = null,
    val isChecked: Boolean = false,
    val isFavorite: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long,
)

/**
 * A recurring household chore. [assignees] holds family member ids in rotation order
 * ("3,1,5"); [rotationIndex] points at whose turn it is.
 */
@Entity(tableName = "chores", indices = [Index("nextDue")])
data class ChoreEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val freq: ChoreFreq = ChoreFreq.WEEKLY,
    val interval: Int = 1,
    val anchorDate: LocalDate,
    val nextDue: LocalDate,
    val assignees: String = "",
    val rotationIndex: Int = 0,
    val remindMinutes: Int? = null,
    val notes: String = "",
    val isActive: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(
    tableName = "chore_logs",
    foreignKeys = [
        ForeignKey(entity = ChoreEntity::class, parentColumns = ["id"], childColumns = ["choreId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = FamilyMemberEntity::class, parentColumns = ["id"], childColumns = ["memberId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("choreId"), Index("memberId")],
)
data class ChoreLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val choreId: Long,
    val doneOn: LocalDate,
    val memberId: Long? = null,
    val createdAt: Long,
)
