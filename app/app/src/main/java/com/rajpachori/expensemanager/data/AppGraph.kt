package com.rajpachori.expensemanager.data

import android.content.Context
import com.rajpachori.expensemanager.data.sms.DemoDataStore
import com.rajpachori.expensemanager.data.sms.SmsImportCoordinator
import com.rajpachori.expensemanager.data.sms.SmsImporter

/**
 * The app's tiny composition root, initialised once from the Application.
 *
 * The repository starts with the mockup fixtures only until the first real SMS
 * import has happened; after that it starts empty and is filled from the device
 * inbox (product decision, S10). The preference that records this survives restarts;
 * the rows themselves do not yet — durable Room storage is S12.
 */
object AppGraph {

    private lateinit var repository: TransactionRepository

    lateinit var smsImport: SmsImportCoordinator
        private set

    val transactions: TransactionRepository
        get() = repository

    fun init(context: Context) {
        val preferences = context.getSharedPreferences("expense_manager", Context.MODE_PRIVATE)
        val demoData = DemoDataStore(preferences)

        repository = FakeTransactionRepository(
            initial = if (demoData.demoCleared) emptyList() else Fixtures.transactions,
        )
        smsImport = SmsImportCoordinator(
            repository = repository,
            importer = SmsImporter(repository),
            demoData = demoData,
        )
    }
}
