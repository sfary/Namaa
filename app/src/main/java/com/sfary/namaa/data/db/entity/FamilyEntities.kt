package com.sfary.namaa.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

enum class Relation { SPOUSE, SON, DAUGHTER, FATHER, MOTHER, BROTHER, SISTER, GRANDPARENT, RELATIVE, FRIEND, OTHER }

enum class OccasionType { ANNIVERSARY, OCCASION }

/** A family member. A [birthDate] makes their birthday appear among the occasions automatically. */
@Entity(tableName = "family_members")
data class FamilyMemberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val relation: Relation = Relation.OTHER,
    val birthDate: LocalDate? = null,
    val notes: String = "",
    val createdAt: Long,
    val updatedAt: Long,
)

/** An anniversary or any other dated occasion; [yearly] occasions come back every year. */
@Entity(
    tableName = "occasions",
    foreignKeys = [ForeignKey(entity = FamilyMemberEntity::class, parentColumns = ["id"], childColumns = ["memberId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("memberId")],
)
data class OccasionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: OccasionType = OccasionType.OCCASION,
    val date: LocalDate,
    val yearly: Boolean = true,
    val memberId: Long? = null,
    val remindDaysBefore: Int = 3,
    val budgetMinor: Long? = null,
    val currency: String? = null,
    val notes: String = "",
    val createdAt: Long,
    val updatedAt: Long,
)

/** A gift idea for a family member and/or an occasion, with an optional estimated price. */
@Entity(
    tableName = "gift_ideas",
    foreignKeys = [
        ForeignKey(entity = FamilyMemberEntity::class, parentColumns = ["id"], childColumns = ["memberId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = OccasionEntity::class, parentColumns = ["id"], childColumns = ["occasionId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("memberId"), Index("occasionId")],
)
data class GiftIdeaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val memberId: Long? = null,
    val occasionId: Long? = null,
    val title: String,
    val priceMinor: Long? = null,
    val currency: String? = null,
    val isBought: Boolean = false,
    val createdAt: Long,
)
