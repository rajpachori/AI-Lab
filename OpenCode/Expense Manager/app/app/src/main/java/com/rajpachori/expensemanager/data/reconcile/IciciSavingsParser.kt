package com.rajpachori.expensemanager.data.reconcile

import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.ui.format.formatInr
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Reads the ICICI savings statement layout (D86):
 *
 * ```
 * S No. | Transaction Date | Cheque Number | Transaction Remarks | Withdrawal | Deposit | Balance
 * ```
 *
 * Two things make this different from the HDFC savings parser. Dates are `dd.MM.yyyy`, and a
 * row's remarks wrap over several lines that sit **above and below** the line carrying the
 * date and the amounts — so a row is rebuilt from vertical bands, and each prose band is
 * attached to the date line it is vertically closest to. Column positions are absolute x
 * ranges because the amounts are right-aligned and column-by-character-offset would drift.
 *
 * The running balance chain is the completeness control (D69). If a row is missed or misread,
 * one transition will not equal the printed balance.
 */
object IciciSavingsParser {

    private val dateFormat = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.ENGLISH)
    private val datePattern = Regex("""^\d{2}\.\d{2}\.\d{4}$""")
    private val periodFormat = DateTimeFormatter.ofPattern("MMMM d yyyy", Locale.ENGLISH)
    private val periodPattern = Regex(
        """period\s+([A-Za-z]{3,}\s+\d{1,2},?\s+\d{4})\s*(?:-|to)\s*([A-Za-z]{3,}\s+\d{1,2},?\s+\d{4})""",
        RegexOption.IGNORE_CASE,
    )
    private val accountPattern = Regex(
        """Statement\s+of\s+Transactions\s+in\s+Account\s*no\.?\s*(\d{6,})""",
        RegexOption.IGNORE_CASE,
    )

    private const val DATE_START = 55f
    private const val DATE_END = 130f
    private const val NARRATION_START = 130f

    /** Remarks never start right of x 360; the withdrawal column starts at 427. */
    private const val NARRATION_END = 420f

    /** The three money columns all begin right of the remarks block. */
    private const val AMOUNT_START = 400f

    /**
     * Withdrawals are right-aligned at x1 453 and deposits at x1 520, so the split sits
     * between them and does not depend on how many digits an amount happens to have.
     */
    private const val DEPOSIT_CUT = 487f

    private const val HEADER_GAP = 3f

    /** How far above a date line its row's first remark line sits. */
    private const val ROW_LEAD = 12f

    private fun topOf(band: List<StatementWord>): Float = band.minOf { it.top }

    private data class Draft(
        val date: LocalDate?,
        val narration: String,
        val withdrawal: Long?,
        val deposit: Long?,
        val balance: Long?,
    )

    fun parse(fileName: String, pages: List<StatementPage>): ParsedStatement? {
        if (pages.isEmpty()) return null
        val pageBands = pages.map { StatementColumns.bands(it.words) }
        val text = StatementColumns.textOf(pageBands.flatten())

        val last4 = accountPattern.find(text)?.groupValues?.get(1)?.takeLast(4) ?: return null
        val period = periodPattern.find(text)

        val drafts = mutableListOf<Draft>()
        var expected = 0
        var skipped = 0
        var unreadBand: List<StatementWord>? = null
        var unreadPage = 0
        var unreadReason: String? = null
        var unreadDraft = -1

        pageBands.forEachIndexed { pageIndex, bands ->
            val body = bodyOf(bands)
            val anchorIndexes = body.indices.filter { anchorDate(body[it]) != null }
            if (anchorIndexes.isEmpty()) return@forEachIndexed

            val start = drafts.size
            anchorIndexes.forEachIndexed { position, index ->
                val band = body[index]
                val date = anchorDate(band)
                val cells = StatementColumns.moneyIn(band, AMOUNT_START)
                if (date == null || cells.size != 2) {
                    if (unreadBand == null) {
                        unreadBand = band
                        unreadPage = pageIndex + 1
                        unreadDraft = start + position
                        unreadReason = if (date == null) {
                            "the transaction date could not be read"
                        } else {
                            "${cells.size} amount columns were read, expected 2"
                        }
                    }
                    skipped++
                }
                val amount = cells.getOrNull(cells.size - 2)
                val balance = cells.lastOrNull()
                val isDeposit = amount != null && amount.x1 > DEPOSIT_CUT
                expected++
                drafts += Draft(
                    date = date,
                    narration = "",
                    withdrawal = if (amount != null && !isDeposit) {
                        StatementColumns.toMinor(amount.text)
                    } else {
                        null
                    },
                    deposit = if (amount != null && isDeposit) {
                        StatementColumns.toMinor(amount.text)
                    } else {
                        null
                    },
                    balance = balance?.let { StatementColumns.toMinor(it.text) },
                )
            }

            // A row's remarks begin on the line just above its date line and run until the
            // next row begins. Grouping by "nearest date line" is wrong: the last remark of
            // a long narration sits closer to the next row's date line than to its own.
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
                // A band above the first row's first remark line belongs to no row at all:
                // it is page furniture that survived the header trim.
                if (position < 0) return@forEach
                groups[position.coerceAtMost(anchorIndexes.size - 1)] += index
            }

            groups.forEachIndexed { position, bandIndexes ->
                val draft = drafts.getOrNull(start + position) ?: return@forEachIndexed
                val pieces = buildList {
                    val onDateLine = StatementColumns.textIn(
                        body[anchorIndexes[position]],
                        NARRATION_START,
                        NARRATION_END,
                    )
                    if (onDateLine.isNotBlank()) {
                        add(anchorTops[position] to onDateLine)
                    }
                    bandIndexes.forEach { index ->
                        val text = StatementColumns.textIn(body[index], NARRATION_START, NARRATION_END)
                        if (text.isNotBlank()) add(topOf(body[index]) to text)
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
                direction = if (draft.withdrawal != null) Direction.EXPENSE else Direction.NON_EXPENSE,
                reference = null,
                kind = StatementKind.ICICI_SAVINGS,
                accountLast4 = last4,
                balanceMinor = draft.balance,
            )
        }

        return ParsedStatement(
            fileName = fileName,
            kind = StatementKind.ICICI_SAVINGS,
            accountLast4 = last4,
            periodStart = period?.groupValues?.get(1)?.toDate(periodFormat),
            periodEnd = period?.groupValues?.get(2)?.toDate(periodFormat),
            rows = rows,
            skipped = skipped,
            control = controlOf(
                rows,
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
     * The table body, with the repeated page header and the three-line footer trimmed off.
     * Without this, the header text would be attached to the first row as a remark.
     */
    private fun bodyOf(bands: List<List<StatementWord>>): List<List<StatementWord>> {
        if (bands.isEmpty()) return emptyList()

        val headerStart = bands.indexOfFirst { band ->
            StatementColumns.containsAll(StatementColumns.text(band), "withdrawal", "deposit")
        }
        var headerBottom: Float? = null
        if (headerStart >= 0) {
            var end = headerStart
            while (end + 1 < bands.size && isHeaderLine(bands[end + 1])) end++
            headerBottom = bands[end].maxOf { it.top }
        }

        val footerTop = bands
            .filter { band ->
                StatementColumns.containsAny(
                    StatementColumns.text(band),
                    "www.",
                    "never share",
                    "please call",
                    "registered mobile number",
                )
            }
            .minOfOrNull { band -> band.minOf { it.top } }

        return bands.filter { band ->
            val top = band.minOf { it.top }
            (headerBottom == null || top > headerBottom + HEADER_GAP) &&
                (footerTop == null || top < footerTop - 1f)
        }
    }

    private fun isHeaderLine(band: List<StatementWord>): Boolean =
        StatementColumns.containsAny(
            StatementColumns.text(band),
            "date",
            "amount",
            "remarks",
            "cheque",
            "s no",
            "(inr)",
        )

    private fun anchorDate(band: List<StatementWord>): LocalDate? = band
        .firstOrNull { datePattern.matches(it.text) && it.x0 >= DATE_START && it.x0 < DATE_END }
        ?.text
        ?.toDate(dateFormat)

    private fun controlOf(
        rows: List<StatementRow>,
        expected: Int,
        unread: String?,
    ): StatementControl {
        if (expected == 0) return StatementControl(false, "No transactions were found.")
        if (rows.size != expected) {
            return StatementControl(
                false,
                "Read ${rows.size} of $expected dated rows.",
                unread,
            )
        }
        val first = rows.first()
        val firstBalance = first.balanceMinor
            ?: return StatementControl(
                false,
                "Closing balance missing on ${first.date}.",
                StatementOffending.row(first, "no balance was read on this row"),
            )
        // The statement prints no opening balance, so derive it from the first row: an
        // expense lowered the balance to reach it, so the previous balance was higher.
        var running = firstBalance -
            (if (first.direction == Direction.NON_EXPENSE) first.amountMinor else 0L) +
            (if (first.direction == Direction.EXPENSE) first.amountMinor else 0L)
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
        return StatementControl(true, "${rows.size} rows reconciled to the closing balance.")
    }

    private fun String.toDate(format: DateTimeFormatter): LocalDate? =
        runCatching { LocalDate.parse(replace(",", "").trim(), format) }.getOrNull()
}
