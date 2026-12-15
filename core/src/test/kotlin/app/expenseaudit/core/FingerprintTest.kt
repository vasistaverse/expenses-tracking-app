package app.expenseaudit.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class FingerprintTest {
    @Test fun sameFileTwiceGivesSameIds_identicalRowsKeptApart() {
        val d = LocalDate.of(2026, 12, 1)
        val rows = listOf(
            ParsedRow(2, d, 15000, Direction.DEBIT, "Coffee"),
            ParsedRow(3, d, 15000, Direction.DEBIT, "Coffee"),
        )
        val a = Fingerprint.forRows(1, rows)
        val b = Fingerprint.forRows(1, rows)
        assertEquals(a, b)
        assertNotEquals(a[0], a[1])
        assertNotEquals(a, Fingerprint.forRows(2, rows))
    }
}
