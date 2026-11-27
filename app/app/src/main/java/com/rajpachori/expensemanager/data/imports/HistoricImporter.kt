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

/**
 * Imports a historic table with the same ten columns as the exports:
 * DATE, TIME, MONTH, MERCHANT, AMOUNT, SOURCE, EXPENSE, CATEGORY, TAGS, NOTE.
 *
 * Rows are added, never replace existing data. Duplicates (same minute, amount,
 * merchant and source) are skipped, and unknown category names become custom
 * categories so ten years of history keeps its labels.
 */
class HistoricImporter(
    private val repository: TransactionRepository,
    private val existingCategories: () -> List<Category>,
    private val addCategory: (String) -> Category?,
    private val prepareForRealData: suspend () -> Unit = {},
) {

    suspend fun importTable(table: List<List<String>>): HistoricImportResult {
        if (table.size < 2) return HistoricImportResult(0, 0, table.size)

        val headers = table.first().map(::normalizeHeader)
        val dateIndex = indexOf(headers, "DATE")
        val timeIndex = indexOf(headers, "TIME")
        val merchantIndex = indexOf(headers, "MERCHANT")
        val amountIndex = indexOf(headers, "AMOUNT")
        val sourceIndex = indexOf(headers, "SOURCE")
        val expenseIndex = indexOf(headers, "EXPENSE")
        val categoryIndex = indexOf(headers, "CATEGORY")
        val tagsIndex = indexOf(headers, "TAGS", "TAG")
        val noteIndex = indexOf(headers, "NOTE", "NOTES")

        if (dateIndex < 0 || merchantIndex < 0 || amountIndex < 0) {
            return HistoricImportResult(0, 0, table.size - 1)
        }

        val existing = repository.snapshot()
        val seen = existing.mapTo(mutableSetOf(), ::dedupKey)

        var skipped = 0
        var errors = 0
        val incoming = mutableListOf<Transaction>()

        table.drop(1).forEach { row ->
            if (row.all { it.isBlank() }) return@forEach
            val merchant = value(row, merchantIndex).trim()
            val amount = parseAmount(value(row, amountIndex))
            val parsedDate = parseDate(value(row, dateIndex))
            if (merchant.isBlank() || amount == null || amount <= 0 || parsedDate == null) {
                errors++
                return@forEach
            }

            val time = parseTime(value(row, timeIndex)) ?: parsedDate.time ?: LocalTime.MIDNIGHT
            val occurredAt = parsedDate.date.atTime(time).atZone(AppZone).toInstant()
            val source = parseSource(value(row, sourceIndex))
            val expenseFlag = value(row, expenseIndex)
            val rawCategory = value(row, categoryIndex).trim()
            val categoryName = rawCategory.ifBlank { Categories.Uncategorized.name }

            val provisional = Transaction(
                id = "hist_",
                merchant = merchant,
                description = null,
                amountMinor = amount,
                direction = directionFor(expenseFlag, categoryName),
                instrument = source.instrument,
                category = Categories.Uncategorized,
                institution = source.institution,
                occurredAt = occurredAt,
            )
            val key = dedupKey(provisional)
            if (!seen.add(key)) {
                skipped++
                return@forEach
            }

            val category = resolveCategory(categoryName)
            incoming += provisional.copy(
                id = "hist_" + UUID.randomUUID().toString().replace("-", "").take(14),
                category = category,
                notes = value(row, noteIndex).trim(),
                tag = value(row, tagsIndex).trim(),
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
        val inserted = repository.addAll(incoming)
        return HistoricImportResult(inserted, skipped + (incoming.size - inserted), errors)
    }

    private fun resolveCategory(raw: String): Category {
        val name = raw.trim().take(40)
        if (name.isBlank()) return Categories.Uncategorized
        existingCategories().firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?.let { return it }
        if (name.equals(Categories.Uncategorized.name, ignoreCase = true)) {
            return Categories.Uncategorized
        }
        return addCategory(name) ?: Categories.Uncategorized
    }

    private fun directionFor(expenseFlag: String, category: String): Direction {
        val flag = expenseFlag.trim().uppercase(Locale.ROOT)
        val isExpense = flag.isEmpty() || flag in setOf("YES", "Y", "TRUE", "1")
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
        if (text.equals("cash", true)) {
            return PaymentSource(Instrument.CASH, null)
        }

        val lower = text.lowercase(Locale.ROOT)
        val instrument = when {
            lower.contains("credit card") -> Instrument.CREDIT_CARD
            lower.contains("debit card") -> Instrument.DEBIT_CARD
            lower.contains("upi") -> Instrument.UPI
            lower.contains("wallet") -> Instrument.WALLET
            lower.contains("net banking") || lower.contains("netbanking") -> Instrument.NETBANKING
            else -> Instrument.BANK
        }
        val suffix = Regex("""(\d{3,4})\s*$""").find(text)?.groupValues?.get(1)
        val known = Institutions.all
            .filter { text.contains(it.name, ignoreCase = true) }
            .maxByOrNull { it.name.length }
        if (known != null) {
            return PaymentSource(
                instrument,
                known.copy(accountSuffix = suffix ?: known.accountSuffix),
            )
        }

        val name = text
            .replace(Regex("(?i)credit card|debit card|bank account|bank|account|upi|wallet"), "")
            .replace(Regex("""[\s\-]*\d{3,4}\s*$"""), "")
            .trim()
            .ifBlank { "Bank" }
        val id = "inst_import_" + name.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]"), "")
            .ifBlank { "bank" }
            .take(20)
        return PaymentSource(instrument, Institution(id, name, suffix))
    }

    private data class ParsedDate(val date: LocalDate, val time: LocalTime?)

    private fun parseDate(raw: String): ParsedDate? {
        val text = raw.trim().removePrefix("'")
        if (text.isBlank()) return null

        val numeric = text.toDoubleOrNull()
        if (numeric != null && numeric in 20_000.0..80_000.0) {
            val days = floor(numeric).toLong()
            val date = LocalDate.of(1899, 12, 30).plusDays(days)
            val fraction = numeric - days
            val time = if (fraction > 0.00001) timeFromFraction(fraction) else null
            return ParsedDate(date, time)
        }

        dateFormats.forEach { formatter ->
            runCatching { LocalDate.parse(text, formatter) }
                .getOrNull()
                ?.let { return ParsedDate(it, null) }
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

    private fun value(row: List<String>, index: Int): String =
        if (index in row.indices) row[index] else ""

    private fun indexOf(headers: List<String>, vararg names: String): Int {
        names.forEach { name ->
            val index = headers.indexOf(name)
            if (index >= 0) return index
        }
        return -1
    }

    private fun normalizeHeader(raw: String): String =
        raw.removePrefix("\uFEFF").trim().uppercase(Locale.ROOT)

    private companion object {
        val dateFormats: List<DateTimeFormatter> = listOf(
            "yyyy-MM-dd",
            "dd-MM-yyyy",
            "d-M-yyyy",
            "dd/MM/yyyy",
            "d/M/yyyy",
            "dd.MM.yyyy",
            "d.M.yyyy",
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

        val timePattern = Regex("""(\d{1,2}):(\d{2})(?::(\d{2}))?\s*(AM|PM)?""")
    }
}
