package com.rajpachori.expensemanager.data.reconcile

import com.rajpachori.expensemanager.model.Direction
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Reads the State Bank of India credit-card statement (D92):
 *
 * ```
 * Date | Transaction Details | Amount (₹) | marker
 * ```
 *
 * Three things separate it from the ICICI card layout.
 *
 * The date is **three words** - `18 Feb 26` - not a single `dd/MM/yyyy` token, so a row is
 * anchored by three consecutive words in the left column rather than by one pattern match.
 *
 * The direction is a **letter**, not a second money column: the amount is followed by its own
 * marker, and the statement's legend defines what each one means (`C` credit, `D` debit, and
 * `EN`, `FP`, `EMD`, `BT`, `M` for the encashment, flexipay, draft, transfer and instalment
 * debits). A dated line whose marker cannot be read is counted as unread rather than guessed
 * at, because guessing a direction would put the amount on the wrong side of the totals.
 *
 * The two pages do **not** share a column position - the amounts on the second page sit about
 * nine points right of the first page's - so nothing here uses an absolute x. The amount is the
 * rightmost money cell on the line and the marker is the first word right of it, which is true
 * on both pages.
 *
 * There is no running balance to check, so the printed account summary is the control: the
 * debits must add up to the printed Purchases & Other Debits plus the printed fee and interest
 * figure, and the credits to the printed payments figure. The printed identity between those
 * four and Total Outstanding is deliberately *not* a control: on the reference statement it is
 * two paise short of its own arithmetic, and a control the bank's own statement fails would
 * block every card import. An unreadable summary is reported incomplete, never trusted.
 */
object SbiCardParser {

    private val dateFormat = DateTimeFormatter.ofPattern("dd MMM yy", Locale.ENGLISH)
    private val periodFormat = DateTimeFormatter.ofPattern("dd MMM yy", Locale.ENGLISH)
    private val dayPattern = Regex("""^\d{2}$""")
    private val monthPattern = Regex("""^[A-Z][a-z]{2}$""")
    private val yearPattern = Regex("""^\d{2}$""")
    private val moneyPattern = Regex("""^[\d,]+\.\d{2}$""")
    private val markerPattern = Regex("""^[A-Z]{1,3}$""")

    private val periodPattern = Regex(
        """Statement\s+Period\s*:?\s*(\d{2}\s+[A-Za-z]{3}\s+\d{2})\s+to\s+(\d{2}\s+[A-Za-z]{3}\s+\d{2})""",
        RegexOption.IGNORE_CASE,
    )

    /** `XXXX XXXX XXXX XX55` - the card number with only its last digits in the clear. */
    private val cardMaskPattern = Regex("""X{4}\s+X{4}\s+X{4}\s+([X\d]{4})""")

    /** The legend's credits. Everything else it names is money spent on the card. */
    private val creditMarkers = setOf("C", "T")

    private val debitMarkers = setOf("D", "EN", "FP", "EMD", "BT", "M")

    /** The date words all end left of this, and the description starts right of it. */
    private const val DATE_END = 0.12f

    /** Left of this are the description columns; no amount is printed inside them. */
    private const val MONEY_START = 0.45f

    /** A wrapped description line sits at most this far under its own date line. */
    private const val WRAP_LEAD = 13f

    /** The summary row carries these five figures, left to right. */
    private const val SUMMARY_VALUES = 5

    private data class Summary(
        val previous: Long?,
        val credits: Long?,
        val debits: Long?,
        val fees: Long?,
        val outstanding: Long?,
    ) {
        val isComplete: Boolean
            get() = previous != null && credits != null && debits != null && fees != null &&
                outstanding != null
    }

    fun parse(fileName: String, pages: List<StatementPage>): ParsedStatement? {
        if (pages.isEmpty()) return null
        val pageBands = pages.map { it to StatementColumns.bands(it.words) }
        val text = StatementColumns.textOf(pageBands.flatMap { it.second })

        // A card statement prints the masked number rather than four digits, so the digits
        // found here may be fewer than four (D90). They are what identifies the card; the
        // rest is asked for rather than invented.
        val last4 = cardMaskPattern.find(text)
            ?.groupValues?.get(1)
            ?.filter { it.isDigit() }
            ?.takeIf { it.isNotEmpty() }
            ?: return null
        val period = periodPattern.find(text)
        val summary = summaryOf(pageBands)

        val rows = mutableListOf<StatementRow>()
        var expected = 0
        var skipped = 0
        var offending: String? = null

        pageBands.forEachIndexed { pageIndex, (page, bands) ->
            val width = page.width
            if (width <= 0f) return@forEachIndexed
            val anchors = bands.indices.mapNotNull { index ->
                dateOf(bands[index], width)?.let { index to it }
            }
            expected += anchors.size

            anchors.forEach { (index, date) ->
                val band = bands[index]
                val dateWords = date.words
                val amount = band
                    .filter { moneyPattern.matches(it.text) && it.x0 >= width * MONEY_START }
                    .maxByOrNull { it.x1 }
                val marker = amount?.let { money ->
                    band.filter { it.x0 > money.x1 && markerPattern.matches(it.text) }
                        .maxByOrNull { it.x0 }
                        ?.text
                }
                val amountMinor = amount?.let { StatementColumns.toMinor(it.text) }
                val credit = marker != null && marker in creditMarkers
                val debit = marker != null && marker in debitMarkers
                if (amountMinor == null || !(credit || debit)) {
                    // Name the line while the printed words are still here: by the results
                    // screen the row is gone and only the count survives (D96).
                    if (offending == null) {
                        offending = StatementOffending.line(pageIndex + 1, band) +
                            when {
                                amountMinor == null -> " — no amount could be read"
                                marker == null -> " — no debit/credit marker after the amount"
                                else -> " — marker \"$marker\" is not in the legend"
                            }
                    }
                    skipped++
                    return@forEach
                }

                rows += StatementRow(
                    date = date.value,
                    time = null,
                    description = descriptionOf(
                        bands = bands,
                        index = index,
                        width = width,
                        from = dateWords.last().x1,
                        to = amount.x0,
                    ),
                    amountMinor = amountMinor,
                    direction = if (credit) Direction.NON_EXPENSE else Direction.EXPENSE,
                    reference = null,
                    kind = StatementKind.SBI_CARD,
                    accountLast4 = last4,
                )
            }
        }

        return ParsedStatement(
            fileName = fileName,
            kind = StatementKind.SBI_CARD,
            accountLast4 = last4,
            periodStart = period?.groupValues?.get(1)?.toPeriodDate(),
            periodEnd = period?.groupValues?.get(2)?.toPeriodDate(),
            rows = rows,
            skipped = skipped,
            control = controlOf(rows, summary, expected, offending),
        )
    }

