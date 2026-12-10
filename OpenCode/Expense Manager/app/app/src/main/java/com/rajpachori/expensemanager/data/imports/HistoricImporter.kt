package com.rajpachori.expensemanager.data.imports

import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.data.Institutions
import com.rajpachori.expensemanager.data.SourceAccount
import com.rajpachori.expensemanager.data.TransactionRepository
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Category
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Institution
import com.rajpachori.expensemanager.model.Instrument
import com.rajpachori.expensemanager.model.ParseStatus
import com.rajpachori.expensemanager.model.PaymentSource
import com.rajpachori.expensemanager.model.Transaction
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.util.Locale
import java.util.UUID
import kotlin.math.floor

data class HistoricImportResult(
    val imported: Int,
    val removed: Int,
    val errors: Int,
)

/** First and last calendar month present in a file. */
data class HistoricFileRange(
    val firstMonth: YearMonth,
    val lastMonth: YearMonth,
)

/** Parsed rows plus the count of rows that could not be imported. */
data class HistoricParsedRows(
    val rows: List<Transaction>,
    val errors: Int,
)

/**
 * Imports a historic table with the same ten concepts as the exports, accepting the
 * column names real spreadsheets use (PLACE/DESC for merchant, ACCOUNT for source).
 *
 * The user chooses the month up to which the file should be imported. Rows after that
 * month are ignored, existing transactions in the file's range through that month are
 * replaced by the file, and every month outside the range is kept unchanged.
 */
