package com.rajpachori.expensemanager.data.sms

import android.content.Context
import android.content.SharedPreferences
import com.rajpachori.expensemanager.data.TransactionRepository
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Transaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate

/**
 * Remembers that demo data has been replaced. Shared between the repository factory
 * and the importer so a relaunch does not reseed the mockups (product decision, S10).
 */
interface DemoDataState {
    val demoCleared: Boolean
    fun markDemoCleared()
}

class DemoDataStore(private val preferences: SharedPreferences) : DemoDataState {
    override val demoCleared: Boolean
        get() = preferences.getBoolean(KeyDemoCleared, false)

    override fun markDemoCleared() {
        preferences.edit().putBoolean(KeyDemoCleared, true).apply()
    }

    companion object {
        const val KeyDemoCleared = "demo_cleared"
    }
}

/**
 * The one path from device SMS to stored rows.
 *
 * The first genuinely transactional message replaces the seeded demo corpus; after
 * that the import is only additive and deduplicated. Clearing only happens when a
 * parseable message exists, so granting access to an empty inbox does not wipe the
 * sample data the user is looking at.
 */
class SmsImportCoordinator(
    private val repository: TransactionRepository,
    private val importer: SmsImporter,
    private val demoData: DemoDataState,
    private val parser: (SmsMessage) -> Transaction? = SmsParser::parse,
    private val smsImportFrom: () -> LocalDate? = { null },
    private val scanState: SmsScanState? = null,
    private val clock: () -> Instant = Instant::now,
    private val readInbox: (Context, Instant, Instant) -> List<SmsMessage>? =
        { context, from, until -> SmsInboxReader.readInbox(context, from, until) },
) {

    private val importMutex = Mutex()

    suspend fun importFromInbox(context: Context): SmsImportResult = withContext(Dispatchers.IO) {
        // Reading the provider and parsing are both too heavy for the main thread.
        importMutex.withLock {
            val scanAt = clock()
            val cutoff = smsImportFrom()?.atStartOfDay(AppZone)?.toInstant()
            val from = SmsScanWindow.start(
                policyStart = SmsImportPolicy.StartInstant,
                cutoff = cutoff,
                lastScanned = scanState?.lastScannedAt,
                overlap = SmsScanStore.Overlap,
            )
            // Bound the query by the scan start so messages arriving during the
            // import are picked up by the next scan rather than lost.
            val until = SmsScanWindow.end(scanAt, from)
            val messages = readInbox(context, from, until)
                ?: return@withLock SmsImportResult(imported = 0, duplicates = 0, rejected = 0)
            val result = importMessagesLocked(messages)
            scanState?.markScanned(until)
            result
        }
    }

    suspend fun importMessages(messages: List<SmsMessage>): SmsImportResult =
        importMutex.withLock { importMessagesLocked(messages) }

    private suspend fun importMessagesLocked(messages: List<SmsMessage>): SmsImportResult {
        if (messages.isEmpty()) return SmsImportResult(imported = 0, duplicates = 0, rejected = 0)

        val hasTransaction = messages.any { message ->
            parser(message)?.let { SmsImportPolicy.isWithinHistory(it.occurredAt) } == true
        }
        if (hasTransaction && !demoData.demoCleared) {
            repository.clearAll()
            demoData.markDemoCleared()
        }
        return importer.import(messages)
    }
}
