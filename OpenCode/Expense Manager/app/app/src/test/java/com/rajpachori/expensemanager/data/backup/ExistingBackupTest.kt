package com.rajpachori.expensemanager.data.backup

import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.data.FakeTransactionRepository
import com.rajpachori.expensemanager.data.Fixtures
import com.rajpachori.expensemanager.data.export.XlsxWriter
import com.rajpachori.expensemanager.data.imports.TableReader
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Category
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Scope
import java.io.ByteArrayOutputStream
import java.time.LocalDateTime
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * F09-B01 / LAB-125 / D137 - backup link safety and existing-file protection
 * (BKP-01..BKP-07, AC-21..AC-25).
 */
class ExistingBackupTest {

    private val header =
        "DATE,TIME,MONTH,MERCHANT,AMOUNT,SOURCE,EXPENSE,CATEGORY,TAGS,NOTE"

    private fun csvTable(vararg rows: String): List<List<String>> = TableReader.read((listOf(header) + rows).joinToString("\n").toByteArray())

    private fun zipWithEntries(vararg entries: Pair<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun zipWithFile(name: String, content: String): ByteArray = zipWithEntries(name to content)

    private fun zipWithDirectory(directory: String, vararg entries: Pair<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry(directory))
            zip.closeEntry()
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun sheetWithRows(rows: List<List<String>>): String {
        val columns = "ABCDEFGHIJ"
        return buildString {
            append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>")
            rows.forEachIndexed { rowIndex, row ->
                val rowNumber = rowIndex + 1
                append("<row r=\"$rowNumber\">")
                row.forEachIndexed { column, value ->
                    val ref = columns[column] + rowNumber
                    append("<c r=\"$ref\" t=\"inlineStr\"><is><t xml:space=\"preserve\">$value</t></is></c>")
                }
                append("</row>")
            }
            append("</sheetData></worksheet>")
        }
    }

    private fun workbookWithSheet(sheet: String): ByteArray = zipWithEntries(
        "xl/workbook.xml" to "<workbook/>",
        "xl/worksheets/sheet1.xml" to sheet
    )

    private fun corruptZipEntry(name: String, compressed: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        val nameBytes = name.toByteArray(Charsets.UTF_8)
        fun le16(value: Int) {
            out.write(value and 0xFF)
            out.write((value shr 8) and 0xFF)
        }
        fun le32(value: Int) {
            le16(value and 0xFFFF)
            le16((value ushr 16) and 0xFFFF)
        }
        le32(0x04034b50)
        le16(20)
        le16(0)
        le16(8)
        le16(0)
        le16(0)
        le32(0)
        le32(compressed.size)
        le32(compressed.size)
        le16(nameBytes.size)
        le16(0)
        out.write(nameBytes)
        out.write(compressed)
        return out.toByteArray()
    }

    private suspend fun restore(
        table: List<List<String>>,
        repository: FakeTransactionRepository,
        addedCategories: MutableList<String> = mutableListOf()
    ): BackupRestoreOutcome? {
        val all = mutableListOf(
            Categories.Dining,
            Categories.Health,
            Categories.Insurance,
            Categories.Transfers,
            Categories.Uncategorized
        )
        return restoreBackupRows(
            table = table,
            repository = repository,
            existingCategories = { all.toList() },
            addCategory = { name ->
                addedCategories += name
                val id = "cat_custom_" + name.lowercase().replace(Regex("[^a-z0-9]"), "")
                Category(id, name, "custom").also { all += it }
            }
        )
    }

    // --- ExistingBackupInspector (BKP-01, BKP-03, D137) ---

    @Test
    fun `inspector treats zero bytes as empty`() {
        assertEquals(
            ExistingBackupInspection.Empty,
            ExistingBackupInspector.inspect(ByteArray(0))
        )
    }

    @Test
    fun `inspector treats blank csv bytes as empty`() {
        assertEquals(
            ExistingBackupInspection.Empty,
            ExistingBackupInspector.inspect("   \n\n".toByteArray())
        )
    }

    @Test
    fun `inspector treats a blank workbook as empty`() {
        val bytes = XlsxWriter.write(emptyList(), includeTotal = false)

        assertEquals(ExistingBackupInspection.Empty, ExistingBackupInspector.inspect(bytes))
    }

    @Test
    fun `inspector treats a header only csv as empty`() {
        assertEquals(
            ExistingBackupInspection.Empty,
            ExistingBackupInspector.inspect(header.toByteArray())
        )
    }

    @Test
    fun `inspector treats a workbook with rows as has rows`() {
        val rows = Fixtures.transactions.take(2)
        val bytes = XlsxWriter.write(rows, includeTotal = false)

        val inspection = ExistingBackupInspector.inspect(bytes)

        assertTrue(inspection is ExistingBackupInspection.HasRows)
        val hasRows = inspection as ExistingBackupInspection.HasRows
        assertEquals(2, hasRows.rowCount)
        assertEquals("DATE", hasRows.table.first().first())
        assertTrue(hasRows.table.any { row -> row.contains(rows.first().merchant) })
    }

    @Test
    fun `inspector treats a csv with rows as has rows`() {
        val bytes = (
            listOf(header) +
                "01-08-2015,10:15 AM,Aug 2015,Old Store,250,Cash,Yes,Health,," +
                "02-08-2015,11:15 AM,Aug 2015,New Store,150,Cash,Yes,Health,,"
            ).joinToString("\n").toByteArray()

        val inspection = ExistingBackupInspector.inspect(bytes)

        assertTrue(inspection is ExistingBackupInspection.HasRows)
        val hasRows = inspection as ExistingBackupInspection.HasRows
        assertEquals(2, hasRows.rowCount)
        assertEquals(3, hasRows.table.size)
    }

    @Test
    fun `inspector treats non empty garbage as invalid`() {
        assertEquals(
            ExistingBackupInspection.Invalid,
            ExistingBackupInspector.inspect("not an excel backup".toByteArray())
        )
    }

    @Test
    fun `inspector treats text without a transaction header as invalid`() {
        assertEquals(
            ExistingBackupInspection.Invalid,
            ExistingBackupInspector.inspect("hello,world\n1,2".toByteArray())
        )
    }

    @Test
    fun `inspector treats a corrupt zip as invalid`() {
        val bytes = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x11, 0x22, 0x33, 0x44)

        assertEquals(ExistingBackupInspection.Invalid, ExistingBackupInspector.inspect(bytes))
    }

