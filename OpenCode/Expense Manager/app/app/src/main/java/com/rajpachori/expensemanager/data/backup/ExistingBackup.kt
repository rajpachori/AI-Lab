package com.rajpachori.expensemanager.data.backup

import com.rajpachori.expensemanager.data.TransactionRepository
import com.rajpachori.expensemanager.data.imports.HistoricImporter
import com.rajpachori.expensemanager.data.imports.TableReader
import com.rajpachori.expensemanager.data.imports.TransactionHeader
import com.rajpachori.expensemanager.model.Category
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

/** Result of a read-only inspection of an existing backup document (BKP-03, D137). */
sealed interface ExistingBackupInspection {
    /** Zero bytes, a blank workbook, or a backup header with no data rows. */
    data object Empty : ExistingBackupInspection

    /** A readable backup file with at least one data row. */
    data class HasRows(
        val table: List<List<String>>,
        val rowCount: Int
    ) : ExistingBackupInspection

    /** Non-empty bytes that are not a readable transaction backup. */
    data object Invalid : ExistingBackupInspection
}

/**
 * Classifies bytes read from an existing user-chosen document without modifying it,
 * so an existing non-empty backup is never treated as a new empty target
 * (BKP-01, BKP-03, BKP-06, D137).
 */
object ExistingBackupInspector {

    fun inspect(bytes: ByteArray): ExistingBackupInspection {
        if (bytes.isEmpty()) return ExistingBackupInspection.Empty
        val isZip = bytes.size >= 2 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte()
        if (isZip && !isReadableWorkbook(bytes)) return ExistingBackupInspection.Invalid
        val table = runCatching { TableReader.read(bytes) }.getOrNull()
            ?: return ExistingBackupInspection.Invalid
        val headerIndex = TransactionHeader.headerRowIndex(table)
        if (headerIndex < 0) {
            val hasContent = table.any { row -> row.any { it.isNotBlank() } }
            return when {
                hasContent -> ExistingBackupInspection.Invalid
                isZip || bytes.toString(Charsets.UTF_8).isBlank() -> ExistingBackupInspection.Empty
                else -> ExistingBackupInspection.Invalid
            }
        }
        val dataRows = table.drop(headerIndex + 1).filter { row -> row.any { it.isNotBlank() } }
        return if (dataRows.isEmpty()) {
            ExistingBackupInspection.Empty
        } else {
            ExistingBackupInspection.HasRows(table = table, rowCount = dataRows.size)
        }
    }

    /**
     * A non-empty zip may only be treated as a blank backup when it is actually a
     * readable `.xlsx` package: corrupt zips and archives without workbook/worksheet
     * entries are [ExistingBackupInspection.Invalid] and are never overwritten.
     */
    private fun isReadableWorkbook(bytes: ByteArray): Boolean {
        var hasWorkbook = false
        var hasWorksheet = false
        val read = runCatching {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val name = entry.name
                    if (name == "xl/workbook.xml") hasWorkbook = true
                    if (name.startsWith("xl/worksheets/") && name.endsWith(".xml")) {
                        hasWorksheet = true
                    }
                    if (!entry.isDirectory) zip.readBytes()
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }
        return read.isSuccess && hasWorkbook && hasWorksheet
    }
}

/** Rows restored from the chosen Excel backup, plus unreadable rows that were skipped. */
data class BackupRestoreOutcome(
    val rows: Int,
    val skipped: Int
)

/**
 * Replaces local transactions with the rows parsed from an existing `.xlsx` backup
 * (D137, BKP-04). Hidden Home years are untouched because the workbook is data-only
 * (D60, D129), and no backup file is written here.
 *
 * Returns null when the table has no readable transaction header or no valid rows.
 */
suspend fun restoreBackupRows(
    table: List<List<String>>,
    repository: TransactionRepository,
    existingCategories: () -> List<Category>,
    addCategory: (String) -> Category?
): BackupRestoreOutcome? {
    val parsed = HistoricImporter(
        repository = repository,
        existingCategories = existingCategories,
        addCategory = addCategory
    ).parseRows(table) ?: return null
    if (parsed.rows.isEmpty()) return null
    repository.restoreAll(parsed.rows)
    return BackupRestoreOutcome(rows = parsed.rows.size, skipped = parsed.errors)
}
