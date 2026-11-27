package com.rajpachori.expensemanager.data.export

import com.rajpachori.expensemanager.data.Fixtures
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Direction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TransactionExportsTest {

    @Test
    fun `tsv has a header and one line per row`() {
        val rows = Fixtures.transactions.take(3)
        val lines = TransactionExports.tsv(rows).trimEnd().lines()

        assertEquals(4, lines.size)
        assertTrue(lines.first().startsWith("DATE\tTIME\tMONTH\tMERCHANT\tAMOUNT\tSOURCE\tEXPENSE\tCATEGORY\tTAGS\tNOTE"))
        rows.forEachIndexed { index, row ->
            assertTrue(lines[index + 1].contains(row.merchant))
        }
    }

    @Test
    fun `tsv flattens tabs and newlines in values`() {
        val row = Fixtures.transactions.first().copy(
            merchant = "A\tB",
            notes = "line1\nline2",
        )
        val line = TransactionExports.tsv(listOf(row)).lines()[1]

        assertTrue(line.contains("A B"))
        assertTrue(line.contains("line1 line2"))
    }

    @Test
    fun `file name is safe and dated`() {
        assertEquals(
            "Expenses_Nov-2026_20261126.xlsx",
            TransactionExports.fileName("Nov 2026", "xlsx", LocalDate.of(2026, 11, 26)),
        )
        assertEquals(
            "Expenses_All-Time_20261126.pdf",
            TransactionExports.fileName("All Time", "pdf", LocalDate.of(2026, 11, 26)),
        )
    }

    @Test
    fun `date time and month use indian export formats`() {
        val row = Fixtures.transactions.first()
        val local = row.occurredAt.atZone(AppZone)
        assertEquals(
            java.time.format.DateTimeFormatter.ofPattern("dd-MM-yyyy")
                .format(local),
            TransactionExports.date(row),
        )
        assertEquals(
            java.time.format.DateTimeFormatter.ofPattern("h:mm a", java.util.Locale("en", "IN"))
                .format(local)
                .uppercase(java.util.Locale.ROOT),
            TransactionExports.time(row),
        )
        assertEquals(
            java.time.format.DateTimeFormatter.ofPattern("MMM yyyy", java.util.Locale("en", "IN"))
                .format(local),
            TransactionExports.month(row),
        )
    }

    @Test
    fun `expense column is yes only for expenses`() {
        Fixtures.transactions.first { it.direction == Direction.EXPENSE }.let {
            assertEquals("Yes", TransactionExports.expense(it))
        }
        Fixtures.transactions.first { it.direction != Direction.EXPENSE }.let {
            assertEquals("No", TransactionExports.expense(it))
        }
    }

    @Test
    fun `source prefers the institution label and falls back to cash`() {
        val bank = Fixtures.transactions.first { it.institution != null }
        assertTrue(TransactionExports.source(bank).contains(bank.institution!!.name))
        val cash = Fixtures.transactions.first().copy(
            institution = null,
            instrument = com.rajpachori.expensemanager.model.Instrument.CASH,
        )
        assertEquals("Cash", TransactionExports.source(cash))
    }
}
