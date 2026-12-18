package com.sfary.namaa.domain.export

/** RFC 4180 CSV with a UTF-8 BOM so spreadsheet apps show Arabic text correctly. */
object Csv {
    const val BOM = "\uFEFF"

    fun field(v: String?): String {
        val s = v ?: ""
        val needsQuotes = s.any { it == ',' || it == '"' || it == '\n' || it == '\r' } || s.startsWith(" ") || s.endsWith(" ")
        // Neutralise spreadsheet formula injection (=, +, -, @ at the start of text).
        val safe = if (s.isNotEmpty() && s[0] in "=+-@" && s.toBigDecimalOrNull() == null) "'$s" else s
        return if (needsQuotes || safe != s) "\"" + safe.replace("\"", "\"\"") + "\"" else s
    }

    fun row(values: List<String?>): String = values.joinToString(",") { field(it) }

    fun document(header: List<String>, rows: List<List<String?>>): String =
        BOM + (listOf(row(header)) + rows.map { row(it) }).joinToString("\r\n") + "\r\n"
}
