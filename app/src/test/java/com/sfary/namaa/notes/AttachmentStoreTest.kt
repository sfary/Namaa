package com.sfary.namaa.notes

import com.sfary.namaa.attachments.AttachmentStore
import com.sfary.namaa.domain.crypto.Hashing
import com.sfary.namaa.domain.crypto.IntegrityException
import com.sfary.namaa.testing.FakeSecretWrapper
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.Random

/** AT-016 (storage part) / AT-019: attachments are encrypted at rest and verified on read. */
class AttachmentStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun storesEncryptedAndReadsBackExactly() {
        val store = AttachmentStore(tmp.newFolder("att"), FakeSecretWrapper())
        val plain = ("PASSPORT NUMBER 123456789 " + "x".repeat(200_000)).toByteArray()
        val stored = store.write(plain.inputStream())
        assertEquals(plain.size.toLong(), stored.sizeBytes)
        assertEquals(Hashing.sha256Hex(plain), stored.sha256)
        val onDisk = store.file(stored.storedName).readBytes()
        assertFalse("plaintext must not appear on disk", String(onDisk, Charsets.ISO_8859_1).contains("PASSPORT"))
        assertTrue(onDisk.size > plain.size)
        assertArrayEquals(plain, store.readBytes(stored.storedName))
    }

    @Test fun detectsTamperingAndChecksumMismatch() {
        val dir = tmp.newFolder("att")
        val store = AttachmentStore(dir, FakeSecretWrapper())
        val bytes = ByteArray(5000).also { Random(1).nextBytes(it) }
        val stored = store.write(bytes.inputStream())
        val f = store.file(stored.storedName)
        val raw = f.readBytes(); raw[raw.size - 30] = (raw[raw.size - 30].toInt() xor 1).toByte(); f.writeBytes(raw)
        assertThrows(IntegrityException::class.java) { store.readBytes(stored.storedName) }

        val good = store.write(bytes.inputStream())
        assertThrows(IntegrityException::class.java) { store.decryptTo(good.storedName, tmp.newFile("out"), "0".repeat(64)) }
    }

    @Test fun eachFileUsesItsOwnKey() {
        val store = AttachmentStore(tmp.newFolder("att"), FakeSecretWrapper())
        val a = store.write("same".toByteArray().inputStream())
        val b = store.write("same".toByteArray().inputStream())
        assertFalse(store.file(a.storedName).readBytes().contentEquals(store.file(b.storedName).readBytes()))
        assertEquals(2, store.storedNames().size)
        store.delete(a.storedName)
        assertEquals(listOf(b.storedName), store.storedNames())
    }

    @Test fun rejectsPathTraversalNames() {
        val store = AttachmentStore(tmp.newFolder("att"), FakeSecretWrapper())
        assertThrows(IllegalArgumentException::class.java) { store.file("../db.key") }
    }
}
