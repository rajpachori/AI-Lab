package com.rajpachori.expensemanager.data.sms

import com.rajpachori.expensemanager.model.Transaction

/**
 * Existing rows imported before the merchant extractor improved still say "Unknown
 * merchant" in storage. On startup we re-parse only those rows from their original
 * SMS; user-edited rows are never touched. Amount, direction and date stay immutable.
 */
object SmsRepair {

    fun repairUnknownMerchants(rows: List<Transaction>): List<Transaction> = rows.map { transaction ->
        if (transaction.userEdited || transaction.merchant != SmsParser.UnknownMerchant) {
            return@map transaction
        }
        val sms = transaction.sourceSms ?: return@map transaction
        val parsed = SmsParser.parse(
            SmsMessage(
                id = sms.messageId ?: transaction.id,
                sender = sms.sender,
                body = sms.body,
                receivedAt = sms.receivedAt,
            ),
        ) ?: return@map transaction

        if (parsed.merchant == SmsParser.UnknownMerchant) {
            transaction
        } else {
            transaction.copy(merchant = parsed.merchant, category = parsed.category)
        }
    }
}
