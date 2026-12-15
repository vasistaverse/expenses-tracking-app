package app.expenseaudit.core

import java.time.LocalDate

/** Money moving out of an account is a DEBIT; money coming in is a CREDIT. */
enum class Direction { DEBIT, CREDIT }

enum class AccountKind { BANK, CREDIT_CARD, CASH, WALLET }

/** How a transaction got into the app. */
enum class TxnSource { MANUAL, CSV }

/**
 * One transaction, kept in paise so no money maths ever uses floating point.
 * [amountPaise] is always positive; [direction] carries the sign.
 */
data class Txn(
    val id: Long = 0,
    val accountId: Long,
    val date: LocalDate,
    val amountPaise: Long,
    val direction: Direction,
    val description: String,
    val categoryId: Long? = null,
    val source: TxnSource = TxnSource.MANUAL,
)

/** A monthly limit for one category, or for all spending when [categoryId] is null. */
data class Budget(val categoryId: Long?, val monthlyLimitPaise: Long)

/**
 * Puts a transaction in a category when its description has [keyword] at the start of a word.
 * End the keyword with a space to need the exact word (for example "emi " so "emirates" doesn't match).
 */
data class CategoryRule(val keyword: String, val categoryId: Long, val priority: Int = 0)

data class AccountInfo(val id: Long, val name: String, val kind: AccountKind, val lastImportOn: LocalDate?)
