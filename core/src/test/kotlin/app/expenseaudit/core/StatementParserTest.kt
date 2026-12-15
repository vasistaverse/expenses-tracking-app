package app.expenseaudit.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class StatementParserTest {
    private val hdfcStyle = """
        HDFC BANK Ltd.,,,,,,
        Statement of account,,,,,,
        Date,Narration,Chq./Ref.No.,Value Dt,Withdrawal Amt.,Deposit Amt.,Closing Balance
        01/12/26,UPI-SWIGGY-SWIGGY@ICICI-ICIC0DC0099-634512345678-PAYMENT,0000634512345678,01/12/26,"1,249.00",,"48,751.00"
        02/12/26,"NEFT CR-ACME SOFTWARE PVT LTD-SALARY DEC",N123,02/12/26,,"85,000.00","1,33,751.00"
        05/12/26,ATW-512345XXXXXX1234-S1AW0001-HYDERABAD,000000123456,05/12/26,"5,000.00",,"1,28,751.00"
        ,,,,,,
        STATEMENT SUMMARY :-,,,,,,
    """.trimIndent()

    @Test fun detectsAndParsesBankStatement() {
        val table = Csv.parse(hdfcStyle)
        val m = assertNotNull(StatementParser.detect(table))
        assertEquals(2, m.headerRow)
        assertEquals(1, m.description)
        assertEquals(4, m.debit); assertEquals(5, m.credit)
        val result = StatementParser.parse(table, m)
        assertEquals(3, result.rows.size)
        assertEquals(0, result.errors.size)
        val first = result.rows[0]
        assertEquals(LocalDate.of(2026, 12, 1), first.date)
        assertEquals(124900, first.amountPaise)
        assertEquals(Direction.DEBIT, first.direction)
        assertEquals(Direction.CREDIT, result.rows[1].direction)
        assertEquals(8500000, result.rows[1].amountPaise)
    }

    @Test fun cardStatementWithSingleAmountColumn() {
        val csv = """
            Date,Transaction Details,Amount (in Rs.)
            03-Dec-2026,AMAZON PAY INDIA BANGALORE,"2,499.00"
            07-Dec-2026,PAYMENT RECEIVED - THANK YOU,"15,000.00 Cr"
            09-Dec-2026 18:42:10,ZOMATO LTD GURGAON,349.50
        """.trimIndent()
        val table = Csv.parse(csv)
        val m = assertNotNull(StatementParser.detect(table, SingleAmountSign.POSITIVE_IS_DEBIT))
        assertEquals(2, m.amount)
        val rows = StatementParser.parse(table, m).rows
        assertEquals(listOf(Direction.DEBIT, Direction.CREDIT, Direction.DEBIT), rows.map { it.direction })
        assertEquals(LocalDate.of(2026, 12, 9), rows[2].date)
        assertEquals(34950, rows[2].amountPaise)
    }

    @Test fun drCrColumn() {
        val csv = "Txn Date,Description,Amount,Dr/Cr\n10 Dec 2026,Electricity TSSPDCL,1890.00,DR\n11 Dec 2026,Refund,200,CR\n"
        val table = Csv.parse(csv)
        val m = assertNotNull(StatementParser.detect(table))
        assertEquals(3, m.drCr)
        val rows = StatementParser.parse(table, m).rows
        assertEquals(listOf(Direction.DEBIT, Direction.CREDIT), rows.map { it.direction })
    }

    @Test fun badDateWithAmountIsReported() {
        val csv = "Date,Description,Debit,Credit\n32/13/2026,Something,100,\n"
        val table = Csv.parse(csv)
        val r = StatementParser.parse(table, StatementParser.detect(table)!!)
        assertEquals(1, r.errors.size)
        assertEquals(2, r.errors[0].line)
    }
}
