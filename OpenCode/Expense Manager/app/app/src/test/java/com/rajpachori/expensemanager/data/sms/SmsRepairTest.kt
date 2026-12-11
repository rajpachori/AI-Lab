package com.rajpachori.expensemanager.data.sms

import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.data.Fixtures
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Institution
import com.rajpachori.expensemanager.model.Instrument
import com.rajpachori.expensemanager.model.SourceSms
import com.rajpachori.expensemanager.model.Transaction
import com.rajpachori.expensemanager.ui.format.formatTransactionTimestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

class SmsRepairTest {

    private val original = Fixtures.transactions.first { it.id == "j26_kims" }

    private fun unknownMerchant(edited: Boolean = false) = original.copy(
        merchant = SmsParser.UnknownMerchant,
        category = Categories.Uncategorized,
        userEdited = edited,
        sourceSms = SourceSms(
            sender = "AX-HDFCBK-S",
            receivedAt = LocalDateTime.of(2026, 9, 1, 12, 0).atZone(AppZone).toInstant(),
            body = "HDFC Bank: Rs.500.00 debited from A/c XX1234 on 01-09-26 " +
                "towards Swiggy. Ref 111222333444.",
        ),
    )

    @Test
    fun `unknown merchant is repaired from the original sms`() {
        val repaired = SmsRepair.repairImportedFields(listOf(unknownMerchant())).single()

        assertEquals("Swiggy", repaired.merchant)
        assertEquals("cat_dining", repaired.category.id)
        assertEquals(original.amountMinor, repaired.amountMinor)
        assertEquals(original.occurredAt, repaired.occurredAt)
    }

    @Test
    fun `user edited rows are left alone`() {
        val edited = unknownMerchant(edited = true)

        val repaired = SmsRepair.repairImportedFields(listOf(edited)).single()

        assertSame(edited, repaired)
    }

    @Test
    fun `known merchants are untouched`() {
        val repaired = SmsRepair.repairImportedFields(listOf(original)).single()

        assertSame(original, repaired)
    }

    @Test
    fun `midnight rows are re-timed from the message receipt time`() {
        val row = original.copy(
            occurredAt = LocalDate.of(2026, 11, 25).atStartOfDay(AppZone).toInstant(),
            userEdited = false,
            sourceSms = SourceSms(
                sender = "VM-HDFCBN-S",
                receivedAt = LocalDateTime.of(2026, 11, 25, 18, 42, 10).atZone(AppZone).toInstant(),
                body = "Rs.1,200.00 debited from A/c XX5678 on 25 Nov 26 to Amazon.",
            ),
        )

        val repaired = SmsRepair.repairMidnightTime(listOf(row)).single()

        assertEquals(
            LocalDateTime.of(2026, 11, 25, 18, 42),
            repaired.occurredAt.atZone(AppZone).toLocalDateTime(),
        )
    }

    @Test
    fun `rows that already carry a time are untouched`() {
        val row = original.copy(
            occurredAt = LocalDateTime.of(2026, 11, 25, 12, 0).atZone(AppZone).toInstant(),
            userEdited = false,
            sourceSms = SourceSms(
                sender = "VM-HDFCBN-S",
                receivedAt = LocalDateTime.of(2026, 11, 25, 18, 42).atZone(AppZone).toInstant(),
                body = "Rs.1,200.00 debited from A/c XX5678 on 25 Nov 26 to Amazon.",
            ),
        )

        val repaired = SmsRepair.repairMidnightTime(listOf(row)).single()

        assertSame(row, repaired)
    }

    @Test
    fun `user edited midnight rows are not re-timed`() {
        val row = original.copy(
            occurredAt = LocalDate.of(2026, 11, 25).atStartOfDay(AppZone).toInstant(),
            userEdited = true,
            sourceSms = SourceSms(
                sender = "VM-HDFCBN-S",
                receivedAt = LocalDateTime.of(2026, 11, 25, 18, 42).atZone(AppZone).toInstant(),
                body = "Rs.1,200.00 debited from A/c XX5678 on 25 Nov 26 to Amazon.",
            ),
        )

        val repaired = SmsRepair.repairMidnightTime(listOf(row)).single()

        assertSame(row, repaired)
    }

    private fun paymentRow(edited: Boolean = false) = Transaction(
        id = "payment",
        merchant = "HDFC Bank Cardmember",
        description = null,
        amountMinor = 5_823_500,
        direction = Direction.NON_EXPENSE,
        instrument = Instrument.CREDIT_CARD,
        category = Categories.Uncategorized,
        institution = Institution("hdfc", "HDFC", null),
        occurredAt = LocalDateTime.of(2026, 1, 2, 20, 25).atZone(AppZone).toInstant(),
        userEdited = edited,
        sourceSms = SourceSms(
            sender = "AX-HDFCBK-S",
            receivedAt = LocalDateTime.of(2026, 1, 2, 20, 25).atZone(AppZone).toInstant(),
            body = "HDFC Bank Cardmember, Payment of Rs 58235 was credited to your card " +
                "ending 2205 on 01/JAN/2026.",
        ),
    )

