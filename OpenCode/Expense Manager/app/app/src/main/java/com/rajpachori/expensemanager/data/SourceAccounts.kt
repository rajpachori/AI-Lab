package com.rajpachori.expensemanager.data

import com.rajpachori.expensemanager.data.accounts.Account
import com.rajpachori.expensemanager.data.accounts.AccountKind
import com.rajpachori.expensemanager.data.accounts.BankNames
import com.rajpachori.expensemanager.model.Institution
import com.rajpachori.expensemanager.model.Instrument
import com.rajpachori.expensemanager.model.PaymentSource
import com.rajpachori.expensemanager.model.Transaction
import java.util.Locale

/**
 * A selectable source of money: cash, a generic bank account, or an account already
 * seen in imported rows. Shared by New transaction, Edit transaction and exports so
 * the same account always has the same label.
 */
data class SourceAccount(
    val label: String,
    val instrument: Instrument,
    val institution: Institution?,
) {
    fun toPaymentSource(): PaymentSource = PaymentSource(instrument, institution)

    companion object {
        val Cash = SourceAccount("Cash", Instrument.CASH, null)
        val Bank = SourceAccount("Bank account", Instrument.BANK, null)

        /** The label shown for a stored row on Transaction Info and in exports. */
        fun of(transaction: Transaction, displayLabel: String? = null): SourceAccount {
            val institution = transaction.institution
            if (institution != null) {
                val card = if (transaction.instrument == Instrument.CREDIT_CARD) " Card" else ""
                return SourceAccount(
                    label = displayLabel?.takeIf { it.isNotBlank() } ?: (
                        institution.name + card +
                            (institution.accountSuffix?.let { " $it" } ?: "")
                        ),
                    instrument = transaction.instrument,
                    institution = institution,
                )
            }
            return when (transaction.instrument) {
                Instrument.CASH -> Cash
                Instrument.BANK -> Bank
                Instrument.UNKNOWN -> SourceAccount("Not available", Instrument.UNKNOWN, null)
                else -> SourceAccount(
                    label = transaction.instrument.label,
                    instrument = transaction.instrument,
                    institution = null,
                )
            }
        }

        suspend fun all(
            repository: TransactionRepository,
            accountOf: (Transaction) -> Account? = { null },
        ): List<SourceAccount> {
            val rows = runCatching { repository.snapshot() }.getOrDefault(emptyList())

            // The account is the identity (D97). One account can arrive under several
            // institution ids - `inst_sbi` from an SMS, `acct_sbi_credit_card_9555` from the
            // resolve dialog, and whatever the historic importer built - and grouping by the
            // institution listed the same account once per spelling, under one name.
            val groups = LinkedHashMap<String, MutableList<Transaction>>()
            rows.forEach { row ->
                val institution = row.institution ?: return@forEach
                val account = accountOf(row)
                val key = account?.id
                    ?: "inst|${institution.id}|${institution.accountSuffix.orEmpty()}"
                groups.getOrPut(key) { mutableListOf() } += row
            }

            val options = groups.values.map { group ->
                val institution = group.firstNotNullOf { it.institution }
                val account = group.firstNotNullOfOrNull { accountOf(it) }
                val instrument = when {
                    // A card account is a card however its rows were recorded. Reading the
                    // instrument off the rows is what offered `ICICI 8002` beside
                    // `ICICI Card 8002` and would have rewritten the row on selection (D88).
                    account?.kind == AccountKind.CREDIT_CARD -> Instrument.CREDIT_CARD
                    else -> group.map { it.instrument }
                        .firstOrNull { it != Instrument.UNKNOWN && it != Instrument.CASH }
                        ?: Instrument.BANK
                }
                SourceAccount(
                    label = account?.displayName ?: fallbackLabel(institution, instrument),
                    instrument = instrument,
                    // Selecting an option writes this institution onto the row, so a merged
                    // entry stores the account rather than whichever spelling came first.
                    // That is what stops the duplicates being created again (D97).
                    institution = account?.let { Institution(it.id, it.bank, it.last4) }
                        ?: institution,
                )
            }.filter { it.label.isNotBlank() }

            return listOf(Cash, Bank) + options
        }

        private fun fallbackLabel(institution: Institution, instrument: Instrument): String =
            institution.name +
                (if (instrument == Instrument.CREDIT_CARD) " Card" else "") +
                (institution.accountSuffix?.let { " $it" } ?: "")

        /**
         * A row's source identity for duplicate detection (D88): the account, not the
         * label. `ICICI Card 8002` and `ICICI 8002` are one account, so an import that
         * writes the account name still recognises the rows already stored under the
         * instrument name.
         */
        fun keyOf(transaction: Transaction): String {
            val institution = transaction.institution
                ?: return of(transaction).label.trim().lowercase(Locale.ROOT)
            val bank = BankNames.normalize(institution.name)
                ?: institution.name.trim().lowercase(Locale.ROOT)
            val digits = institution.accountSuffix.orEmpty().filter { it.isDigit() }
            return if (digits.isEmpty()) bank else "$bank|$digits"
        }
    }
}
