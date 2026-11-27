package com.rajpachori.expensemanager.data.imports

import java.util.Locale

/**
 * Header detection shared by the CSV and XLSX readers and the importer. Real files use
 * different names for the same concept — this workbook says PLACE/DESC and ACCOUNT —
 * so every alias is resolved in one place.
 */
internal object TransactionHeader {

    private val dateNames = listOf("DATE")
    private val timeNames = listOf("TIME")
    private val monthNames = listOf("MONTH")
    private val amountNames = listOf("AMOUNT")
    private val merchantNames = listOf(
        "MERCHANT",
        "PLACE/DESC",
        "PLACE DESC",
        "PLACE",
        "DESC",
        "DESCRIPTION",
        "NARRATION",
        "PARTICULARS",
        "PAYEE",
        "DETAILS",
    )
    private val sourceNames = listOf("SOURCE", "ACCOUNT", "BANK", "PAID FROM", "PAYMENT SOURCE")
    private val expenseNames = listOf("EXPENSE")
    private val categoryNames = listOf("CATEGORY")
    private val tagNames = listOf("TAGS", "TAG")
    private val noteNames = listOf("NOTE", "NOTES", "REMARKS")

    data class Indices(
        val date: Int,
        val time: Int,
        val month: Int,
        val merchant: Int,
        val amount: Int,
        val source: Int,
        val expense: Int,
        val category: Int,
        val tags: Int,
        val note: Int,
    )

    fun normalize(raw: String): String =
        raw.removePrefix("\uFEFF").trim().uppercase(Locale.ROOT)

    /** The first row in the first [limit] that looks like a transaction header. */
    fun headerRowIndex(rows: List<List<String>>, limit: Int = 25): Int {
        for (index in 0 until minOf(limit, rows.size)) {
            if (indicesFor(rows[index]) != null) return index
        }
        return -1
    }

    fun indicesFor(row: List<String>): Indices? {
        val headers = row.map(::normalize)
        val date = headers.indexAny(dateNames)
        val merchant = headers.indexAny(merchantNames)
        val amount = headers.indexAny(amountNames)
        if (date < 0 || merchant < 0 || amount < 0) return null
        return Indices(
            date = date,
            time = headers.indexAny(timeNames),
            month = headers.indexAny(monthNames),
            merchant = merchant,
            amount = amount,
            source = headers.indexAny(sourceNames),
            expense = headers.indexAny(expenseNames),
            category = headers.indexAny(categoryNames),
            tags = headers.indexAny(tagNames),
            note = headers.indexAny(noteNames),
        )
    }

    private fun List<String>.indexAny(names: List<String>): Int {
        names.forEach { name ->
            val index = indexOf(name)
            if (index >= 0) return index
        }
        return -1
    }
}