    @Test
    fun `inspector treats a non backup zip as invalid`() {
        val bytes = zipWithFile("notes.txt", "important data that must not be overwritten")

        assertEquals(ExistingBackupInspection.Invalid, ExistingBackupInspector.inspect(bytes))
    }

    @Test
    fun `inspector treats a zip without a workbook as invalid`() {
        val bytes = zipWithEntries("xl/worksheets/sheet1.xml" to "<worksheet/>")

        assertEquals(ExistingBackupInspection.Invalid, ExistingBackupInspector.inspect(bytes))
    }

    @Test
    fun `inspector treats a zip with a workbook but no worksheet as invalid`() {
        val bytes = zipWithEntries("xl/workbook.xml" to "<workbook/>")

        assertEquals(ExistingBackupInspection.Invalid, ExistingBackupInspector.inspect(bytes))
    }

    @Test
    fun `inspector treats a workbook with a malformed worksheet as invalid`() {
        val bytes = zipWithEntries(
            "xl/workbook.xml" to "<workbook/>",
            "xl/worksheets/sheet1.xml" to "<worksheet><sheetData><row></worksheet>"
        )

        assertEquals(ExistingBackupInspection.Invalid, ExistingBackupInspector.inspect(bytes))
    }

    @Test
    fun `inspector treats a readable workbook with an empty worksheet as empty`() {
        val sheet = "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
            "<sheetData/></worksheet>"
        val bytes = zipWithEntries(
            "xl/workbook.xml" to "<workbook/>",
            "xl/worksheets/sheet1.xml" to sheet
        )

        assertEquals(ExistingBackupInspection.Empty, ExistingBackupInspector.inspect(bytes))
    }

    @Test
    fun `inspector treats a readable workbook without a transaction header as invalid`() {
        val sheet = "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
            "<sheetData><row r=\"1\"><c r=\"A1\" t=\"inlineStr\"><is><t>HELLO</t></is></c></row>" +
            "</sheetData></worksheet>"
        val bytes = zipWithEntries(
            "xl/workbook.xml" to "<workbook/>",
            "xl/worksheets/sheet1.xml" to sheet
        )

        assertEquals(ExistingBackupInspection.Invalid, ExistingBackupInspector.inspect(bytes))
    }

