package com.rajpachori.expensemanager.data.reconcile

import com.rajpachori.expensemanager.model.Direction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HdfcCardParserTest {

    @Test
    fun `reads purchases credits payments and reward noise`() {
        val lines = listOf(
            "Credit Card No. 552260XXXXXX2205",
            "Billing Period 14 Nov, 2025 - 13 Dec, 2025",
            "16/11/2025| 18:08 EMI LIFE STYLE INTERNATIONABANGALORE + 192 C 7,252.14 l",
            "21/11/2025| 00:00 PETRO SURCHARGE WAIVER + C 10.02 l",
            "01/12/2025| 07:02 CREDIT CARD PAYMENTNet Banking (Ref# 00000000001201020518950) + C 24,989.00 l",
        )

        val statement = HdfcCardParser.parse("card.pdf", lines)!!

        assertEquals("2205", statement.accountLast4)
        assertEquals(LocalDate.of(2025, 11, 14), statement.periodStart)
        assertEquals(LocalDate.of(2025, 12, 13), statement.periodEnd)
        assertEquals(3, statement.rows.size)
        assertEquals(Direction.EXPENSE, statement.rows[0].direction)
        assertEquals(725_214L, statement.rows[0].amountMinor)
        assertEquals("EMI LIFE STYLE INTERNATIONABANGALORE", statement.rows[0].description)
        assertEquals(Direction.NON_EXPENSE, statement.rows[1].direction)
        assertEquals(1_002L, statement.rows[1].amountMinor)
        assertEquals(Direction.NON_EXPENSE, statement.rows[2].direction)
        assertEquals("00000000001201020518950", statement.rows[2].reference)
        assertTrue(statement.control?.ok == true)
    }

    @Test
    fun `reads a february card payment on its own line`() {
        val lines = listOf(
            "Credit Card No. 552260XXXXXX2205",
            "Billing Period 14 Jan, 2026 - 13 Feb, 2026",
            "01/02/2026| 08:16 CREDIT CARD PAYMENTNet Banking (Ref# 00000000000201019075856) + C 94,909.00 l",
        )

        val statement = HdfcCardParser.parse("card.pdf", lines)!!
        val row = statement.rows.single()

        assertEquals(9_490_900L, row.amountMinor)
        assertEquals(Direction.NON_EXPENSE, row.direction)
        assertEquals("00000000000201019075856", row.reference)
        assertTrue(row.description.contains("CREDIT CARD PAYMENT"))
        assertTrue(statement.control?.ok == true)
    }

    // F17-S02 / D96: a line that matched the date|time shape but yielded no amount names
    // itself, so the person can look at that row on the PDF.
    @Test
    fun `a line with no amount names itself`() {
        val lines = listOf(
            "Credit Card No. 552260XXXXXX2205",
            "16/11/2025| 18:08 EMI LIFE STYLE INTERNATIONAL + 192 C 7,252.14 l",
            "21/11/2025| 00:00 PETRO SURCHARGE WAIVER",
        )

        val statement = HdfcCardParser.parse("card.pdf", lines)!!

        val control = statement.control!!
        assertEquals(false, control.ok)
        assertEquals("Read 1 of 2 transaction lines.", control.detail)
        val offending = control.offending!!
        assertTrue(offending, offending.startsWith("Line: "))
        assertTrue(offending, offending.contains("21/11/2025| 00:00 PETRO SURCHARGE WAIVER"))
    }

    @Test
    fun `a complete statement names nothing`() {
        val lines = listOf(
            "Credit Card No. 552260XXXXXX2205",
            "16/11/2025| 18:08 EMI LIFE STYLE INTERNATIONAL + 192 C 7,252.14 l",
        )

        assertEquals(null, HdfcCardParser.parse("card.pdf", lines)!!.control!!.offending)
    }
}