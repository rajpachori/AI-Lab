package com.rajpachori.expensemanager.data.sms

import com.rajpachori.expensemanager.model.Transaction

/**
 * Rows imported by older parser versions can say "Unknown merchant" or carry a
 * truncated/wrong merchant and direction. On startup we re-parse only rows the user
 * has not edited, from their original SMS. Amounts, notes and deletion state are
 * never changed. One separate, one-time repair may also correct the account suffix
 * and transaction timestamp (see [repairSuffixAndDate]).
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

    /**
     * One-time v0.15.2 repair for rows imported before the parser learned
     * "card ending 2205" and `dd/MMM/yyyy` dates. Only the account suffix and the
     * transaction timestamp are copied; amounts, notes, categories and edits are
     * untouched. Rows without a source SMS or marked user-edited are skipped.
     */
    fun repairSuffixAndDate(rows: List<Transaction>): List<Transaction> = rows.map { transaction ->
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

        val suffix = parsed.institution?.accountSuffix?.takeIf { it.isNotBlank() }
        val institution = when {
            suffix == null -> transaction.institution
            transaction.institution == null -> parsed.institution
            else -> transaction.institution.copy(accountSuffix = suffix)
        }
        val updated = transaction.copy(
            institution = institution,
            occurredAt = parsed.occurredAt,
        )
        if (updated.institution == transaction.institution &&
            updated.occurredAt == transaction.occurredAt
        ) {
            transaction
        } else {
            updated
        }
    }
}
