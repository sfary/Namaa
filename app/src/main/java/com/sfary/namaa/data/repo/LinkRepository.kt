package com.sfary.namaa.data.repo

import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.db.NamaaDatabase
import com.sfary.namaa.data.db.entity.LinkEntity
import com.sfary.namaa.data.db.entity.OwnerType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapLatest

/** A linked item ready for display: its type, id and current title. */
data class LinkedItem(val type: OwnerType, val id: Long, val title: String)

/**
 * Generic links between any two records (e.g. a note linked to a goal). Titles are resolved
 * live, so renamed items show their new name and deleted items disappear.
 */
class LinkRepository(private val dbProvider: () -> NamaaDatabase, private val time: TimeProvider) {
    private val db get() = dbProvider()

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeLinked(type: OwnerType, id: Long): Flow<List<LinkedItem>> =
        db.linkDao().observeLinked(type, id).mapLatest { refs -> refs.mapNotNull { resolve(it.type, it.id) }.sortedBy { it.type.ordinal } }

    suspend fun link(aType: OwnerType, aId: Long, bType: OwnerType, bId: Long) {
        if (aType == bType && aId == bId) return
        db.linkDao().insert(LinkEntity(fromType = aType, fromId = aId, toType = bType, toId = bId, createdAt = time.nowMillis()))
    }

    suspend fun unlink(aType: OwnerType, aId: Long, bType: OwnerType, bId: Long) = db.linkDao().delete(aType, aId, bType, bId)

    suspend fun removeAllFor(type: OwnerType, id: Long) = db.linkDao().deleteAllFor(type, id)

    /** Searches link targets of [type] by title. */
    suspend fun search(type: OwnerType, query: String): List<LinkedItem> = LinkTargets.search(db, type, query.trim())

    suspend fun resolve(type: OwnerType, id: Long): LinkedItem? = LinkTargets.title(db, type, id)?.let { LinkedItem(type, id, it) }
}

/** Which record types can be link targets, and how to find their titles. Extended as modules are added. */
object LinkTargets {
    val supported: List<OwnerType> = listOf(OwnerType.NOTE)

    suspend fun title(db: NamaaDatabase, type: OwnerType, id: Long): String? = when (type) {
        OwnerType.NOTE -> db.noteDao().get(id)?.takeIf { it.deletedAt == null }?.let { it.title.ifBlank { "#${it.id}" } }
        else -> null
    }

    suspend fun search(db: NamaaDatabase, type: OwnerType, q: String): List<LinkedItem> = when (type) {
        OwnerType.NOTE -> db.noteDao().searchTitles(q).map { LinkedItem(OwnerType.NOTE, it.id, it.title.ifBlank { "#${it.id}" }) }
        else -> emptyList()
    }
}
