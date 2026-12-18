package com.sfary.namaa.security

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sfary.namaa.backup.RestoreFailedException
import com.sfary.namaa.data.db.entity.AccountEntity
import com.sfary.namaa.data.db.entity.AccountType
import com.sfary.namaa.data.db.entity.DocumentCategory
import com.sfary.namaa.data.db.entity.DocumentEntity
import com.sfary.namaa.data.db.entity.OwnerType
import com.sfary.namaa.data.db.entity.TaskEntity
import com.sfary.namaa.data.db.entity.TxType
import com.sfary.namaa.data.repo.NoteQuery
import com.sfary.namaa.data.repo.TransactionInput
import com.sfary.namaa.domain.backup.BackupException
import com.sfary.namaa.domain.crypto.IntegrityException
import com.sfary.namaa.testing.TestNamaaApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate

/** AT-017 create & restore a backup, AT-018 reject damaged backups, rollback on failure. */
@RunWith(AndroidJUnit4::class)
@Config(application = TestNamaaApp::class)
class BackupRestoreTest {
    private val app = ApplicationProvider.getApplicationContext<TestNamaaApp>()
    private val c = app.testContainer
    private val pw = "Namaa-test-2026".toCharArray()
    private val scan = ByteArray(180_000) { (it % 253).toByte() }

    private fun seed(): Long = runBlocking {
        c.notesRepository.create("Plan", "خطة **الادخار**")
        c.notesRepository.create("Groceries", "milk")
        val acc = c.financeRepository.saveAccount(AccountEntity(name = "Bank", type = AccountType.BANK, currency = "USD", openingBalanceMinor = 100_000, createdAt = 0, updatedAt = 0))
        c.financeRepository.saveTransaction(TransactionInput(type = TxType.EXPENSE, amountMinor = 2_550, accountId = acc, date = LocalDate.of(2026, 12, 1), description = "Café"))
        c.planningRepository.saveTask(TaskEntity(title = "Renew passport", dueDate = LocalDate.of(2027, 1, 5), createdAt = 0, updatedAt = 0))
        val doc = c.vaultRepository.saveDocument(DocumentEntity(title = "Passport", category = DocumentCategory.PERSONAL_ID, isSensitive = true, createdAt = 0, updatedAt = 0))
        c.attachmentRepository.add(OwnerType.DOCUMENT, doc, "passport.jpg", "image/jpeg", scan.inputStream())
    }

    private suspend fun snapshot() = Triple(
        c.database.metaDao().counts(),
        c.financeRepository.accounts().map { it.account.name to it.balance },
        c.notesRepository.observeList(NoteQuery()).first().map { it.title }.sorted(),
    )

    @Test fun createVerifyRestoreRoundTrip() = runBlocking {
        val attId = seed()
        val before = snapshot()
        val out = File(app.cacheDir, "manual.namaabak")
        val result = c.backupManager.writeBackup(pw, out)
        assertEquals(1, result.attachments)
        assertEquals(before.first, result.counts)
        // The backup file never contains readable personal data.
        val raw = String(out.readBytes(), Charsets.ISO_8859_1)
        assertTrue(!raw.contains("Groceries") && !raw.contains("Passport") && !raw.contains("SQLite format 3"))

        // Change everything after the backup…
        c.notesRepository.deletePermanently(c.notesRepository.observeList(NoteQuery()).first().first().id)
        c.notesRepository.create("Written after backup", "x")
        c.attachmentRepository.delete(attId)

        // …then restore: data returns exactly to the backed-up state.
        val preview = c.backupManager.prepareRestoreFromFile(out, pw)
        assertEquals(before.first, preview.counts)
        val counts = c.backupManager.applyRestore(preview)
        assertEquals(before.first, counts)
        assertEquals(before, snapshot())
        val restoredAtt = c.database.attachmentDao().all().single()
        assertArrayEquals(scan, c.attachmentRepository.readBytes(restoredAtt.id))
    }

    @Test fun createBackupWritesVerifiedCopyToChosenLocation() = runBlocking {
        seed()
        val dest = File(app.filesDir, "user-chosen/backup.namaabak").apply { parentFile!!.mkdirs(); createNewFile() }
        val r = c.backupManager.createBackup(pw, Uri.fromFile(dest))
        assertTrue(dest.length() > 1000)
        assertEquals(r.sizeBytes, dest.length())
        assertNotNull(c.settingsRepository.current().lastBackupAt)
        assertTrue(File(app.cacheDir, "backup-work").listFiles().isNullOrEmpty()) // plaintext temp files removed
    }

    @Test fun damagedOrForeignBackupsAreRejectedAndDataUntouched() = runBlocking {
        seed()
        val good = File(app.cacheDir, "good.namaabak")
        c.backupManager.writeBackup(pw, good)
        val bytes = good.readBytes()
        val before = snapshot()
        fun tryRestore(data: ByteArray, password: CharArray = pw): Exception {
            val f = File(app.cacheDir, "x.namaabak").apply { writeBytes(data) }
            return try { c.backupManager.prepareRestoreFromFile(f, password); fail("should be rejected"); throw IllegalStateException() } catch (e: Exception) { e }
        }
        assertTrue(tryRestore(bytes, "wrong-password".toCharArray()) is BackupException.WrongPassword)
        assertTrue(tryRestore(bytes.copyOf().also { it[it.size / 2] = (it[it.size / 2].toInt() xor 1).toByte() }) is IntegrityException)
        val truncated = tryRestore(bytes.copyOf(bytes.size - 5000))
        assertTrue("truncated: $truncated", truncated is IntegrityException || truncated is java.io.IOException)
        assertTrue(tryRestore("not a backup at all".toByteArray()) is BackupException.NotABackup)
        assertEquals(before, snapshot()) // nothing changed
    }

    @Test fun failedRestoreRollsBackToPreviousData() = runBlocking {
        seed()
        val good = File(app.cacheDir, "good.namaabak")
        c.backupManager.writeBackup(pw, good)
        c.notesRepository.create("Kept after failure", "y")
        val before = snapshot()
        val preview = c.backupManager.prepareRestoreFromFile(good, pw)
        // Sabotage: the manifest now claims a different number of notes, so post-restore validation fails.
        val broken = preview.copy(counts = preview.counts + ("notes" to 999L))
        try { c.backupManager.applyRestore(broken); fail() } catch (e: RestoreFailedException) { }
        assertEquals(before, snapshot())
        assertEquals(1, c.database.attachmentDao().all().size)
        assertArrayEquals(scan, c.attachmentRepository.readBytes(c.database.attachmentDao().all().single().id))
    }
}
