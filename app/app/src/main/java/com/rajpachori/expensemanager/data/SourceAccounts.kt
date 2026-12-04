package com.rajpachori.expensemanager.data

import com.rajpachori.expensemanager.model.Institution
import com.rajpachori.expensemanager.model.Instrument
import com.rajpachori.expensemanager.model.PaymentSource
import com.rajpachori.expensemanager.model.Transaction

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

        suspend fun all(repository: TransactionRepository): List<SourceAccount> {
            val rows = runCatching { repository.snapshot() }.getOrDefault(emptyList())
            val accounts = rows
                .mapNotNull { it.institution }
                .distinctBy { it.id to it.accountSuffix }
                .map { institution ->
                    val instrument = rows
                        .filter { it.institution == institution }
                        .map { it.instrument }
                        .firstOrNull { it != Instrument.UNKNOWN && it != Instrument.CASH }
                        ?: Instrument.BANK
                    SourceAccount(
                        label = institution.name +
                            (institution.accountSuffix?.let { " $it" } ?: ""),
                        instrument = instrument,
                        institution = institution,
                    )
                }
                .filter { it.label.isNotBlank() }
            return listOf(Cash, Bank) + accounts
        }
    }
}
