package com.rajpachori.expensemanager.data.export

import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Transaction
import com.rajpachori.expensemanager.ui.format.formatAmountPlain
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Shared formatting for the clipboard copy, Excel and PDF exports, so all three show
 * the same rows, dates and amounts as the filtered list.
 */
object TransactionExports {

    const val XLSX_MIME =
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    const val PDF_MIME = "application/pdf"

    private val isoDate: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val fileDateFormat: DateTimeFormatter = DateTimeFormatter.BASIC_ISO_DATE

    val headers: List<String> =
        listOf("Date", "Merchant", "Description", "Category", "Direction", "Amount (INR)", "Notes")

    fun date(transaction: Transaction): String =
        isoDate.format(transaction.occurredAt.atZone(AppZone).toLocalDate())

    /**
     * Tab-separated text for the clipboard. Tabs/newlines inside a value are flattened
     * so pasting into a spreadsheet lines up.
     */
    fun tsv(rows: List<Transaction>): String = buildString {
        appendLine(headers.joinToString("\t"))
        rows.forEach { row ->
            val values = listOf(
                date(row),
                row.merchant,
                row.description.orEmpty(),
                row.category.name,
                row.direction.accessibleLabel,
                formatAmountPlain(row.amountMinor),
                row.notes,
            )
            appendLine(values.joinToString("\t") { clean(it) })
        }
    }

    /** A safe file name such as "Expenses_Nov-2026_20261126.xlsx". */
    fun fileName(
        label: String,
        extension: String,
        today: LocalDate = LocalDate.now(AppZone),
    ): String {
        val safeLabel = label
            .replace(Regex("[^A-Za-z0-9]+"), "-")
            .trim('-')
            .ifEmpty { "All-Time" }
        return "Expenses_${safeLabel}_${fileDateFormat.format(today)}.$extension"
    }

    fun clean(value: String): String =
        value.replace('\t', ' ')
            .replace('\r', ' ')
            .replace('\n', ' ')
            .trim()

    fun directionLabel(transaction: Transaction): String = transaction.direction.accessibleLabel

    fun locale(): Locale = Locale("en", "IN")
}
