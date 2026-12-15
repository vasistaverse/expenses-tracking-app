package app.expenseaudit.core

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

enum class Severity { INFO, WARNING, ALERT }

enum class FindingType {
    LARGE_TRANSACTION, POSSIBLE_DUPLICATE, BUDGET_NEAR, BUDGET_EXCEEDED,
    CATEGORY_SPIKE, FEES_CHARGED, UNCATEGORISED, STALE_ACCOUNT, NOTHING_LOGGED_TODAY,
}

/**
 * One thing the audit wants you to look at. [key] is stable for the same issue,
 * so the app can notify about it once and not every day.
 */
data class Finding(
    val key: String,
    val type: FindingType,
    val severity: Severity,
    val title: String,
    val detail: String,
    val txnIds: List<Long> = emptyList(),
)

data class AuditSettings(
    val largeTxnPaise: Long = 10_000_00,          // ₹10,000
    val budgetWarnPercent: Int = 80,
    val spikeFactor: Double = 1.5,
    val spikeMinPaise: Long = 2_000_00,           // ₹2,000 over the usual before it counts
    val staleAfterDays: Long = 35,                // about one statement cycle
    val duplicateWindowDays: Long = 1,
    val lookbackDays: Long = 30,
    val remindIfNothingLoggedToday: Boolean = true,
)

data class AuditInput(
    val today: LocalDate,
    val txns: List<Txn>,
    val budgets: List<Budget>,
    val accounts: List<AccountInfo>,
    val categoryNames: Map<Long, String>,
    /** Categories that aren't spending (transfers, investments, card bill payments, income). */
    val nonSpendCategoryIds: Set<Long>,
    val feesCategoryId: Long?,
)

class AuditEngine(private val s: AuditSettings = AuditSettings()) {

    fun run(input: AuditInput): List<Finding> = buildList {
        addAll(largeTransactions(input))
        addAll(possibleDuplicates(input))
        addAll(budgets(input))
        addAll(categorySpikes(input))
        addAll(fees(input))
        addAll(uncategorised(input))
        addAll(staleAccounts(input))
        nothingLoggedToday(input)?.let(::add)
    }.sortedByDescending { it.severity }

    private fun recentDebits(input: AuditInput) =
        input.txns.filter { it.direction == Direction.DEBIT && ChronoUnit.DAYS.between(it.date, input.today) in 0..s.lookbackDays }

    private fun isSpend(t: Txn, input: AuditInput) =
        t.direction == Direction.DEBIT && (t.categoryId == null || t.categoryId !in input.nonSpendCategoryIds)

    private fun largeTransactions(input: AuditInput) = recentDebits(input)
        .filter { it.amountPaise >= s.largeTxnPaise && isSpend(it, input) }
        .map {
            Finding("large:${it.id}", FindingType.LARGE_TRANSACTION, Severity.WARNING,
                "Large spend of ${Amounts.format(it.amountPaise)}",
                "${it.date}: ${it.description}", listOf(it.id))
        }

    private fun possibleDuplicates(input: AuditInput): List<Finding> {
        val debits = recentDebits(input).sortedBy { it.date }
        val out = mutableListOf<Finding>()
        for (i in debits.indices) for (j in i + 1 until debits.size) {
            val a = debits[i]; val b = debits[j]
            if (ChronoUnit.DAYS.between(a.date, b.date) > s.duplicateWindowDays) break
            if (a.accountId != b.accountId || a.amountPaise != b.amountPaise) continue
            if (similar(a.description, b.description) || a.source != b.source) {
                val (lo, hi) = listOf(a.id, b.id).sorted()
                out += Finding("dup:$lo:$hi", FindingType.POSSIBLE_DUPLICATE, Severity.WARNING,
                    "Possible double entry of ${Amounts.format(a.amountPaise)}",
                    "${a.date} \"${a.description}\" and ${b.date} \"${b.description}\"", listOf(lo, hi))
            }
        }
        return out
    }

    private fun similar(x: String, y: String): Boolean {
        val a = meaningfulTokens(x); val b = meaningfulTokens(y)
        if (a.isEmpty() || b.isEmpty()) return a == b
        return a.intersect(b).size.toDouble() / a.union(b).size >= 0.5
    }