    /** `18 Feb 26` split into its three words, once they are known to be a date. */
    private data class DateWords(val value: LocalDate, val words: List<StatementWord>)

    private fun dateOf(band: List<StatementWord>, width: Float): DateWords? {
        val left = band.filter { it.x0 < width * DATE_END }
        if (left.size < 3) return null
        for (index in 0..left.size - 3) {
            val triple = left.subList(index, index + 3)
            if (!dayPattern.matches(triple[0].text)) continue
            if (!monthPattern.matches(triple[1].text)) continue
            if (!yearPattern.matches(triple[2].text)) continue
            if (triple[0].x0 >= triple[1].x0 || triple[1].x0 >= triple[2].x0) continue
            val value = triple.joinToString(" ") { it.text }.toDate() ?: continue
            return DateWords(value, triple)
        }
        return null
    }

    /**
     * The description sits between the date and the amount, and a merchant name long enough to
     * wrap continues on the next line. Only a line entirely inside those two edges can be that
     * continuation: the legal text and the summary below the table start left of the date
     * column, so they never qualify.
     */
    private fun descriptionOf(
        bands: List<List<StatementWord>>,
        index: Int,
        width: Float,
        from: Float,
        to: Float,
    ): String {
        val band = bands[index]
        val builder = StringBuilder(StatementColumns.textIn(band, from, to))
        val next = bands.getOrNull(index + 1)
        if (next != null && next.isNotEmpty()) {
            val gap = next.first().top - band.first().top
            val inside = next.all { it.x0 >= from && it.x0 < to }
            if (gap > 0f && gap <= WRAP_LEAD && inside && dateOf(next, width) == null) {
                builder.append(' ')
                builder.append(StatementColumns.textIn(next, from, to))
            }
        }
        return builder.toString().replace(Regex("\\s+"), " ").trim()
    }

    /**
     * The five printed figures under ACCOUNT SUMMARY, read left to right in the one band that
     * carries them: previous balance, payments and other credits, purchases and other debits,
     * fee/taxes/interest, total outstanding.
     */
    private fun summaryOf(
        pageBands: List<Pair<StatementPage, List<List<StatementWord>>>>,
    ): Summary? {
        pageBands.forEach { (_, bands) ->
            val heading = bands.indexOfFirst {
                StatementColumns.containsAny(StatementColumns.text(it), "account summary")
            }
            if (heading < 0) return@forEach
            val values = bands.drop(heading + 1).firstOrNull { band ->
                band.count { moneyPattern.matches(it.text) } >= SUMMARY_VALUES
            } ?: return@forEach

            val money = values
                .filter { moneyPattern.matches(it.text) }
                .sortedBy { it.x0 }
                .mapNotNull { StatementColumns.toMinor(it.text) }
            if (money.size < SUMMARY_VALUES) return@forEach
            return Summary(
                previous = money[0],
                credits = money[1],
                debits = money[2],
                fees = money[3],
                outstanding = money[4],
            )
        }
        return null
    }

    private fun controlOf(
        rows: List<StatementRow>,
        summary: Summary?,
        expected: Int,
        offending: String?,
    ): StatementControl {
        if (rows.isEmpty()) return StatementControl(false, "No transactions were found.")
        if (summary == null || !summary.isComplete) {
            return StatementControl(false, "The statement summary could not be read.")
        }
        if (rows.size != expected) {
            return StatementControl(
                false,
                "Read ${rows.size} of $expected dated rows.",
                offending,
            )
        }
        val debits = rows.filter { it.direction == Direction.EXPENSE }.sumOf { it.amountMinor }
        // The summary counts fees, taxes and interest apart from purchases, but both are
        // debits on the card, so the row sum has to be compared with their combined figure.
        if (debits != summary.debits!! + summary.fees!!) {
            return StatementControl(false, "Debits do not add up to the printed total.")
        }
        val credits = rows.filter { it.direction == Direction.NON_EXPENSE }.sumOf { it.amountMinor }
        if (credits != summary.credits) {
            return StatementControl(false, "Credits do not add up to the printed total.")
        }
        return StatementControl(true, "${rows.size} rows reconciled to the printed totals.")
    }

    private fun String.toDate(): LocalDate? =
        runCatching { LocalDate.parse(trim(), dateFormat) }.getOrNull()

    private fun String.toPeriodDate(): LocalDate? =
        runCatching {
            LocalDate.parse(trim().replace(Regex("\\s+"), " "), periodFormat)
        }.getOrNull()
}
