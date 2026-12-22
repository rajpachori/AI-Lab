package com.rajpachori.expensemanager.data.storage

import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Category
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Institution
import com.rajpachori.expensemanager.model.Instrument
import com.rajpachori.expensemanager.model.ParseStatus
import com.rajpachori.expensemanager.model.SourceSms
import com.rajpachori.expensemanager.model.Transaction
import java.time.Instant
import java.time.LocalTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The on-disk (and later Drive) representation. It stores soft-deleted rows too:
 * tombstones prevent a deleted transaction from being recreated by the next SMS
 * import after a restore.
 */
@Serializable
data class StoredTransaction(
    val id: String,
    val merchant: String,
    val description: String? = null,
    val amountMinor: Long,
    val currency: String = "INR",
    val direction: String,
    val instrument: String,
    val categoryId: String,
    val categoryName: String,
    val categoryIconKey: String,
    val institutionId: String? = null,
    val institutionName: String? = null,
    val accountSuffix: String? = null,
    val occurredAtEpochMillis: Long,
    val notes: String = "",
    val tag: String = "",
    val parseStatus: String = "PARSED",
    val userEdited: Boolean = false,
    val deleted: Boolean = false,
    /**
     * Null in snapshots written before D80; those rows are inferred from their
     * timestamp on read, then written explicitly by the next save.
     */
    val timeMissing: Boolean? = null,
    val smsSender: String? = null,
    val smsReceivedAtEpochMillis: Long? = null,
    val smsBody: String? = null,
    val smsMessageId: String? = null,
    val smsReference: String? = null,
    val smsFingerprint: String? = null
)

@Serializable
data class TransactionSnapshot(
    val version: Int = 1,
    val transactions: List<StoredTransaction> = emptyList(),
    /**
     * Hidden Home years (D129, HIDE-10). Optional for older snapshots: a missing or
     * empty list means every year is visible.
     */
    val hiddenYears: List<Int> = emptyList()
)

/** Rows plus the snapshot's hidden-year set, as restored by the JSON path (D62). */
data class DecodedSnapshot(
    val transactions: List<Transaction>,
    val hiddenYears: Set<Int> = emptySet()
)

object TransactionCodec {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(
        rows: List<Transaction>,
        hiddenYears: Set<Int> = emptySet()
    ): String = json.encodeToString(
        TransactionSnapshot(
            transactions = rows.map(::toStored),
            hiddenYears = hiddenYears.sorted()
        )
    )

    /** Null means the file is unreadable, not that it is empty. */
    fun decode(text: String): List<Transaction>? = decodeSnapshot(text)?.transactions

    fun decodeSnapshot(text: String): DecodedSnapshot? = runCatching {
        val stored = json.decodeFromString<TransactionSnapshot>(text)
        DecodedSnapshot(
            transactions = stored.transactions.map(::toDomain),
            hiddenYears = stored.hiddenYears.toSet()
        )
    }.getOrNull()

    fun toStored(transaction: Transaction): StoredTransaction {
        val institution = transaction.institution
        val sms = transaction.sourceSms
        return StoredTransaction(
            id = transaction.id,
            merchant = transaction.merchant,
            description = transaction.description,
            amountMinor = transaction.amountMinor,
            currency = transaction.currency,
            direction = transaction.direction.name,
            instrument = transaction.instrument.name,
            categoryId = transaction.category.id,
            categoryName = transaction.category.name,
            categoryIconKey = transaction.category.iconKey,
            institutionId = institution?.id,
            institutionName = institution?.name,
            accountSuffix = institution?.accountSuffix,
            occurredAtEpochMillis = transaction.occurredAt.toEpochMilli(),
            notes = transaction.notes,
            tag = transaction.tag,
            parseStatus = transaction.parseStatus.name,
            userEdited = transaction.userEdited,
            deleted = transaction.deleted,
            timeMissing = transaction.timeMissing,
            smsSender = sms?.sender,
            // A placeholder arrival is not written back, or the next load would read it as
            // a real receipt time and start showing "Received …" for it (D83).
            smsReceivedAtEpochMillis = sms?.receivedAt?.toEpochMilli()?.takeIf { sms.receivedAtKnown },
            smsBody = sms?.body,
            smsMessageId = sms?.messageId,
            smsReference = sms?.reference,
            smsFingerprint = sms?.fingerprint
        )
    }

    fun toDomain(stored: StoredTransaction): Transaction {
        val category = Categories.all.firstOrNull { it.id == stored.categoryId }
            ?: Categories.byName(stored.categoryName)
            ?: Category(stored.categoryId, stored.categoryName, stored.categoryIconKey)
        val institution = stored.institutionId?.let {
            Institution(
                id = it,
                name = stored.institutionName.orEmpty(),
                accountSuffix = stored.accountSuffix
            )
        }
        val sourceSms = stored.smsSender?.let { sender ->
            // Snapshots written before the receipt time was stored fall back to the row's
            // own timestamp, which for a no-clock body is midnight. That is a placeholder,
            // so it is flagged and never shown as the message's arrival (D83).
            val storedReceivedAt = stored.smsReceivedAtEpochMillis
            SourceSms(
                sender = sender,
                receivedAt = Instant.ofEpochMilli(storedReceivedAt ?: stored.occurredAtEpochMillis),
                body = stored.smsBody.orEmpty(),
                messageId = stored.smsMessageId,
                reference = stored.smsReference,
                fingerprint = stored.smsFingerprint,
                receivedAtKnown = storedReceivedAt != null
            )
        }
        val occurredAt = Instant.ofEpochMilli(stored.occurredAtEpochMillis)
        return Transaction(
            id = stored.id,
            merchant = stored.merchant,
            description = stored.description,
            amountMinor = stored.amountMinor,
            currency = stored.currency,
            direction = directionOf(stored.direction),
            instrument = enumOrDefault(stored.instrument, Instrument.UNKNOWN),
            category = category,
            institution = institution,
            occurredAt = occurredAt,
            notes = stored.notes,
            tag = stored.tag,
            parseStatus = enumOrDefault(stored.parseStatus, ParseStatus.PARSED),
            timeMissing = stored.timeMissing
                ?: (occurredAt.atZone(AppZone).toLocalTime() == LocalTime.MIDNIGHT),
            sourceSms = sourceSms,
            userEdited = stored.userEdited,
            deleted = stored.deleted
        )
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String, fallback: T): T = runCatching { enumValueOf<T>(name) }.getOrDefault(fallback)

    /**
     * Old backups stored INCOME, TRANSFER and REFUND as directions. All three now
     * mean Non Expense; only an exact EXPENSE keeps contributing to totals (D55).
     */
    private fun directionOf(name: String): Direction = if (name == Direction.EXPENSE.name) Direction.EXPENSE else Direction.NON_EXPENSE
}
