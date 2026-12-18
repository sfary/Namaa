package com.sfary.namaa.notes

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sfary.namaa.data.db.entity.NoteKind
import com.sfary.namaa.data.db.entity.OwnerType
import com.sfary.namaa.data.repo.NoteFilter
import com.sfary.namaa.data.repo.NoteQuery
import com.sfary.namaa.data.repo.NotesRepository
import com.sfary.namaa.testing.TestNamaaApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** AT-003: create, edit, search, organise and delete notes. */
@RunWith(AndroidJUnit4::class)
@Config(application = TestNamaaApp::class)
class NotesRepositoryTest {
    private val container = ApplicationProvider.getApplicationContext<TestNamaaApp>().testContainer
    private val repo: NotesRepository = container.notesRepository
    private suspend fun list(q: NoteQuery = NoteQuery()) = repo.observeList(q).first()

    @Test fun createEditSearchDelete() = runBlocking {
        val id = repo.create("Car savings plan", "Save **500** each month for the new car")
        repo.create("Groceries", "- [ ] milk\n- [ ] bread")
        assertEquals(2, list().size)

        repo.saveContent(id, "Car savings plan 2027", "Updated: save 600 each month")
        assertEquals("Car savings plan 2027", repo.get(id)!!.title)
        assertTrue(repo.get(id)!!.updatedAt >= repo.get(id)!!.createdAt)

        // Full-text search: prefix matching on title and body, multiple words must all match.
        assertEquals(listOf(id), list(NoteQuery(search = "sav")).map { it.id })
        assertEquals(listOf(id), list(NoteQuery(search = "car 600")).map { it.id })
        assertEquals(1, list(NoteQuery(search = "milk")).size)
        assertTrue(list(NoteQuery(search = "500")).isEmpty()) // old body text no longer indexed
        assertTrue(list(NoteQuery(search = "\"; DROP TABLE notes; --")).isEmpty()) // safe query building

        repo.moveToTrash(id)
        assertEquals(1, list().size)
        assertEquals(listOf(id), list(NoteQuery(NoteFilter.TRASH)).map { it.id })
        assertTrue(list(NoteQuery(search = "car")).isEmpty())
        repo.restore(id)
        assertEquals(2, list().size)

        repo.moveToTrash(id)
        repo.deletePermanently(id)
        assertNull(repo.get(id))
        assertTrue(list(NoteQuery(NoteFilter.TRASH)).isEmpty())
    }

    @Test fun arabicSearch() = runBlocking {
        val id = repo.create("خطة الادخار", "ادخار مبلغ شهري لشراء سيارة")
        repo.create("قائمة التسوق", "حليب وخبز")
        assertEquals(listOf(id), list(NoteQuery(search = "سيار")).map { it.id })
        assertEquals(listOf(id), list(NoteQuery(search = "خطة")).map { it.id })
    }

    @Test fun pinArchiveFoldersTagsAndFilters() = runBlocking {
        val a = repo.create("A", "a"); val b = repo.create("B", "b"); val c = repo.create("C", "c")
        repo.setPinned(b, true)
        assertEquals(b, list().first().id) // pinned first
        assertEquals(listOf(b), list(NoteQuery(NoteFilter.PINNED)).map { it.id })

        repo.setArchived(c, true)
        assertEquals(setOf(a, b), list().map { it.id }.toSet())
        assertEquals(listOf(c), list(NoteQuery(NoteFilter.ARCHIVE)).map { it.id })

        val folder = repo.createFolder("Work")
        repo.setFolder(a, folder)
        assertEquals(listOf(a), list(NoteQuery(folderId = folder)).map { it.id })
        repo.deleteFolder(folder)
        assertNull(repo.get(a)!!.folderId) // note survives folder deletion

        repo.addTag(a, "#Finance"); repo.addTag(b, "finance") // case-insensitive, same tag
        val tags = repo.observeTags().first()
        assertEquals(1, tags.size)
        assertEquals(2, tags.single().noteCount)
        assertEquals(setOf(a, b), list(NoteQuery(tagId = tags.single().id)).map { it.id }.toSet())
        assertEquals("Finance", list().first { it.id == a }.tags)
        repo.removeTag(a, tags.single().id)
        assertEquals(listOf(b), list(NoteQuery(tagId = tags.single().id)).map { it.id })

        repo.setCategory(b, "  Ideas ")
        assertEquals(listOf("Ideas"), repo.observeCategories().first())
    }

    @Test fun journalIsOnePerDay() = runBlocking {
        val d = LocalDate.of(2026, 12, 18)
        val j1 = repo.journalFor(d)
        val j2 = repo.journalFor(d)
        assertEquals(j1, j2)
        assertNotEquals(j1, repo.journalFor(d.plusDays(1)))
        assertEquals(NoteKind.JOURNAL, repo.get(j1)!!.kind)
        assertEquals(2, list(NoteQuery(NoteFilter.JOURNAL)).size)
    }

    @Test fun attachmentsAndLinksAreRemovedWithTheNote() = runBlocking {
        val note = repo.create("With file", "")
        val other = repo.create("Other", "")
        val bytes = "receipt-bytes".toByteArray()
        val attId = container.attachmentRepository.add(OwnerType.NOTE, note, "receipt.pdf", "application/pdf", bytes.inputStream())
        assertArrayEquals(bytes, container.attachmentRepository.readBytes(attId))
        assertEquals(1, list().first { it.id == note }.attachmentCount)

        container.linkRepository.link(OwnerType.NOTE, note, OwnerType.NOTE, other)
        assertEquals(listOf("With file"), container.linkRepository.observeLinked(OwnerType.NOTE, other).first().map { it.title })

        val storedFiles = container.attachmentStore.storedNames().size
        repo.deletePermanently(note)
        assertEquals(storedFiles - 1, container.attachmentStore.storedNames().size)
        assertTrue(container.linkRepository.observeLinked(OwnerType.NOTE, other).first().isEmpty())
    }

    @Test fun ftsQueryBuilder() {
        assertNull(NotesRepository.ftsQuery("   "))
        assertEquals("\"car*\" \"plan*\"", NotesRepository.ftsQuery(" car, plan! "))
        assertEquals("\"سيارة*\"", NotesRepository.ftsQuery("سيارة؟"))
    }
}
