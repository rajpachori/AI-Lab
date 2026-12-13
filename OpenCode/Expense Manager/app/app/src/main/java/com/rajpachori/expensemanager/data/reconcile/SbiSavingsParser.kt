package com.rajpachori.expensemanager.data.reconcile

import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.ui.format.formatInr
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Reads the State Bank of India savings statement (D91):
 *
 * ```
 * Txn Date | Value Date | Description | Debit | Credit | Balance
 * ```
 *
 * Three things separate it from the ICICI savings layout. Every transaction line carries
 * **two dates**, and only the left-hand one is the transaction date: the second is the value
 * date, which for the PMSBY and PMJJBY renewals posted in July is months later than the date
 * the SMS for that debit carries. Only the left column anchors a row, so the pair cannot
 * double the read, and the transaction date is the one kept.
 *
 * The money columns are right-aligned, so they are told apart by their right edge rather than
 * by where they start: the debit amount ends near x 385, the credit near x 465 and the
 * balance near x 548. An empty cell prints `-`, which is not money and is not read as zero.
 *
 * The statement also prints its own summary, so the completeness control checks six
 * independent things rather than one (D69): the row count against the printed Dr/Cr counts,
 * each side's total against the printed totals, the derived opening against the printed
 * Brought Forward, the running chain, and the last balance against the printed Closing
 * Balance. None of them is relaxed to let a statement through.
 */
object SbiSavingsParser {

