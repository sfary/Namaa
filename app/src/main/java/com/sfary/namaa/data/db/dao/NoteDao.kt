package com.sfary.namaa.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sfary.namaa.data.db.entity.FolderEntity
import com.sfary.namaa.data.db.entity.NoteEntity
import com.sfary.namaa.data.db.entity.NoteKind
import com.sfary.namaa.data.db.entity.NoteTagEntity
import com.sfary.namaa.data.db.entity.TagEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

data class NoteListItem(
    val id: Long,
    val title: String,
    val preview: String,
    val kind: NoteKind,
    val journalDate: LocalDate?,
    val isPinned: Boolean,
    val isArchived: Boolean,
    val deletedAt: Long?,
    val createdAt: Long,
    val updatedAt: Long,
    val folderId: Long?,
    val tags: String?,
    val attachmentCount: Int,
)

data class FolderWithCount(val id: Long, val name: String, val color: Int?, val noteCount: Int)
data class TagWithCount(val id: Long, val name: String, val noteCount: Int)

@Dao
interface NoteDao {
    @Query(
        """
        SELECT n.id, n.title, substr(n.body, 1, 400) AS preview, n.kind, n.journalDate, n.isPinned, n.isArchived,
               n.deletedAt, n.createdAt, n.updatedAt, n.folderId,
               (SELECT GROUP_CONCAT(t.name, ', ') FROM note_tags nt JOIN tags t ON t.id = nt.tagId WHERE nt.noteId = n.id) AS tags,
               (SELECT COUNT(*) FROM attachments a WHERE a.ownerType = 'NOTE' AND a.ownerId = n.id) AS attachmentCount
        FROM notes n
        WHERE ((:trash = 1 AND n.deletedAt IS NOT NULL) OR (:trash = 0 AND n.deletedAt IS NULL AND n.isArchived = :archived))
          AND (:kind IS NULL OR n.kind = :kind)
          AND (:pinnedOnly = 0 OR n.isPinned = 1)
          AND (:folderId IS NULL OR n.folderId = :folderId)
          AND (:tagId IS NULL OR EXISTS (SELECT 1 FROM note_tags x WHERE x.noteId = n.id AND x.tagId = :tagId))
          AND (:match IS NULL OR n.id IN (SELECT rowid FROM notes_fts WHERE notes_fts MATCH :match))
        ORDER BY n.isPinned DESC, CASE WHEN n.kind = 'JOURNAL' AND :kind = 'JOURNAL' THEN n.journalDate END DESC, n.updatedAt DESC
        LIMIT :limit
        """,
    )
    fun observeList(
        trash: Boolean, archived: Boolean, kind: NoteKind?, pinnedOnly: Boolean, folderId: Long?, tagId: Long?,
        match: String?, limit: Int = 2000,
    ): Flow<List<NoteListItem>>

    @Query("SELECT * FROM notes WHERE id = :id")
    fun observe(id: Long): Flow<NoteEntity?>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun get(id: Long): NoteEntity?

    @Query("SELECT * FROM notes WHERE kind = 'JOURNAL' AND journalDate = :date AND deletedAt IS NULL LIMIT 1")
    suspend fun journalFor(date: LocalDate): NoteEntity?

    @Insert suspend fun insert(note: NoteEntity): Long
    @Update suspend fun update(note: NoteEntity)

    @Query("UPDATE notes SET title = :title, body = :body, updatedAt = :now WHERE id = :id")
    suspend fun updateContent(id: Long, title: String, body: String, now: Long)

    @Query("UPDATE notes SET isPinned = :pinned, updatedAt = :now WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean, now: Long)

    @Query("UPDATE notes SET isArchived = :archived, updatedAt = :now WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean, now: Long)

    @Query("UPDATE notes SET deletedAt = :deletedAt WHERE id = :id")
    suspend fun setDeletedAt(id: Long, deletedAt: Long?)

    @Query("UPDATE notes SET folderId = :folderId, updatedAt = :now WHERE id = :id")
    suspend fun setFolder(id: Long, folderId: Long?, now: Long)

    @Query("UPDATE notes SET category = :category, updatedAt = :now WHERE id = :id")
    suspend fun setCategory(id: Long, category: String?, now: Long)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT id FROM notes WHERE deletedAt IS NOT NULL")
    suspend fun trashedIds(): List<Long>

    @Query("SELECT DISTINCT category FROM notes WHERE category IS NOT NULL AND category != '' ORDER BY category")
    fun observeCategories(): Flow<List<String>>

    @Query("SELECT id, title FROM notes WHERE deletedAt IS NULL AND (:q = '' OR title LIKE '%' || :q || '%') ORDER BY updatedAt DESC LIMIT 50")
    suspend fun searchTitles(q: String): List<IdTitle>

    @Query("SELECT COUNT(*) FROM notes WHERE deletedAt IS NULL")
    fun observeActiveCount(): Flow<Int>

    // Folders
    @Query("SELECT f.id, f.name, f.color, (SELECT COUNT(*) FROM notes n WHERE n.folderId = f.id AND n.deletedAt IS NULL) AS noteCount FROM folders f ORDER BY f.name COLLATE NOCASE")
    fun observeFolders(): Flow<List<FolderWithCount>>

    @Insert suspend fun insertFolder(folder: FolderEntity): Long
    @Query("UPDATE folders SET name = :name WHERE id = :id") suspend fun renameFolder(id: Long, name: String)
    @Query("DELETE FROM folders WHERE id = :id") suspend fun deleteFolder(id: Long)

    // Tags
    @Query("SELECT t.id, t.name, (SELECT COUNT(*) FROM note_tags nt JOIN notes n ON n.id = nt.noteId WHERE nt.tagId = t.id AND n.deletedAt IS NULL) AS noteCount FROM tags t ORDER BY t.name COLLATE NOCASE")
    fun observeTags(): Flow<List<TagWithCount>>

    @Query("SELECT t.* FROM tags t JOIN note_tags nt ON nt.tagId = t.id WHERE nt.noteId = :noteId ORDER BY t.name COLLATE NOCASE")
    fun observeTagsOf(noteId: Long): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findTag(name: String): TagEntity?

    @Insert suspend fun insertTag(tag: TagEntity): Long
    @Query("UPDATE tags SET name = :name WHERE id = :id") suspend fun renameTag(id: Long, name: String)
    @Query("DELETE FROM tags WHERE id = :id") suspend fun deleteTag(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addNoteTag(ref: NoteTagEntity)
    @Query("DELETE FROM note_tags WHERE noteId = :noteId AND tagId = :tagId") suspend fun removeNoteTag(noteId: Long, tagId: Long)
}

data class IdTitle(val id: Long, val title: String)
