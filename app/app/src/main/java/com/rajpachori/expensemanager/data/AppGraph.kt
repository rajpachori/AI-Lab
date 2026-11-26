package com.rajpachori.expensemanager.data

import android.content.Context
import com.rajpachori.expensemanager.data.sms.DemoDataStore
import com.rajpachori.expensemanager.data.sms.SmsImportCoordinator
import com.rajpachori.expensemanager.data.sms.SmsImporter
import com.rajpachori.expensemanager.data.storage.TransactionFileStorage
import java.io.File

/**
 * The app's tiny composition root, initialised once from the Application.
 *
 * Rows are loaded from a versioned JSON snapshot in the app's files directory and
 * written back after every mutation. The first install still starts with the mockup
 * fixtures; the first real SMS import clears them and persists the imported rows.
 * Uninstall survival will add the same snapshot to Google Drive (D28).
 */
object AppGraph {

    private lateinit var repository: TransactionRepository
    private lateinit var demoDataStore: DemoDataStore

    lateinit var smsImport: SmsImportCoordinator
        private set

    lateinit var session: SessionStore
        private set

    val transactions: TransactionRepository
        get() = repository

    fun init(context: Context) {
        val preferences = context.getSharedPreferences("expense_manager", Context.MODE_PRIVATE)
        val demoData = DemoDataStore(preferences)
        demoDataStore = demoData
        val storage = TransactionFileStorage(File(context.filesDir, "transactions.json"))

        val seed = if (demoData.demoCleared) emptyList() else Fixtures.transactions
        val initial = storage.load() ?: seed

        repository = FakeTransactionRepository(
            initial = initial,
            onChanged = { rows -> storage.save(rows) },
        )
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
}
