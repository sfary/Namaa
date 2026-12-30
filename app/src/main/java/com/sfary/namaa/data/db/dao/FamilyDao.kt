package com.sfary.namaa.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.sfary.namaa.data.db.entity.FamilyMemberEntity
import com.sfary.namaa.data.db.entity.GiftIdeaEntity
import com.sfary.namaa.data.db.entity.OccasionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FamilyDao {
    @Query("SELECT * FROM family_members ORDER BY name COLLATE NOCASE") fun observeMembers(): Flow<List<FamilyMemberEntity>>
    @Query("SELECT * FROM family_members ORDER BY name COLLATE NOCASE") suspend fun members(): List<FamilyMemberEntity>
    @Query("SELECT * FROM family_members WHERE id = :id") suspend fun member(id: Long): FamilyMemberEntity?
    @Query("SELECT * FROM family_members WHERE name LIKE '%' || :q || '%' ORDER BY name COLLATE NOCASE LIMIT 30") suspend fun searchMembers(q: String): List<FamilyMemberEntity>
    @Insert suspend fun insertMember(m: FamilyMemberEntity): Long
    @Update suspend fun updateMember(m: FamilyMemberEntity)
    @Query("DELETE FROM family_members WHERE id = :id") suspend fun deleteMember(id: Long)

    @Query("SELECT * FROM occasions ORDER BY title COLLATE NOCASE") fun observeOccasions(): Flow<List<OccasionEntity>>
    @Query("SELECT * FROM occasions") suspend fun occasions(): List<OccasionEntity>
    @Query("SELECT * FROM occasions WHERE id = :id") suspend fun occasion(id: Long): OccasionEntity?
    @Insert suspend fun insertOccasion(o: OccasionEntity): Long
    @Update suspend fun updateOccasion(o: OccasionEntity)
    @Query("DELETE FROM occasions WHERE id = :id") suspend fun deleteOccasion(id: Long)

    @Query("SELECT * FROM gift_ideas WHERE (:memberId IS NULL OR memberId = :memberId) AND (:occasionId IS NULL OR occasionId = :occasionId) ORDER BY isBought, id")
    fun observeGifts(memberId: Long?, occasionId: Long?): Flow<List<GiftIdeaEntity>>
    @Query("SELECT * FROM gift_ideas WHERE id = :id") suspend fun gift(id: Long): GiftIdeaEntity?
    @Insert suspend fun insertGift(g: GiftIdeaEntity): Long
    @Update suspend fun updateGift(g: GiftIdeaEntity)
    @Query("DELETE FROM gift_ideas WHERE id = :id") suspend fun deleteGift(id: Long)
}
