package com.sfary.namaa.backup

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import com.sfary.namaa.AppContainer
import com.sfary.namaa.BuildConfig
import com.sfary.namaa.data.db.NamaaDatabase
import com.sfary.namaa.data.db.dao.MetaDao
import com.sfary.namaa.domain.backup.BackupContainer
import com.sfary.namaa.domain.backup.BackupException
import com.sfary.namaa.domain.crypto.Hashing
import com.sfary.namaa.domain.crypto.HashingOutputStream
import com.sfary.namaa.domain.crypto.IntegrityException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.util.Properties
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupResult(val sizeBytes: Long, val sha256: String, val counts: Map<String, Long>, val attachments: Int, val createdAt: Long)

/** What a verified backup contains, shown before the user confirms the restore. */
data class RestorePreview(
    val createdAt: Long,
    val appVersion: String,
    val schemaVersion: Int,
    val counts: Map<String, Long>,
    val attachments: Int,
    internal val workDir: File,
)

class RestoreFailedException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Creates and restores encrypted backups. Nothing is reported as done until it has been
 * verified: a new backup is decrypted and checked again after it is written, and a restore keeps
 * a safety copy of the current data that is put back automatically if anything fails.
 *
 * ZIP payload: `manifest.properties`, `database/namaa.db` (plaintext SQLite), `attachments/<name>`
 * (plaintext; re-encrypted with this device's keys on restore).
 */
class BackupManager(
    private val context: Context,
    private val container: AppContainer,
    private val exporter: DatabaseExporter,
    private val iterations: Int = BackupContainer.DEFAULT_ITERATIONS,
) {
    private val work get() = File(context.cacheDir, "backup-work")

    suspend fun createBackup(password: CharArray, destination: Uri, onProgress: (Float) -> Unit = {}): BackupResult = withContext(Dispatchers.IO) {
        require(password.size >= BackupContainer.MIN_PASSWORD)
        work.deleteRecursively(); work.mkdirs()
        val temp = File(work, "backup.namaabak")
        try {
            val result = writeBackup(password, temp, onProgress)
            onProgress(0.8f)
            verifyBackupFile(temp, password) // decrypt everything again and check every hash
            onProgress(0.9f)
            // Copy to the user's chosen location and confirm the copy is byte-identical.
            context.contentResolver.openOutputStream(destination, "wt")!!.use { out -> temp.inputStream().use { it.copyTo(out) } }
            val copied = context.contentResolver.openInputStream(destination)!!.use { Hashing.sha256Hex(it) }
            if (copied != result.sha256) throw IntegrityException("The saved copy does not match the backup")
            container.settingsRepository.update { it.copy(lastBackupAt = result.createdAt) }
            onProgress(1f)
            result
        } finally {
            work.deleteRecursively()
        }
    }

    /** Writes a backup to [target] (also used by tests). */
    internal suspend fun writeBackup(password: CharArray, target: File, onProgress: (Float) -> Unit = {}): BackupResult = withContext(Dispatchers.IO) {
        work.mkdirs()
        val dbPlain = File(work, "export.db")
        val db = container.database
        val counts = db.metaDao().counts()
        exporter.exportPlaintext(db, dbPlain)
        onProgress(0.2f)
        val attachments = db.attachmentDao().all()
        val createdAt = container.time.nowMillis()
        val hashes = linkedMapOf<String, Pair<String, Long>>()
        val fileHash = HashingOutputStream(target.outputStream().buffered())
        BackupContainer.create(fileHash, password, createdAt, BuildConfig.VERSION_NAME, NamaaDatabase.SCHEMA_VERSION, iterations).use { enc ->
            ZipOutputStream(enc).use { zip ->
                fun entry(name: String, writer: (java.io.OutputStream) -> Unit) {
                    zip.putNextEntry(ZipEntry(name))
                    val h = HashingOutputStream(NonClosing(zip))
                    writer(h)
                    h.flush()
                    hashes[name] = h.hex() to h.count
                    zip.closeEntry()
                }
                entry(DB_ENTRY) { out -> dbPlain.inputStream().use { it.copyTo(out) } }
                attachments.forEachIndexed { i, a ->
                    entry(ATT_PREFIX + a.storedName) { out -> container.attachmentStore.read(a.storedName, out) }
                    onProgress(0.2f + 0.5f * (i + 1) / attachments.size.coerceAtLeast(1))
                }
                val manifest = Properties().apply {
                    setProperty("format", "1"); setProperty("createdAt", createdAt.toString())
                    setProperty("appVersion", BuildConfig.VERSION_NAME); setProperty("versionCode", BuildConfig.VERSION_CODE.toString())
                    setProperty("schemaVersion", NamaaDatabase.SCHEMA_VERSION.toString()); setProperty("attachments", attachments.size.toString())
                    counts.forEach { (t, n) -> setProperty("count.$t", n.toString()) }
                    hashes.forEach { (name, h) -> setProperty("sha256.$name", h.first); setProperty("size.$name", h.second.toString()) }
                }
                zip.putNextEntry(ZipEntry(MANIFEST))
                manifest.store(NonClosing(zip), "Tadbeer Life backup manifest")
                zip.closeEntry()
            }
        }
        dbPlain.delete()
        BackupResult(target.length(), fileHash.hex(), counts, attachments.size, createdAt)
    }

    /**
     * Decrypts [file] completely, checks every entry against the manifest and checks the database.
     * Throws BackupException / IntegrityException on any problem. Returns the extracted preview.
     */
    internal fun verifyBackupFile(file: File, password: CharArray, extractTo: File? = null): RestorePreview {
        val dir = extractTo ?: File(work, "verify").also { it.deleteRecursively(); it.mkdirs() }
        dir.mkdirs()
        val (header, stream) = file.inputStream().buffered().let { BackupContainer.open(it, password) }
        val actual = mutableMapOf<String, Pair<String, Long>>()
        var manifest: Properties? = null
        stream.use { s ->
            ZipInputStream(s).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    val name = e.name
                    if (name.contains("..") || name.startsWith("/")) throw IntegrityException("Unsafe entry name in backup")
                    if (name == MANIFEST) { manifest = Properties().apply { load(NonClosingInput(zip)) }; continue }
                    val out = when {
                        name == DB_ENTRY -> File(dir, "namaa.db")
                        name.startsWith(ATT_PREFIX) -> File(File(dir, "attachments").apply { mkdirs() }, name.removePrefix(ATT_PREFIX))
                        else -> null
                    }
                    val h = HashingOutputStream(out?.outputStream()?.buffered() ?: DiscardingOutputStream)
                    h.use { zip.copyTo(it) }
                    actual[name] = h.hex() to h.count
                }
            }
        }
        val m = manifest ?: throw IntegrityException("The backup has no manifest")
        val expected = m.stringPropertyNames().filter { it.startsWith("sha256.") }.associate { it.removePrefix("sha256.") to (m.getProperty(it) to m.getProperty("size." + it.removePrefix("sha256.")).toLong()) }
        if (expected != actual) throw IntegrityException("Backup contents do not match their checksums")
        if (DB_ENTRY !in expected) throw IntegrityException("The backup has no database")
        val schema = m.getProperty("schemaVersion")?.toIntOrNull() ?: throw IntegrityException("Unknown schema version")
        if (schema > NamaaDatabase.SCHEMA_VERSION) throw BackupException.UnsupportedVersion(schema)
        checkDatabase(File(dir, "namaa.db"), schema)
        val counts = m.stringPropertyNames().filter { it.startsWith("count.") }.associate { it.removePrefix("count.") to m.getProperty(it).toLong() }
        return RestorePreview(header.createdAt, header.appVersion, schema, counts, m.getProperty("attachments")?.toIntOrNull() ?: 0, dir)
    }

    private fun checkDatabase(dbFile: File, schema: Int) {
        val db = SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
        try {
            val ok = db.rawQuery("PRAGMA integrity_check", null).use { it.moveToFirst(); it.getString(0) }
            if (ok != "ok") throw IntegrityException("The backed-up database is damaged: $ok")
            val version = db.rawQuery("PRAGMA user_version", null).use { it.moveToFirst(); it.getInt(0) }
            if (version != schema) throw IntegrityException("Database version does not match the manifest")
        } finally { db.close() }
    }

    /** Step 1 of a restore: copy, decrypt and fully verify the backup. Current data is untouched. */
    suspend fun prepareRestore(source: Uri, password: CharArray): RestorePreview = withContext(Dispatchers.IO) {
        work.deleteRecursively(); work.mkdirs()
        val copy = File(work, "restore.namaabak")
        context.contentResolver.openInputStream(source)!!.use { input -> copy.outputStream().use { input.copyTo(it) } }
        prepareRestoreFromFile(copy, password)
    }

    internal fun prepareRestoreFromFile(file: File, password: CharArray): RestorePreview {
        val dir = File(work, "restore").also { it.deleteRecursively(); it.mkdirs() }
        return try {
            verifyBackupFile(file, password, dir)
        } catch (e: Exception) {
            dir.deleteRecursively(); throw e
        } finally {
            file.delete()
        }
    }

    /**
     * Step 2: replaces all current data with the verified backup. Current files are moved to a
     * safety folder first and restored automatically if anything fails.
     */
    suspend fun applyRestore(preview: RestorePreview): Map<String, Long> = withContext(Dispatchers.IO) {
        val dbFile = container.databaseFile()
        val attDir = File(context.filesDir, "attachments")
        val safety = File(context.filesDir, "restore-safety").also { it.deleteRecursively(); it.mkdirs() }
        val dbFiles = listOf(dbFile, File(dbFile.path + "-wal"), File(dbFile.path + "-shm"), File(dbFile.path + "-journal"))
        runCatching { container.alarmScheduler.cancelAll() }
        container.closeDatabase()
        // 1. Safety copy (move, so nothing is duplicated on disk).
        dbFiles.filter { it.exists() }.forEach { check(it.renameTo(File(safety, it.name))) { "Could not secure ${it.name}" } }
        if (attDir.exists()) check(attDir.renameTo(File(safety, "attachments"))) { "Could not secure attachments" }
        try {
            // 2. Install the database and attachments from the backup.
            dbFile.parentFile?.mkdirs()
            exporter.importPlaintext(File(preview.workDir, "namaa.db"), dbFile)
            attDir.mkdirs()
            File(preview.workDir, "attachments").listFiles()?.forEach { f -> f.inputStream().use { container.attachmentStore.writeAs(f.name, it) } }
            // 3. Open through Room (runs migrations for older backups) and confirm the data is readable.
            val counts = container.database.metaDao().counts()
            val expected = preview.counts.filterKeys { it in MetaDao.COUNTED_TABLES }
            expected.forEach { (t, n) -> if (counts[t] != n) throw RestoreFailedException("Restored $t count ${counts[t]} does not match $n") }
            safety.deleteRecursively()
            preview.workDir.deleteRecursively()
            runCatching { container.reminderSync.syncNow() }
            counts
        } catch (e: Exception) {
            // 4. Roll back to the data that was there before.
            container.closeDatabase()
            dbFiles.forEach { it.delete() }
            attDir.deleteRecursively()
            safety.listFiles()?.forEach { f -> f.renameTo(File(if (f.name == "attachments") context.filesDir else dbFile.parentFile, f.name)) }
            safety.deleteRecursively()
            runCatching { container.database.metaDao().counts() }
            throw RestoreFailedException("Restore failed; your previous data was kept", e)
        }
    }

    fun discard(preview: RestorePreview) { preview.workDir.deleteRecursively() }

    private class NonClosing(out: java.io.OutputStream) : java.io.FilterOutputStream(out) {
        override fun write(b: ByteArray, off: Int, len: Int) = out.write(b, off, len)
        override fun close() = flush()
    }
    /** Counts/hashes entries we do not keep (OutputStream.nullOutputStream needs API 33). */
    private object DiscardingOutputStream : java.io.OutputStream() {
        override fun write(b: Int) {}
        override fun write(b: ByteArray, off: Int, len: Int) {}
    }
    private class NonClosingInput(input: InputStream) : java.io.FilterInputStream(input) { override fun close() {} }

    companion object {
        const val MANIFEST = "manifest.properties"
        const val DB_ENTRY = "database/namaa.db"
        const val ATT_PREFIX = "attachments/"
        const val MIME = "application/octet-stream"
        fun suggestedName(now: java.time.LocalDateTime) = "tadbeer-backup-" + now.toString().take(16).replace(":", "").replace("T", "-") + ".tadbeerbak"
    }
}
