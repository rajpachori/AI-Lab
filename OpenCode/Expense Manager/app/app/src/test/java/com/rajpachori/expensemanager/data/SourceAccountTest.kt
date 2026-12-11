package com.rajpachori.expensemanager.data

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

        val options = SourceAccount.all(repository) { "ICICI Card 8002" }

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
}
