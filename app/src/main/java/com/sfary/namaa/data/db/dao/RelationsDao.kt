package com.sfary.namaa.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Lightweight id/title lists used by "related goal / project / asset" pickers across modules. */
@Dao
interface RelationsDao {
    @Query("SELECT id, title FROM goals WHERE status != 'CANCELLED' ORDER BY title COLLATE NOCASE")
    fun goals(): Flow<List<IdTitle>>

    @Query("SELECT id, name AS title FROM projects WHERE status != 'CANCELLED' ORDER BY name COLLATE NOCASE")
    fun projects(): Flow<List<IdTitle>>

    @Query("SELECT id, name AS title FROM assets WHERE isDisposed = 0 ORDER BY name COLLATE NOCASE")
    fun assets(): Flow<List<IdTitle>>
}

class RelationOptions(dao: RelationsDao) {
    val goals = dao.goals()
    val projects = dao.projects()
    val assets = dao.assets()
}

/** Title search used by the link picker. */
@Dao
interface LinkSearchDao {
    @Query("SELECT id, title FROM goals WHERE title LIKE '%' || :q || '%' ORDER BY updatedAt DESC LIMIT 50") suspend fun goals(q: String): List<IdTitle>
    @Query("SELECT id, title FROM tasks WHERE title LIKE '%' || :q || '%' ORDER BY isDone, updatedAt DESC LIMIT 50") suspend fun tasks(q: String): List<IdTitle>
    @Query("SELECT id, title FROM habits WHERE title LIKE '%' || :q || '%' ORDER BY title LIMIT 50") suspend fun habits(q: String): List<IdTitle>
    @Query("SELECT id, counterparty || CASE WHEN title != '' THEN ' · ' || title ELSE '' END AS title FROM debts WHERE counterparty LIKE '%' || :q || '%' OR title LIKE '%' || :q || '%' LIMIT 50") suspend fun debts(q: String): List<IdTitle>
    @Query("SELECT id, name AS title FROM projects WHERE name LIKE '%' || :q || '%' ORDER BY updatedAt DESC LIMIT 50") suspend fun projects(q: String): List<IdTitle>
    @Query("SELECT id, title FROM documents WHERE title LIKE '%' || :q || '%' ORDER BY updatedAt DESC LIMIT 50") suspend fun documents(q: String): List<IdTitle>
    @Query("SELECT id, name AS title FROM assets WHERE name LIKE '%' || :q || '%' ORDER BY name LIMIT 50") suspend fun assets(q: String): List<IdTitle>
    @Query("SELECT id, title FROM events WHERE title LIKE '%' || :q || '%' ORDER BY startAt DESC LIMIT 50") suspend fun events(q: String): List<IdTitle>
}
