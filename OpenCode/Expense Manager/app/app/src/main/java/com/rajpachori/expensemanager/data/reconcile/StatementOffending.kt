package com.rajpachori.expensemanager.data.reconcile

import com.rajpachori.expensemanager.ui.format.formatInr

/**
 * Names the line a failed completeness check stopped on (F17-S02, D96).
 *
 * A control that reports "Read 3 of 4 dated rows" tells a person that something is wrong and
 * nothing about what to look at. The parser is the only place that still holds the printed
 * words, so it records them here while it fails, and the verdict and the results screen show
 * the sentence unchanged.
 *
 * Kept as a short string rather than a structure: it is display text, it is written once by
 * the parser that knows the layout, and nothing downstream reasons about it. The date and
 * amounts are formatted the way the rest of the app prints them, so the line matches what the
 * person sees on the PDF.
 */
internal object StatementOffending {

    /** Long descriptions are cut rather than wrapped into a wall of text. */
    private const val LIMIT = 96

    /** A line the parser could not read, quoted as printed. */
    fun text(label: String, raw: String, reason: String? = null): String {
        val collapsed = raw.replace(Regex("\\s+"), " ").trim()
        val shown = if (collapsed.length > LIMIT) collapsed.take(LIMIT - 1) + "…" else collapsed
        return buildString {
            append(label).append(": ").append(shown)
            if (!reason.isNullOrBlank()) append(" — ").append(reason)
        }
    }

    /**
     * A table line that anchored a date but produced no row.
     *
     * [description] is passed separately because a band only holds the words printed on the
     * date's own line: on the ICICI and SBI savings layouts the narration wraps above and
     * below it, and several rows can share one date. Without it the line names a date and
     * nothing else.
     */
    fun line(
        page: Int,
        band: List<StatementWord>,
        description: String? = null,
        reason: String? = null,
    ): String {
        val printed = StatementColumns.text(band)
        val withDescription = if (description.isNullOrBlank()) {
            printed
        } else {
            printed + " · " + description.trim()
        }
        return text("Page $page", withDescription, reason)
    }

    /**
     * A row that was read, for a check that failed on its figures rather than on its text.
     * [note] carries the two numbers that disagree, because a balance break is not visible
     * from the row alone.
     */
    fun row(row: StatementRow, note: String? = null): String = buildString {
        append(row.date)
        if (row.description.isNotBlank()) {
            append(" · ")
            append(row.description.take(60))
        }
        append(" · ")
        append(formatInr(row.amountMinor))
        if (!note.isNullOrBlank()) {
            append(" — ")
            append(note)
        }
    }

    /** The two balances that disagree on a running chain. */
    fun balances(printed: Long, expected: Long): String =
        "printed ${formatInr(printed)}, expected ${formatInr(expected)}"
}
