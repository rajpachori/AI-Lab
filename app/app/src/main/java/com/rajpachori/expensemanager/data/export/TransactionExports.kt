package com.rajpachori.expensemanager.data.export

import com.rajpachori.expensemanager.data.SourceAccount
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Transaction
import com.rajpachori.expensemanager.ui.format.formatAmountPlain
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Shared formatting for the clipboard copy, Excel and PDF exports, so all three show
 * the same rows, dates, sources and amounts as the filtered list.
 */
object TransactionExports {

    const val XLSX_MIME =
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    const val PDF_MIME = "application/pdf"

    private val inLocale = Locale("en", "IN")
    private val dateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd-MM-yyyy", inLocale)
    private val timeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", inLocale)
    private val monthFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM yyyy", inLocale)
    private val fileDateFormat: DateTimeFormatter = DateTimeFormatter.BASIC_ISO_DATE

    val headers: List<String> = listOf(
        "DATE",
        "TIME",
        "MONTH",
        "MERCHANT",
        "AMOUNT",
        "SOURCE",
        "EXPENSE",
        "CATEGORY",
        "TAGS",
        "NOTE",
    )

    fun date(transaction: Transaction): String =
        dateFormat.format(transaction.occurredAt.atZone(AppZone))

    fun time(transaction: Transaction): String =
        timeFormat.format(transaction.occurredAt.atZone(AppZone)).uppercase(Locale.ROOT)

    fun month(transaction: Transaction): String =
        monthFormat.format(transaction.occurredAt.atZone(AppZone))

    fun source(transaction: Transaction): String = SourceAccount.of(transaction).label

    fun expense(transaction: Transaction): String =
        if (transaction.direction == Direction.EXPENSE) "Yes" else "No"

    /** The ten export values in header order. */
    fun values(transaction: Transaction): List<String> = listOf(
        date(transaction),
        time(transaction),
        month(transaction),
        transaction.merchant,
        formatAmountPlain(transaction.amountMinor),
        source(transaction),
        expense(transaction),
        transaction.category.name,
        transaction.tag,
        transaction.notes,
    )

    /**
     * Tab-separated text for the clipboard. Tabs/newlines inside a value are flattened
     * so pasting into a spreadsheet lines up.
     */
    fun tsv(rows: List<Transaction>): String = buildString {
        appendLine(headers.joinToString("\t"))
        rows.forEach { row ->
            appendLine(values(row).joinToString("\t") { clean(it) })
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

    fun locale(): Locale = inLocale
}
