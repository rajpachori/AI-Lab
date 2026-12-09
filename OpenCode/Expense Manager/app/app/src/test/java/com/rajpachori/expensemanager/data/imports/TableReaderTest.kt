package com.rajpachori.expensemanager.data.imports

import com.rajpachori.expensemanager.data.Fixtures
import com.rajpachori.expensemanager.data.export.XlsxWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TableReaderTest {

    @Test
    fun `reads csv with quotes and comma thousands`() {
        val csv = """
            DATE,TIME,MONTH,MERCHANT,AMOUNT,SOURCE,EXPENSE,CATEGORY,TAGS,NOTE
            01-08-2015,10:15 AM,Aug 2015,"Old, Store","1,250.50",Cash,Yes,Insurance,Family,Policy note
        """.trimIndent()

        val table = TableReader.read(csv.toByteArray())

        assertEquals(2, table.size)
        assertEquals("DATE", table[0][0])
        assertEquals("Old, Store", table[1][3])
        assertEquals("1,250.50", table[1][4])
        assertEquals("Family", table[1][8])
    }

    @Test
    fun `header can start below title rows`() {
        val csv = """
            My expense tracker,,,
            exported 27-11-2026,,,
            DATE,PLACE/DESC,AMOUNT,ACCOUNT,EXPENSE,CATEGORY
            18-11-2026,Cafe,250,Cash,Yes,Food
        """.trimIndent()

        val table = TableReader.read(csv.toByteArray())

        assertEquals("DATE", table[2][0])
        assertEquals("Cafe", table[3][1])
    }

    @Test
    fun `detects tab separated files`() {
        val tsv = "DATE\tMERCHANT\tAMOUNT\n18-11-2026\tCafe\t250"

        val table = TableReader.read(tsv.toByteArray())

        assertEquals(listOf("DATE", "MERCHANT", "AMOUNT"), table[0])
        assertEquals(listOf("18-11-2026", "Cafe", "250"), table[1])
    }

    @Test
    fun `reads an xlsx written by the exporter`() {
        val rows = Fixtures.transactions.take(2)
        val bytes = XlsxWriter.write(rows)

        val table = TableReader.read(bytes)

        assertEquals(
            listOf("DATE", "TIME", "MONTH", "MERCHANT", "AMOUNT", "SOURCE", "EXPENSE", "CATEGORY", "TAGS", "NOTE"),
            table.first(),
        )
        assertEquals(rows.first().merchant, table[1][3])
        assertTrue(table.size >= 3)
    }

    @Test
    fun `reads shared string xlsx cells`() {
        // Minimal workbook with a shared string table, as produced by Excel.
        val bytes = buildWorkbook(
            sharedStrings = "<sst xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" count=\"2\" uniqueCount=\"2\">" +
                "<si><t>DATE</t></si><si><t>Cafe</t></si></sst>",
            sheet = "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>" +
                "<row r=\"1\"><c r=\"A1\" t=\"s\"><v>0</v></c></row>" +
                "<row r=\"2\"><c r=\"A2\" t=\"s\"><v>1</v></c><c r=\"B2\"><v>250</v></c></row>" +
                "</sheetData></worksheet>",
        )

        val table = TableReader.read(bytes)

        assertEquals(listOf("DATE"), table[0])
        assertEquals(listOf("Cafe", "250"), table[1])
    }

    private fun buildWorkbook(sharedStrings: String, sheet: String): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(out).use { zip ->
            fun put(name: String, content: String) {
                zip.putNextEntry(java.util.zip.ZipEntry(name))
                zip.write(content.toByteArray())
                zip.closeEntry()
            }
            put("xl/sharedStrings.xml", sharedStrings)
            put("xl/worksheets/sheet1.xml", sheet)
        }
        return out.toByteArray()
    }
}
