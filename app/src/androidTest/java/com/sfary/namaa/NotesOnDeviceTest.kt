package com.sfary.namaa

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sfary.namaa.data.db.entity.OwnerType
import com.sfary.namaa.data.repo.NoteQuery
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Real-device checks for Phase 2: full-text search works inside the SQLCipher database,
 * notes persist across database reopen (AT-004), and attachments round-trip through the
 * Android Keystore-backed encryption (AT-016).
 */
@RunWith(AndroidJUnit4::class)
class NotesOnDeviceTest {
    private val container get() = (InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as NamaaApp).container

    @Test fun ftsPersistenceAndAttachments() = runBlocking {
        val marker = "zq" + System.nanoTime()
        val id = container.notesRepository.create("Device note $marker", "body with ملاحظة $marker")
        val bytes = ByteArray(300_000) { (it % 251).toByte() }
        val att = container.attachmentRepository.add(OwnerType.NOTE, id, "scan.pdf", "application/pdf", bytes.inputStream())

        container.closeDatabase()

        val found = container.notesRepository.observeList(NoteQuery(search = marker)).first()
        assertEquals(listOf(id), found.map { it.id })
        assertEquals(listOf(id), container.notesRepository.observeList(NoteQuery(search = "ملاحظ")).first().filter { it.id == id }.map { it.id })
        assertArrayEquals(bytes, container.attachmentRepository.readBytes(att))
        val stored = container.attachmentStore.storedNames()
        assertFalse(stored.isEmpty())

        container.notesRepository.deletePermanently(id)
        assertEquals(0, container.notesRepository.observeList(NoteQuery(search = marker)).first().size)
    }
}
