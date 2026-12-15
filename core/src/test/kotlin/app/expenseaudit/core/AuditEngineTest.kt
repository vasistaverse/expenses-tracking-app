package app.expenseaudit.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AuditEngineTest {
    private val today = LocalDate.of(2026, 12, 15)
    private val food = 1L; private val fees = 2L; private val transfers = 3L
    private fun debit(id: Long, date: LocalDate, rupees: Long, desc: String, cat: Long? = food, source: TxnSource = TxnSource.CSV, account: Long = 1) =
        Txn(id, account, date, rupees * 100, Direction.DEBIT, desc, cat, source)

    private fun input(txns: List<Txn>, budgets: List<Budget> = emptyList(), accounts: List<AccountInfo> = emptyList()) = AuditInput(
        today, txns, budgets, accounts, mapOf(food to "Food & Dining", fees to "Fees & Charges", transfers to "Transfers"),
        nonSpendCategoryIds = setOf(transfers), feesCategoryId = fees,
    )

    private val engine = AuditEngine(AuditSettings(remindIfNothingLoggedToday = false))

    @Test fun largeSpendButNotTransfers() {
        val f = engine.run(input(listOf(debit(1, today, 15_000, "Laptop"), debit(2, today, 50_000, "Self transfer", transfers))))
        assertEquals(listOf("large:1"), f.filter { it.type == FindingType.LARGE_TRANSACTION }.map { it.key })
    }

    @Test fun manualAndImportedCopyIsFlagged() {
        val f = engine.run(input(listOf(
            debit(1, today.minusDays(1), 450, "lunch", source = TxnSource.MANUAL),
            debit(2, today, 450, "UPI-ZOMATO-634512345678"),
        )))
        assertEquals(listOf("dup:1:2"), f.filter { it.type == FindingType.POSSIBLE_DUPLICATE }.map { it.key })
    }

    @Test fun differentRefsSameMerchantFlagged_differentMerchantNot() {
        val f = engine.run(input(listOf(
            debit(1, today, 199, "UPI-SWIGGY-111111111111"),
            debit(2, today, 199, "UPI-SWIGGY-222222222222"),
            debit(3, today, 199, "UPI-BLINKIT-333333333333"),
        )))
        assertEquals(listOf("dup:1:2"), f.filter { it.type == FindingType.POSSIBLE_DUPLICATE }.map { it.key })
    }

    @Test fun budgetNearAndOver() {
        val txns = listOf(debit(1, today.withDayOfMonth(2), 8_500, "groceries"))
        val f = engine.run(input(txns, budgets = listOf(Budget(food, 10_000_00), Budget(null, 8_000_00))))
        assertTrue(f.any { it.key == "budget:1:2026-12:near" })
        assertTrue(f.any { it.key == "budget:0:2026-12:over" && it.severity == Severity.ALERT })
    }

    @Test fun spikeAgainstLastThreeMonths() {
        val txns = listOf(
            debit(1, LocalDate.of(2026, 9, 10), 3_000, "a"),
            debit(2, LocalDate.of(2026, 10, 10), 3_000, "b"),
            debit(3, LocalDate.of(2026, 11, 10), 3_000, "c"),
            debit(4, LocalDate.of(2026, 12, 3), 7_000, "d"),
        )
        assertTrue(engine.run(input(txns)).any { it.key == "spike:1:2026-12" })
    }

    @Test fun feesAndStaleAccounts() {
        val f = engine.run(input(
            listOf(debit(1, today, 590, "ANNUAL FEE", fees)),
            accounts = listOf(
                AccountInfo(1, "HDFC Savings", AccountKind.BANK, today.minusDays(40)),
                AccountInfo(2, "ICICI Card", AccountKind.CREDIT_CARD, today.minusDays(3)),
                AccountInfo(3, "Cash", AccountKind.CASH, null),
            ),
        ))
        assertTrue(f.any { it.key == "fee:1" })
        assertEquals(listOf("Time to import HDFC Savings"), f.filter { it.type == FindingType.STALE_ACCOUNT }.map { it.title })
    }

    @Test fun reminderWhenNothingLogged() {
        val f = AuditEngine().run(input(emptyList()))
        assertTrue(f.any { it.type == FindingType.NOTHING_LOGGED_TODAY })
    }
}
