package app.expenseaudit.core

/** A small RFC 4180 reader: quoted fields, doubled quotes, commas and newlines inside quotes. */
object Csv {
    fun parse(text: String, delimiter: Char = detectDelimiter(text)): List<List<String>> {
        val t = text.removePrefix("﻿")
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < t.length) {
            val c = t[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < t.length && t[i + 1] == '"') { field.append('"'); i++ } else inQuotes = false
                } else field.append(c)
            } else when (c) {
                '"' -> inQuotes = true
                delimiter -> { row.add(field.toString()); field.clear() }
                '\r' -> Unit
                '\n' -> { row.add(field.toString()); field.clear(); rows.add(row); row = mutableListOf() }
                else -> field.append(c)
            }
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) { row.add(field.toString()); rows.add(row) }
        return rows.map { r -> r.map { it.trim() } }.filterNot { r -> r.all { it.isEmpty() } }
    }

    fun detectDelimiter(text: String): Char {
        val sample = text.lineSequence().take(30).joinToString("\n")
        return listOf(',', '\t', ';', '|').maxBy { d -> sample.count { it == d } }
    }
}
