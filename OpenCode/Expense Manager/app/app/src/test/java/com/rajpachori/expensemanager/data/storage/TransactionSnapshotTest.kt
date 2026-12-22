package com.rajpachori.expensemanager.data.storage

import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Instrument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionSnapshotTest {

    private fun stored(
        id: String,
        categoryId: String,
        categoryName: String,
        iconKey: String
    ) = StoredTransaction(
        id = id,
        merchant = "Store",
        amountMinor = 100,
        direction = Direction.EXPENSE.name,
        instrument = Instrument.CASH.name,
        categoryId = categoryId,
        categoryName = categoryName,
        categoryIconKey = iconKey,
        occurredAtEpochMillis = 0
    )

    @Test
    fun `unknown custom id resolves by its name`() {
        val row = stored("1", "cat_custom_abc", "Dining", "custom")

        assertEquals(Categories.Dining, TransactionCodec.toDomain(row).category)
    }

    @Test
    fun `retired built-in ids resolve to the workbook categories`() {
        val food = stored("2", "cat_food", "Food", "food")
        val education = stored("3", "cat_education", "Education", "education")

        assertEquals(Categories.Dining, TransactionCodec.toDomain(food).category)
        assertEquals(Categories.Learning, TransactionCodec.toDomain(education).category)
    }

    @Test
    fun `retired directions become non expense`() {
        val base = stored("4", "cat_income", "Income", "income")

        listOf("INCOME", "REFUND", "TRANSFER", "NON_EXPENSE").forEach { legacy ->
            assertEquals(
                legacy,
                Direction.NON_EXPENSE,
                TransactionCodec.toDomain(base.copy(direction = legacy)).direction
            )
        }
        assertEquals(
            Direction.EXPENSE,
            TransactionCodec.toDomain(base.copy(direction = "EXPENSE")).direction
        )
    }

    // --- D80: rows whose source carried no clock time ---

    @Test fun `a snapshot written before d80 infers a missing time from midnight`() {
        val row = stored("5", "cat_misc", "Miscellaneous", "misc")
        val midnight = java.time.LocalDate.of(2026, 11, 25).atStartOfDay(AppZone).toInstant()
        val noon = java.time.LocalDateTime.of(2026, 11, 25, 12, 0).atZone(AppZone).toInstant()

        assertEquals(
            true,
            TransactionCodec.toDomain(row.copy(occurredAtEpochMillis = midnight.toEpochMilli())).timeMissing
        )
        assertEquals(
            false,
            TransactionCodec.toDomain(row.copy(occurredAtEpochMillis = noon.toEpochMilli())).timeMissing
        )
    }

    @Test
    fun `an explicit flag wins over the timestamp`() {
        val row = stored("6", "cat_misc", "Miscellaneous", "misc")
        val midnight = java.time.LocalDate.of(2026, 11, 25).atStartOfDay(AppZone).toInstant()

        // A message that really did say 00:00 stays a known time.
        assertEquals(
            false,
            TransactionCodec.toDomain(
                row.copy(occurredAtEpochMillis = midnight.toEpochMilli(), timeMissing = false)
            ).timeMissing
        )
    }

    @Test
    fun `the missing time flag survives a round trip`() {
        val row = stored("7", "cat_misc", "Miscellaneous", "misc")
        val late = java.time.LocalDateTime.of(2026, 11, 25, 21, 14).atZone(AppZone).toInstant()

        val domain = TransactionCodec.toDomain(
            row.copy(occurredAtEpochMillis = late.toEpochMilli(), timeMissing = true)
        )
        val restored = TransactionCodec.decode(TransactionCodec.encode(listOf(domain)))

        assertEquals(true, restored?.single()?.timeMissing)
        assertEquals(domain, restored?.single())
    }

    // --- D83: whether the message arrival time is a fact or a placeholder ---

    private fun smsRow(sentAtMillis: Long?, occurredAtMillis: Long) = stored("8", "cat_misc", "Miscellaneous", "misc")
        .copy(
            smsSender = "VM-HDFCBN-S",
            smsBody = "Rs.1,200.00 debited from A/c XX5678 on 25 Nov 26 to Amazon.",
            smsReceivedAtEpochMillis = sentAtMillis,
            occurredAtEpochMillis = occurredAtMillis
        )

    @Test
    fun `a stored receipt time is presented as the message arrival`() {
        val received = java.time.LocalDateTime.of(2026, 11, 25, 18, 42).atZone(AppZone).toInstant()

        val domain = TransactionCodec.toDomain(
            smsRow(received.toEpochMilli(), received.toEpochMilli())
        )

        assertEquals(true, domain.sourceSms?.receivedAtKnown)
        assertEquals(received, domain.sourceSms?.receivedAt)
    }

    @Test
    fun `a snapshot without a receipt time does not invent one`() {
        // Pre-D78 snapshots have no receipt time; the loader falls back to the row itself,
        // which must not then be shown as "Received …" (D83).
        val midnight = java.time.LocalDate.of(2026, 11, 25).atStartOfDay(AppZone).toInstant()

        val domain = TransactionCodec.toDomain(smsRow(null, midnight.toEpochMilli()))

        assertEquals(false, domain.sourceSms?.receivedAtKnown)
        assertEquals(midnight, domain.sourceSms?.receivedAt)
    }

    @Test
    fun `the known receipt time survives a round trip`() {
        val received = java.time.LocalDateTime.of(2026, 11, 25, 18, 42).atZone(AppZone).toInstant()
        val domain = TransactionCodec.toDomain(smsRow(received.toEpochMilli(), received.toEpochMilli()))

        val restored = TransactionCodec.decode(TransactionCodec.encode(listOf(domain)))

        assertEquals(true, restored?.single()?.sourceSms?.receivedAtKnown)
        assertEquals(domain, restored?.single())
    }

    @Test
    fun `an unknown receipt time is not written back as if it were known`() {
        val midnight = java.time.LocalDate.of(2026, 11, 25).atStartOfDay(AppZone).toInstant()
        val domain = TransactionCodec.toDomain(smsRow(null, midnight.toEpochMilli()))

        // Saving the list for any other reason must not turn the placeholder into a fact.
        val restored = TransactionCodec.decode(TransactionCodec.encode(listOf(domain)))

        assertEquals(false, restored?.single()?.sourceSms?.receivedAtKnown)
        assertEquals(domain, restored?.single())
    }

    // --- D129 / HIDE-10: hidden Home years in the versioned snapshot ---

    @Test
    fun `hidden years survive a snapshot round trip`() {
        val domain = TransactionCodec.toDomain(stored("9", "cat_misc", "Miscellaneous", "misc"))

        val encoded = TransactionCodec.encode(listOf(domain), setOf(2025, 2019))
        val restored = TransactionCodec.decodeSnapshot(encoded)

        assertEquals(setOf(2019, 2025), restored?.hiddenYears)
        assertEquals(listOf(domain), restored?.transactions)
        // The list-only decode stays available for callers that only want rows.
        assertEquals(listOf(domain), TransactionCodec.decode(encoded))
    }

    @Test
    fun `an older snapshot without hidden years defaults to all visible`() {
        val legacy = """
            {
              "version": 1,
              "transactions": [
                {
                  "id": "old",
                  "merchant": "Store",
                  "amountMinor": 100,
                  "direction": "EXPENSE",
                  "instrument": "CASH",
                  "categoryId": "cat_misc",
                  "categoryName": "Miscellaneous",
                  "categoryIconKey": "misc",
                  "occurredAtEpochMillis": 0
                }
              ]
            }
        """.trimIndent()

        val restored = TransactionCodec.decodeSnapshot(legacy)

        assertEquals(1, restored?.transactions?.size)
        assertTrue(restored?.hiddenYears?.isEmpty() == true)
    }

    @Test
    fun `an empty hidden-year set round trips as no hidden years`() {
        val domain = TransactionCodec.toDomain(stored("10", "cat_misc", "Miscellaneous", "misc"))

        val restored = TransactionCodec.decodeSnapshot(
            TransactionCodec.encode(listOf(domain), emptySet())
        )

        assertTrue(restored?.hiddenYears?.isEmpty() == true)
        assertEquals(listOf(domain), restored?.transactions)
    }

    @Test
    fun `unreadable snapshot text is rejected as null rather than treated as empty`() {
        // HIDE-10: only a missing hiddenYears field defaults to all years visible; text that
        // is not a snapshot at all must stay indistinguishable from "no snapshot".
        assertNull(TransactionCodec.decode("{not json"))
        assertNull(TransactionCodec.decodeSnapshot("{not json"))
    }
}
