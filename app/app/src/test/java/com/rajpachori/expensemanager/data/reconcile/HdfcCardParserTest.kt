package com.rajpachori.expensemanager.data.reconcile

import com.rajpachori.expensemanager.model.Direction
import org.junit.Assert.assertEquals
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
    }
}
