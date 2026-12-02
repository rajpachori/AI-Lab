package com.rajpachori.expensemanager.data.reconcile

import java.util.Locale

object StatementDetector {

    fun parse(fileName: String, pages: List<StatementPage>): ParsedStatement? {
        val text = pages.joinToString("\n") { it.lines.joinToString("\n") }
        val lower = text.lowercase(Locale.ROOT)
        return when {
            lower.contains("credit card no") || lower.contains("credit card statement") ->
                HdfcCardParser.parse(fileName, pages.flatMap { it.lines })
            lower.contains("account no") || lower.contains("accountno") ||
                lower.contains("statement of account") || lower.contains("statementofaccount") ->
                HdfcSavingsParser.parse(fileName, pages)
            else -> null
        }
    }
}
