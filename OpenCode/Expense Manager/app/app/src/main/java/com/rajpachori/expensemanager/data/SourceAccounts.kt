package com.rajpachori.expensemanager.data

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
            accountLabel: (Transaction) -> String? = { null },
        ): List<SourceAccount> {
            val rows = runCatching { repository.snapshot() }.getOrDefault(emptyList())
            val accounts = rows
                .mapNotNull { it.institution }
                .distinctBy { it.id to it.accountSuffix }
                .map { institution ->
                    val group = rows.filter { it.institution == institution }
                    val instrument = group
                        .map { it.instrument }
                        .firstOrNull { it != Instrument.UNKNOWN && it != Instrument.CASH }
                        ?: Instrument.BANK
                    // The confirmed account names the row (D88). Falling back to the
                    // instrument here is what made a card read "ICICI 8002" in the picker
                    // while the screen showed "ICICI Card 8002".
                    val resolved = group.firstNotNullOfOrNull { row ->
                        accountLabel(row)?.takeIf { it.isNotBlank() }
                    }
                    SourceAccount(
                        label = resolved ?: (
                            institution.name +
                                (if (instrument == Instrument.CREDIT_CARD) " Card" else "") +
                                (institution.accountSuffix?.let { " $it" } ?: "")
                            ),
                        instrument = instrument,
                        institution = institution,
                    )
                }
                .filter { it.label.isNotBlank() }
            return listOf(Cash, Bank) + accounts
        }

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
