package com.rajpachori.expensemanager.data.sms

import com.rajpachori.expensemanager.data.TransactionRepository
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Transaction
import java.time.Instant
import java.time.LocalDate

/**
 * Turns a batch of messages into transactions, skipping anything unsupported and
 * anything already present (SMS-09, AC-10). Duplicate detection is delegated to the
 * repository for rows already stored, and handled in-batch here so a single import
 * cannot insert the same reference twice.
 */
class SmsImporter(
    private val repository: TransactionRepository,
    private val parser: (SmsMessage) -> Transaction? = SmsParser::parse,
    private val minimumOccurredAt: Instant? = SmsImportPolicy.StartInstant,
    private val smsImportFrom: () -> LocalDate? = { null },
) {

    suspend fun import(messages: List<SmsMessage>): SmsImportResult {
        val accepted = mutableListOf<Transaction>()
        val batchKeys = mutableSetOf<String>()
        var duplicates = 0
        var rejected = 0

        messages.forEach { message ->
            val transaction = parser(message)
            if (transaction == null) {
                rejected++
                return@forEach
            }
            if (minimumOccurredAt != null && transaction.occurredAt.isBefore(minimumOccurredAt)) {
                rejected++
                return@forEach
            }
            val cutoff = smsImportFrom()
            if (cutoff != null &&
                transaction.occurredAt.atZone(AppZone).toLocalDate().isBefore(cutoff)
            ) {
                rejected++
                return@forEach
            }
            val key = transaction.dedupKey
            if (key != null && !batchKeys.add(key)) {
                duplicates++
                return@forEach
            }
            accepted += transaction
        }

        val inserted = repository.addAll(accepted)
        return SmsImportResult(
            imported = inserted,
            duplicates = duplicates + (accepted.size - inserted),
            rejected = rejected,
        )
    }
}
