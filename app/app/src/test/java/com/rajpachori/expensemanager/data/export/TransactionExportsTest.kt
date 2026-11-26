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
        assertTrue(lines.first().startsWith("Date\tMerchant"))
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
    fun `date uses the app zone`() {
        val row = Fixtures.transactions.first()
        val expected = row.occurredAt.atZone(AppZone).toLocalDate().toString()
        assertEquals(expected, TransactionExports.date(row))
    }

    @Test
    fun `direction label is the accessible label`() {
        val row = Fixtures.transactions.first { it.direction == Direction.REFUND }
        assertEquals("Refund", TransactionExports.directionLabel(row))
    }
}
