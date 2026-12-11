package com.rajpachori.expensemanager.data.accounts

import android.content.SharedPreferences
import com.rajpachori.expensemanager.model.Instrument
import com.rajpachori.expensemanager.model.Transaction
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.Locale

enum class AccountKind {
    SAVINGS,
    CREDIT_CARD,
}

data class Account(
    val id: String,
    val bank: String,
    val kind: AccountKind,
    val last4: String,
    val label: String? = null,
) {
    val key: String get() = "$bank|${kind.name}|$last4"

    val displayName: String
        get() = label?.takeIf { it.isNotBlank() }
            ?: if (kind == AccountKind.CREDIT_CARD) "$bank Card $last4" else "$bank $last4"
}

/** Bank aliases seen in SMS headers, statements and historic import sources. */
object BankNames {
    private val aliases = mapOf(
        "HDFC" to "HDFC",
        "HDFCBK" to "HDFC",
        "ICICI" to "ICICI",
        "ICICIB" to "ICICI",
        "SBI" to "SBI",
        "SBIN" to "SBI",
        "STATEBANK" to "SBI",
        "AXIS" to "AXIS",
        "UTIB" to "AXIS",
        "KOTAK" to "KOTAK",
        "KKBK" to "KOTAK",
        "YES" to "YES",
        "YESB" to "YES",
        "IDFC" to "IDFC",
        "IDFB" to "IDFC",
        "BOB" to "BOB",
        "BARODA" to "BOB",
        "PNB" to "PNB",
        "CANARA" to "CANARA",
        "UNION" to "UNION",
        "INDUSIND" to "INDUSIND",
        "FEDERAL" to "FEDERAL",
        "AMEX" to "AMEX",
        "HSBC" to "HSBC",
    )

    fun normalize(raw: String?): String? {
        val cleaned = raw.orEmpty()
            .uppercase(Locale.ROOT)
            .replace(Regex("[^A-Z0-9]"), "")
        if (cleaned.isBlank()) return null
        aliases[cleaned]?.let { return it }
        return aliases.entries
            .sortedByDescending { it.key.length }
            .firstOrNull { cleaned.contains(it.key) }
            ?.value
            ?: cleaned.take(12)
    }
}

@Serializable
private data class StoredAccount(
    val id: String,
    val bank: String,
    val kind: String,
    val last4: String,
    val label: String? = null,
)

/** The confirmed `bank + type + last 4` catalogue. */
interface AccountDirectory {
    fun all(): List<Account>
    fun find(bank: String, kind: AccountKind, last4: String): Account?
    fun accountFor(transaction: Transaction): Account?
}

/** Read-only directory for tests and for a snapshot passed into matching. */
class SimpleAccountDirectory(
    private val accounts: List<Account>,
) : AccountDirectory {
    override fun all(): List<Account> = accounts

    override fun find(bank: String, kind: AccountKind, last4: String): Account? =
        accounts.firstOrNull { it.bank == bank && it.kind == kind && it.last4 == last4 }

    override fun accountFor(transaction: Transaction): Account? =
        com.rajpachori.expensemanager.data.accounts.accountFor(accounts, transaction)
}

/**
 * The confirmed `bank + type + last 4` catalogue. Bank/card accounts are discovered
 * from statements (or explicitly confirmed from a transaction) and are the only
 * identities reconciliation accepts.
 */
