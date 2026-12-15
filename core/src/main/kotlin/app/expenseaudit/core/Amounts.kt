package app.expenseaudit.core

import java.math.RoundingMode
import kotlin.math.abs

/** An amount read from a statement: absolute paise, whether it was written as negative, and any Dr/Cr marker. */
data class RawAmount(val paise: Long, val negative: Boolean, val marker: Direction?)

object Amounts {
    private val currency = Regex("(?i)(₹|inr|rs\\.?)")

    /**
     * Reads amounts the way Indian statements write them:
     * "1,23,456.78", "₹500", "Rs. 500", "INR 500.50", "(250.00)", "-250", "250.00 Dr", "250 CR".
     * Returns null for blanks and things that aren't numbers.
     */
    fun parse(raw: String?): RawAmount? {
        var s = raw?.trim() ?: return null
        if (s.isEmpty()) return null
        var negative = false
        var marker: Direction? = null
        val upper = s.uppercase()
        if (upper.endsWith("DR")) { marker = Direction.DEBIT; s = s.dropLast(2) }
        else if (upper.endsWith("CR")) { marker = Direction.CREDIT; s = s.dropLast(2) }
        s = s.trim().trimEnd('.').trim()
        if (s.startsWith("(") && s.endsWith(")")) { negative = true; s = s.substring(1, s.length - 1) }
        s = s.replace(currency, "").replace(",", "").replace(" ", "").trim()
        if (s.startsWith("-")) { negative = true; s = s.drop(1) } else if (s.startsWith("+")) s = s.drop(1)
        if (s.isEmpty()) return null
        val value = s.toBigDecimalOrNull() ?: return null
        val paise = value.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact()
        return RawAmount(abs(paise), negative, marker)
    }

    /** Parses a rupee amount typed by hand, such as "249.50", into paise. */
    fun rupeesToPaise(text: String): Long? = parse(text)?.takeIf { !it.negative && it.paise > 0 }?.paise

    /** Formats paise with Indian digit grouping: 12345678 -> "₹1,23,456.78". */
    fun format(paise: Long, showPaise: Boolean = true): String {
        val sign = if (paise < 0) "-" else ""
        val a = abs(paise)
        val rupees = (a / 100).toString()
        val grouped = if (rupees.length <= 3) rupees else {
            var rest = rupees.dropLast(3)
            val parts = ArrayDeque<String>()
            while (rest.length > 2) { parts.addFirst(rest.takeLast(2)); rest = rest.dropLast(2) }
            if (rest.isNotEmpty()) parts.addFirst(rest)
            parts.joinToString(",") + "," + rupees.takeLast(3)
        }
        val tail = if (showPaise) "." + (a % 100).toString().padStart(2, '0') else ""
        return "$sign₹$grouped$tail"
    }
}
