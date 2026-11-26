package com.rajpachori.expensemanager.data.sms

import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.data.FakeTransactionRepository
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.ParseStatus
import com.rajpachori.expensemanager.model.Scope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class SmsImporterTest {

    private fun message(
        id: String,
        body: String,
        sender: String = "HDFCBK",
        minute: Int = 0,
    ) = SmsMessage(
        id = id,
        sender = sender,
        body = body,
        receivedAt = LocalDateTime.of(2026, 6, 1, 10, minute).atZone(AppZone).toInstant(),
    )

    @Test
    fun `corpus imports once and rejects non-financial messages`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())
        val importer = SmsImporter(repository)

        val result = importer.import(SmsCorpus.messages)

        assertEquals(12, result.imported)
        assertEquals(0, result.duplicates)
        assertEquals(3, result.rejected)
        assertEquals(12, repository.transactions(Scope.ALL).size)
    }

    @Test
    fun `re-importing the same corpus creates zero duplicates`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())
        val importer = SmsImporter(repository)
        importer.import(SmsCorpus.messages)

        val second = importer.import(SmsCorpus.messages)

        assertEquals(0, second.imported)
        assertEquals(12, second.duplicates)
        assertEquals(3, second.rejected)
        assertEquals(12, repository.transactions(Scope.ALL).size)
    }

    @Test
    fun `same reference with different formatting is one transaction`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())
        val importer = SmsImporter(repository)

        val result = importer.import(
            listOf(
                message(
                    id = "a",
                    body = "HDFC Bank: INR 100.00 debited from A/c XX112 on 01-06-26 10:00 AM to Swiggy. Ref 55 6677 8899.",
                ),
                message(
                    id = "b",
                    body = "HDFC Bank: INR 100.00 debited from A/c XX112 on 01-06-26 10:00 AM to Swiggy. Ref 5566778899.",
                ),
            ),
        )

        assertEquals(1, result.imported)
        assertEquals(1, result.duplicates)
        assertEquals(1, repository.transactions(Scope.ALL).size)
    }

    @Test
    fun `messages without a reference dedupe on their fingerprint`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())
        val importer = SmsImporter(repository)
        val body = "HDFC Bank: INR 100.00 debited from A/c XX112 on 01-06-26 10:00 AM to Big Bazaar."

        val result = importer.import(
            listOf(
                message(id = "a", body = body),
                message(id = "b", body = body),
            ),
        )

        assertEquals(1, result.imported)
        assertEquals(1, result.duplicates)
    }

    @Test
    fun `same body at different times is not a duplicate`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())
        val importer = SmsImporter(repository)
        val body = "HDFC Bank: INR 100.00 debited from A/c XX112 on 01-06-26 10:00 AM to Big Bazaar."

        val result = importer.import(
            listOf(
                message(id = "a", body = body, minute = 0),
                message(id = "b", body = body, minute = 5),
            ),
        )

        assertEquals(2, result.imported)
        assertEquals(0, result.duplicates)
    }

    @Test
    fun `needs review rows are stored and remain visible`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())
        val importer = SmsImporter(repository)

        importer.import(SmsCorpus.messages)

        val unknown = repository.transactions(Scope.ALL).first { it.id.contains("sms_") && it.merchant == "Sharma Store" }
        assertEquals("cat_uncategorized", unknown.category.id)
        assertEquals(ParseStatus.NEEDS_REVIEW, unknown.parseStatus)
        assertNotNull(unknown.sourceSms)
    }

    @Test
    fun `imported rows roll into the period totals`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())
        val importer = SmsImporter(repository)
        val messages = SmsCorpus.messages.filter { it.id in setOf("sms_icici_kims", "sms_hdfc_rent") }

        importer.import(messages)

        // ₹499 + ₹85,000 in June 2026.
        assertEquals(
            8_549_900L,
            repository.summary(Scope.MONTH, year = 2026, month = 6).totalMinor,
        )
    }

    @Test
    fun `re-import cannot overwrite a user edit`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())
        val importer = SmsImporter(repository)
        importer.import(SmsCorpus.messages)
        val imported = repository.transactions(Scope.ALL)
            .first { it.sourceSms?.reference == "123456789012" }

        repository.patch(imported.id, category = Categories.Food, notes = "Family lunch")
        importer.import(SmsCorpus.messages)

        val after = repository.transaction(imported.id)!!
        assertEquals("cat_food", after.category.id)
        assertEquals("Family lunch", after.notes)
        assertTrue(after.userEdited)
    }

    @Test
    fun `transactions before 2024 are ignored`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())
        val importer = SmsImporter(repository)
        val old = message(
            id = "old",
            body = "HDFC Bank: Rs.100.00 debited from A/c XX1234 on 2017-04-01:10:00:00.",
        )

        val result = importer.import(listOf(old))

        assertEquals(0, result.imported)
        assertEquals(1, result.rejected)
        assertTrue(repository.transactions(Scope.ALL).isEmpty())
    }

    @Test
    fun `duplicate batch entries are counted once`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())
        val importer = SmsImporter(repository)
        val duplicate = SmsCorpus.messages.first { it.id == "sms_icici_kims" }

        val result = importer.import(listOf(duplicate, duplicate, duplicate))

        assertEquals(1, result.imported)
        assertEquals(2, result.duplicates)
    }

    @Test
    fun `re-import does not resurrect a deleted transaction`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())
        val importer = SmsImporter(repository)
        importer.import(SmsCorpus.messages)
        val imported = repository.transactions(Scope.ALL)
            .first { it.sourceSms?.reference == "123456789012" }

        repository.delete(imported.id)
        val result = importer.import(SmsCorpus.messages)

        assertEquals(0, result.imported)
        assertEquals(null, repository.transaction(imported.id))
    }
}