    @Test
    fun `one-time repair adds the suffix and the parsed date`() {
        val repaired = SmsRepair.repairSuffixAndDate(listOf(paymentRow())).single()

        assertEquals("2205", repaired.institution?.accountSuffix)
        assertEquals(LocalDate.of(2026, 1, 1), repaired.occurredAt.atZone(AppZone).toLocalDate())
        assertEquals(5_823_500L, repaired.amountMinor)
        assertEquals(Direction.NON_EXPENSE, repaired.direction)
    }

    @Test
    fun `one-time repair leaves user edited rows alone`() {
        val edited = paymentRow(edited = true)

        assertSame(edited, SmsRepair.repairSuffixAndDate(listOf(edited)).single())
    }

    // --- D79: recovering the receipt time from the device inbox ---

    private val amazonBody = "Rs.85.00 debited from A/c XX5678 on 25 Nov 26 to Amazon."

    /** The pre-D78 shape: the receipt time was never stored, so it falls back to midnight. */
    private fun legacyMidnightRow(
        messageId: String? = "sms_42",
        sender: String = "VM-HDFCBN-S",
        body: String = amazonBody,
        edited: Boolean = false,
    ) = original.copy(
        occurredAt = LocalDate.of(2026, 11, 25).atStartOfDay(AppZone).toInstant(),
        userEdited = edited,
        sourceSms = SourceSms(
            sender = sender,
            receivedAt = LocalDate.of(2026, 11, 25).atStartOfDay(AppZone).toInstant(),
            body = body,
            messageId = messageId,
            receivedAtKnown = false,
        ),
    )

    private fun inboxMessage(
        id: String = "sms_42",
        sender: String = "VM-HDFCBN-S",
        body: String = amazonBody,
        at: LocalDateTime = LocalDateTime.of(2026, 11, 25, 18, 42, 10),
    ) = SmsMessage(
        id = id,
        sender = sender,
        body = body,
        receivedAt = at.atZone(AppZone).toInstant(),
    )

    @Test
    fun `a row with no stored receipt time is re-timed from the inbox`() {
        val repaired = SmsRepair.repairTimesFromInbox(
            listOf(legacyMidnightRow()),
            listOf(inboxMessage()),
        ).single()

        assertEquals(
            LocalDateTime.of(2026, 11, 25, 18, 42),
            repaired.occurredAt.atZone(AppZone).toLocalDateTime(),
        )
        assertEquals(original.amountMinor, repaired.amountMinor)
        assertEquals(original.merchant, repaired.merchant)
    }

    @Test
    fun `rows without a stored message id are matched on sender and body`() {
        val repaired = SmsRepair.repairTimesFromInbox(
            listOf(legacyMidnightRow(messageId = null)),
            listOf(inboxMessage()),
        ).single()

        assertEquals(LocalDateTime.of(2026, 11, 25, 18, 42), repaired.occurredAt.atZone(AppZone).toLocalDateTime())
    }

    @Test
    fun `a repeated message body is not borrowed from another day`() {
        // The same body arrives every month; only the November one belongs to this row.
        val row = legacyMidnightRow(messageId = null)
        val october = inboxMessage(
            id = "sms_41",
            at = LocalDateTime.of(2026, 10, 25, 9, 5),
        )

        val repaired = SmsRepair.repairTimesFromInbox(listOf(row), listOf(october)).single()

        assertSame(row, repaired)
    }

    @Test
    fun `a row whose message has left the inbox keeps its timestamp`() {
        val row = legacyMidnightRow()
        val unrelated = inboxMessage(
            id = "sms_99",
            body = "Rs.250.00 debited from A/c XX5678 on 27 Nov 26 to Swiggy.",
            at = LocalDateTime.of(2026, 11, 27, 13, 10),
        )

        val repaired = SmsRepair.repairTimesFromInbox(listOf(row), listOf(unrelated)).single()

        assertSame(row, repaired)
    }

    @Test
    fun `a row re-timed by an earlier build also gains its receipt time`() {
        // v0.17.0 moved occurredAt to the arrival but left the source SMS pointing at the
        // midnight placeholder, so Transaction Info hid a clock it had (D83).
        val reTimed = legacyMidnightRow().copy(
            occurredAt = LocalDateTime.of(2026, 11, 25, 18, 42).atZone(AppZone).toInstant(),
        )

        val repaired = SmsRepair.repairTimesFromInbox(listOf(reTimed), listOf(inboxMessage())).single()

        assertEquals(reTimed.occurredAt, repaired.occurredAt)
        assertEquals(true, repaired.sourceSms?.receivedAtKnown)
        assertEquals(
            LocalDateTime.of(2026, 11, 25, 18, 42, 10),
            repaired.sourceSms?.receivedAt?.atZone(AppZone)?.toLocalDateTime(),
        )
    }

