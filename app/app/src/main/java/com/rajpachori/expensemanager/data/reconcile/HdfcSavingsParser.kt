package com.rajpachori.expensemanager.data.reconcile

import com.rajpachori.expensemanager.model.Direction
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Reads the HDFC savings statement layout: Date | Narration | Chq./Ref.No. |
 * ValueDt | Withdrawal | Deposit | ClosingBalance. Column positions are fractions of
 * the page width, so the parser does not depend on the PDF's point size.
 */
object HdfcSavingsParser {

    private val dateFormat = DateTimeFormatter.ofPattern("dd/MM/yy", Locale.ENGLISH)
    private val fullDateFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ENGLISH)
    private val datePattern = Regex("""^\d{2}/\d{2}/\d{2}$""")
    private val amountPattern = Regex("""^[\d,]+\.\d{2}$""")

    private const val DATE_END = 0.12f
    private const val NARRATION_START = 0.10f
    private const val NARRATION_END = 0.40f
    private const val REF_START = 0.43f
    private const val REF_END = 0.57f
    private const val WITHDRAWAL_START = 0.62f
    private const val WITHDRAWAL_END = 0.74f
    private const val DEPOSIT_START = 0.76f
    private const val DEPOSIT_END = 0.85f

    private data class Draft(
        val date: LocalDate,
        var narration: String,
        var reference: String,
        var withdrawal: Long?,
        var deposit: Long?,
    )

    fun parse(fileName: String, pages: List<StatementPage>): ParsedStatement? {
        if (pages.isEmpty()) return null
        val allText = pages.joinToString("\n") { it.lines.joinToString("\n") }
        val last4 = Regex("""Account\s*No\s*:?\s*(\d{6,})""")
            .find(allText)?.groupValues?.get(1)?.takeLast(4)
            ?: return null
        val period = Regex(
            """Statement\s*From\s*:?\s*(\d{2}/\d{2}/\d{4}).*?To\s*:?\s*(\d{2}/\d{2}/\d{4})""",
            RegexOption.DOT_MATCHES_ALL,
        ).find(allText)
        val periodStart = period?.groupValues?.get(1)?.let { runCatching { LocalDate.parse(it, fullDateFormat) }.getOrNull() }
        val periodEnd = period?.groupValues?.get(2)?.let { runCatching { LocalDate.parse(it, fullDateFormat) }.getOrNull() }

        val drafts = mutableListOf<Draft>()
        var current: Draft? = null
        var skipped = 0

        pages.forEach { page ->
            lineLoop@ for (line in groupLines(page.words)) {
                val dateWord = line.firstOrNull {
                    datePattern.matches(it.text) && center(it, page.width) < DATE_END
                }
                if (dateWord != null) {
                    current?.let { drafts += it }
                    val date = runCatching { LocalDate.parse(dateWord.text, dateFormat) }.getOrNull()
                    if (date == null) {
                        skipped++
                        current = null
                        continue@lineLoop
                    }
                    current = Draft(
                        date = date,
                        narration = wordsIn(line, page.width, NARRATION_START, NARRATION_END),
                        reference = wordsIn(line, page.width, REF_START, REF_END).replace(" ", ""),
                        withdrawal = amountIn(line, page.width, WITHDRAWAL_START, WITHDRAWAL_END),
                        deposit = amountIn(line, page.width, DEPOSIT_START, DEPOSIT_END),
                    )
                } else {
                    val open = current ?: continue@lineLoop
                    val extra = wordsIn(line, page.width, NARRATION_START, NARRATION_END)
                    if (extra.isNotBlank()) {
                        open.narration = (open.narration + " " + extra).trim()
                    }
                }
            }
        }
        current?.let { drafts += it }

        val rows = drafts.mapNotNull { draft ->
            val amount = draft.withdrawal ?: draft.deposit ?: return@mapNotNull null
            if (amount <= 0) return@mapNotNull null
            StatementRow(
                date = draft.date,
                time = null,
                description = draft.narration,
                amountMinor = amount,
                direction = if (draft.withdrawal != null) Direction.EXPENSE else Direction.NON_EXPENSE,
                reference = draft.reference.ifBlank { null },
                kind = StatementKind.HDFC_SAVINGS,
                accountLast4 = last4,
            )
        }

        return ParsedStatement(
            fileName = fileName,
            kind = StatementKind.HDFC_SAVINGS,
            accountLast4 = last4,
            periodStart = periodStart,
            periodEnd = periodEnd,
            rows = rows,
            skipped = skipped,
        )
    }

    private fun groupLines(words: List<StatementWord>): List<List<StatementWord>> {
        if (words.isEmpty()) return emptyList()
        val sorted = words.sortedBy { it.top }
        val lines = mutableListOf<MutableList<StatementWord>>()
        var current = mutableListOf<StatementWord>()
        var anchor = sorted.first().top
        sorted.forEach { word ->
            if (kotlin.math.abs(word.top - anchor) > 3f && current.isNotEmpty()) {
                lines += current
                current = mutableListOf()
                anchor = word.top
            }
            current += word
        }
        if (current.isNotEmpty()) lines += current
        return lines.map { it.sortedBy { w -> w.x0 } }
    }

    private fun center(word: StatementWord, width: Float): Float =
        if (width <= 0f) 0f else ((word.x0 + word.x1) / 2f) / width

    private fun wordsIn(
        line: List<StatementWord>,
        width: Float,
        start: Float,
        end: Float,
    ): String = line
        .filter { center(it, width) in start..end }
        .joinToString(" ") { it.text }
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun amountIn(
        line: List<StatementWord>,
        width: Float,
        start: Float,
        end: Float,
    ): Long? = line
        .firstOrNull { center(it, width) in start..end && amountPattern.matches(it.text) }
        ?.text
        ?.replace(",", "")
        ?.toBigDecimalOrNull()
        ?.movePointRight(2)
        ?.setScale(0, RoundingMode.HALF_UP)
        ?.toLong()
}
