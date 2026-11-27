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
    val skipped: Int,
    val errors: Int,
)

enum class HistoricImportMode { MERGE, REPLACE }

/** The date ranges that make an import overlap; used by the three-way warning. */
data class HistoricOverlap(
    val fileFrom: LocalDate,
    val fileTo: LocalDate,
    val existingFrom: LocalDate,
    val existingTo: LocalDate,
    val overlapFrom: LocalDate,
    val overlapTo: LocalDate,
)

/**
 * Imports a historic table with the same ten concepts as the exports, accepting the
 * column names real spreadsheets use (PLACE/DESC for merchant, ACCOUNT for source).
 *
 * Rows are added, never replace existing data. Rows whose date, amount, merchant and
 * source already match stored data are skipped; identical rows inside one file are
 * kept because they can be genuine repeat purchases. Unknown category names become
 * custom categories so years of history keep their labels.
 */
class HistoricImporter(
    private val repository: TransactionRepository,
    private val existingCategories: () -> List<Category>,
    private val addCategory: (String) -> Category?,
    private val prepareForRealData: suspend () -> Unit = {},
) {

    suspend fun importTable(
        table: List<List<String>>,
        mode: HistoricImportMode = HistoricImportMode.MERGE,
    ): HistoricImportResult {
        if (table.size < 2) return HistoricImportResult(0, 0, table.size)

        val headerIndex = TransactionHeader.headerRowIndex(table)
        if (headerIndex < 0) return HistoricImportResult(0, 0, table.size)
        val columns = TransactionHeader.indicesFor(table[headerIndex])
            ?: return HistoricImportResult(0, 0, table.size)

        val existingRows = if (mode == HistoricImportMode.MERGE) {
            repository.snapshot().filterNot { it.deleted }
        } else {
            emptyList()
        }
        val existingExact = existingRows.mapTo(mutableSetOf(), ::dedupKey)
        val existingLoose = existingRows.mapTo(mutableSetOf(), ::looseKey)
        var skipped = 0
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

            val time = parseTime(value(row, columns.time)) ?: parsedDate.time ?: LocalTime.MIDNIGHT
            val occurredAt = parsedDate.date.atTime(time).atZone(AppZone).toInstant()
            val source = parseSource(value(row, columns.source))
            val expenseFlag = value(row, columns.expense)

            val provisional = Transaction(
                id = "hist_",
                merchant = merchant,
                description = null,
                amountMinor = amount,
                direction = Direction.EXPENSE,
                instrument = source.instrument,
                category = Categories.Uncategorized,
                institution = source.institution,
                occurredAt = occurredAt,
            )
            if (existingExact.contains(dedupKey(provisional)) ||
                existingLoose.contains(looseKey(provisional))
            ) {
                skipped++
                return@forEach
            }

            val rawCategory = value(row, columns.category).trim()
            val category = resolveCategory(rawCategory)
            incoming += provisional.copy(
                id = "hist_" + UUID.randomUUID().toString().replace("-", "").take(14),
                direction = directionFor(expenseFlag, category.name),
                category = category,
                notes = value(row, columns.note).trim(),
                tag = value(row, columns.tags).trim(),
                parseStatus = if (category.id == Categories.Uncategorized.id) {
                    ParseStatus.NEEDS_REVIEW
                } else {
                    ParseStatus.PARSED
                },
            )
        }

        if (incoming.isEmpty()) {
            return HistoricImportResult(0, skipped, errors)
        }

        prepareForRealData()
        if (mode == HistoricImportMode.REPLACE) {
            val existing = repository.snapshot()
            val window = overlapWindow(existing.filterNot { it.deleted }, incoming)
            val kept = if (window == null) {
                existing
            } else {
                existing.filterNot { inWindow(it, window) }
            }
            repository.restoreAll(kept + incoming)
            return HistoricImportResult(incoming.size, skipped, errors)
        }
        val inserted = repository.addAll(incoming)
        return HistoricImportResult(inserted, skipped + (incoming.size - inserted), errors)
    }

    /**
     * The calendar-month window shared by existing rows and the file. Replace mode
     * removes only rows inside this window; everything outside it stays untouched.
     */
    private data class MonthWindow(val start: LocalDate, val end: LocalDate)

    private fun overlapWindow(
        existing: List<Transaction>,
        incoming: List<Transaction>,
    ): MonthWindow? {
        if (existing.isEmpty() || incoming.isEmpty()) return null
        val existingFrom = existing.minOf { it.occurredAt.atZone(AppZone).toLocalDate() }
        val existingTo = existing.maxOf { it.occurredAt.atZone(AppZone).toLocalDate() }
        val fileFrom = incoming.minOf { it.occurredAt.atZone(AppZone).toLocalDate() }
        val fileTo = incoming.maxOf { it.occurredAt.atZone(AppZone).toLocalDate() }

        val start = maxOf(existingFrom, fileFrom).withDayOfMonth(1)
        val endMonth = minOf(existingTo, fileTo)
        val end = endMonth.withDayOfMonth(endMonth.lengthOfMonth())
        return if (start.isAfter(end)) null else MonthWindow(start, end)
    }

    private fun inWindow(transaction: Transaction, window: MonthWindow): Boolean {
        val date = transaction.occurredAt.atZone(AppZone).toLocalDate()
        return !date.isBefore(window.start) && !date.isAfter(window.end)
    }

    /**
     * True when the file's date range intersects the live data already on the phone.
     * The caller uses this to offer Replace / Combine / Cancel before touching anything.
     */
    suspend fun findOverlap(table: List<List<String>>): HistoricOverlap? {
        if (table.size < 2) return null
        val headerIndex = TransactionHeader.headerRowIndex(table)
        if (headerIndex < 0) return null
        val columns = TransactionHeader.indicesFor(table[headerIndex]) ?: return null

        var fileFrom: LocalDate? = null
        var fileTo: LocalDate? = null
        table.drop(headerIndex + 1).forEach { row ->
            val date = parseDate(
                value(row, columns.date),
                parseMonthHint(value(row, columns.month)),
            )?.date ?: return@forEach
            val currentFrom = fileFrom
            val currentTo = fileTo
            if (currentFrom == null || date.isBefore(currentFrom)) fileFrom = date
            if (currentTo == null || date.isAfter(currentTo)) fileTo = date
        }
        val from = fileFrom ?: return null
        val to = fileTo ?: return null

        val live = repository.snapshot().filterNot { it.deleted }
        if (live.isEmpty()) return null
        val dates = live.map { it.occurredAt.atZone(AppZone).toLocalDate() }
        val existingFrom = dates.minOrNull() ?: return null
        val existingTo = dates.maxOrNull() ?: return null

        val overlaps = !from.isAfter(existingTo) && !existingFrom.isAfter(to)
        return if (overlaps) {
            val overlapStart = maxOf(from, existingFrom).withDayOfMonth(1)
            val overlapEndMonth = minOf(to, existingTo)
            HistoricOverlap(
                fileFrom = from,
                fileTo = to,
                existingFrom = existingFrom,
                existingTo = existingTo,
                overlapFrom = overlapStart,
                overlapTo = overlapEndMonth.withDayOfMonth(overlapEndMonth.lengthOfMonth()),
            )
        } else {
            null
        }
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

    private fun directionFor(expenseFlag: String, category: String): Direction {
        val flag = expenseFlag.trim().uppercase(Locale.ROOT)
        val isExpense = flag !in setOf("NO", "N", "FALSE", "0", "INCOME")
        if (isExpense) return Direction.EXPENSE
        if (category.equals(Categories.Transfers.name, ignoreCase = true) ||
            category.contains("transfer", ignoreCase = true)
        ) {
            return Direction.TRANSFER
        }
        if (category.contains("refund", ignoreCase = true)) return Direction.REFUND
        return Direction.INCOME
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
            return ParsedDate(date, time)
        }

        // Some sheets write date and time in one cell: "18-11-2026 11:33 AM".
        combinedDateTime.find(text)?.let { match ->
            parseDateOnly(match.groupValues[1], monthHint)?.let { date ->
                return ParsedDate(date, parseTime(match.groupValues[2]))
            }
        }

        return parseDateOnly(text, monthHint)?.let { ParsedDate(it, null) }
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

    private fun dedupKey(transaction: Transaction): String {
        val minute = transaction.occurredAt.toEpochMilli() / 60_000
        val merchant = transaction.merchant.lowercase(Locale.ROOT).trim()
        val source = SourceAccount.of(transaction).label.lowercase(Locale.ROOT)
        return "$minute|${transaction.amountMinor}|$merchant|$source"
    }

    /**
     * Looser identity used only when merging into existing data: the same day, amount
     * and merchant almost certainly means the overlapping import already contains the
     * row, even if its time or account label differs.
     */
    private fun looseKey(transaction: Transaction): String {
        val date = transaction.occurredAt.atZone(AppZone).toLocalDate()
        val merchant = transaction.merchant.lowercase(Locale.ROOT).trim()
        return "$date|${transaction.amountMinor}|$merchant"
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
            "FOOD & DRINKS" to "Food",
            "FOOD AND DRINKS" to "Food",
            "FOOD" to "Food",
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
            "EDUCATION" to "Education",
            "LEARNING" to "Education",
            "TRANSFER" to "Transfers",
            "TRANSFERS" to "Transfers",
            "ACCOUNT TRANSFER" to "Transfers",
            "KIDS ECPENSES" to "Kids Expenses",
            "HOME APPLIANCES" to "Home Appliance",
        )
    }
}
