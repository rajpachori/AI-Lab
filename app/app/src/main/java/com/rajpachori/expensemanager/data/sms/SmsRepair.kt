package com.rajpachori.expensemanager.data.sms

import com.rajpachori.expensemanager.model.Transaction

/**
 * Rows imported by older parser versions can say "Unknown merchant" or carry a
 * truncated/wrong merchant and direction. On startup we re-parse only rows the user
 * has not edited, from their original SMS. Amounts, dates, notes and deletion state
 * are never changed.
 */
object SmsRepair {

    fun repairImportedFields(rows: List<Transaction>): List<Transaction> = rows.map { transaction ->
        if (transaction.userEdited) return@map transaction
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
            val updated = transaction.copy(
                merchant = parsed.merchant,
                category = parsed.category,
                direction = parsed.direction,
                parseStatus = parsed.parseStatus,
            )
            if (updated.merchant == transaction.merchant &&
                updated.category == transaction.category &&
                updated.direction == transaction.direction &&
                updated.parseStatus == transaction.parseStatus
            ) {
                transaction
            } else {
                updated
            }
        }
    }
}
