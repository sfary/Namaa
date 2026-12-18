package com.sfary.namaa.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sfary.namaa.data.db.entity.ActivityEntity
import com.sfary.namaa.data.db.entity.AttachmentEntity
import com.sfary.namaa.data.db.entity.LinkEntity
import com.sfary.namaa.data.db.entity.OwnerType
import kotlinx.coroutines.flow.Flow

@Dao
interface AttachmentDao {
    @Query("SELECT * FROM attachments WHERE ownerType = :type AND ownerId = :id ORDER BY createdAt")
    fun observeFor(type: OwnerType, id: Long): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments WHERE ownerType = :type AND ownerId = :id")
    suspend fun listFor(type: OwnerType, id: Long): List<AttachmentEntity>

    @Query("SELECT * FROM attachments WHERE id = :id") suspend fun get(id: Long): AttachmentEntity?
    @Query("SELECT * FROM attachments") suspend fun all(): List<AttachmentEntity>
    @Insert suspend fun insert(a: AttachmentEntity): Long
    @Query("DELETE FROM attachments WHERE id = :id") suspend fun delete(id: Long)
    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM attachments") fun observeTotalSize(): Flow<Long>
    @Query("SELECT COUNT(*) FROM attachments") fun observeCount(): Flow<Int>
}

@Dao
interface LinkDao {
    /** Links in both directions, normalised so that the "other" side is returned. */
    @Query(
        """
        SELECT toType AS type, toId AS id FROM links WHERE fromType = :type AND fromId = :id
        UNION
        SELECT fromType AS type, fromId AS id FROM links WHERE toType = :type AND toId = :id
        """,
    )
    fun observeLinked(type: OwnerType, id: Long): Flow<List<LinkRef>>

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insert(link: LinkEntity): Long

    @Query("DELETE FROM links WHERE (fromType = :aType AND fromId = :aId AND toType = :bType AND toId = :bId) OR (fromType = :bType AND fromId = :bId AND toType = :aType AND toId = :aId)")
    suspend fun delete(aType: OwnerType, aId: Long, bType: OwnerType, bId: Long)

    @Query("DELETE FROM links WHERE (fromType = :type AND fromId = :id) OR (toType = :type AND toId = :id)")
    suspend fun deleteAllFor(type: OwnerType, id: Long)
}

data class LinkRef(val type: OwnerType, val id: Long)

@Dao
interface ActivityDao {
    @Insert suspend fun insert(a: ActivityEntity)
    @Query("SELECT * FROM activity_log WHERE ownerType = :type AND ownerId = :id ORDER BY at DESC, id DESC")
    fun observeFor(type: OwnerType, id: Long): Flow<List<ActivityEntity>>
    @Query("DELETE FROM activity_log WHERE ownerType = :type AND ownerId = :id")
    suspend fun deleteFor(type: OwnerType, id: Long)
}
