package com.rajpachori.expensemanager.ui.search

import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Transaction
import com.rajpachori.expensemanager.ui.format.formatAmountPlain
import com.rajpachori.expensemanager.ui.format.formatInr
import java.time.format.DateTimeFormatter
import java.util.Locale

private val searchDateFormat = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale("en", "IN"))

/**
 * Free-text search shared by the search screen and its tests. Matches merchant,
 * description, category, notes, institution, the amount in several written forms and
 * the transaction date. Case-insensitive; blank queries match nothing.
 */
fun Transaction.matchesSearch(rawQuery: String): Boolean {
    val query = rawQuery.trim()
    if (query.isEmpty()) return false

    val date = occurredAt.atZone(AppZone).toLocalDate()
    val haystacks = listOfNotNull(
        merchant,
        description,
        notes,
        tag,
        category.name,
        institution?.name,
        direction.accessibleLabel,
        date.toString(),
        searchDateFormat.format(date),
        formatInr(amountMinor),
        formatAmountPlain(amountMinor),
        amountMinor.toString(),
        (amountMinor / 100).toString(),
    )
    return haystacks.any { it.contains(query, ignoreCase = true) }
}
