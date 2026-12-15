package app.expenseaudit.core

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.util.Locale

/** How to read a single signed amount column when there is no Dr/Cr marker. */
enum class SingleAmountSign {
    /** Bank style: negative numbers are money out. */
    NEGATIVE_IS_DEBIT,
    /** Card style: plain numbers are spends; refunds and payments carry "Cr" or a minus. */
    POSITIVE_IS_DEBIT,
}

/** Which column holds what, counted from 0. Either [amount] or [debit]/[credit] is set. */
data class ColumnMapping(
    val headerRow: Int,
    val date: Int,
    val description: Int,
    val amount: Int? = null,
    val debit: Int? = null,
    val credit: Int? = null,
    val drCr: Int? = null,
    val datePattern: String? = null,
    val singleAmountSign: SingleAmountSign = SingleAmountSign.NEGATIVE_IS_DEBIT,
)

data class ParsedRow(val line: Int, val date: LocalDate, val amountPaise: Long, val direction: Direction, val description: String)
data class RowError(val line: Int, val reason: String)
data class ParseResult(val rows: List<ParsedRow>, val errors: List<RowError>, val skippedLines: Int)

/**
 * Reads a bank or card statement exported as CSV.
 * Column names differ by bank, so [detect] looks for the usual Indian headers
 * (HDFC "Narration / Withdrawal Amt.", SBI "Txn Date / Debit / Credit",
 * ICICI "Transaction Remarks / Withdrawal Amount (INR )", card "Transaction Details / Amount").
 */
object StatementParser {
    private val dateHeaders = listOf("txn date", "transaction date", "tran date", "date", "trans date", "posting date", "value date", "value dt")
    private val descHeaders = listOf("narration", "description", "transaction remarks", "transaction details", "particulars", "details", "remarks", "merchant", "transaction description")
    private val debitHeaders = listOf("withdrawal amt", "withdrawal amount inr", "withdrawal amount", "withdrawals", "withdrawal", "debit amount", "debit amt", "debit", "dr amount")
    private val creditHeaders = listOf("deposit amt", "deposit amount inr", "deposit amount", "deposits", "deposit", "credit amount", "credit amt", "credit", "cr amount")
    private val amountHeaders = listOf("amount", "amount inr", "amount in rs", "amount rs", "transaction amount", "txn amount", "amt")
    private val drCrHeaders = listOf("dr cr", "cr dr", "debit credit", "type", "txn type", "transaction type")

    private fun header(s: String) = s.lowercase().replace(Regex("[^a-z ]+"), " ").trim().replace(Regex("\\s+"), " ")

    private fun findCol(cells: List<String>, candidates: List<String>, exactOnly: Boolean = false, exclude: Set<Int> = emptySet()): Int? {
        for (c in candidates) cells.indices.firstOrNull { it !in exclude && cells[it] == c }?.let { return it }
        if (exactOnly) return null
        for (c in candidates) cells.indices.firstOrNull { it !in exclude && " ${cells[it]} ".contains(" $c ") }?.let { return it }
        return null
    }

    /** Finds the header row and guesses the column mapping. Returns null when it can't tell. */
    fun detect(table: List<List<String>>, singleAmountSign: SingleAmountSign = SingleAmountSign.NEGATIVE_IS_DEBIT): ColumnMapping? {
        for ((idx, row) in table.take(60).withIndex()) {
            val cells = row.map(::header)
            val date = findCol(cells, dateHeaders) ?: continue
            val desc = findCol(cells, descHeaders, exclude = setOf(date)) ?: continue
            val used = setOf(date, desc)
            val drCr = findCol(cells, drCrHeaders, exactOnly = true, exclude = used)
            val taken = used + setOfNotNull(drCr)
            val debit = findCol(cells, debitHeaders, exclude = taken)
            val credit = findCol(cells, creditHeaders, exclude = taken + setOfNotNull(debit))
            if (debit != null && credit != null) return ColumnMapping(idx, date, desc, debit = debit, credit = credit, drCr = drCr, singleAmountSign = singleAmountSign)
            val amount = findCol(cells, amountHeaders, exclude = taken) ?: debit ?: credit ?: continue
            return ColumnMapping(idx, date, desc, amount = amount, drCr = drCr, singleAmountSign = singleAmountSign)
        }
        return null
    }