    @Test
    fun `inspector treats a zip with backslash entry names as invalid`() {
        val bytes = zipWithEntries(
            "xl\\workbook.xml" to "<workbook/>",
            "xl\\worksheets\\sheet1.xml" to "<worksheet/>"
        )

        assertEquals(ExistingBackupInspection.Invalid, ExistingBackupInspector.inspect(bytes))
    }

    @Test
    fun `inspector treats one non-empty byte as invalid`() {
        assertEquals(
            ExistingBackupInspection.Invalid,
            ExistingBackupInspector.inspect(byteArrayOf(0x41))
        )
    }

    @Test
    fun `inspector treats bytes starting with 0x50 not followed by 0x4B as invalid`() {
        assertEquals(
            ExistingBackupInspection.Invalid,
            ExistingBackupInspector.inspect(byteArrayOf(0x50, 0x51))
        )
    }

    @Test
    fun `inspector treats bom only bytes as invalid`() {
        val bytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())

        assertEquals(ExistingBackupInspection.Invalid, ExistingBackupInspector.inspect(bytes))
    }

    @Test
    fun `inspector treats a workbook with only a whitespace cell row as empty`() {
        val bytes = workbookWithSheet(sheetWithRows(listOf(listOf("   "))))

        assertEquals(ExistingBackupInspection.Empty, ExistingBackupInspector.inspect(bytes))
    }

    @Test
    fun `inspector treats a header with a blank data row as empty`() {
        val bytes = workbookWithSheet(
            sheetWithRows(listOf(header.split(","), listOf("   ")))
        )

        assertEquals(ExistingBackupInspection.Empty, ExistingBackupInspector.inspect(bytes))
    }

    @Test
    fun `inspector treats a worksheet path not ending in xml as invalid`() {
        val bytes = zipWithEntries(
            "xl/workbook.xml" to "<workbook/>",
            "xl/worksheets/sheet1.xml.bak" to "<worksheet/>"
        )

        assertEquals(ExistingBackupInspection.Invalid, ExistingBackupInspector.inspect(bytes))
    }

    @Test
    fun `inspector accepts a readable workbook containing a directory entry`() {
        val sheet = sheetWithRows(
            listOf(
                header.split(","),
                listOf("01-08-2015", "10:15 AM", "Aug 2015", "Old Store", "250", "Cash", "Yes", "Health", "", "")
            )
        )
        val bytes = zipWithDirectory(
            "xl/worksheets/",
            "xl/workbook.xml" to "<workbook/>",
            "xl/worksheets/sheet1.xml" to sheet
        )

        val inspection = ExistingBackupInspector.inspect(bytes)

        assertTrue(inspection is ExistingBackupInspection.HasRows)
        assertEquals(1, (inspection as ExistingBackupInspection.HasRows).rowCount)
    }

    @Test
    fun `inspector treats an unreadable zip entry as invalid`() {
        val bytes = corruptZipEntry(
            "xl/workbook.xml",
            byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte())
        )

        assertEquals(ExistingBackupInspection.Invalid, ExistingBackupInspector.inspect(bytes))
    }

    // --- restoreBackupRows (BKP-04, AC-23, D137) ---

    @Test
    fun `restore replaces existing local rows with the file rows`() = runBlocking {
        val repository = FakeTransactionRepository(Fixtures.transactions.take(3))
        val originalIds = repository.snapshot().map { it.id }.toSet()
        val table = csvTable(
            "01-08-2015,10:15 AM,Aug 2015,Old Store,\"1,250.50\",Cash,Yes,Health,Family,Policy"
        )

        val outcome = restore(table, repository)

        assertNotNull(outcome)
        assertEquals(1, outcome!!.rows)
        assertEquals(0, outcome.skipped)
        val rows = repository.snapshot()
        assertEquals(1, rows.size)
        assertTrue(rows.none { it.id in originalIds })
        val row = rows.single()
        assertTrue(row.id.startsWith("hist_"))
        assertEquals("Old Store", row.merchant)
        assertEquals(125_050L, row.amountMinor)
        assertEquals(Direction.EXPENSE, row.direction)
        assertEquals("Health", row.category.name)
        assertEquals("Family", row.tag)
        assertEquals("Policy", row.notes)
        assertEquals(
            LocalDateTime.of(2015, 8, 1, 10, 15),
            row.occurredAt.atZone(AppZone).toLocalDateTime()
        )
    }

    @Test
    fun `restore replaces tombstones and soft deleted rows too`() = runBlocking {
        val initial = Fixtures.transactions.take(2).map { it.copy(deleted = true) } +
            Fixtures.transactions[2]
        val repository = FakeTransactionRepository(initial)

        val outcome = restore(
            csvTable("01-08-2015,10:15 AM,Aug 2015,Fresh Store,100,Cash,Yes,Health,,"),
            repository
        )

        assertEquals(1, outcome?.rows)
        assertEquals(listOf("Fresh Store"), repository.snapshot().map { it.merchant })
    }

    @Test
    fun `restore leaves hidden years untouched`() = runBlocking {
        val repository = FakeTransactionRepository(
            initial = Fixtures.transactions.take(2),
            initialHiddenYears = setOf(2024, 2025)
        )

        val outcome = restore(
            csvTable("01-08-2015,10:15 AM,Aug 2015,Old Store,250,Cash,Yes,Health,,"),
            repository
        )

        assertEquals(1, outcome?.rows)
        assertEquals(setOf(2024, 2025), repository.hiddenYears())
    }

    @Test
    fun `restore returns null for an empty table and keeps local rows`() = runBlocking {
        val repository = FakeTransactionRepository(Fixtures.transactions.take(2))
        val before = repository.snapshot()

        assertNull(restore(emptyList(), repository))
        assertEquals(before, repository.snapshot())
    }

    @Test
    fun `restore returns null for a header only table and keeps local rows`() = runBlocking {
        val repository = FakeTransactionRepository(Fixtures.transactions.take(2))
        val before = repository.snapshot()

        assertNull(restore(listOf(header.split(",")), repository))
        assertEquals(before, repository.snapshot())
    }

    @Test
    fun `restore returns null without a transaction header and keeps local rows`() = runBlocking {
        val repository = FakeTransactionRepository(Fixtures.transactions.take(2))
        val before = repository.snapshot()

        assertNull(restore(listOf(listOf("HELLO", "WORLD"), listOf("1", "2")), repository))
        assertEquals(before, repository.snapshot())
    }

    @Test
    fun `restore returns null when no row parses and keeps local rows`() = runBlocking {
        val repository = FakeTransactionRepository(Fixtures.transactions.take(2))
        val before = repository.snapshot()

        assertNull(
            restore(
                csvTable("not-a-date,9:00 AM,Nov 2026,Bad,250,Cash,Yes,Health,,"),
                repository
            )
        )
        assertEquals(before, repository.snapshot())
    }

    @Test
    fun `restore reports unreadable rows as skipped`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())
        val table = csvTable(
            "01-08-2015,10:15 AM,Aug 2015,Good Store,250,Cash,Yes,Health,,",
            "not-a-date,9:00 AM,Aug 2015,Bad Store,250,Cash,Yes,Health,,"
        )

        val outcome = restore(table, repository)

        assertNotNull(outcome)
        assertEquals(1, outcome!!.rows)
        assertEquals(1, outcome.skipped)
        assertEquals(listOf("Good Store"), repository.snapshot().map { it.merchant })
    }

    @Test
    fun `restore adds a missing category from the file`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())
        val added = mutableListOf<String>()

        val outcome = restore(
            csvTable("01-08-2015,10:15 AM,Aug 2015,Repair Shop,500,Cash,Yes,Gadget Repair,,"),
            repository,
            added
        )

        assertEquals(1, outcome?.rows)
        assertEquals(listOf("Gadget Repair"), added)
        assertEquals("Gadget Repair", repository.snapshot().single().category.name)
    }

    @Test
    fun `restore resolves an existing category and keeps non expense rows non expense`() = runBlocking {
        val repository = FakeTransactionRepository(Fixtures.transactions.take(2))

        val outcome = restore(
            csvTable(
                "18-11-2026,9:00 AM,Nov 2026,Salary,50000,Bank account,No,Income,,",
                "18-11-2026,10:00 AM,Nov 2026,Moved,1000,ICICI 870,No,Transfers,,"
            ),
            repository
        )

        assertEquals(2, outcome?.rows)
        val rows = repository.transactions(Scope.ALL)
        assertEquals(Direction.NON_EXPENSE, rows.first { it.merchant == "Salary" }.direction)
        assertEquals(Categories.Transfers, rows.first { it.merchant == "Moved" }.category)
    }
}
