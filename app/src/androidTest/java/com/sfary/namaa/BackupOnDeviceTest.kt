package com.sfary.namaa

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sfary.namaa.data.db.entity.AccountEntity
import com.sfary.namaa.data.db.entity.AccountType
import com.sfary.namaa.data.db.entity.OwnerType
import com.sfary.namaa.data.db.entity.TxType
import com.sfary.namaa.data.repo.NoteQuery
import com.sfary.namaa.data.repo.TransactionInput
import com.sfary.namaa.domain.backup.BackupException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

/** AT-017 / AT-018 / AT-019 on a real device: SQLCipher export/import and Keystore attachments. */
@RunWith(AndroidJUnit4::class)
class BackupOnDeviceTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val c get() = (context.applicationContext as NamaaApp).container

    @Test fun backupAndRestoreThroughSqlCipher() = runBlocking {
        val marker = "backup-${System.nanoTime()}"
        val note = c.notesRepository.create(marker, "مرحبا")
        val bytes = ByteArray(90_000) { (it % 241).toByte() }
        c.attachmentRepository.add(OwnerType.NOTE, note, "a.bin", "application/octet-stream", bytes.inputStream())
        val acc = c.financeRepository.saveAccount(AccountEntity(name = marker, type = AccountType.CASH, currency = "USD", openingBalanceMinor = 10_000, createdAt = 0, updatedAt = 0))
        c.financeRepository.saveTransaction(TransactionInput(type = TxType.EXPENSE, amountMinor = 1_234, accountId = acc, date = LocalDate.now()))
        val countsBefore = c.database.metaDao().counts()

        val file = File(context.cacheDir, "device.namaabak")
        val result = c.backupManager.writeBackup("device-pass-123".toCharArray(), file)
        assertEquals(countsBefore, result.counts)
        try { c.backupManager.prepareRestoreFromFile(file.copyTo(File(context.cacheDir, "copy.namaabak"), true), "nope-nope".toCharArray()); throw AssertionError() }
        catch (e: BackupException.WrongPassword) { }

        c.notesRepository.deletePermanently(note)
        val preview = c.backupManager.prepareRestoreFromFile(file, "device-pass-123".toCharArray())
        c.backupManager.applyRestore(preview)

        assertEquals(countsBefore, c.database.metaDao().counts())
        assertEquals(listOf(note), c.notesRepository.observeList(NoteQuery(search = marker)).first().map { it.id })
        assertEquals(8_766L, c.financeRepository.accounts().first { it.account.name == marker }.balance)
        val att = c.database.attachmentDao().all().first { it.ownerId == note && it.ownerType == OwnerType.NOTE }
        assertArrayEquals(bytes, c.attachmentRepository.readBytes(att.id))
        // The restored database is encrypted again on disk.
        val header = c.databaseFile().inputStream().use { s -> ByteArray(16).also { s.read(it) } }
        assertFalse(String(header, Charsets.US_ASCII).startsWith("SQLite format 3"))
        assertTrue(File(context.filesDir, "restore-safety").listFiles().isNullOrEmpty())
    }
}
