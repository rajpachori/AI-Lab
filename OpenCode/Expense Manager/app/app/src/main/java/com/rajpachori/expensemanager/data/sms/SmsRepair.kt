package com.rajpachori.expensemanager.data.sms

import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Transaction
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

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
        val message = messageOf(transaction) ?: return@map transaction
        val parsed = SmsParser.parse(message) ?: return@map transaction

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
        val message = messageOf(transaction) ?: return@map transaction
        val parsed = SmsParser.parse(message) ?: return@map transaction

        val suffix = parsed.institution?.accountSuffix?.takeIf { it.isNotBlank() }
        val institution = when {
            suffix == null -> transaction.institution
            transaction.institution == null -> parsed.institution
            else -> transaction.institution.copy(accountSuffix = suffix)
        }
        val updated = transaction.copy(
            institution = institution,
            occurredAt = parsed.occurredAt,
            timeMissing = parsed.timeMissing,
        )
        if (updated.institution == transaction.institution &&
            updated.occurredAt == transaction.occurredAt &&
            updated.timeMissing == transaction.timeMissing
        ) {
            transaction
        } else {
            updated
        }
    }

    /**
     * One-time v0.17.0 repair for rows imported while a message with no clock time became
     * 00:00 (D78). Only the timestamp changes, and only when the row still sits exactly at
     * midnight and the date is unchanged. Amounts, merchants, notes, categories and edits
     * are untouched; user-edited rows and rows without a source SMS are skipped.
     */
    fun repairMidnightTime(rows: List<Transaction>): List<Transaction> = rows.map { transaction ->
        if (transaction.userEdited) return@map transaction
        val message = messageOf(transaction) ?: return@map transaction
        val local = localOf(transaction)
        if (local.toLocalTime() != LocalTime.MIDNIGHT) return@map transaction

        val parsed = SmsParser.parse(message) ?: return@map transaction
        val parsedLocal = parsed.occurredAt.atZone(AppZone)
        if (parsedLocal.toLocalDate() != local.toLocalDate()) return@map transaction
        if (parsedLocal.toLocalTime() == LocalTime.MIDNIGHT) return@map transaction

        transaction.copy(occurredAt = parsed.occurredAt, timeMissing = parsed.timeMissing)
    }

    /**
     * One-time repair for rows whose receipt time was never stored (D79).
     *
     * [repairMidnightTime] can only re-parse with the receipt time already on the row. A
     * snapshot written before that field existed loads it as `null`, so the row falls back
     * to its own timestamp and the repair has nothing better to use. The messages
     * themselves are still in the device inbox, so this pass looks each row up there and
     * re-parses with the real arrival time.
     *
     * The work list is `receivedAtKnown == false` — the loader sets it only when the
     * snapshot had no receipt time at all — rather than "still at midnight", so a row
     * re-timed by an earlier build but left with the placeholder arrival is repaired too.
     *
     * Pure: [inbox] is supplied by the caller. A row is only re-timed when a message is
     * found that arrived on the same day the body names — bank bodies repeat verbatim
     * (monthly rent, for instance), and matching on text alone would borrow the wrong
     * time. Rows with no match, no source SMS, or a user edit keep their timestamp.
     */
    fun repairTimesFromInbox(
        rows: List<Transaction>,
        inbox: List<SmsMessage>,
    ): List<Transaction> {
        if (inbox.isEmpty()) return rows
        val byId = inbox.associateBy { it.id }
        val byBody = inbox.groupBy { bodyKey(it.sender, it.body) }

        return rows.map { transaction ->
            if (transaction.userEdited) return@map transaction
            val sms = transaction.sourceSms ?: return@map transaction
            if (sms.receivedAtKnown) return@map transaction
            val rowDate = localOf(transaction).toLocalDate()

            val known = sms.messageId?.let(byId::get)
                ?.takeIf { receivedOn(it, rowDate) }
            val candidate = known ?: byBody[bodyKey(sms.sender, sms.body)]
                ?.firstOrNull { receivedOn(it, rowDate) }
                ?: return@map transaction

            val parsed = SmsParser.parse(
                messageOf(transaction, receivedAt = candidate.receivedAt) ?: return@map transaction,
            ) ?: return@map transaction
            val parsedLocal = parsed.occurredAt.atZone(AppZone)
            if (parsedLocal.toLocalDate() != rowDate) return@map transaction

            transaction.copy(
                occurredAt = parsed.occurredAt,
                timeMissing = parsed.timeMissing,
                // Now that the arrival is a fact, the row can show it — and Transaction
                // Info no longer has to hide the clock it recovered (D83).
                sourceSms = sms.copy(
                    receivedAt = candidate.receivedAt,
                    receivedAtKnown = true,
                ),
            )
        }
    }

    /**
     * Brings rows whose clock is still a midnight placeholder in line with the receipt
     * time stored beside them (D84).
     *
     * A body with only a date used to be stored as `00:00` even though the message arrival
     * was saved on the same row, and the one-shot repairs below never reached rows imported
     * afterwards. Midnight is the exact signature of that clockless body, so this needs no
     * flag: it matches only rows still in the broken state and finds nothing once settled,
     * which is what a flag cannot promise if a later import writes another such row.
     *
     * Only the time-of-day changes — the date still comes from the body, seconds are
     * dropped as in D78, and user-edited rows, rows with an explicit clock and rows whose
     * receipt time was never stored are untouched.
     */
    fun alignMissingTimeWithReceipt(rows: List<Transaction>): List<Transaction> = rows.map { transaction ->
        if (!transaction.timeMissing) return@map transaction
        if (transaction.userEdited) return@map transaction
        val sms = transaction.sourceSms ?: return@map transaction
        if (!sms.receivedAtKnown) return@map transaction

        val local = localOf(transaction)
        if (local.toLocalTime() != LocalTime.MIDNIGHT) return@map transaction

        val arrivalTime = sms.receivedAt.atZone(AppZone).toLocalTime().withSecond(0).withNano(0)
        val aligned = local.with(arrivalTime).toInstant()
        if (aligned == transaction.occurredAt) transaction else transaction.copy(occurredAt = aligned)
    }

    /** Rebuilds the source message, optionally with a receipt time from the inbox. */
    private fun messageOf(
        transaction: Transaction,
        receivedAt: Instant? = null,
    ): SmsMessage? {
        val sms = transaction.sourceSms ?: return null
        return SmsMessage(
            id = sms.messageId ?: transaction.id,
            sender = sms.sender,
            body = sms.body,
            receivedAt = receivedAt ?: sms.receivedAt,
        )
    }

    private fun localOf(transaction: Transaction) = transaction.occurredAt.atZone(AppZone)

    private fun receivedOn(message: SmsMessage, date: LocalDate): Boolean =
        message.receivedAt.atZone(AppZone).toLocalDate() == date

    private fun bodyKey(sender: String, body: String): String =
        sender.uppercase(Locale.ROOT) + "|" + body
}
