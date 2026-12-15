package com.rajpachori.expensemanager.debug

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import com.rajpachori.expensemanager.data.Fixtures
import com.rajpachori.expensemanager.data.accounts.AccountCatalogue
import com.rajpachori.expensemanager.data.accounts.AccountKind
import com.rajpachori.expensemanager.data.imports.ImportCutoffStore
import com.rajpachori.expensemanager.data.sms.SmsScanStore
import com.rajpachori.expensemanager.data.storage.TransactionFileStorage
import com.rajpachori.expensemanager.model.AppZone
import java.io.File
import java.time.Instant
import java.time.LocalDate

/**
 * Debug-only fixture seeder for the Maestro UI suite (step 6).
 *
 * Each scenario wipes the app's files and SharedPreferences synchronously, suppresses
 * the one-time SMS disclosure and Google Drive backup prompts, then writes a known
 * state. It lives in src/debug, so release builds never contain it.
 *
 * The caller must force-stop the app first so [AppGraph][com.rajpachori.expensemanager.data.AppGraph]
 * has not cached state in memory before the reset:
 *
 * ```
 * adb shell am force-stop com.rajpachori.expensemanager
 * adb shell am start -W -n com.rajpachori.expensemanager/.debug.FixtureActivity --es scenario default
 * ```
 */
object FixtureSeeder {

    const val SCENARIO_DEFAULT = "default"
    const val SCENARIO_EMPTY = "empty"

    private const val PREFS_MAIN = "expense_manager"
    private const val PREFS_DRIVE_BACKUP = "drive_backup"
    private const val PREFS_SMS_ONBOARDING = "sms_onboarding"
    private const val KEY_DISCLOSURE_SHOWN = "disclosure_shown"
    private const val KEY_PROMPTED = "prompted"
    private const val KEY_DEMO_CLEARED = "demo_cleared"
    private const val KEY_SUFFIX_DATE_REPAIR = "sms_suffix_date_repair_v1"
    private const val KEY_MIDNIGHT_TIME_REPAIR = "sms_midnight_time_repair_v1"
    private const val KEY_INBOX_TIME_REPAIR = "sms_inbox_time_repair_v2"

    /** Known confirmed accounts that match the institution suffixes in [Fixtures.transactions]. */
    private val DEFAULT_ACCOUNTS = listOf(
        Triple("ICICI", AccountKind.SAVINGS, "9870"),
        Triple("ICICI", AccountKind.CREDIT_CARD, "8870"),
        Triple("HDFC", AccountKind.SAVINGS, "8112"),
        Triple("SBI", AccountKind.SAVINGS, "9449"),
        Triple("AXIS", AccountKind.SAVINGS, "9203"),
        Triple("KOTAK", AccountKind.SAVINGS, "9771")
    )

    data class Seeded(
        val scenario: String,
        val transactions: Int,
        val accounts: Int
    )

    @SuppressLint("ApplySharedPref")
    fun seed(context: Context, scenario: String): Seeded {
        require(scenario == SCENARIO_DEFAULT || scenario == SCENARIO_EMPTY) {
            "Unknown fixture scenario: $scenario"
        }
        val app = context.applicationContext
        reset(app)
        suppressFirstRunDialogs(app)
        seedMainPreferences(app)
        return when (scenario) {
            SCENARIO_DEFAULT -> seedDefault(app)
            else -> Seeded(scenario, transactions = 0, accounts = 0)
        }
    }

    @SuppressLint("ApplySharedPref")
    private fun reset(context: Context) {
        context.filesDir.listFiles()?.forEach { it.deleteRecursively() }
        prefs(context, PREFS_MAIN).edit().clear().commit()
        prefs(context, PREFS_DRIVE_BACKUP).edit().clear().commit()
        prefs(context, PREFS_SMS_ONBOARDING).edit().clear().commit()
    }

    @SuppressLint("ApplySharedPref")
    private fun suppressFirstRunDialogs(context: Context) {
        prefs(context, PREFS_SMS_ONBOARDING).edit()
            .putBoolean(KEY_DISCLOSURE_SHOWN, true)
            .commit()
        prefs(context, PREFS_DRIVE_BACKUP).edit()
            .putBoolean(KEY_PROMPTED, true)
            .commit()
    }

    @SuppressLint("ApplySharedPref")
    private fun seedMainPreferences(context: Context) {
        val main = prefs(context, PREFS_MAIN)
        // Seeded rows are already in post-repair shape, and the device inbox must not
        // leak into a fixture run. Move the SMS cutoff to today and mark the inbox as
        // scanned so only a deliberate later SMS flow can import messages.
        main.edit()
            .putBoolean(KEY_DEMO_CLEARED, true)
            .putBoolean(KEY_SUFFIX_DATE_REPAIR, true)
            .putBoolean(KEY_MIDNIGHT_TIME_REPAIR, true)
            .putBoolean(KEY_INBOX_TIME_REPAIR, true)
            .commit()
        ImportCutoffStore(main).advanceTo(LocalDate.now(AppZone))
        SmsScanStore(main).markScanned(Instant.now())
    }

    private fun seedDefault(context: Context): Seeded {
        val main = prefs(context, PREFS_MAIN)
        val accounts = AccountCatalogue(main)
        DEFAULT_ACCOUNTS.forEach { (bank, kind, last4) ->
            accounts.confirm(bank, kind, last4)
        }

        val rows = Fixtures.transactions
        TransactionFileStorage(File(context.filesDir, "transactions.json")).save(rows)
        return Seeded(
            scenario = SCENARIO_DEFAULT,
            transactions = rows.size,
            accounts = accounts.all().size
        )
    }

    private fun prefs(context: Context, name: String): SharedPreferences = context.getSharedPreferences(name, Context.MODE_PRIVATE)
}
