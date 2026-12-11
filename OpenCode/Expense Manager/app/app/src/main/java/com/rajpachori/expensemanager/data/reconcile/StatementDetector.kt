package com.rajpachori.expensemanager.data.reconcile

import java.util.Locale

/**
 * Picks a parser by bank first, then by layout (D86).
 *
 * The previous version routed on bare `account no` / `credit card no`, not on any bank
 * marker, and it handed card pages to the card parser with `flatMap { it.lines }`. An ICICI
 * savings statement saying "Statement of Account" therefore went to the HDFC savings parser
 * and failed on column geometry rather than on the bank, which is impossible to diagnose
 * from the outside. Each branch now needs the bank's own name as well, and a candidate that
 * cannot find its anchors returns null so the next one is tried.
 *
 * A file is never offered to another bank's parser: a wrong-but-plausible parse is worse
 * than an honest "unsupported". SBI is the case that makes this matter most - an SBI savings
 * statement's own descriptions name ICICI and HDFC ("TOICICI", "NEFT*HDFC0000240"), and it
 * prints "Statement of Account", so both other banks would otherwise be tried first. The CIF
 * number appears only on the account statement, which is what identifies it. The card
 * statement has no CIF at all: it prints a masked card number and its own "SBI Card" name,
 * and both other branches are held off it by the same guard (D92).
 */
object StatementDetector {

    fun parse(fileName: String, pages: List<StatementPage>): ParsedStatement? {
        if (pages.isEmpty()) return null
        val text = textOf(pages)

        val looksLikeSbiSavings = text.contains("cif number") &&
            text.contains("account number") &&
            text.contains("statement from")

        val looksLikeSbiCard = !looksLikeSbiSavings &&
            maskedCardNumberPattern.containsMatchIn(text) &&
            (text.contains("sbi card") || text.contains("sbicard"))

        val candidates = mutableListOf<() -> ParsedStatement?>()

        if (looksLikeSbiSavings) {
            candidates += { SbiSavingsParser.parse(fileName, pages) }
        }
        if (looksLikeSbiCard) {
            candidates += { SbiCardParser.parse(fileName, pages) }
        }

        val mentionsIcici = text.contains("icici")
        if (mentionsIcici && !looksLikeSbiSavings && !looksLikeSbiCard) {
            val looksLikeCard = text.contains("credit card statement") ||
                text.contains("credit card no")
            val looksLikeSavings = text.contains("statement of transactions in account no")
            if (looksLikeSavings || !looksLikeCard) {
                candidates += { IciciSavingsParser.parse(fileName, pages) }
            }
            if (looksLikeCard || !looksLikeSavings) {
                candidates += { IciciCardParser.parse(fileName, pages) }
            }
        }

        if (!looksLikeSbiSavings && !looksLikeSbiCard && (text.contains("hdfc") || !mentionsIcici)) {
            if (text.contains("credit card no") || text.contains("credit card statement")) {
                candidates += { HdfcCardParser.parse(fileName, pages.flatMap { it.lines }) }
            }
            if (text.contains("account no") || text.contains("accountno") ||
                text.contains("statement of account")
            ) {
                candidates += { HdfcSavingsParser.parse(fileName, pages) }
            }
        }

        return candidates.firstNotNullOfOrNull { it() }
    }

    /**
     * What the file looked like, for the message shown when no parser claimed it (D92).
     *
     * "Unsupported statement layout" alone cannot tell a stale APK from the wrong PDF, and it
     * cost a round trip to find that out. This names the marker that was actually seen without
     * printing any statement text, so the next answer is in the message itself.
     */
    fun diagnosis(pages: List<StatementPage>): String {
        if (pages.isEmpty()) return "The file has no pages."
        val text = textOf(pages)
        val seen = buildList {
            if (text.contains("cif number")) add("an SBI account header")
            if (maskedCardNumberPattern.containsMatchIn(text)) add("a masked card number")
            if (text.contains("sbi card") || text.contains("sbicard")) add("the SBI Card name")
            if (text.contains("icici")) add("the name ICICI")
            if (text.contains("hdfc")) add("the name HDFC")
            if (text.contains("statement of account")) add("a statement of account")
        }
        if (seen.isEmpty()) return "No bank or card marker was found in it."
        return "It contains ${seen.readable()}."
    }

    private fun List<String>.readable(): String = when (size) {
        0 -> ""
        1 -> single()
        2 -> "${first()} and ${last()}"
        else -> "${dropLast(1).joinToString(", ")} and ${last()}"
    }

    private fun textOf(pages: List<StatementPage>): String = StatementColumns
        .textOf(pages.flatMap { StatementColumns.bands(it.words) })
        .lowercase(Locale.ROOT)

    /** `XXXX XXXX XXXX XX55`, the card number SBI prints with only its tail in the clear. */
    private val maskedCardNumberPattern = Regex(
        """X{4}\s+X{4}\s+X{4}\s+[X\d]{4}""",
        RegexOption.IGNORE_CASE,
    )
}
