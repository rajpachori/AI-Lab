package com.rajpachori.expensemanager.data

import android.content.Context
import com.rajpachori.expensemanager.data.backup.DriveBackupManager
import com.rajpachori.expensemanager.data.sms.DemoDataStore
import com.rajpachori.expensemanager.data.sms.SmsImportCoordinator
import com.rajpachori.expensemanager.data.sms.SmsImporter
import com.rajpachori.expensemanager.data.sms.SmsRepair
import com.rajpachori.expensemanager.data.storage.TransactionFileStorage
import java.io.File

/**
 * The app's tiny composition root, initialised once from the Application.
 *
 * Rows are loaded from a versioned JSON snapshot in the app's files directory and
 * written back after every mutation. When the user links a backup document, the same
 * snapshot is written there automatically (D28); Android Auto Backup covers reinstall.
 * The first install still starts with the mockup fixtures; the first real SMS import
 * clears them and persists the imported rows.
 */
object AppGraph {

    private lateinit var repository: TransactionRepository
    private lateinit var demoDataStore: DemoDataStore

    lateinit var smsImport: SmsImportCoordinator
        private set

    lateinit var session: SessionStore
        private set

    lateinit var driveBackup: DriveBackupManager
        private set

    lateinit var categories: CategoryStore
        private set

    val transactions: TransactionRepository
        get() = repository

    fun init(context: Context) {
        val preferences = context.getSharedPreferences("expense_manager", Context.MODE_PRIVATE)
        val demoData = DemoDataStore(preferences)
        demoDataStore = demoData
        val storage = TransactionFileStorage(File(context.filesDir, "transactions.json"))

        val seed = if (demoData.demoCleared) emptyList() else Fixtures.transactions
        val loaded = storage.load() ?: seed
        val initial = SmsRepair.repairImportedFields(loaded)
        if (initial != loaded) storage.save(initial)

        categories = CategoryStore(preferences)
        driveBackup = DriveBackupManager(context) { repository.snapshot() }
        repository = FakeTransactionRepository(
            initial = initial,
            onChanged = { rows ->
                storage.save(rows)
                driveBackup.scheduleWrite()
            },
        )
        driveBackup.start()
        smsImport = SmsImportCoordinator(
            repository = repository,
            importer = SmsImporter(repository),
            demoData = demoData,
        )
        session = PreferencesSessionStore(preferences)
    }

    /** A manual restore is real data, so the seeded mockups must not return later. */
    fun markDemoCleared() {
        demoDataStore.markDemoCleared()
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
}
