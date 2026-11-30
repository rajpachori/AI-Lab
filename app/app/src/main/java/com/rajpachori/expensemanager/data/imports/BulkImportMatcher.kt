package com.rajpachori.expensemanager.data.imports

import com.rajpachori.expensemanager.data.SourceAccount
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Transaction
import java.util.Locale

/** Identity used to warn when a bulk file overlaps rows already in the app. */
data class BulkRowKey(
    val date: String,
    val hour: Int,
    val minute: Int,
    val merchant: String,
    val amountMinor: Long,
    val source: String,
)

data class BulkSplit(
    val unique: List<Transaction>,
    val duplicates: Int,
)

/**
 * Compares a bulk import with stored rows only. Repeats *inside* the chosen file are
 * kept, because D52 treats those as genuine repeat purchases.
 */
object BulkImportMatcher {

    fun key(transaction: Transaction): BulkRowKey {
        val local = transaction.occurredAt.atZone(AppZone)
        return BulkRowKey(
            date = local.toLocalDate().toString(),
            hour = local.hour,
            minute = local.minute,
            merchant = transaction.merchant.trim().lowercase(Locale.ROOT),
            amountMinor = transaction.amountMinor,
            source = SourceAccount.of(transaction).label.trim().lowercase(Locale.ROOT),
        )
    }

    fun split(existing: List<Transaction>, incoming: List<Transaction>): BulkSplit {
        val existingKeys = existing.filterNot { it.deleted }.map(::key).toHashSet()
        val unique = incoming.filterNot { key(it) in existingKeys }
        return BulkSplit(unique = unique, duplicates = incoming.size - unique.size)
    }
}
