package com.rajpachori.expensemanager.data.export

import com.rajpachori.expensemanager.data.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfExporterTest {

    @Test
    fun `writes a pdf header font resources and rows`() {
        val rows = Fixtures.transactions.take(3)
        val bytes = PdfExporter.write(rows, subtitle = "Nov 2026")
        val text = bytes.toString(Charsets.ISO_8859_1)

        assertTrue(text.startsWith("%PDF-1.4"))
        assertTrue(text.contains("/Type /Catalog"))
        assertTrue(text.contains("/BaseFont /Helvetica"))
        assertTrue(text.contains("Expense Manager"))
        assertTrue(text.contains("Nov 2026"))
        assertTrue(text.contains(rows.first().merchant))
        assertTrue(text.contains("Net total"))
        assertEquals('%', bytes.first().toInt().toChar())
    }

    @Test
    fun `long lists paginate with page numbers`() {
        val rows = Fixtures.transactions.take(60)
        val text = PdfExporter.write(rows, subtitle = "All Time").toString(Charsets.ISO_8859_1)

        assertTrue(text.contains("Page 1 of 3"))
        assertTrue(text.contains("Page 2 of 3"))
        assertTrue(text.contains("Page 3 of 3"))
        assertTrue(text.contains("/Count 3"))
    }

    @Test
    fun `empty list still writes a valid single page`() {
        val text = PdfExporter.write(emptyList(), subtitle = "All Time")
            .toString(Charsets.ISO_8859_1)

        assertTrue(text.contains("/Count 1"))
        assertTrue(text.contains("Page 1 of 1"))
        assertTrue(text.contains("Net total"))
    }
}
