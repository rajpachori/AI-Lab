package com.rajpachori.expensemanager.data.reconcile

import com.rajpachori.expensemanager.model.Direction
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Reads the HDFC credit-card "Domestic Transactions" lines:
 * `dd/MM/yyyy| HH:mm DESCRIPTION [rewards] C amount`.
 * A `+ C` marker means a credit (refund, waiver or card payment); everything else is
 * a purchase.
 */
object HdfcCardParser {

    private val linePattern = Regex(
        """^(\d{2}/\d{2}/\d{4})\s*\|\s*(\d{2}:\d{2})\s+(.+)$""",
    )
    private val amountPattern = Regex("""[C₹]\s*([\d,]+\.\d{2})""")
    private val dateFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ENGLISH)
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
    private val periodPattern = Regex(
        """Billing Period\s+(\d{1,2}\s+\w{3},?\s+\d{4})\s*-\s*(\d{1,2}\s+\w{3},?\s+\d{4})""",
        RegexOption.IGNORE_CASE,
    )
    private val periodFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

    fun parse(fileName: String, lines: List<String>): ParsedStatement? {
        val text = lines.joinToString("\n")
        val last4 = Regex("""Credit Card No\.?\s*([\dX]+)""")
            .find(text)?.groupValues?.get(1)?.takeLast(4)
            ?: return null
        val period = periodPattern.find(text)
        val periodStart = period?.groupValues?.get(1)?.let {
            runCatching { LocalDate.parse(it.replace(",", ""), periodFormat) }.getOrNull()
        }
        val periodEnd = period?.groupValues?.get(2)?.let {
            runCatching { LocalDate.parse(it.replace(",", ""), periodFormat) }.getOrNull()
        }

        val rows = mutableListOf<StatementRow>()
        var unread: String? = null
        lines.forEach { raw ->
            val line = raw.trim()
            val match = linePattern.matchEntire(line) ?: return@forEach
            val (dateText, timeText, rest) = match.destructured
            val amount = amountPattern.findAll(rest).lastOrNull()
            if (amount == null) {
                if (unread == null) unread = StatementOffending.text("Line", line)
                return@forEach
            }
            val amountMinor = amount.groupValues[1]
                .replace(",", "")
                .toBigDecimalOrNull()
                ?.movePointRight(2)
                ?.setScale(0, RoundingMode.HALF_UP)
                ?.toLong()
            if (amountMinor == null) {
                if (unread == null) unread = StatementOffending.text("Line", line)
                return@forEach
            }
            val description = rest.substring(0, amount.range.first)
                .replace(Regex("""(?:\s*[+-]\s*\d+|\s*[+-])+\s*$"""), "")
                .trim()
            if (description.isBlank()) {
                if (unread == null) unread = StatementOffending.text("Line", line)
                return@forEach
            }

            val isCredit = Regex("""\+\s*[C₹]\s*[\d,]+\.\d{2}""").containsMatchIn(rest) ||
                listOf("PAYMENT", "REFUND", "CASHBACK", "REVERSAL", "WAIVER")
                    .any { description.uppercase(Locale.ROOT).contains(it) }

            rows += StatementRow(
                date = LocalDate.parse(dateText, dateFormat),
                time = LocalTime.parse(timeText, timeFormat),
                description = description,
                amountMinor = amountMinor,
                direction = if (isCredit) Direction.NON_EXPENSE else Direction.EXPENSE,
                reference = Regex("""Ref#\s*(\d+)""", RegexOption.IGNORE_CASE)
                    .find(description)?.groupValues?.get(1),
                kind = StatementKind.HDFC_CARD,
                accountLast4 = last4,
            )
        }

        return ParsedStatement(
            fileName = fileName,
            kind = StatementKind.HDFC_CARD,
            accountLast4 = last4,
            periodStart = periodStart,
            periodEnd = periodEnd,
            rows = rows,
            control = cardControl(lines, rows, unread),
        )
    }

    /**
     * Every date|time line should have produced a row. If a line failed the amount
     * pattern, the parsed count is lower and the statement is not fully covered.
     */
    private fun cardControl(
        lines: List<String>,
        rows: List<StatementRow>,
        unread: String?,
    ): StatementControl {
        val transactionLines = lines.count { linePattern.matches(it.trim()) }
        if (transactionLines == 0) {
            return StatementControl(false, "No transaction lines were found.")
        }
        if (rows.size != transactionLines) {
            return StatementControl(
                false,
                "Read ${rows.size} of $transactionLines transaction lines.",
                unread,
            )
        }
        return StatementControl(true, "$transactionLines transaction lines read.")
    }
}
