package com.rajpachori.expensemanager.data.export

import com.rajpachori.expensemanager.data.SourceAccount
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Transaction
import com.rajpachori.expensemanager.ui.format.effectiveClock
import com.rajpachori.expensemanager.ui.format.formatAmountPlain
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Shared formatting for the clipboard copy, Excel and PDF exports, so all three show
 * the same rows, dates, sources and amounts as the filtered list.
 *
 * Source and time follow the app rather than the raw row (D88, D89): a resolved account
 * names the row, and a row with no clock leaves its time blank instead of claiming
 * midnight.
 */
object TransactionExports {

    /** Resolves the account name to show, or null when the row belongs to no account. */
    typealias AccountLabel = (Transaction) -> String?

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

    /**
     * The clock the app shows, or an empty cell when the app shows none (D89). Printing
     * `12:00 AM` for a clockless row states a fact the app does not have, and re-importing
     * that file would turn the placeholder into a real midnight timestamp.
     */
    fun time(transaction: Transaction): String {
        val clock = effectiveClock(
            occurredAt = transaction.occurredAt,
            timeMissing = transaction.timeMissing,
            arrivalAt = transaction.sourceSms?.takeIf { it.receivedAtKnown }?.receivedAt,
        ) ?: return ""
        return timeFormat.format(clock).uppercase(Locale.ROOT)
    }

    fun month(transaction: Transaction): String =
        monthFormat.format(transaction.occurredAt.atZone(AppZone))

    /**
     * The account the row belongs to (D88). One card account is one name, whether the
     * purchase is stored as a card or as a UPI payment made on that card; the instrument
     * only supplies the label when no account resolves.
     */
    fun source(
        transaction: Transaction,
        accountLabel: AccountLabel = { null },
    ): String = SourceAccount.of(transaction, accountLabel(transaction)).label

    fun expense(transaction: Transaction): String =
        if (transaction.direction == Direction.EXPENSE) "Yes" else "No"

    /** The ten export values in header order. */
    fun values(
        transaction: Transaction,
        accountLabel: AccountLabel = { null },
    ): List<String> = listOf(
        date(transaction),
        time(transaction),
        month(transaction),
        transaction.merchant,
        formatAmountPlain(transaction.amountMinor),
        source(transaction, accountLabel),
        expense(transaction),
        transaction.category.name,
        transaction.tag,
        transaction.notes,
    )

    /**
     * Tab-separated text for the clipboard. Tabs/newlines inside a value are flattened
     * so pasting into a spreadsheet lines up.
     */
    fun tsv(
        rows: List<Transaction>,
        accountLabel: AccountLabel = { null },
    ): String = buildString {
        appendLine(headers.joinToString("\t"))
        rows.forEach { row ->
            appendLine(values(row, accountLabel).joinToString("\t") { clean(it) })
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