class HistoricImporter(
    private val repository: TransactionRepository,
    private val existingCategories: () -> List<Category>,
    private val addCategory: (String) -> Category?,
    private val prepareForRealData: suspend () -> Unit = {},
) {

    /** Imports the whole file (its latest month is the cutoff). */
    suspend fun importTable(table: List<List<String>>): HistoricImportResult {
        val range = fileRange(table)
        return importTable(table, range?.lastMonth ?: YearMonth.of(2100, 12))
    }

    suspend fun importTable(
        table: List<List<String>>,
        until: YearMonth,
    ): HistoricImportResult {
        val parsed = parseRows(table, until) ?: return HistoricImportResult(0, 0, table.size)
        val incoming = parsed.rows
        if (incoming.isEmpty()) return HistoricImportResult(0, 0, parsed.errors)

        val cutoffDate = until.atEndOfMonth()
        val firstMonth = incoming.minOf { YearMonth.from(it.occurredAt.atZone(AppZone)) }
        val windowStart = firstMonth.atDay(1)
        val existing = repository.snapshot()
        val incomingKeys = incoming.map(::contentKey).toHashSet()
        val kept = existing.filterNot {
            inRange(it, windowStart, cutoffDate) || isStaleMisparsedRow(it, windowStart, incomingKeys)
        }
        val removed = existing.count {
            !it.deleted &&
                (inRange(it, windowStart, cutoffDate) ||
                    isStaleMisparsedRow(it, windowStart, incomingKeys))
        }

        prepareForRealData()
        repository.restoreAll(kept + incoming)
        return HistoricImportResult(incoming.size, removed, parsed.errors)
    }

    /**
     * Parses rows without touching the repository, for Bulk transactions. A null
     * [until] keeps every dated row in the file.
     */
    fun parseRows(table: List<List<String>>, until: YearMonth? = null): HistoricParsedRows? {
        if (table.size < 2) return null

        val headerIndex = TransactionHeader.headerRowIndex(table)
        if (headerIndex < 0) return null
        val columns = TransactionHeader.indicesFor(table[headerIndex]) ?: return null

        val cutoffDate = until?.atEndOfMonth()
        var errors = 0
        val incoming = mutableListOf<Transaction>()

        table.drop(headerIndex + 1).forEach { row ->
            if (row.all { it.isBlank() }) return@forEach
            val merchant = value(row, columns.merchant).trim()
            val amount = parseAmount(value(row, columns.amount))
            val monthHint = parseMonthHint(value(row, columns.month))
            val parsedDate = parseDate(value(row, columns.date), monthHint)
            if (merchant.isBlank() || amount == null || amount <= 0 || parsedDate == null) {
                errors++
                return@forEach
            }
            if (cutoffDate != null && parsedDate.date.isAfter(cutoffDate)) return@forEach

            val explicitTime = parseTime(value(row, columns.time)) ?: parsedDate.time
            val occurredAt = parsedDate.date.atTime(explicitTime ?: LocalTime.MIDNIGHT)
                .atZone(AppZone).toInstant()
            val source = parseSource(value(row, columns.source))
            val expenseFlag = value(row, columns.expense)
            val category = resolveCategory(value(row, columns.category))

            incoming += Transaction(
                id = "hist_" + UUID.randomUUID().toString().replace("-", "").take(14),
                merchant = merchant,
                description = null,
                amountMinor = amount,
                direction = directionFor(expenseFlag),
                instrument = source.instrument,
                category = category,
                institution = source.institution,
                occurredAt = occurredAt,
                notes = value(row, columns.note).trim(),
                tag = value(row, columns.tags).trim(),
                parseStatus = if (category.id == Categories.Uncategorized.id) {
                    ParseStatus.NEEDS_REVIEW
                } else {
                    ParseStatus.PARSED
                },
                timeMissing = explicitTime == null,
            )
        }

        return HistoricParsedRows(incoming, errors)
    }

    /** Calendar-month span of all valid dated rows, for the month/year prompt. */
    fun fileRange(table: List<List<String>>): HistoricFileRange? {
        if (table.size < 2) return null
        val headerIndex = TransactionHeader.headerRowIndex(table)
        if (headerIndex < 0) return null
        val columns = TransactionHeader.indicesFor(table[headerIndex]) ?: return null

        var from: LocalDate? = null
        var to: LocalDate? = null
        table.drop(headerIndex + 1).forEach { row ->
            val date = parseDate(
                value(row, columns.date),
                parseMonthHint(value(row, columns.month)),
            )?.date ?: return@forEach
            val currentFrom = from
            val currentTo = to
            if (currentFrom == null || date.isBefore(currentFrom)) from = date
            if (currentTo == null || date.isAfter(currentTo)) to = date
        }
        val first = from ?: return null
        val last = to ?: return null
        return HistoricFileRange(
            firstMonth = YearMonth.from(first),
            lastMonth = YearMonth.from(last),
        )
    }

    private fun inRange(
        transaction: Transaction,
        start: LocalDate,
        end: LocalDate,
    ): Boolean {
        val date = transaction.occurredAt.atZone(AppZone).toLocalDate()
        return !date.isBefore(start) && !date.isAfter(end)
    }

    private data class ContentKey(
        val merchant: String,
        val amountMinor: Long,
        val hour: Int,
        val minute: Int,
        val source: String,
    )

    private fun contentKey(transaction: Transaction): ContentKey {
        val local = transaction.occurredAt.atZone(AppZone)
        return ContentKey(
            merchant = transaction.merchant.trim().lowercase(Locale.ROOT),
            amountMinor = transaction.amountMinor,
            hour = local.hour,
            minute = local.minute,
            source = SourceAccount.of(transaction).label.trim().lowercase(Locale.ROOT),
        )
    }

    /**
     * Older builds imported a dd/MM date as MM/dd, leaving phantom rows in the months
     * just before the file's real first month (for example Jan–Jun 2015 before Jul
     * 2015). Those rows are outside the normal replacement window, so drop a row when
     * it was created by a historic import, sits earlier in the same year, and matches
     * an incoming row on merchant, amount, time and source.
     */
    private fun isStaleMisparsedRow(
        transaction: Transaction,
        windowStart: LocalDate,
        incomingKeys: Set<ContentKey>,
    ): Boolean {
        if (transaction.deleted || !transaction.id.startsWith("hist_")) return false
        val date = transaction.occurredAt.atZone(AppZone).toLocalDate()
        if (date.year != windowStart.year || !date.isBefore(windowStart)) return false
        return contentKey(transaction) in incomingKeys
    }

    private fun resolveCategory(raw: String): Category {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return Categories.Uncategorized

        val key = trimmed.uppercase(Locale.ROOT).replace(Regex("\\s+"), " ")
        val name = (categoryAliases[key] ?: titleCase(trimmed)).take(40)
        if (name.equals(Categories.Uncategorized.name, ignoreCase = true)) {
            return Categories.Uncategorized
        }
        existingCategories().firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?.let { return it }
        return addCategory(name) ?: Categories.Uncategorized
    }

    private fun directionFor(expenseFlag: String): Direction {
        val flag = expenseFlag.trim().uppercase(Locale.ROOT)
        return if (flag in setOf("NO", "N", "FALSE", "0", "INCOME")) {
            Direction.NON_EXPENSE
        } else {
            Direction.EXPENSE
        }
    }

    private fun parseSource(raw: String): PaymentSource {
        val text = raw.trim()
        if (text.isEmpty() || text.equals("bank", true) || text.equals("bank account", true)) {
            return PaymentSource(Instrument.BANK, null)
        }
        if (text.startsWith("cash", ignoreCase = true)) {
            return PaymentSource(Instrument.CASH, null)
        }
        if (text.equals("credit card", true)) {
            return PaymentSource(Instrument.CREDIT_CARD, null)
        }
        if (text.equals("debit card", true)) {
            return PaymentSource(Instrument.DEBIT_CARD, null)
        }

        val lower = text.lowercase(Locale.ROOT)
        val instrument = when {
            lower.contains("credit") -> Instrument.CREDIT_CARD
            lower.contains("debit") -> Instrument.DEBIT_CARD
            lower.contains("card") -> Instrument.CREDIT_CARD
            lower.contains("upi") -> Instrument.UPI
            lower.contains("wallet") || lower.contains("paytm") -> Instrument.WALLET
            lower.contains("net banking") || lower.contains("netbanking") -> Instrument.NETBANKING
            else -> Instrument.BANK
        }
        val suffix = Regex("""(\d{3,4})\s*$""").find(text)?.groupValues?.get(1)
        val known = Institutions.all
            .filter { text.contains(it.name, ignoreCase = true) }
            .maxByOrNull { it.name.length }
        if (known != null) {
            return PaymentSource(instrument, known.copy(accountSuffix = suffix))
        }

        val name = text
            .replace(Regex("(?i)credit card|debit card|credit|debit|card|account|upi|wallet|unknown"), " ")
            .replace(Regex("""(?i)\b(?:x{2,}|\*{2,})\b"""), " ")
            .replace(Regex("""[\s\-]*\d{3,4}\s*$"""), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { "Bank" }
        val id = "inst_import_" + name.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]"), "")
            .ifBlank { "bank" }
            .take(20)
        return PaymentSource(instrument, Institution(id, name, suffix))
    }

    private data class ParsedDate(val date: LocalDate, val time: LocalTime?)

    private fun parseDate(raw: String, monthHint: YearMonth?): ParsedDate? {
        val text = raw.trim().removePrefix("'")
        if (text.isBlank()) return null

        val numeric = text.toDoubleOrNull()
        if (numeric != null && numeric in 20_000.0..80_000.0) {
            val days = floor(numeric).toLong()
            val date = LocalDate.of(1899, 12, 30).plusDays(days)
            if (date.year !in 2000..2100) return null
            val fraction = numeric - days
            val time = if (fraction > 0.00001) timeFromFraction(fraction) else null
            return ParsedDate(reconcileWithMonth(date, monthHint), time)
        }

        // Some sheets write date and time in one cell: "18-11-2026 11:33 AM".
        combinedDateTime.find(text)?.let { match ->
            parseDateOnly(match.groupValues[1], monthHint)?.let { date ->
                return ParsedDate(date, parseTime(match.groupValues[2]))
            }
        }

        return parseDateOnly(text, monthHint)?.let { ParsedDate(it, null) }
    }

    /**
     * Serial dates are already concrete values, so a spreadsheet that misparsed
     * dd/MM as MM/dd (or has a year/month typo) can only be recovered with the
     * MONTH column. Try the three corrections the workbook needs, in order: swap
     * day/month, hint year, then hint month. No hint or no match leaves it alone.
     */
    private fun reconcileWithMonth(date: LocalDate, hint: YearMonth?): LocalDate {
        if (hint == null || YearMonth.from(date) == hint) return date

        val swapped = runCatching {
            LocalDate.of(date.year, date.dayOfMonth, date.monthValue)
        }.getOrNull()
        if (swapped != null && YearMonth.from(swapped) == hint) return swapped

        val correctedYear = runCatching {
            LocalDate.of(hint.year, date.monthValue, date.dayOfMonth)
        }.getOrNull()
        if (correctedYear != null && YearMonth.from(correctedYear) == hint) return correctedYear

        val correctedMonth = runCatching {
            LocalDate.of(date.year, hint.monthValue, date.dayOfMonth)
        }.getOrNull()
        if (correctedMonth != null && YearMonth.from(correctedMonth) == hint) return correctedMonth

        return date
    }

    private fun parseDateOnly(text: String, monthHint: YearMonth?): LocalDate? {
        numericDate.find(text)?.let { match ->
            val first = match.groupValues[1].toIntOrNull() ?: return@let
            val second = match.groupValues[2].toIntOrNull() ?: return@let
            val rawYear = match.groupValues[3].toIntOrNull() ?: return@let
            val year = if (rawYear < 100) 2000 + rawYear else rawYear

            val dayFirst = runCatching { LocalDate.of(year, second, first) }.getOrNull()
            val monthFirst = runCatching { LocalDate.of(year, first, second) }.getOrNull()
            chooseDate(dayFirst, monthFirst, monthHint)?.let { return acceptYear(it) }
        }

        dateFormats.forEach { formatter ->
            runCatching { LocalDate.parse(text, formatter) }
                .getOrNull()
                ?.let { return acceptYear(it) }
        }
        return null
    }

    /**
     * Spreadsheets mix dd/MM and MM/dd. When both readings are valid the MONTH column
     * decides; otherwise day-first (the Indian convention) wins.
     */
    private fun chooseDate(
        dayFirst: LocalDate?,
        monthFirst: LocalDate?,
        hint: YearMonth?,
    ): LocalDate? {
        if (dayFirst == null) return monthFirst
        if (monthFirst == null) return dayFirst
        if (dayFirst == monthFirst) return dayFirst
        if (hint != null) {
            val dayMatches = YearMonth.from(dayFirst) == hint
            val monthMatches = YearMonth.from(monthFirst) == hint
            if (dayMatches && !monthMatches) return dayFirst
            if (monthMatches && !dayMatches) return monthFirst
        }
        return dayFirst
    }

    /** Corrects obvious century typos such as 3016 -> 2016 and rejects nonsense years. */
    private fun acceptYear(date: LocalDate): LocalDate? {
        val fixed = if (date.year in 3000..3099) date.withYear(date.year - 1000) else date
        return fixed.takeIf { it.year in 2000..2100 }
    }

    private fun parseMonthHint(raw: String): YearMonth? {
        val text = raw.trim()
        if (text.isBlank()) return null
        monthHintFormats.forEach { formatter ->
            runCatching { YearMonth.parse(text, formatter) }
                .getOrNull()
                ?.let { return it }
        }
        return null
    }

    private fun parseTime(raw: String): LocalTime? {
        val text = raw.trim().removePrefix("'")
        if (text.isBlank()) return null
        text.toDoubleOrNull()?.let { return timeFromFraction(it) }

        val match = timePattern.find(text.uppercase(Locale.ROOT)) ?: return null
        val hour = match.groupValues[1].toIntOrNull() ?: return null
        val minute = match.groupValues[2].toIntOrNull() ?: return null
        val second = match.groupValues[3].toIntOrNull() ?: 0
        val meridiem = match.groupValues[4]
        val adjusted = when (meridiem) {
            "PM" -> if (hour % 12 == 0) 12 else hour % 12 + 12
            "AM" -> if (hour == 12) 0 else hour % 12
            else -> hour
        }
        if (adjusted !in 0..23 || minute !in 0..59 || second !in 0..59) return null
        return LocalTime.of(adjusted, minute, second)
    }

    private fun timeFromFraction(value: Double): LocalTime? {
        if (value < 0.0 || value >= 1.0) return null
        val seconds = (value * 86_400).toLong().coerceIn(0, 86_399)
        return LocalTime.ofSecondOfDay(seconds)
    }

    private fun parseAmount(raw: String): Long? {
        val cleaned = raw.replace(Regex("[^0-9.,\\-]"), "")
            .replace(",", "")
        val decimal = cleaned.toBigDecimalOrNull() ?: return null
        return decimal.abs()
            .movePointRight(2)
            .setScale(0, RoundingMode.HALF_UP)
            .toLong()
    }

    private fun value(row: List<String>, index: Int): String =
        if (index in row.indices) row[index] else ""

    private fun titleCase(value: String): String =
        value.lowercase(Locale.ROOT)
            .split(Regex("\\s+"))
            .joinToString(" ") { word ->
                if (word == "&") "&" else word.replaceFirstChar { it.titlecase(Locale.ROOT) }
            }
            .trim()

    private companion object {
        val dateFormats: List<DateTimeFormatter> = listOf(
            "yyyy-MM-dd",
            "yyyy/MM/dd",
            "dd-MMM-yyyy",
            "dd-MMM-yy",
            "d-MMM-yy",
            "dd MMM yyyy",
            "d MMM yyyy",
            "dd MMM yy",
            "d MMM yy",
        ).map { pattern ->
            DateTimeFormatterBuilder()
                .parseCaseInsensitive()
                .appendPattern(pattern)
                .toFormatter(Locale.ENGLISH)
        }

        val monthHintFormats: List<DateTimeFormatter> = listOf(
            "MMM yyyy",
            "MMM yy",
            "MMM-yyyy",
            "MMM-yy",
        ).map { pattern ->
            DateTimeFormatterBuilder()
                .parseCaseInsensitive()
                .appendPattern(pattern)
                .toFormatter(Locale.ENGLISH)
        }

        val numericDate = Regex("""^(\d{1,2})[./-](\d{1,2})[./-](\d{2,4})$""")
        val timePattern = Regex("""(\d{1,2}):(\d{2})(?::(\d{2}))?\s*(AM|PM)?""")
        val combinedDateTime = Regex(
            """^(.+?)\s+(\d{1,2}:\d{2}(?::\d{2})?\s*(?:AM|PM)?)$""",
            RegexOption.IGNORE_CASE,
        )

        /** Common category spellings mapped onto the built-in categories. */
        val categoryAliases = mapOf(
            "FOOD & DRINKS" to "Dining",
            "FOOD AND DRINKS" to "Dining",
            "FOOD" to "Dining",
            "DINING" to "Dining",
            "DINE" to "Dining",
            "GROCERIES" to "Groceries",
            "GROCERY" to "Groceries",
            "HEALTH" to "Health",
            "MEDICAL" to "Health",
            "TRANSPORT" to "Transport",
            "SHOPPING" to "Shopping",
            "CLOTHS AND ACCESSORIES" to "Shopping",
            "CLOTHS & ACCESSORIES" to "Shopping",
            "CLOTHING" to "Shopping",
            "ENTERTAINMENT" to "Entertainment",
            "TRAVEL" to "Travel",
            "BILLS" to "Bills",
            "UTILITY" to "Bills",
            "UTILITIES" to "Bills",
            "BILL PAYMENT" to "Bills",
            "TELEPHONE" to "Bills",
            "RECHARGE" to "Bills",
            "RENT" to "Rent",
            "EDUCATION" to "Learning",
            "LEARNING" to "Learning",
            "TRANSFER" to "Transfers",
            "TRANSFERS" to "Transfers",
            "ACCOUNT TRANSFER" to "Transfers",
            "KIDS ECPENSES" to "Kids Expenses",
            "HOME APPLIANCES" to "Home Appliance",
        )
    }
}
