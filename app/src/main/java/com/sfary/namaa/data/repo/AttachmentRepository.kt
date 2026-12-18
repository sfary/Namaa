package com.sfary.namaa.data.repo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.sfary.namaa.attachments.AttachmentStore
import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.db.NamaaDatabase
import com.sfary.namaa.data.db.entity.AttachmentEntity
import com.sfary.namaa.data.db.entity.OwnerType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream

class AttachmentRepository(
    private val context: Context,
    private val dbProvider: () -> NamaaDatabase,
    private val store: AttachmentStore,
    private val time: TimeProvider,
) {
    private val dao get() = dbProvider().attachmentDao()
    private val openDir get() = File(context.cacheDir, "open")

    fun observe(type: OwnerType, id: Long): Flow<List<AttachmentEntity>> = dao.observeFor(type, id)
    fun observeTotalSize(): Flow<Long> = dao.observeTotalSize()
    fun observeCount(): Flow<Int> = dao.observeCount()

    /** Copies the document at [uri] into encrypted storage and records it. */
    suspend fun addFromUri(type: OwnerType, ownerId: Long, uri: Uri): Long = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var name = "file"
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.let { name = it }
        }
        val mime = resolver.getType(uri) ?: guessMime(name)
        val input = resolver.openInputStream(uri) ?: error("Cannot read $uri")
        input.use { add(type, ownerId, name, mime, it) }
    }

    suspend fun add(type: OwnerType, ownerId: Long, displayName: String, mime: String, input: InputStream): Long = withContext(Dispatchers.IO) {
        val stored = store.write(input)
        try {
            dao.insert(
                AttachmentEntity(
                    ownerType = type, ownerId = ownerId, displayName = displayName.take(200), mimeType = mime,
                    sizeBytes = stored.sizeBytes, storedName = stored.storedName, sha256 = stored.sha256, createdAt = time.nowMillis(),
                ),
            )
        } catch (e: Exception) {
            store.delete(stored.storedName)
            throw e
        }
    }

    suspend fun delete(id: Long) = withContext(Dispatchers.IO) {
        val a = dao.get(id) ?: return@withContext
        dao.delete(id)
        store.delete(a.storedName)
    }

    suspend fun deleteAllFor(type: OwnerType, ownerId: Long) = withContext(Dispatchers.IO) {
        dao.listFor(type, ownerId).forEach { delete(it.id) }
    }

    suspend fun readBytes(id: Long): ByteArray = withContext(Dispatchers.IO) {
        val a = dao.get(id) ?: error("Attachment $id not found")
        store.readBytes(a.storedName)
    }

    /** Decrypts into the short-lived share cache and returns a content URI another app can view. */
    suspend fun shareableUri(id: Long): Pair<Uri, String> = withContext(Dispatchers.IO) {
        val a = dao.get(id) ?: error("Attachment $id not found")
        val safeName = a.displayName.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "file" }
        val target = File(File(openDir, a.id.toString()), safeName)
        store.decryptTo(a.storedName, target, a.sha256)
        FileProvider.getUriForFile(context, context.packageName + ".files", target) to a.mimeType
    }

    /** Small in-memory thumbnail for images (never written to disk unencrypted). */
    suspend fun thumbnail(a: AttachmentEntity, maxPx: Int = 256): Bitmap? = withContext(Dispatchers.IO) {
        if (!a.mimeType.startsWith("image/") || a.sizeBytes > 30L * 1024 * 1024) return@withContext null
        runCatching {
            val bytes = store.readBytes(a.storedName)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= maxPx && bounds.outHeight / (sample * 2) >= maxPx) sample *= 2
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
    }

    /** Removes decrypted copies handed to other apps. Called on start and when the app goes to background. */
    fun clearOpenCache() { openDir.deleteRecursively() }

    fun bytesOnDisk(): Long = store.bytesOnDisk()

    companion object {
        fun guessMime(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
            "pdf" -> "application/pdf"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "heic" -> "image/heic"
            "txt" -> "text/plain"
            "doc" -> "application/msword"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "xls" -> "application/vnd.ms-excel"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            else -> "application/octet-stream"
        }
    }
}