    fun parse(table: List<List<String>>, m: ColumnMapping): ParseResult {
        val rows = mutableListOf<ParsedRow>()
        val errors = mutableListOf<RowError>()
        var skipped = 0
        val fixedFormat = m.datePattern?.let { formatter(it) }
        for (i in (m.headerRow + 1) until table.size) {
            val r = table[i]
            val line = i + 1
            fun cell(idx: Int?) = idx?.let { r.getOrNull(it) }.orEmpty()
            val dateText = cell(m.date)
            val date = if (fixedFormat != null) Dates.parseWith(dateText, fixedFormat) else Dates.parse(dateText)
            val amount = resolveAmount(m, ::cell)
            if (date == null) {
                // Footers, opening balance lines and blank rows have no date: skip them quietly.
                if (amount == null || dateText.isBlank()) skipped++ else errors += RowError(line, "Couldn't read the date \"$dateText\"")
                continue
            }
            if (amount == null) { skipped++; continue }
            val desc = cell(m.description).replace(Regex("\\s+"), " ").trim()
            rows += ParsedRow(line, date, amount.first, amount.second, desc.ifEmpty { "(no description)" })
        }
        return ParseResult(rows, errors, skipped)
    }

    private fun resolveAmount(m: ColumnMapping, cell: (Int?) -> String): Pair<Long, Direction>? {
        if (m.debit != null || m.credit != null) {
            val d = Amounts.parse(cell(m.debit))?.paise ?: 0
            val c = Amounts.parse(cell(m.credit))?.paise ?: 0
            return when {
                d > 0 -> d to Direction.DEBIT
                c > 0 -> c to Direction.CREDIT
                else -> null
            }
        }
        val raw = Amounts.parse(cell(m.amount)) ?: return null
        if (raw.paise == 0L) return null
        val typeCell = cell(m.drCr).trim().uppercase()
        val dir = when {
            typeCell.startsWith("D") -> Direction.DEBIT
            typeCell.startsWith("C") -> Direction.CREDIT
            raw.marker != null -> raw.marker
            m.singleAmountSign == SingleAmountSign.NEGATIVE_IS_DEBIT -> if (raw.negative) Direction.DEBIT else Direction.CREDIT
            else -> if (raw.negative) Direction.CREDIT else Direction.DEBIT
        }
        return raw.paise to dir
    }

    private fun formatter(pattern: String): DateTimeFormatter =
        DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(pattern).toFormatter(Locale.ENGLISH)
}

/** Day-first date reading, as Indian statements write dates. Month-first dates need an explicit pattern. */
object Dates {
    private val patterns = listOf(
        "dd/MM/yyyy", "dd/MM/yy", "d/M/yyyy", "d/M/yy", "dd-MM-yyyy", "dd-MM-yy", "d-M-yyyy",
        "dd-MMM-yyyy", "dd-MMM-yy", "d-MMM-yyyy", "dd MMM yyyy", "dd MMM yy", "d MMM yyyy", "dd MMM, yyyy",
        "dd.MM.yyyy", "dd.MM.yy", "yyyy-MM-dd", "dd/MMM/yyyy", "MMM dd, yyyy", "dd-MMMM-yyyy", "dd MMMM yyyy",
    ).map { DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(it).toFormatter(Locale.ENGLISH) }

    private val timeSuffix = Regex("[ T]+\\d{1,2}:\\d{2}(:\\d{2})?(\\.\\d+)?\\s*([AaPp][Mm])?\\s*$")

    fun parse(text: String): LocalDate? {
        val t = text.trim().replace(timeSuffix, "").trim()
        if (t.isEmpty()) return null
        for (f in patterns) parseWith(t, f)?.let { return it }
        return null
    }

    fun parseWith(text: String, f: DateTimeFormatter): LocalDate? =
        runCatching { LocalDate.parse(text.trim(), f) }.getOrNull()
}
