package com.sfary.namaa.data.repo

import androidx.room.withTransaction
import com.sfary.namaa.R
import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.db.NamaaDatabase
import com.sfary.namaa.data.db.dao.FolderWithCount
import com.sfary.namaa.data.db.dao.NoteListItem
import com.sfary.namaa.data.db.dao.TagWithCount
import com.sfary.namaa.data.db.entity.FolderEntity
import com.sfary.namaa.data.db.entity.NoteEntity
import com.sfary.namaa.data.db.entity.NoteKind
import com.sfary.namaa.data.db.entity.NoteTagEntity
import com.sfary.namaa.data.db.entity.OwnerType
import com.sfary.namaa.data.db.entity.TagEntity
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

enum class NoteFilter { ALL, JOURNAL, PINNED, ARCHIVE, TRASH }

data class NoteQuery(
    val filter: NoteFilter = NoteFilter.ALL,
    val folderId: Long? = null,
    val tagId: Long? = null,
    val search: String = "",
)

class NotesRepository(
    private val dbProvider: () -> NamaaDatabase,
    private val attachments: AttachmentRepository,
    private val links: LinkRepository,
    private val time: TimeProvider,
) {
    private val db get() = dbProvider()
    private val dao get() = db.noteDao()

    fun observeList(q: NoteQuery): Flow<List<NoteListItem>> = dao.observeList(
        trash = q.filter == NoteFilter.TRASH,
        archived = q.filter == NoteFilter.ARCHIVE,
        kind = if (q.filter == NoteFilter.JOURNAL) NoteKind.JOURNAL else null,
        pinnedOnly = q.filter == NoteFilter.PINNED,
        folderId = q.folderId,
        tagId = q.tagId,
        match = ftsQuery(q.search),
    )

    fun observe(id: Long): Flow<NoteEntity?> = dao.observe(id)
    suspend fun get(id: Long): NoteEntity? = dao.get(id)
    fun observeFolders(): Flow<List<FolderWithCount>> = dao.observeFolders()
    fun observeTags(): Flow<List<TagWithCount>> = dao.observeTags()
    fun observeTagsOf(noteId: Long): Flow<List<TagEntity>> = dao.observeTagsOf(noteId)
    fun observeCategories(): Flow<List<String>> = dao.observeCategories()
    fun observeActiveCount(): Flow<Int> = dao.observeActiveCount()

    suspend fun create(
        title: String,
        body: String,
        kind: NoteKind = NoteKind.NOTE,
        journalDate: LocalDate? = null,
        folderId: Long? = null,
    ): Long {
        val now = time.nowMillis()
        return dao.insert(
            NoteEntity(
                title = title, body = body, kind = kind,
                journalDate = if (kind == NoteKind.JOURNAL) journalDate ?: time.today() else null,
                folderId = folderId, createdAt = now, updatedAt = now,
            ),
        )
    }

    /** Returns the journal entry for [date], creating an empty one if needed. */
    suspend fun journalFor(date: LocalDate): Long = db.withTransaction {
        dao.journalFor(date)?.id ?: create(title = "", body = "", kind = NoteKind.JOURNAL, journalDate = date)
    }

    /** Autosave entry point: writes the latest title and body. */
    suspend fun saveContent(id: Long, title: String, body: String) {
        dao.updateContent(id, title, body, time.nowMillis())
    }

    suspend fun setPinned(id: Long, pinned: Boolean) = dao.setPinned(id, pinned, time.nowMillis())
    suspend fun setArchived(id: Long, archived: Boolean) = dao.setArchived(id, archived, time.nowMillis())
    suspend fun moveToTrash(id: Long) = dao.setDeletedAt(id, time.nowMillis())
    suspend fun restore(id: Long) = dao.setDeletedAt(id, null)
    suspend fun setFolder(id: Long, folderId: Long?) = dao.setFolder(id, folderId, time.nowMillis())
    suspend fun setCategory(id: Long, category: String?) = dao.setCategory(id, category?.trim()?.ifBlank { null }, time.nowMillis())

    /** Permanent deletion: removes attachments (and their encrypted files) and links too. */
    suspend fun deletePermanently(id: Long) {
        attachments.deleteAllFor(OwnerType.NOTE, id)
        db.withTransaction {
            links.removeAllFor(OwnerType.NOTE, id)
            dao.delete(id)
        }
    }

    suspend fun emptyTrash(): Int {
        val ids = dao.trashedIds()
        ids.forEach { deletePermanently(it) }
        return ids.size
    }

    // Folders
    suspend fun createFolder(name: String): Long {
        val n = name.trim()
        if (n.isEmpty()) throw ValidationException(R.string.error_required)
        return dao.insertFolder(FolderEntity(name = n, createdAt = time.nowMillis()))
    }
    suspend fun renameFolder(id: Long, name: String) {
        val n = name.trim()
        if (n.isEmpty()) throw ValidationException(R.string.error_required)
        dao.renameFolder(id, n)
    }
    suspend fun deleteFolder(id: Long) = dao.deleteFolder(id) // notes keep existing (folderId → NULL)

    // Tags
    suspend fun addTag(noteId: Long, rawName: String) {
        val name = rawName.trim().removePrefix("#").trim()
        if (name.isEmpty()) return
        db.withTransaction {
            val tagId = dao.findTag(name)?.id ?: dao.insertTag(TagEntity(name = name))
            dao.addNoteTag(NoteTagEntity(noteId, tagId))
        }
    }
    suspend fun removeTag(noteId: Long, tagId: Long) = dao.removeNoteTag(noteId, tagId)
    suspend fun renameTag(id: Long, name: String) {
        val n = name.trim()
        if (n.isEmpty()) throw ValidationException(R.string.error_required)
        dao.renameTag(id, n)
    }
    suspend fun deleteTag(id: Long) = dao.deleteTag(id)

    companion object {
        /**
         * Turns free text into a safe FTS4 query: every word must match as a prefix
         * ("bud rep" → `"bud*" "rep*"`; in FTS4 the prefix star goes inside the quotes).
         * Returns null for blank input.
         */
        fun ftsQuery(input: String): String? {
            val tokens = input.split(Regex("[\\s\\p{Punct}،؛؟]+")).map { it.replace("\"", "") }.filter { it.isNotBlank() }
            if (tokens.isEmpty()) return null
            return tokens.take(8).joinToString(" ") { "\"$it*\"" }
        }
    }
}