    @Test
    fun `a stored receipt time makes the recovered clock visible`() {
        val repaired = SmsRepair.repairTimesFromInbox(
            listOf(legacyMidnightRow()),
            listOf(inboxMessage()),
        ).single()

        // The row still needs review because the body never said a time, but the clock it
        // shows is the message's arrival (D84).
        assertEquals(true, repaired.timeMissing)
        assertEquals(
            "Wed, 25th Nov 2026, 6:42 PM",
            formatTransactionTimestamp(
                occurredAt = repaired.occurredAt,
                timeMissing = repaired.timeMissing,
                arrivalAt = repaired.sourceSms?.receivedAt,
            ),
        )
    }

    @Test
    fun `rows whose receipt time is stored are left alone`() {
        val timed = original.copy(
            occurredAt = LocalDateTime.of(2026, 11, 25, 12, 0).atZone(AppZone).toInstant(),
            sourceSms = SourceSms(
                sender = "VM-HDFCBN-S",
                receivedAt = LocalDateTime.of(2026, 11, 25, 12, 0).atZone(AppZone).toInstant(),
                body = amazonBody,
            ),
        )

        assertSame(timed, SmsRepair.repairTimesFromInbox(listOf(timed), listOf(inboxMessage())).single())
    }

    @Test
    fun `user edited and manual rows are never re-timed from the inbox`() {
        val edited = legacyMidnightRow(edited = true)
        val manual = original.copy(deleted = false, sourceSms = null)

        val repaired = SmsRepair.repairTimesFromInbox(listOf(edited, manual), listOf(inboxMessage()))

        assertSame(edited, repaired[0])
        assertSame(manual, repaired[1])
    }

    // --- D84: rows whose clock is still the midnight placeholder ---

    private fun midnightClockRow(
        arrivalAt: Instant? = LocalDateTime.of(2026, 11, 25, 10, 41).atZone(AppZone).toInstant(),
        edited: Boolean = false,
        timeMissing: Boolean = true,
    ) = original.copy(
        occurredAt = LocalDate.of(2026, 11, 25).atStartOfDay(AppZone).toInstant(),
        timeMissing = timeMissing,
        userEdited = edited,
        sourceSms = SourceSms(
            sender = "VM-HDFCBN-S",
            receivedAt = arrivalAt ?: LocalDate.of(2026, 11, 25).atStartOfDay(AppZone).toInstant(),
            body = amazonBody,
            receivedAtKnown = arrivalAt != null,
        ),
    )

    @Test
    fun `a midnight clock takes the time of day from the stored receipt`() {
        // The reported case: receipt stored, clock never moved off midnight, and the
        // one-shot passes had already run on that install.
        val aligned = SmsRepair.alignMissingTimeWithReceipt(listOf(midnightClockRow())).single()

        assertEquals(
            LocalDateTime.of(2026, 11, 25, 10, 41),
            aligned.occurredAt.atZone(AppZone).toLocalDateTime(),
        )
        assertEquals(
            "Wed, 25th Nov 2026, 10:41 AM",
            formatTransactionTimestamp(
                occurredAt = aligned.occurredAt,
                timeMissing = aligned.timeMissing,
                arrivalAt = aligned.sourceSms?.receivedAt,
            ),
        )
    }

    @Test
    fun `seconds are dropped when the clock is aligned`() {
        val withSeconds = midnightClockRow(
            arrivalAt = LocalDateTime.of(2026, 11, 25, 10, 41, 37).atZone(AppZone).toInstant(),
        )

        val aligned = SmsRepair.alignMissingTimeWithReceipt(listOf(withSeconds)).single()

        assertEquals(
            LocalDateTime.of(2026, 11, 25, 10, 41),
            aligned.occurredAt.atZone(AppZone).toLocalDateTime(),
        )
    }

    @Test
    fun `rows that already carry a clock are untouched`() {
        val timed = midnightClockRow().copy(
            occurredAt = LocalDateTime.of(2026, 11, 25, 10, 41).atZone(AppZone).toInstant(),
        )

        assertSame(timed, SmsRepair.alignMissingTimeWithReceipt(listOf(timed)).single())
    }

    @Test
    fun `a message that really arrived at midnight stays at midnight`() {
        val genuine = midnightClockRow(
            arrivalAt = LocalDate.of(2026, 11, 25).atStartOfDay(AppZone).toInstant(),
        )

        assertSame(genuine, SmsRepair.alignMissingTimeWithReceipt(listOf(genuine)).single())
    }

    @Test
    fun `an unknown arrival is not used to invent a clock`() {
        val unknown = midnightClockRow(arrivalAt = null)

        assertSame(unknown, SmsRepair.alignMissingTimeWithReceipt(listOf(unknown)).single())
    }

    @Test
    fun `user edited rows keep their clock`() {
        val edited = midnightClockRow(edited = true)

        assertSame(edited, SmsRepair.alignMissingTimeWithReceipt(listOf(edited)).single())
    }
}
