package app.expenseaudit.core

import java.security.MessageDigest
import java.time.LocalDate

/**
 * A stable id for an imported row, so importing the same statement twice adds nothing.
 * Identical rows inside one file (two same-priced coffees with the same narration)
 * get an occurrence number so both are kept.
 */
object Fingerprint {
    fun of(accountId: Long, date: LocalDate, amountPaise: Long, direction: Direction, description: String, occurrence: Int = 0): String {
        val base = "$accountId|$date|$amountPaise|$direction|${normalizeWords(description).trim()}|$occurrence"
        val digest = MessageDigest.getInstance("SHA-256").digest(base.toByteArray())
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    fun forRows(accountId: Long, rows: List<ParsedRow>): List<String> {
        val seen = HashMap<String, Int>()
        return rows.map { r ->
            val key = "${r.date}|${r.amountPaise}|${r.direction}|${normalizeWords(r.description)}"
            val n = seen.merge(key, 1, Int::plus)!! - 1
            of(accountId, r.date, r.amountPaise, r.direction, r.description, n)
        }
    }
}