    private fun monthSpend(input: AuditInput, month: YearMonth, categoryId: Long?): Long =
        input.txns.filter { isSpend(it, input) && YearMonth.from(it.date) == month && (categoryId == null || it.categoryId == categoryId) }
            .sumOf { it.amountPaise }

    private fun budgets(input: AuditInput): List<Finding> {
        val month = YearMonth.from(input.today)
        return input.budgets.filter { it.monthlyLimitPaise > 0 }.mapNotNull { b ->
            val spent = monthSpend(input, month, b.categoryId)
            val name = b.categoryId?.let { input.categoryNames[it] } ?: "All spending"
            val pct = spent * 100 / b.monthlyLimitPaise
            when {
                spent > b.monthlyLimitPaise -> Finding("budget:${b.categoryId ?: 0}:$month:over", FindingType.BUDGET_EXCEEDED, Severity.ALERT,
                    "$name is over budget", "${Amounts.format(spent)} spent of ${Amounts.format(b.monthlyLimitPaise)} this month")
                pct >= s.budgetWarnPercent -> Finding("budget:${b.categoryId ?: 0}:$month:near", FindingType.BUDGET_NEAR, Severity.WARNING,
                    "$name has used $pct% of its budget", "${Amounts.format(spent)} spent of ${Amounts.format(b.monthlyLimitPaise)} this month")
                else -> null
            }
        }
    }

    /** This month's spend in a category is well above the average of the three months before it. */
    private fun categorySpikes(input: AuditInput): List<Finding> {
        val month = YearMonth.from(input.today)
        val previous = (1L..3L).map { month.minusMonths(it) }
        val cats = input.txns.filter { isSpend(it, input) && it.categoryId != null }.mapNotNull { it.categoryId }.toSet()
        return cats.mapNotNull { cat ->
            val history = previous.map { monthSpend(input, it, cat) }
            if (history.count { it > 0 } < 2) return@mapNotNull null
            val avg = history.sum() / 3
            val now = monthSpend(input, month, cat)
            if (now >= avg * s.spikeFactor && now - avg >= s.spikeMinPaise) {
                val name = input.categoryNames[cat] ?: "A category"
                Finding("spike:$cat:$month", FindingType.CATEGORY_SPIKE, Severity.WARNING,
                    "$name spending is higher than usual",
                    "${Amounts.format(now)} so far this month, against about ${Amounts.format(avg)} a month before")
            } else null
        }
    }

    private fun fees(input: AuditInput): List<Finding> {
        val feeCat = input.feesCategoryId ?: return emptyList()
        return recentDebits(input).filter { it.categoryId == feeCat }.map {
            Finding("fee:${it.id}", FindingType.FEES_CHARGED, Severity.WARNING,
                "Charge of ${Amounts.format(it.amountPaise)}", "${it.date}: ${it.description}", listOf(it.id))
        }
    }

    private fun uncategorised(input: AuditInput): List<Finding> {
        val month = YearMonth.from(input.today)
        val list = input.txns.filter { it.direction == Direction.DEBIT && it.categoryId == null && YearMonth.from(it.date) == month }
        if (list.isEmpty()) return emptyList()
        return listOf(Finding("uncat:$month", FindingType.UNCATEGORISED, Severity.INFO,
            "${list.size} spends this month have no category", "Give them a category so budgets and trends stay accurate", list.map { it.id }))
    }

    private fun staleAccounts(input: AuditInput) = input.accounts
        .filter { it.kind == AccountKind.BANK || it.kind == AccountKind.CREDIT_CARD }
        .filter { it.lastImportOn == null || ChronoUnit.DAYS.between(it.lastImportOn, input.today) > s.staleAfterDays }
        .map {
            Finding("stale:${it.id}:${it.lastImportOn ?: "never"}", FindingType.STALE_ACCOUNT, Severity.WARNING,
                "Time to import ${it.name}",
                if (it.lastImportOn == null) "No statement has been imported for this account yet"
                else "The last statement was imported on ${it.lastImportOn}")
        }

    private fun nothingLoggedToday(input: AuditInput): Finding? {
        if (!s.remindIfNothingLoggedToday) return null
        if (input.txns.any { it.source == TxnSource.MANUAL && it.date == input.today }) return null
        return Finding("today:${input.today}", FindingType.NOTHING_LOGGED_TODAY, Severity.INFO,
            "Nothing logged today", "Add any cash or UPI spends from today while you remember them")
    }
}
