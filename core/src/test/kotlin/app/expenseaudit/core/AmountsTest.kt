package app.expenseaudit.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AmountsTest {
    @Test fun readsIndianFormats() {
        assertEquals(RawAmount(12345678, false, null), Amounts.parse("1,23,456.78"))
        assertEquals(RawAmount(50000, false, null), Amounts.parse("₹500"))
        assertEquals(RawAmount(50050, false, null), Amounts.parse("Rs. 500.50"))
        assertEquals(RawAmount(25000, true, null), Amounts.parse("(250.00)"))
        assertEquals(RawAmount(25000, true, null), Amounts.parse("-250"))
        assertEquals(RawAmount(25000, false, Direction.DEBIT), Amounts.parse("250.00 Dr"))
        assertEquals(RawAmount(25000, false, Direction.CREDIT), Amounts.parse("250 CR"))
        assertEquals(RawAmount(100, false, null), Amounts.parse("INR 1"))
        assertNull(Amounts.parse(""))
        assertNull(Amounts.parse("abc"))
    }

    @Test fun formatsWithIndianGrouping() {
        assertEquals("₹1,23,456.78", Amounts.format(12345678))
        assertEquals("₹999.00", Amounts.format(99900))
        assertEquals("₹1,00,00,000.00", Amounts.format(1_00_00_000_00))
        assertEquals("-₹5.05", Amounts.format(-505))
    }

    @Test fun typedRupees() {
        assertEquals(24950, Amounts.rupeesToPaise("249.50"))
        assertNull(Amounts.rupeesToPaise("-5"))
        assertNull(Amounts.rupeesToPaise("0"))
    }
}
