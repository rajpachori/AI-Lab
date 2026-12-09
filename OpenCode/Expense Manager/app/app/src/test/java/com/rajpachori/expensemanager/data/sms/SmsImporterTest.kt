package com.rajpachori.expensemanager.data.sms

import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.data.FakeTransactionRepository
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Instrument
import com.rajpachori.expensemanager.model.Scope
import com.rajpachori.expensemanager.model.SourceSms
import com.rajpachori.expensemanager.model.Transaction
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

class SmsImporterTest {

    private fun transaction(id: String, at: LocalDateTime): Transaction = Transaction(
        id = id,
        merchant = "Shop",
        description = null,
        amountMinor = 10_000,
        direction = Direction.EXPENSE,
        instrument = Instrument.CASH,
        category = Categories.Dining,
        institution = null,
        occurredAt = at.atZone(AppZone).toInstant(),
        sourceSms = SourceSms(
            sender = "AX-HDFCBK-S",
            receivedAt = at.atZone(AppZone).toInstant(),
            body = "body",
            fingerprint = id,
        ),
    )

    private fun message(id: String): SmsMessage = SmsMessage(
        id = id,
        sender = "AX-HDFCBK-S",
        body = "body",
        receivedAt = Instant.parse("2025-04-15T05:00:00Z"),
    )

    @Test
    fun `messages before the historic import cutoff are skipped`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())
        val january = transaction("january", LocalDateTime.of(2025, 1, 15, 10, 0))
        val april = transaction("april", LocalDateTime.of(2025, 4, 15, 10, 0))
        val importer = SmsImporter(
            repository = repository,
            parser = { message -> if (message.id == "january") january else april },
            minimumOccurredAt = null,
            smsImportFrom = { LocalDate.of(2025, 4, 1) },
        )

        val result = importer.import(listOf(message("january"), message("april")))

        assertEquals(1, result.imported)
        assertEquals(1, result.rejected)
        assertEquals(listOf("april"), repository.transactions(Scope.ALL).map { it.id })
    }

    @Test
    fun `messages on the cutoff day are allowed`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())
        val firstDay = transaction("first", LocalDateTime.of(2025, 4, 1, 0, 30))
        val importer = SmsImporter(
            repository = repository,
            parser = { firstDay },
            minimumOccurredAt = null,
            smsImportFrom = { LocalDate.of(2025, 4, 1) },
        )

        assertEquals(1, importer.import(listOf(message("first"))).imported)
    }
}