class AccountCatalogue(
    private val preferences: SharedPreferences,
) : AccountDirectory {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val accounts: MutableList<Account> = load()

    override fun all(): List<Account> = accounts.toList()

    override fun find(bank: String, kind: AccountKind, last4: String): Account? =
        accounts.firstOrNull { it.bank == bank && it.kind == kind && it.last4 == last4 }

    override fun accountFor(transaction: Transaction): Account? =
        com.rajpachori.expensemanager.data.accounts.accountFor(accounts, transaction)

    /**
     * Confirms an account from a statement or from the user. The four digits are required
     * (D90): a shorter mask from an SMS is never promoted to an account of its own, and a
     * longer entry is a typo rather than a number to truncate. Legacy suffixes that hold
     * more than four digits are normalised on load instead.
     */
    fun confirm(
        bank: String,
        kind: AccountKind,
        last4: String,
        label: String? = null,
    ): Account? {
        val normalizedBank = BankNames.normalize(bank) ?: return null
        val digits = AccountNumbers.confirmed(last4) ?: return null
        find(normalizedBank, kind, digits)?.let { return it }

        val account = Account(
            id = "acct_${normalizedBank.lowercase(Locale.ROOT)}_${kind.name.lowercase(Locale.ROOT)}_$digits",
            bank = normalizedBank,
            kind = kind,
            last4 = digits,
            label = label?.trim()?.takeIf { it.isNotBlank() },
        )
        accounts += account
        persist()
        return account
    }

    fun rename(id: String, label: String?): Boolean {
        val index = accounts.indexOfFirst { it.id == id }
        if (index < 0) return false
        accounts[index] = accounts[index].copy(
            label = label?.trim()?.takeIf { it.isNotBlank() },
        )
        persist()
        return true
    }

    fun remove(id: String): Boolean {
        val removed = accounts.removeAll { it.id == id }
        if (removed) persist()
        return removed
    }

    private fun load(): MutableList<Account> {
        val raw = preferences.getString(KEY, null) ?: return mutableListOf()
        return runCatching {
            json.decodeFromString<List<StoredAccount>>(raw)
                .map {
                    Account(
                        id = it.id,
                        bank = it.bank,
                        kind = runCatching { AccountKind.valueOf(it.kind) }
                            .getOrDefault(AccountKind.SAVINGS),
                        // A snapshot written before D90 can hold a whole account number as
                        // the suffix; the identity is its last four. A short suffix is left
                        // alone here, because it may still be holding rows.
                        last4 = AccountNumbers.lastFour(it.last4) ?: it.last4,
                        label = it.label,
                    )
                }
                // Two stored suffixes can normalise to the same four digits; one account
                // is enough.
                .distinctBy { Triple(it.bank, it.kind, it.last4) }
                .toMutableList()
        }.getOrDefault(mutableListOf())
    }

    private fun persist() {
        val stored = accounts.map {
            StoredAccount(it.id, it.bank, it.kind.name, it.last4, it.label)
        }
        preferences.edit().putString(KEY, json.encodeToString(stored)).apply()
    }

    private companion object {
        const val KEY = "account_catalogue"
    }
}

internal fun Transaction.accountKind(): AccountKind? = when (instrument) {
    Instrument.CREDIT_CARD -> AccountKind.CREDIT_CARD
    Instrument.BANK, Instrument.DEBIT_CARD, Instrument.UPI, Instrument.NETBANKING ->
        AccountKind.SAVINGS
    else -> null
}

/**
 * The account a row belongs to, for display and for duplicate detection.
 *
 * An exact match wins; otherwise a masked suffix is recognised by the account whose four
 * digits end with it, exactly as the identity gate and matching do (D90). Ambiguity returns
 * null so the caller falls back to the row's own label rather than showing the wrong account.
 */
internal fun accountFor(
    accounts: List<Account>,
    transaction: Transaction,
): Account? {
    val bank = BankNames.normalize(transaction.institution?.name) ?: return null
    val mask = AccountNumbers.digitsOf(transaction.institution?.accountSuffix) ?: return null
    val atBank = accounts.filter { it.bank == bank }
    val exact = atBank.filter { it.last4 == mask }
    val candidates = if (exact.isNotEmpty()) {
        exact
    } else {
        atBank.filter { AccountNumbers.maskMatches(it.last4, mask) }
    }
    if (candidates.size == 1) return candidates.single()
    val kind = transaction.accountKind() ?: return null
    // Only a unique same-product candidate disambiguates. Two savings accounts ending in the
    // same digits are a genuine ambiguity, and guessing would put the wrong name on a row.
    return candidates.filter { it.kind == kind }.singleOrNull()
}
