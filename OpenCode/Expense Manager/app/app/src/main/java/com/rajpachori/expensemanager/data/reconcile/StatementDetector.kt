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
 * number appears only on the account statement, which is what identifies it.
 */
object StatementDetector {

    fun parse(fileName: String, pages: List<StatementPage>): ParsedStatement? {
        if (pages.isEmpty()) return null
        val text = StatementColumns
            .textOf(pages.flatMap { StatementColumns.bands(it.words) })
            .lowercase(Locale.ROOT)

        val looksLikeSbiSavings = text.contains("cif number") &&
            text.contains("account number") &&
            text.contains("statement from")

        val candidates = mutableListOf<() -> ParsedStatement?>()

        if (looksLikeSbiSavings) {
            candidates += { SbiSavingsParser.parse(fileName, pages) }
        }

        val mentionsIcici = text.contains("icici")
        if (mentionsIcici && !looksLikeSbiSavings) {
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

        if (!looksLikeSbiSavings && (text.contains("hdfc") || !mentionsIcici)) {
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
}
