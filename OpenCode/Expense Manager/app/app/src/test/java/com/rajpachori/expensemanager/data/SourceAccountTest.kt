package com.rajpachori.expensemanager.data

import com.rajpachori.expensemanager.data.accounts.Account
import com.rajpachori.expensemanager.data.accounts.AccountKind
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Institution
import com.rajpachori.expensemanager.model.Instrument
import com.rajpachori.expensemanager.model.Transaction
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

/**
 * One account is one name (D88). The Excel printed `ICICI 8002` and `ICICI Card 8002` for
 * two rows of the same card, because the label came from the row's instrument.
 */
class SourceAccountTest {

    private fun row(
        id: String,
        instrument: Instrument,
        institution: Institution? = Institution("icici", "ICICI", "8002"),
    ) = Transaction(
        id = id,
        merchant = "Shop",
        description = null,
        amountMinor = 10_000,
        direction = Direction.EXPENSE,
        instrument = instrument,
        category = Categories.Groceries,
        institution = institution,
        occurredAt = LocalDateTime.of(2026, 1, 5, 10, 0).atZone(AppZone).toInstant(),
    )

    @Test
    fun `the picker names a card account the way the account does`() = runBlocking {
        val rows = listOf(
            row("card", Instrument.CREDIT_CARD),
            row("upi-on-card", Instrument.UPI),
        )
        val repository = FakeTransactionRepository(initial = rows)
        val account = Account(
            id = "acct_icici_credit_card_8002",
            bank = "ICICI",
            kind = AccountKind.CREDIT_CARD,
            last4 = "8002",
        )

        val options = SourceAccount.all(repository) { account }

        assertEquals(listOf("Cash", "Bank account", "ICICI Card 8002"), options.map { it.label })
    }

    @Test
    fun `without a catalogue a card institution still reads as a card`() = runBlocking {
        val repository = FakeTransactionRepository(
            initial = listOf(row("card", Instrument.CREDIT_CARD)),
        )

        val options = SourceAccount.all(repository)

        assertEquals("ICICI Card 8002", options.last().label)
    }

    @Test
    fun `a savings account keeps its plain name`() = runBlocking {
        val repository = FakeTransactionRepository(
            initial = listOf(
                row("upi", Instrument.UPI, Institution("icici", "ICICI", "4870")),
            ),
        )

        val options = SourceAccount.all(repository)

        assertEquals("ICICI 4870", options.last().label)
    }

    @Test
    fun `duplicate detection treats card and upi spellings as one account`() {
        val card = row("card", Instrument.CREDIT_CARD)
        val upi = row("upi", Instrument.UPI)

        assertEquals(SourceAccount.keyOf(card), SourceAccount.keyOf(upi))
        assertEquals("ICICI|8002", SourceAccount.keyOf(card))
    }

    @Test
    fun `duplicate detection keeps different accounts apart`() {
        val card = row("card", Instrument.CREDIT_CARD)
        val savings = row("savings", Instrument.UPI, Institution("icici", "ICICI", "4870"))

        assertEquals(false, SourceAccount.keyOf(card) == SourceAccount.keyOf(savings))
    }

    @Test
    fun `a row with no institution falls back to its label`() {
        val cash = row("cash", Instrument.CASH, institution = null)

        assertEquals("cash", SourceAccount.keyOf(cash))
    }

    // One account, several institution ids (D97). The same card arrives as `inst_sbi` from
    // SMS, `acct_sbi_credit_card_9555` from the resolve dialog and a third id from the
    // historic importer. Grouping by the institution listed the account once per spelling,
    // so the Source dropdown showed the same name two or three times.
    private val card = Account(
        id = "acct_sbi_credit_card_9555",
        bank = "SBI",
        kind = AccountKind.CREDIT_CARD,
        last4 = "9555",
    )

    private fun sbiRow(id: String, institutionId: String, instrument: Instrument = Instrument.UPI) =
        row(id, instrument, Institution(institutionId, "SBI", "9555"))

    @Test
    fun `one account under three institution ids is one option`() = runBlocking {
        val repository = FakeTransactionRepository(
            initial = listOf(
                sbiRow("sms", "inst_sbi"),
                sbiRow("resolved", "acct_sbi_credit_card_9555", Instrument.CREDIT_CARD),
                sbiRow("historic", "hist_sbi_9555"),
            ),
        )

        val options = SourceAccount.all(repository) { card }

        assertEquals(listOf("Cash", "Bank account", "SBI Card 9555"), options.map { it.label })
    }

    @Test
    fun `the merged option stores the account rather than one spelling`() = runBlocking {
        val repository = FakeTransactionRepository(
            initial = listOf(
                sbiRow("sms", "inst_sbi"),
                sbiRow("resolved", "acct_sbi_credit_card_9555", Instrument.CREDIT_CARD),
            ),
        )

        val merged = SourceAccount.all(repository) { card }.last()

        // Selecting an option writes its institution onto the row, so the merged entry must
        // carry the account: otherwise picking it creates yet another spelling (D97).
        assertEquals("acct_sbi_credit_card_9555", merged.institution?.id)
        assertEquals("9555", merged.institution?.accountSuffix)
        // A card account is a card however its rows were recorded, which is what stopped the
        // picker offering `ICICI 8002` beside `ICICI Card 8002` (D88).
        assertEquals(Instrument.CREDIT_CARD, merged.instrument)
    }

    @Test
    fun `two accounts without a catalogue keep their own options`() = runBlocking {
        val repository = FakeTransactionRepository(
            initial = listOf(
                sbiRow("one", "inst_sbi"),
                sbiRow("two", "hist_sbi_9555"),
            ),
        )

        val options = SourceAccount.all(repository)

        // Nothing is confirmed, so there is no account to merge on: a bare suffix is not an
        // identity (D90). Cash, Bank account and the two spellings.
        assertEquals(4, options.size)
    }

    @Test
    fun `different accounts stay apart even when both are confirmed`() = runBlocking {
        val savings = Account("acct_sbi_savings_5525", "SBI", AccountKind.SAVINGS, "5525")
        val repository = FakeTransactionRepository(
            initial = listOf(
                sbiRow("card-row", "inst_sbi"),
                row("savings-row", Instrument.UPI, Institution("inst_sbi", "SBI", "5525")),
            ),
        )

        val options = SourceAccount.all(repository) { row ->
            if (row.institution?.accountSuffix == "5525") savings else card
        }

        assertEquals(
            listOf("Cash", "Bank account", "SBI Card 9555", "SBI 5525"),
            options.map { it.label },
        )
    }
}
