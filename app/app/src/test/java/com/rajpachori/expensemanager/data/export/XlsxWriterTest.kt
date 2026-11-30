package com.rajpachori.expensemanager.data.export

import com.rajpachori.expensemanager.data.Fixtures
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Transaction
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

class XlsxWriterTest {

    private fun entries(bytes: ByteArray): Map<String, String> {
        val result = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                result[entry.name] = zip.readBytes().toString(Charsets.UTF_8)
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return result
    }

    @Test
    fun `writes the required workbook parts`() {
        val parts = entries(XlsxWriter.write(Fixtures.transactions.take(2)))

        assertTrue(parts.containsKey("[Content_Types].xml"))
        assertTrue(parts.containsKey("_rels/.rels"))
        assertTrue(parts.containsKey("xl/workbook.xml"))
        assertTrue(parts.containsKey("xl/worksheets/sheet1.xml"))
        assertTrue(parts.containsKey("xl/styles.xml"))
    }

    @Test
    fun `sheet contains headers rows and a net total`() {
        val rows = Fixtures.transactions.take(3)
        val sheet = entries(XlsxWriter.write(rows))["xl/worksheets/sheet1.xml"].orEmpty()

        TransactionExports.headers.forEach { header ->
            assertTrue("missing header $header", sheet.contains(header))
        }
        rows.forEach { row ->
            assertTrue("missing merchant ${row.merchant}", sheet.contains(row.merchant))
        }
        assertTrue(sheet.contains("Total"))
        assertTrue(sheet.contains("Net"))
        assertTrue(sheet.contains("<autoFilter"))
    }

    @Test
    fun `backup workbook omits the total row so it stays importable`() {
        val sheet = entries(
            XlsxWriter.write(Fixtures.transactions.take(3), includeTotal = false),
        )["xl/worksheets/sheet1.xml"].orEmpty()

        assertTrue(sheet.contains("<autoFilter"))
        assertTrue(!sheet.contains("Total"))
        assertTrue(!sheet.contains("Net"))
    }

    @Test
    fun `amount cells are numeric and two decimals`() {
        val row = Fixtures.transactions.first { it.direction == Direction.EXPENSE }
        val sheet = entries(XlsxWriter.write(listOf(row)))["xl/worksheets/sheet1.xml"].orEmpty()

        val expected = String.format(java.util.Locale.ROOT, "%.2f", row.amountMinor / 100.0)
        assertTrue(sheet.contains("<v>$expected</v>"))
    }

    @Test
    fun `escapes xml characters in merchant names`() {
        val row: Transaction = Fixtures.transactions.first().copy(
            merchant = "Cafe & Bar <South>",
        )
        val sheet = entries(XlsxWriter.write(listOf(row)))["xl/worksheets/sheet1.xml"].orEmpty()

        assertTrue(sheet.contains("Cafe &amp; Bar &lt;South&gt;"))
    }
}
