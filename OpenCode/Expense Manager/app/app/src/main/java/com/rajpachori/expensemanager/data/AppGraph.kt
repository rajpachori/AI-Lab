package com.rajpachori.expensemanager.data

import android.content.Context
import com.rajpachori.expensemanager.data.accounts.Account
import com.rajpachori.expensemanager.data.accounts.AccountCatalogue
import com.rajpachori.expensemanager.data.accounts.AccountRetirement
import com.rajpachori.expensemanager.data.backup.DriveBackupManager
import com.rajpachori.expensemanager.data.imports.ImportCutoffStore
import com.rajpachori.expensemanager.data.reconcile.ReconcileDraftStore
import com.rajpachori.expensemanager.data.sms.DemoDataStore
import com.rajpachori.expensemanager.data.sms.SmsImportCoordinator
import com.rajpachori.expensemanager.data.sms.SmsImporter
import com.rajpachori.expensemanager.data.sms.SmsInboxReader
import com.rajpachori.expensemanager.data.sms.SmsRepair
import com.rajpachori.expensemanager.data.sms.SmsScanStore
import com.rajpachori.expensemanager.data.storage.ReconcileDraftFileStorage
import com.rajpachori.expensemanager.data.storage.TransactionFileStorage
import com.rajpachori.expensemanager.model.Transaction
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/**
 * The app's tiny composition root, initialised once when the first screen is ready.
 *
 * Rows are loaded from a versioned JSON snapshot in the app's files directory and
 * written back after every mutation. When the user links a backup document, the same
 * snapshot is written there automatically (D28); Android Auto Backup covers reinstall.
 *
 * A fresh install starts empty: the old mockup fixtures are no longer seeded, so sample
 * rows never flash before the user's own data (or an import) arrives.
 */
object AppGraph {

    private lateinit var repository: TransactionRepository
    private lateinit var demoDataStore: DemoDataStore

    @Volatile
    var isReady: Boolean = false
        private set

    lateinit var smsImport: SmsImportCoordinator
        private set

    lateinit var driveBackup: DriveBackupManager
        private set

    lateinit var categories: CategoryStore
        private set

    lateinit var accounts: AccountCatalogue
        private set

    lateinit var importCutoff: ImportCutoffStore
        private set

    /** Survives leaving the reconcile screen, so Menu → Accounts does not lose the batch (D76). */
    val reconcileDraft = ReconcileDraftStore()
    val transactions: TransactionRepository
        get() = repository

