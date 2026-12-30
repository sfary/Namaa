package com.sfary.namaa.backup

import android.content.Context
import android.net.Uri
import com.sfary.namaa.data.db.NamaaDatabase
import com.sfary.namaa.domain.export.Csv
import com.sfary.namaa.domain.money.MoneyParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class ExportKind(val fileName: String, val mime: String) {
    TRANSACTIONS("tadbeer-transactions.csv", "text/csv"),
    TASKS("tadbeer-tasks.csv", "text/csv"),
    NOTES("tadbeer-notes.zip", "application/zip"),
}

/** Plain, readable exports for use in other apps. These files are NOT encrypted. */
class DataExporter(private val context: Context, private val db: () -> NamaaDatabase) {

    suspend fun export(kind: ExportKind, destination: Uri, categoryName: (String?, String?) -> String): Int = withContext(Dispatchers.IO) {
        val out = context.contentResolver.openOutputStream(destination, "wt") ?: error("Cannot write export")
        out.use { stream ->
            when (kind) {
                ExportKind.TRANSACTIONS -> {
                    val rows = db().financeDao().observeTransactions().first()
                    stream.write(Csv.document(
                        listOf("date", "type", "amount", "currency", "account", "to_account", "received_amount", "category", "description", "payment_method"),
                        rows.map { r ->
                            listOf(r.date.toString(), r.type.name, MoneyParser.toEditable(r.amountMinor, r.currency), r.currency, r.accountName, r.toAccountName,
                                r.toAmountMinor?.let { MoneyParser.toEditable(it, r.toCurrency ?: r.currency) }, if (r.categoryId == null) "" else categoryName(r.categoryKey, r.categoryName),
                                r.description, r.paymentMethod.name)
                        },
                    ).toByteArray(Charsets.UTF_8))
                    rows.size
                }
                ExportKind.TASKS -> {
                    val rows = db().planningDao().observeTasks(done = null).first()
                    stream.write(Csv.document(
                        listOf("title", "done", "due_date", "priority", "category", "goal", "project", "repeat", "notes"),
                        rows.map { r -> listOf(r.task.title, r.task.isDone.toString(), r.task.dueDate?.toString(), r.task.priority.name, r.task.category, r.goalTitle, r.projectName, r.task.repeatFreq.name, r.task.notes) },
                    ).toByteArray(Charsets.UTF_8))
                    rows.size
                }
                ExportKind.NOTES -> {
                    val dao = db().noteDao()
                    val list = dao.observeList(trash = false, archived = false, kind = null, pinnedOnly = false, folderId = null, tagId = null, match = null, limit = 100_000).first() +
                        dao.observeList(trash = false, archived = true, kind = null, pinnedOnly = false, folderId = null, tagId = null, match = null, limit = 100_000).first()
                    val used = mutableSetOf<String>()
                    ZipOutputStream(stream).use { zip ->
                        list.forEach { item ->
                            val n = dao.get(item.id) ?: return@forEach
                            val base = (n.title.ifBlank { n.journalDate?.toString() ?: "note-${n.id}" }).replace(Regex("[\\\\/:*?\"<>|]"), "_").take(80)
                            var name = "$base.md"; var i = 2
                            while (!used.add(name)) name = "$base ($i).md".also { i++ }
                            zip.putNextEntry(ZipEntry(name))
                            zip.write(("# " + n.title.ifBlank { base } + "\n\n" + n.body + "\n").toByteArray(Charsets.UTF_8))
                            zip.closeEntry()
                        }
                    }
                    list.size
                }
            }
        }
    }
}
