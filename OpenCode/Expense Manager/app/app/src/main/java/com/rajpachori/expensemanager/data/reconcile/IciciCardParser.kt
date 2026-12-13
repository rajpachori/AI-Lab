package com.rajpachori.expensemanager.data.reconcile

import com.rajpachori.expensemanager.model.Direction
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Reads the ICICI credit-card transaction table (D86):
 *
 * ```
 * Date | SerNo. | Transaction Details | Reward Points | Intl.# amount | Amount (in ₹)
 * ```
 *
 * Amounts are bare numbers — no `₹` prefix, unlike HDFC — and a credit carries a separate
 * `CR` marker after the amount. There is no clock anywhere in the layout, so rows arrive
 * with `time = null`. Reward points are numbers too, which is why the amount column starts
 * at x 500 rather than at the first numeric cell after the description.
 *
 * Completeness is the line count: every dated line must have produced a row.
 */
object IciciCardParser {

    private val dateFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ENGLISH)
    private val datePattern = Regex("""^\d{2}/\d{2}/\d{4}$""")

    /** `4315XXXXXXXX8002` — ICICI masks the middle of the card number. */
    private val cardNumberPattern = Regex("""\d{4}X{4,}\d{4}""")

    private val periodFormat = DateTimeFormatter.ofPattern("MMMM d yyyy", Locale.ENGLISH)
    private val periodPattern = Regex(
        """Statement\s+period\s*:?\s*([A-Za-z]{3,}\s+\d{1,2},?\s+\d{4})\s+(?:to|-)\s+([A-Za-z]{3,}\s+\d{1,2},?\s+\d{4})""",
        RegexOption.IGNORE_CASE,
    )
    private val referencePattern = Regex("""Ref#\s*(\d+)""", RegexOption.IGNORE_CASE)

    private const val DATE_START = 195f
    private const val DATE_END = 250f
    private const val DESCRIPTION_START = 300f
    private const val DESCRIPTION_END = 445f

    /** Right of the reward-points column. */
    private const val AMOUNT_START = 500f

    /** The `CR` marker sits immediately right of the amount. */
    private const val CREDIT_MARKER = 545f

    /** A wrapped merchant line sits this close under its own date line. */
    private const val WRAP_GAP = 6f

    fun parse(fileName: String, pages: List<StatementPage>): ParsedStatement? {
        if (pages.isEmpty()) return null
        val pageBands = pages.map { StatementColumns.bands(it.words) }
        val text = StatementColumns.textOf(pageBands.flatten())

        val last4 = cardNumberPattern.find(text)?.value?.takeLast(4) ?: return null
        val period = periodPattern.find(text)

        val rows = mutableListOf<StatementRow>()
        var expected = 0
        var skipped = 0
        var offending: String? = null

        pageBands.forEachIndexed { pageIndex, bands ->
            val anchorIndexes = bands.indices.filter { dateOf(bands[it]) != null }
            expected += anchorIndexes.size

            anchorIndexes.forEach { index ->
                val band = bands[index]
                val date = dateOf(band) ?: return@forEach
                val amount = StatementColumns.moneyIn(band, AMOUNT_START).lastOrNull()
                val amountMinor = amount?.let { StatementColumns.toMinor(it.text) }
                if (amountMinor == null) {
                    // The amount column is the one thing this layout can lose, and the row
                    // text is only available here (D96).
                    if (offending == null) {
                        offending = StatementOffending.line(pageIndex + 1, band) +
                            " — no amount could be read"
                    }
                    skipped++
                    return@forEach
                }

                val isCredit = band.any {
                    it.text.equals("CR", ignoreCase = true) && it.x0 >= CREDIT_MARKER
                }
                val description = descriptionOf(bands, index)
                rows += StatementRow(
                    date = date,
                    time = null,
                    description = description,
                    amountMinor = amountMinor,
                    direction = if (isCredit) Direction.NON_EXPENSE else Direction.EXPENSE,
                    reference = referencePattern.find(description)?.groupValues?.get(1),
                    kind = StatementKind.ICICI_CARD,
                    accountLast4 = last4,
                )
            }
        }

        return ParsedStatement(
            fileName = fileName,
            kind = StatementKind.ICICI_CARD,
            accountLast4 = last4,
            periodStart = period?.groupValues?.get(1)?.toDate(periodFormat),
            periodEnd = period?.groupValues?.get(2)?.toDate(periodFormat),
            rows = rows,
            skipped = skipped,
            control = controlOf(rows.size, expected, offending),
        )
    }

    private fun descriptionOf(bands: List<List<StatementWord>>, index: Int): String {
        val band = bands[index]
        val builder = StringBuilder(
            StatementColumns.textIn(band, DESCRIPTION_START, DESCRIPTION_END),
        )
        // A merchant name long enough to wrap continues on the next band, which holds
        // nothing but description-column words. Legal text further down the page has words
        // outside that column, so it is never mistaken for a wrapped row.
        val next = bands.getOrNull(index + 1)
        if (next != null) {
            val gap = next.first().top - band.first().top
            val insideColumn = next.all { it.x0 >= DESCRIPTION_START && it.x0 < DESCRIPTION_END }
            if (gap > 0f && gap <= WRAP_GAP && insideColumn && dateOf(next) == null) {
                builder.append(' ')
                builder.append(StatementColumns.textIn(next, DESCRIPTION_START, DESCRIPTION_END))
            }
        }
        return builder.toString().replace(Regex("\\s+"), " ").trim()
    }

    private fun controlOf(read: Int, expected: Int, offending: String?): StatementControl {
        if (expected == 0) return StatementControl(false, "No transaction lines were found.")
        if (read != expected) {
            return StatementControl(
                false,
                "Read $read of $expected transaction lines.",
                offending,
            )
        }
        return StatementControl(true, "$expected transaction lines read.")
    }

    private fun dateOf(band: List<StatementWord>): LocalDate? = band
        .firstOrNull { datePattern.matches(it.text) && it.x0 >= DATE_START && it.x0 < DATE_END }
        ?.text
        ?.toDate(dateFormat)

    private fun String.toDate(format: DateTimeFormatter): LocalDate? =
        runCatching { LocalDate.parse(replace(",", "").trim(), format) }.getOrNull()
}