    @Synchronized
    fun init(context: Context) {
        if (isReady) return
        val preferences = context.getSharedPreferences("expense_manager", Context.MODE_PRIVATE)
        val demoData = DemoDataStore(preferences)
        demoDataStore = demoData
        // No sample rows exist any more; marking this keeps the SMS importer from
        // clearing real rows when the first message arrives.
        demoData.markDemoCleared()

        val storage = TransactionFileStorage(File(context.filesDir, "transactions.json"))
        val storedSnapshot = storage.loadSnapshot()
        val loaded = storedSnapshot?.transactions ?: emptyList()
        // Missing hidden-year data (older snapshots) defaults to every year visible (HIDE-10).
        val loadedHiddenYears = storedSnapshot?.hiddenYears ?: emptySet()
        val regularRepair = SmsRepair.repairImportedFields(loaded)
        val suffixDateRepaired = preferences.getBoolean(KEY_SMS_SUFFIX_DATE_REPAIR, false)
        val initial = if (suffixDateRepaired) {
            regularRepair
        } else {
            SmsRepair.repairSuffixAndDate(regularRepair)
        }
        if (initial != loaded) storage.save(initial, loadedHiddenYears)
        if (!suffixDateRepaired) {
            preferences.edit().putBoolean(KEY_SMS_SUFFIX_DATE_REPAIR, true).apply()
        }

        // Rows imported before D78 sit at midnight even though the message arrived at a
        // real time. Repair once, then keep the flag so a restart is cheap.
        val midnightRepaired = preferences.getBoolean(KEY_SMS_MIDNIGHT_TIME_REPAIR, false)
        val repaired = if (midnightRepaired) initial else SmsRepair.repairMidnightTime(initial)
        if (repaired != initial) storage.save(repaired, loadedHiddenYears)
        if (!midnightRepaired) {
            preferences.edit().putBoolean(KEY_SMS_MIDNIGHT_TIME_REPAIR, true).apply()
        }

        // A snapshot written before the receipt time was stored has nothing for the repair
        // above to re-parse with, so those rows are still at midnight (D79). Read the inbox
        // once and recover the time from the message itself. Kept as a separate flag: if the
        // read fails (permission revoked) nothing is written and the next launch retries.
        // v2: the pass now also stores the recovered receipt time, so rows re-timed by the
        // first version can show their clock instead of "Time not in source" (D83).
        val inboxTimeRepaired = preferences.getBoolean(KEY_SMS_INBOX_TIME_REPAIR, false)
        val settled = if (inboxTimeRepaired) {
            repaired
        } else {
            val inbox = runCatching { SmsInboxReader.readInbox(context) }.getOrNull()
            if (inbox == null) {
                repaired
            } else {
                val recovered = SmsRepair.repairTimesFromInbox(repaired, inbox)
                if (recovered != repaired) storage.save(recovered, loadedHiddenYears)
                preferences.edit().putBoolean(KEY_SMS_INBOX_TIME_REPAIR, true).apply()
                recovered
            }
        }

        // A row stored before the arrival fallback (D78) can still sit at midnight while its
        // receipt time is stored beside it, and the one-shot passes above are already spent
        // on some installs (D84). This filter only matches that broken state, so it runs on
        // every launch and costs nothing once settled.
        val aligned = SmsRepair.alignMissingTimeWithReceipt(settled)
        if (aligned != settled) storage.save(aligned, loadedHiddenYears)

        categories = CategoryStore(preferences)
        accounts = AccountCatalogue(preferences)
        // An account created from a shortened SMS mask (D90) is noise once nothing points at
        // it. One that still holds rows is kept and flagged on the Accounts screen, because
        // removing it would make those rows unconfirmed and block every run at the gate.
        AccountRetirement.retired(accounts.all(), aligned).forEach { accounts.remove(it.id) }
        importCutoff = ImportCutoffStore(preferences)
        val scanStore = SmsScanStore(preferences)
        driveBackup = DriveBackupManager(
            context = context,
            snapshotProvider = { repository.snapshot() },
            accountLabel = { transaction -> accounts.accountFor(transaction)?.displayName }
        )
        var currentHiddenYears = loadedHiddenYears
        var latestRows = aligned
        repository = FakeTransactionRepository(
            initial = aligned,
            initialHiddenYears = loadedHiddenYears,
            onVisibilityChanged = { hidden ->
                // D129/Q3: the hidden set lives in the JSON snapshot; the linked Drive
                // .xlsx stays data-only (D60), so only the snapshot is rewritten here.
                currentHiddenYears = hidden
                storage.save(latestRows, currentHiddenYears)
            },
            onChanged = { rows ->
                latestRows = rows
                storage.save(rows, currentHiddenYears)
                driveBackup.scheduleWrite()
            }
        )
        driveBackup.start()
        smsImport = SmsImportCoordinator(
            repository = repository,
            importer = SmsImporter(
                repository = repository,
                smsImportFrom = { importCutoff.smsImportFrom }
            ),
            demoData = demoData,
            smsImportFrom = { importCutoff.smsImportFrom },
            scanState = scanStore
        )

        // A reconciliation left unfinished when the process died (D81). Rows that no longer
        // exist are dropped so the restored batch cannot offer a deleted transaction, and the
        // write is serialised on a single IO thread so two quick saves cannot land out of order.
        val draftStorage = ReconcileDraftFileStorage(File(context.filesDir, "reconcile-draft.json"))
        val draftWriter = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
        val existingIds = runBlocking { repository.snapshot() }.map { it.id }.toSet()
        reconcileDraft.restore(draftStorage.load()?.pruned(existingIds))
        reconcileDraft.onSave = { draft -> draftWriter.launch { draftStorage.save(draft) } }

        isReady = true
    }

    /** A manual restore is real data, so the seeded mockups must not return later. */
    fun markDemoCleared() {
        demoDataStore.markDemoCleared()
    }

    /**
     * The account name an export, backup or source picker shows for a row (D88), or null
     * when no confirmed account claims it. Keeping this in one place is what stops one
     * account from being printed under two labels.
     */
    fun accountLabel(transaction: Transaction): String? = accountOf(transaction)?.displayName

    /**
     * The confirmed account a row belongs to, or null when none claims it (D90).
     *
     * The source picker groups by this rather than by the row's institution, because one
     * account can be stored under several institution ids (D97).
     */
    fun accountOf(transaction: Transaction): Account? {
        if (!isReady) return null
        return accounts.accountFor(transaction)
    }

    /**
     * The first manually-added transaction is real data too: drop the seeded mockup
     * rows before inserting it so totals do not mix sample and real entries.
     */
    suspend fun clearDemoIfNeeded() {
        if (!demoDataStore.demoCleared) {
            repository.clearAll()
            demoDataStore.markDemoCleared()
        }
    }

    private const val KEY_SMS_SUFFIX_DATE_REPAIR = "sms_suffix_date_repair_v1"
    private const val KEY_SMS_MIDNIGHT_TIME_REPAIR = "sms_midnight_time_repair_v1"
    private const val KEY_SMS_INBOX_TIME_REPAIR = "sms_inbox_time_repair_v2"
}