    private val dateFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ENGLISH)
    private val datePattern = Regex("""^\d{2}/\d{2}/\d{4}$""")
    private val periodFormat = DateTimeFormatter.ofPattern("dd-MM-yyyy", Locale.ENGLISH)
    private val periodPattern = Regex(
        """Statement\s+From\s*:?\s*(\d{2}-\d{2}-\d{4})\s*to\s*(\d{2}-\d{2}-\d{4})""",
        RegexOption.IGNORE_CASE,
    )
    private val accountPattern = Regex(
        """Account\s+Number\s*:?\s*(\d{6,})""",
        RegexOption.IGNORE_CASE,
    )
    private val moneyPattern = Regex("""^[\d,]+\.\d{2}$""")
    private val creditMarkerPattern = Regex("""^([\d,]+\.\d{2})CR$""")
    private val countPattern = Regex("""^\d+$""")

    // Columns as fractions of the page width, so the parser does not depend on the PDF's
    // point size. The two dates and the description column: the transaction date ends before
    // 0.12, the value date fills 0.13-0.21, and the description starts at 0.23.
    private const val TXN_DATE_END = 0.12f
    private const val NARRATION_START = 0.20f
    private const val NARRATION_END = 0.45f

    /** Right edges: a debit amount ends before 0.72, a credit before 0.86, a balance after. */
    private const val DEBIT_END = 0.72f
    private const val CREDIT_END = 0.86f

    // The summary block's six values sit under their own column headings.
    private const val BROUGHT_FORWARD_END = 0.18f
    private const val DEBIT_COUNT_END = 0.30f
    private const val CREDIT_COUNT_END = 0.40f
    private const val TOTAL_DEBITS_END = 0.57f
    private const val TOTAL_CREDITS_END = 0.75f

    /** How far above a date line its row's first description line sits. */
    private const val ROW_LEAD = 12f

    /** Page furniture that would otherwise be read as the last row's description. */
    private val furniture = arrayOf(
        "page no",
        "statement summary",
        "brought forward",
        "computer generated",
        "please do not share",
    )

    private data class Draft(
        val date: LocalDate?,
        val narration: String,
        val withdrawal: Long?,
        val deposit: Long?,
        val balance: Long?,
    )

    /** The figures the statement prints under Statement Summary, used as the control. */
    private data class Summary(
        val broughtForward: Long?,
        val debitCount: Int?,
        val creditCount: Int?,
        val totalDebits: Long?,
        val totalCredits: Long?,
        val closing: Long?,
    ) {
        val isComplete: Boolean
            get() = broughtForward != null && debitCount != null && creditCount != null &&
                totalDebits != null && totalCredits != null && closing != null
    }

    private fun topOf(band: List<StatementWord>): Float = band.minOf { it.top }

    fun parse(fileName: String, pages: List<StatementPage>): ParsedStatement? {
        if (pages.isEmpty()) return null
        val pageBands = pages.map { it to StatementColumns.bands(it.words) }
        val text = StatementColumns.textOf(pageBands.flatMap { it.second })

        val last4 = accountPattern.find(text)?.groupValues?.get(1)?.takeLast(4) ?: return null
        val period = periodPattern.find(text)
        val summary = summaryOf(pageBands)

        val drafts = mutableListOf<Draft>()
        var expected = 0
        var skipped = 0
        var unreadBand: List<StatementWord>? = null
        var unreadPage = 0
        var unreadReason: String? = null
        var unreadDraft = -1

        pageBands.forEachIndexed { pageIndex, (page, bands) ->
            val width = page.width
            if (width <= 0f) return@forEachIndexed
            val body = bodyOf(bands)
            val anchorIndexes = body.indices.filter { anchorDate(body[it], width) != null }
            if (anchorIndexes.isEmpty()) return@forEachIndexed

            val start = drafts.size
            anchorIndexes.forEachIndexed { position, index ->
                val band = body[index]
                val date = anchorDate(band, width)
                val cells = band.filter {
                    moneyPattern.matches(it.text) && it.x0 >= width * NARRATION_END
                }
                val debit = cells.firstOrNull { it.x1 <= width * DEBIT_END }
                val credit = cells.firstOrNull {
                    it.x1 > width * DEBIT_END && it.x1 <= width * CREDIT_END
                }
                val balance = cells.firstOrNull { it.x1 > width * CREDIT_END }
                // A row carries an amount in exactly one column. Both at once means the band
                // was misread, so the row is counted as unread rather than guessed at.
                val amount = if (debit != null && credit != null) null else debit ?: credit
                expected++
                if (date == null || amount == null) {
                    // Remember the band, not a sentence: the narration that tells two rows on
                    // the same date apart is only assembled after this loop (D96).
                    if (unreadBand == null) {
                        unreadBand = band
                        unreadPage = pageIndex + 1
                        unreadDraft = start + position
                        unreadReason = when {
                            date == null -> "the transaction date could not be read"
                            debit != null && credit != null ->
                                "both a debit and a credit were read"
                            else -> "no amount could be read"
                        }
                    }
                    skipped++
                }
                drafts += Draft(
                    date = date,
                    narration = "",
                    withdrawal = if (amount != null && debit != null) {
                        StatementColumns.toMinor(amount.text)
                    } else {
                        null
                    },
                    deposit = if (amount != null && credit != null) {
                        StatementColumns.toMinor(amount.text)
                    } else {
                        null
                    },
                    balance = balance?.let { StatementColumns.toMinor(it.text) },
                )
            }

            // A row's description begins on the line just above its date line and runs until
            // the next row begins. Bounding rows by where they start, rather than by which
            // date line they are nearest, keeps a long description with its own row.
            val anchorTops = anchorIndexes.map { topOf(body[it]) }
            val rowStarts = anchorIndexes.mapIndexed { position, index ->
                val anchorTop = anchorTops[position]
                body.indices
                    .filter { it < index && anchorTop - topOf(body[it]) <= ROW_LEAD }
                    .minByOrNull { anchorTop - topOf(body[it]) }
                    ?.let { topOf(body[it]) }
                    ?: anchorTop
            }
            val groups = MutableList(anchorIndexes.size) { mutableListOf<Int>() }
            body.indices.forEach { index ->
                if (index in anchorIndexes) return@forEach
                val position = rowStarts
                    .indexOfLast { it <= topOf(body[index]) + 0.01f }
                // Above the first row's first description line is page furniture that
                // survived the trim, and belongs to no row at all.
                if (position < 0) return@forEach
                groups[position.coerceAtMost(anchorIndexes.size - 1)] += index
            }

            groups.forEachIndexed { position, bandIndexes ->
                val draft = drafts.getOrNull(start + position) ?: return@forEachIndexed
                val pieces = buildList {
                    val onDateLine = StatementColumns.textIn(
                        body[anchorIndexes[position]],
                        width * NARRATION_START,
                        width * NARRATION_END,
                    )
                    if (onDateLine.isNotBlank()) add(anchorTops[position] to onDateLine)
                    bandIndexes.forEach { index ->
                        val line = StatementColumns.textIn(
                            body[index],
                            width * NARRATION_START,
                            width * NARRATION_END,
                        )
                        if (line.isNotBlank()) add(topOf(body[index]) to line)
                    }
                }
                drafts[start + position] = draft.copy(
                    narration = pieces.sortedBy { it.first }
                        .joinToString(" ") { it.second }
                        .replace(Regex("\\s+"), " ")
                        .trim(),
                )
            }
        }

        val rows = drafts.mapNotNull { draft ->
            val date = draft.date ?: return@mapNotNull null
            val amount = draft.withdrawal ?: draft.deposit ?: return@mapNotNull null
            if (amount <= 0) return@mapNotNull null
            StatementRow(
                date = date,
                time = null,
                description = draft.narration,
                amountMinor = amount,
                direction = if (draft.withdrawal != null) {
                    Direction.EXPENSE
                } else {
                    Direction.NON_EXPENSE
                },
                reference = null,
                kind = StatementKind.SBI_SAVINGS,
                accountLast4 = last4,
                balanceMinor = draft.balance,
            )
        }

        return ParsedStatement(
            fileName = fileName,
            kind = StatementKind.SBI_SAVINGS,
            accountLast4 = last4,
            periodStart = period?.groupValues?.get(1)?.toDate(periodFormat),
            periodEnd = period?.groupValues?.get(2)?.toDate(periodFormat),
            rows = rows,
            skipped = skipped,
            control = controlOf(
                rows,
                summary,
                expected,
                unreadBand?.let { band ->
                    StatementOffending.line(
                        page = unreadPage,
                        band = band,
                        description = drafts.getOrNull(unreadDraft)?.narration,
                        reason = unreadReason,
                    )
                },
            ),
        )
    }

    /**
     * The transaction body, without the page footer and without the closing summary block,
     * which on the last page sits directly under the final row and would otherwise be read
     * as that row's description.
     */
    private fun bodyOf(bands: List<List<StatementWord>>): List<List<StatementWord>> {
        if (bands.isEmpty()) return emptyList()
        val cutoff = bands
            .filter { StatementColumns.containsAny(StatementColumns.text(it), *furniture) }
            .minOfOrNull { topOf(it) }
        return if (cutoff == null) bands else bands.filter { topOf(it) < cutoff - 1f }
    }

    /**
     * The six printed figures. The values sit in one band under their headings, so they are
     * read by column rather than by chasing labels through the text: the brought-forward and
     * closing figures carry a `CR` marker, the counts are bare integers, and the two totals
     * are plain amounts between them.
     */
    private fun summaryOf(
        pageBands: List<Pair<StatementPage, List<List<StatementWord>>>>,
    ): Summary? {
        pageBands.forEach { (page, bands) ->
            val width = page.width
            if (width <= 0f) return@forEach
            val band = bands.firstOrNull { band ->
                band.any { creditMarkerPattern.matches(it.text) && it.x0 < width * BROUGHT_FORWARD_END }
            } ?: return@forEach

            fun amountIn(from: Float, to: Float): Long? = band
                .firstOrNull { it.x0 >= width * from && it.x0 < width * to }
                ?.let { creditMarkerPattern.find(it.text)?.groupValues?.get(1) ?: it.text }
                ?.takeIf { moneyPattern.matches(it) }
                ?.let { StatementColumns.toMinor(it) }

            fun countIn(from: Float, to: Float): Int? = band
                .firstOrNull {
                    countPattern.matches(it.text) && it.x0 >= width * from && it.x0 < width * to
                }
                ?.text
                ?.toIntOrNull()

            return Summary(
                broughtForward = amountIn(0f, BROUGHT_FORWARD_END),
                debitCount = countIn(BROUGHT_FORWARD_END, DEBIT_COUNT_END),
                creditCount = countIn(DEBIT_COUNT_END, CREDIT_COUNT_END),
                totalDebits = amountIn(CREDIT_COUNT_END, TOTAL_DEBITS_END),
                totalCredits = amountIn(TOTAL_DEBITS_END, TOTAL_CREDITS_END),
                closing = amountIn(TOTAL_CREDITS_END, 1f),
            )
        }
        return null
    }

    private fun controlOf(
        rows: List<StatementRow>,
        summary: Summary?,
        expected: Int,
        unread: String?,
    ): StatementControl {
        if (rows.isEmpty()) return StatementControl(false, "No transactions were found.")
        if (summary == null || !summary.isComplete) {
            return StatementControl(false, "The statement summary could not be read.")
        }
        val printed = summary.debitCount!! + summary.creditCount!!
        if (expected != rows.size) {
            return StatementControl(
                false,
                "Read ${rows.size} of $expected dated rows.",
                unread,
            )
        }
        if (rows.size != printed) {
            return StatementControl(
                false,
                "Read ${rows.size} of $printed rows " +
                    "(${summary.debitCount} debit, ${summary.creditCount} credit).",
                unread,
            )
        }
        val debits = rows.filter { it.direction == Direction.EXPENSE }.sumOf { it.amountMinor }
        if (debits != summary.totalDebits) {
            return StatementControl(false, "Debits do not add up to the printed total.")
        }
        val credits = rows.filter { it.direction == Direction.NON_EXPENSE }.sumOf { it.amountMinor }
        if (credits != summary.totalCredits) {
            return StatementControl(false, "Credits do not add up to the printed total.")
        }

        val first = rows.first()
        val firstBalance = first.balanceMinor
            ?: return StatementControl(
                false,
                "Closing balance missing on ${first.date}.",
                StatementOffending.row(first, "no balance was read on this row"),
            )
        // The opening balance is not printed beside the first row, so derive it from that
        // row: an expense lowered the balance to reach it, so the previous balance was higher.
        var running = firstBalance -
            (if (first.direction == Direction.NON_EXPENSE) first.amountMinor else 0L) +
            (if (first.direction == Direction.EXPENSE) first.amountMinor else 0L)
        if (running != summary.broughtForward) {
            return StatementControl(
                false,
                "The opening balance does not match the printed one.",
                StatementOffending.row(
                    first,
                    "the printed Brought Forward is ${formatInr(summary.broughtForward!!)}",
                ),
            )
        }
        rows.forEach { row ->
            val balance = row.balanceMinor
                ?: return StatementControl(
                    false,
                    "Closing balance missing on ${row.date}.",
                    StatementOffending.row(row, "no balance was read on this row"),
                )
            val expectedBalance = running -
                (if (row.direction == Direction.EXPENSE) row.amountMinor else 0L) +
                (if (row.direction == Direction.NON_EXPENSE) row.amountMinor else 0L)
            if (balance != expectedBalance) {
                return StatementControl(
                    false,
                    "Balance chain breaks on ${row.date}.",
                    StatementOffending.row(
                        row,
                        StatementOffending.balances(balance, expectedBalance),
                    ),
                )
            }
            running = balance
        }
        if (running != summary.closing) {
            return StatementControl(
                false,
                "The closing balance does not match the printed one.",
                "Printed closing balance ${formatInr(summary.closing!!)}, " +
                    "the last row leaves ${formatInr(running)}.",
            )
        }
        return StatementControl(true, "${rows.size} rows reconciled to the closing balance.")
    }

    private fun anchorDate(band: List<StatementWord>, width: Float): LocalDate? = band
        .firstOrNull { datePattern.matches(it.text) && it.x0 < width * TXN_DATE_END }
        ?.text
        ?.toDate(dateFormat)

    private fun String.toDate(format: DateTimeFormatter): LocalDate? =
        runCatching { LocalDate.parse(trim(), format) }.getOrNull()
}
