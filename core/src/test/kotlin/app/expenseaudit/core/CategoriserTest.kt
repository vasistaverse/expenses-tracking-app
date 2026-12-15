package app.expenseaudit.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CategoriserTest {
    private val ids = DefaultData.categories.withIndex().associate { (i, n) -> n to (i + 1L) }
    private val c = Categoriser(DefaultData.keywords.flatMap { (cat, kws) -> kws.map { CategoryRule(it, ids.getValue(cat)) } })

    @Test fun matchesWordStarts() {
        assertEquals(ids["Food & Dining"], c.categorise("UPI-SWIGGY-SWIGGY@ICICI-634512345678"))
        assertEquals(ids["Shopping"], c.categorise("AMAZONPAY INDIA"))
        assertEquals(ids["Cash Withdrawal"], c.categorise("ATW-512345XXXXXX1234-S1AW0001"))
        assertEquals(ids["Bills & Utilities"], c.categorise("BillDesk TSSPDCL electricity"))
    }

    @Test fun exactWordKeywordsDontMatchLongerWords() {
        assertNull(c.categorise("EMIRATES SKYCARGO"))
        assertNull(c.categorise("Third Wave Coffee"))
        assertEquals(ids["EMI & Loans"], c.categorise("EMI 12 of 24"))
    }

    @Test fun priorityWins() {
        val custom = Categoriser(listOf(CategoryRule("amazon", 1), CategoryRule("amazon prime", 2), CategoryRule("amazon", 3, priority = 5)))
        assertEquals(3, custom.categorise("Amazon Prime membership"))
    }
}
