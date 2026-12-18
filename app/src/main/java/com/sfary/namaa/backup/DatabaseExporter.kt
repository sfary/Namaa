package com.sfary.namaa.backup

import androidx.sqlite.db.SupportSQLiteDatabase
import com.sfary.namaa.data.db.NamaaDatabase
import java.io.File

/** Moves the database between its on-device form and the plaintext SQLite file stored inside backups. */
interface DatabaseExporter {
    /** Writes a consistent plaintext snapshot of [db] to [target]. */
    fun exportPlaintext(db: NamaaDatabase, target: File)
    /** Creates the device database file [target] from a plaintext SQLite file. */
    fun importPlaintext(source: File, target: File)
}

private fun SupportSQLiteDatabase.userVersion(): Int = query("PRAGMA user_version").use { it.moveToFirst(); it.getInt(0) }

/** SQLCipher database (production): uses sqlcipher_export to decrypt into / encrypt from a plaintext file. */
class SqlCipherExporter(private val passphrase: () -> ByteArray) : DatabaseExporter {
    override fun exportPlaintext(db: NamaaDatabase, target: File) {
        target.delete()
        val sql = db.openHelper.writableDatabase
        sql.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() }
        val version = sql.userVersion()
        sql.execSQL("ATTACH DATABASE ? AS plaintext KEY ''", arrayOf(target.absolutePath))
        try {
            sql.query("SELECT sqlcipher_export('plaintext')").use { it.moveToFirst() }
            sql.execSQL("PRAGMA plaintext.user_version = $version")
        } finally {
            sql.execSQL("DETACH DATABASE plaintext")
        }
    }

    override fun importPlaintext(source: File, target: File) {
        target.delete()
        System.loadLibrary("sqlcipher")
        val key = passphrase()
        val db = net.zetetic.database.sqlcipher.SQLiteDatabase.openDatabase(
            target.absolutePath, key, null,
            net.zetetic.database.sqlcipher.SQLiteDatabase.OPEN_READWRITE or net.zetetic.database.sqlcipher.SQLiteDatabase.CREATE_IF_NECESSARY, null, null,
        )
        try {
            db.execSQL("ATTACH DATABASE ? AS plaintext KEY ''", arrayOf(source.absolutePath))
            val version = db.rawQuery("PRAGMA plaintext.user_version", emptyArray<String>()).use { it.moveToFirst(); it.getInt(0) }
            db.rawQuery("SELECT sqlcipher_export('main', 'plaintext')", emptyArray<String>()).use { it.moveToFirst() }
            db.execSQL("PRAGMA main.user_version = $version")
            db.execSQL("DETACH DATABASE plaintext")
        } finally {
            db.close()
            key.fill(0)
        }
    }
}

/** Unencrypted database (JVM tests only). */
class PlainExporter : DatabaseExporter {
    override fun exportPlaintext(db: NamaaDatabase, target: File) {
        target.delete()
        val sql = db.openHelper.writableDatabase
        sql.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() }
        sql.execSQL("VACUUM INTO ?", arrayOf(target.absolutePath))
    }

    override fun importPlaintext(source: File, target: File) {
        target.delete()
        source.copyTo(target)
    }
}
