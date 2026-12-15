package com.rajpachori.expensemanager.data.sms

import com.rajpachori.expensemanager.data.Institutions
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Instrument
import com.rajpachori.expensemanager.model.ParseStatus
import java.time.Instant
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsParserTest {

    private fun message(id: String): SmsMessage = SmsCorpus.messages.first { it.id == id }

    private fun parse(id: String) = SmsParser.parse(message(id)) ?: error("expected $id to parse")

    private fun localDateTime(instant: Instant): LocalDateTime = instant.atZone(AppZone).toLocalDateTime()

    @Test
    fun `icici debit card message parses every field`() {
        val transaction = parse("sms_icici_kims")

        assertEquals(49_900L, transaction.amountMinor)
        assertEquals(Direction.EXPENSE, transaction.direction)
        assertEquals(Instrument.DEBIT_CARD, transaction.instrument)
        assertEquals("Kims Hospital B", transaction.merchant)
        assertEquals("cat_health", transaction.category.id)
        assertEquals(Institutions.Icici.id, transaction.institution?.id)
        assertEquals("870", transaction.institution?.accountSuffix)
        assertEquals(LocalDateTime.of(2026, 6, 30, 11, 2), localDateTime(transaction.occurredAt))
        assertEquals(ParseStatus.PARSED, transaction.parseStatus)
        assertEquals("123456789012", transaction.sourceSms?.reference)
        assertEquals("ref:123456789012", transaction.dedupKey)
    }

    @Test
    fun `refund is not misread as income`() {
        val transaction = parse("sms_icici_refund")

        assertEquals(Direction.NON_EXPENSE, transaction.direction)
        assertEquals(129_900L, transaction.amountMinor)
        assertEquals(Instrument.CREDIT_CARD, transaction.instrument)
        assertEquals("Amazon", transaction.merchant)
        assertEquals("cat_refund", transaction.category.id)
    }

    @Test
    fun `hdfc rent handles rs decimals and uppercase merchant`() {
        val transaction = parse("sms_hdfc_rent")

        assertEquals(8_500_000L, transaction.amountMinor)
        assertEquals("House Rent", transaction.merchant)
        assertEquals("cat_rent", transaction.category.id)
        assertEquals("112", transaction.institution?.accountSuffix)
        assertEquals(ParseStatus.PARSED, transaction.parseStatus)
        assertEquals(LocalDateTime.of(2026, 6, 5, 10, 0), localDateTime(transaction.occurredAt))
    }

    @Test
    fun `sbi slash date and bank instrument`() {
        val transaction = parse("sms_sbi_fuel")

        assertEquals(400_000L, transaction.amountMinor)
        assertEquals("Indian Oil", transaction.merchant)
        assertEquals("cat_transport", transaction.category.id)
        assertEquals(Instrument.BANK, transaction.instrument)
        assertEquals(LocalDateTime.of(2026, 1, 13, 8, 30), localDateTime(transaction.occurredAt))
        assertEquals("334455667788", transaction.sourceSms?.reference)
    }

    @Test
    fun `axis month name date with explicit year`() {
        val transaction = parse("sms_axis_electricity")

        assertEquals(200_000L, transaction.amountMinor)
        assertEquals("cat_bills", transaction.category.id)
        assertEquals(LocalDateTime.of(2026, 4, 9, 12, 0), localDateTime(transaction.occurredAt))
    }

    @Test
    fun `kotak previous year date is not shifted to the current year`() {
        val transaction = parse("sms_kotak_electricity")

        assertEquals(500_000L, transaction.amountMinor)
        assertEquals(LocalDateTime.of(2025, 11, 8, 12, 0), localDateTime(transaction.occurredAt))
        assertEquals("771", transaction.institution?.accountSuffix)
    }

    @Test
    fun `amazon pay and upi wallets parse as upi`() {
        val transaction = parse("sms_amazonpay_shopping")

        assertEquals(45_500L, transaction.amountMinor)
        assertEquals("Amazon Pay In E", transaction.merchant)
        assertEquals("cat_shopping", transaction.category.id)
        assertEquals(Instrument.UPI, transaction.instrument)
        assertEquals(Institutions.AmazonPay.id, transaction.institution?.id)
    }

    @Test
    fun `phonepe date without a year uses the current year`() {
        val transaction = parse("sms_phonepe_health")

        assertEquals(84_900L, transaction.amountMinor)
        assertEquals("Sri Sai Medical", transaction.merchant)
        assertEquals("cat_health", transaction.category.id)
        assertEquals(LocalDateTime.of(2026, 6, 28, 20, 10), localDateTime(transaction.occurredAt))
        assertEquals("410923", transaction.sourceSms?.reference)
    }

    @Test
    fun `google pay rupee glyph amount parses`() {
        val transaction = parse("sms_gpay_food")

        assertEquals(50_000L, transaction.amountMinor)
        assertEquals("Swiggy", transaction.merchant)
        assertEquals("cat_dining", transaction.category.id)
        assertEquals(Instrument.UPI, transaction.instrument)
    }

    @Test
    fun `transfer becomes non expense and keeps its category`() {
        val transaction = parse("sms_hdfc_transfer")

        assertEquals(Direction.NON_EXPENSE, transaction.direction)
        assertEquals("cat_transfers", transaction.category.id)
        assertEquals("Anshita Pachori", transaction.merchant)
        assertEquals(2_000_000L, transaction.amountMinor)
    }

    @Test
    fun `unknown merchant still imports but needs review`() {
        val transaction = parse("sms_gpay_unknown")

        assertEquals("Sharma Store", transaction.merchant)
        assertEquals("cat_uncategorized", transaction.category.id)
        assertEquals(ParseStatus.NEEDS_REVIEW, transaction.parseStatus)
        assertEquals(25_000L, transaction.amountMinor)
    }

    @Test
    fun `income without a counterparty is explicitly unknown`() {
        val transaction = parse("sms_hdfc_salary")

        assertEquals(Direction.NON_EXPENSE, transaction.direction)
        assertEquals(SmsParser.UNKNOWN_MERCHANT, transaction.merchant)
        assertEquals("cat_income", transaction.category.id)
        assertEquals(ParseStatus.NEEDS_REVIEW, transaction.parseStatus)
        assertEquals(6_000_000L, transaction.amountMinor)
    }

    @Test
    fun `otp promotional and personal messages are rejected`() {
        listOf("sms_otp", "sms_promo", "sms_personal").forEach { id ->
            assertNull("expected $id to be rejected", SmsParser.parse(message(id)))
        }
    }

    @Test
    fun `unsupported sender is rejected even when the body looks financial`() {
        val message = SmsMessage(
            id = "sms_random",
            sender = "RANDOM",
            body = "INR 100 debited from A/c XX999 on 01-06-26 to Cafe Coffee Day. Ref 123123123.",
            receivedAt = message("sms_icici_kims").receivedAt
        )

        assertNull(SmsParser.parse(message))
    }

    @Test
    fun `yearless date across new year resolves to the previous year`() {
        val message = SmsMessage(
            id = "sms_december",
            sender = "HDFCBK",
            body = "HDFC Bank: INR 1,000.00 debited from A/c XX112 on 30-Dec 10:00 AM to Big Bazaar.",
            receivedAt = LocalDateTime.of(2027, 1, 2, 9, 0).atZone(AppZone).toInstant()
        )

        val transaction = SmsParser.parse(message) ?: error("expected parse")
        assertEquals(LocalDateTime.of(2026, 12, 30, 10, 0), localDateTime(transaction.occurredAt))
    }

    @Test
    fun `missing date falls back to receipt time and needs review`() {
        val message = SmsMessage(
            id = "sms_no_date",
            sender = "PHONEPE",
            body = "PhonePe: You paid INR 100 to Swiggy. UPI Ref 111222333.",
            receivedAt = LocalDateTime.of(2026, 6, 10, 13, 30).atZone(AppZone).toInstant()
        )

        val transaction = SmsParser.parse(message) ?: error("expected parse")
        assertEquals(ParseStatus.NEEDS_REVIEW, transaction.parseStatus)
        assertEquals(
            LocalDateTime.of(2026, 6, 10, 13, 30),
            localDateTime(transaction.occurredAt)
        )
    }

    @Test
    fun `operator prefixed hdfc sender is recognised`() {
        val message = SmsMessage(
            id = "sms_prefixed_hdfc",
            sender = "AX-HDFCBK-S",
            body = "Sent Rs.500.00 from HDFC Bank A/c XX1234 to Swiggy on 25-11-26 08:30 PM. " +
                "UPI Ref 112233445566.",
            receivedAt = LocalDateTime.of(2026, 11, 25, 20, 31).atZone(AppZone).toInstant()
        )

        val transaction = SmsParser.parse(message) ?: error("expected parse")
        assertEquals(Institutions.Hdfc.id, transaction.institution?.id)
        assertEquals(50_000L, transaction.amountMinor)
        assertEquals(Direction.EXPENSE, transaction.direction)
        assertEquals("Swiggy", transaction.merchant)
        assertEquals("cat_dining", transaction.category.id)
        assertEquals("1234", transaction.institution?.accountSuffix)
        assertEquals(LocalDateTime.of(2026, 11, 25, 20, 30), localDateTime(transaction.occurredAt))
    }

    @Test
    fun `space separated date with notification sender parses`() {
        val message = SmsMessage(
            id = "sms_prefixed_hdfc_bn",
            sender = "VM-HDFCBN-S",
            body = "Rs.1,200.00 debited from A/c XX5678 on 25 Nov 26 to Amazon.",
            receivedAt = LocalDateTime.of(2026, 11, 25, 18, 0).atZone(AppZone).toInstant()
        )

        val transaction = SmsParser.parse(message) ?: error("expected parse")
        assertEquals(120_000L, transaction.amountMinor)
        assertEquals("Amazon", transaction.merchant)
        assertEquals("cat_shopping", transaction.category.id)
        // The body has no clock, so the message's own receipt time is used (D78).
        assertEquals(LocalDateTime.of(2026, 11, 25, 18, 0), localDateTime(transaction.occurredAt))
        assertEquals(ParseStatus.NEEDS_REVIEW, transaction.parseStatus)
        assertEquals(true, transaction.timeMissing)
    }

    @Test
    fun `a body without a clock time keeps the message receipt time`() {
        val message = SmsMessage(
            id = "sms_receipt_time",
            sender = "VM-HDFCBN-S",
            body = "Rs.85.00 debited from A/c XX5678 on 02 Dec 26 to Swiggy.",
            receivedAt = LocalDateTime.of(2026, 12, 2, 21, 14, 37).atZone(AppZone).toInstant()
        )

        val transaction = SmsParser.parse(message) ?: error("expected parse")

        // Seconds are dropped so same-day rows read and match cleanly.
        assertEquals(LocalDateTime.of(2026, 12, 2, 21, 14), localDateTime(transaction.occurredAt))
        assertEquals(ParseStatus.NEEDS_REVIEW, transaction.parseStatus)
        assertEquals(true, transaction.timeMissing)
    }

    @Test
    fun `a body with a clock keeps it and is not flagged`() {
        val message = SmsMessage(
            id = "sms_explicit_clock",
            sender = "VM-HDFCBN-S",
            body = "Rs.85.00 debited from A/c XX5678 on 02 Dec 26 at 09:05 AM to Swiggy.",
            receivedAt = LocalDateTime.of(2026, 12, 2, 9, 6).atZone(AppZone).toInstant()
        )

        val transaction = SmsParser.parse(message) ?: error("expected parse")

        assertEquals(LocalDateTime.of(2026, 12, 2, 9, 5), localDateTime(transaction.occurredAt))
        assertEquals(false, transaction.timeMissing)
    }

    @Test
    fun `prefixed senders are resolved by their dlt header`() {
        assertTrue(SmsParser.isSupportedSender("AX-HDFCBK-S"))
        assertTrue(SmsParser.isSupportedSender("VM-HDFCBN-S"))
        assertTrue(SmsParser.isSupportedSender("AX-ICICIO-S"))
        assertTrue(SmsParser.isSupportedSender("AD-ICICIB-S"))
        assertFalse(SmsParser.isSupportedSender("AX-UNKNOWN-S"))
        assertFalse(SmsParser.isSupportedSender("9876543210"))
    }

    @Test
    fun `icici otp from a prefixed sender is still rejected`() {
        val message = SmsMessage(
            id = "sms_prefixed_otp",
            sender = "AX-ICICIO-S",
            body = "Dear Customer, 460143 is your OTP for ICICI Bank. Do not share it with anyone.",
            receivedAt = LocalDateTime.of(2026, 11, 25, 9, 1).atZone(AppZone).toInstant()
        )

        assertNull(SmsParser.parse(message))
    }

    @Test
    fun `hdfc iso timestamp with colon separator is parsed`() {
        val message = SmsMessage(
            id = "sms_hdfc_iso",
            sender = "AX-HDFCBK-S",
            body = "Spent Rs.800 On HDFC Bank Card 2205 At M S KIMS HOSPITAL BENG On " +
                "2026-09-01:17:57:57.NotYou? To Block+Reissue Call 18002586161/SMS BLOCK CC 2205 " +
                "to 7308080808",
            receivedAt = LocalDateTime.of(2026, 11, 25, 10, 41).atZone(AppZone).toInstant()
        )

        val transaction = SmsParser.parse(message) ?: error("expected parse")
        assertEquals(80_000L, transaction.amountMinor)
        assertEquals("cat_health", transaction.category.id)
        assertEquals("2205", transaction.institution?.accountSuffix)
        assertEquals(LocalDateTime.of(2026, 9, 1, 17, 57), localDateTime(transaction.occurredAt))
    }

    @Test
    fun `iso date ending on the 31st does not become 2031`() {
        val message = SmsMessage(
            id = "sms_iso_end_of_month",
            sender = "AX-HDFCBK-S",
            body = "HDFC Bank: Rs.100.00 debited from A/c XX1234 on 2026-12-31:10:15:00.",
            receivedAt = LocalDateTime.of(2027, 1, 2, 9, 0).atZone(AppZone).toInstant()
        )

        val transaction = SmsParser.parse(message) ?: error("expected parse")
        assertEquals(
            LocalDateTime.of(2026, 12, 31, 10, 15),
            localDateTime(transaction.occurredAt)
        )
    }

    @Test
    fun `merchant can follow towards`() {
        val message = SmsMessage(
            id = "towards",
            sender = "AX-HDFCBK-S",
            body = "HDFC Bank: Rs.500.00 debited from A/c XX1234 on 01-09-26 towards Swiggy. " +
                "Ref 111222333444.",
            receivedAt = LocalDateTime.of(2026, 9, 1, 12, 0).atZone(AppZone).toInstant()
        )

        assertEquals("Swiggy", SmsParser.parse(message)?.merchant)
    }

    @Test
    fun `merchant can come from the Info section`() {
        val message = SmsMessage(
            id = "info_merchant",
            sender = "AX-ICICIO-S",
            body = "ICICI Bank Acct XX123 debited Rs.500.00 on 01-Sep-26. " +
                "Info: UPI/P2M/123456/KIMS HOSPITAL.",
            receivedAt = LocalDateTime.of(2026, 9, 1, 12, 0).atZone(AppZone).toInstant()
        )

        val transaction = SmsParser.parse(message) ?: error("expected parse")
        assertEquals("Kims Hospital", transaction.merchant)
        assertEquals("cat_health", transaction.category.id)
    }

    @Test
    fun `merchant label wins when present`() {
        val message = SmsMessage(
            id = "label",
            sender = "AX-HDFCBK-S",
            body = "Rs.1,000.00 debited from A/c XX1234 on 01-09-26. " +
                "Merchant: Anshita Pachori. Ref 999888777666.",
            receivedAt = LocalDateTime.of(2026, 9, 1, 12, 0).atZone(AppZone).toInstant()
        )

        assertEquals("Anshita Pachori", SmsParser.parse(message)?.merchant)
    }

    @Test
    fun `debit before credited keeps the icici message an expense`() {
        val message = SmsMessage(
            id = "icici_dispute",
            sender = "AX-ICICIO-S",
            body = "ICICI Bank Acct XX870 debited for Rs 1001.00 on 21-Nov-26; " +
                "SAMEER NIMJE credited. UPI:319659856217. Call 18002662 for dispute. " +
                "SMS BLOCK 870 to 9215676766.",
            receivedAt = LocalDateTime.of(2026, 11, 21, 19, 0).atZone(AppZone).toInstant()
        )

        val transaction = SmsParser.parse(message) ?: error("expected parse")
        assertEquals(100_100L, transaction.amountMinor)
        assertEquals(Direction.EXPENSE, transaction.direction)
        assertEquals("Sameer Nimje", transaction.merchant)
    }

    @Test
    fun `hdfc merchant with leading punctuation and underscore is cleaned`() {
        val message = SmsMessage(
            id = "hdfc_dots",
            sender = "AX-HDFCBK-S",
            body = "Spent Rs.714 On HDFC Bank Card 2205 At ..ISIRI HOSPITALIT_ On " +
                "2026-11-21:20:56:07.Not You? To Block+Reissue Call 18002586161/SMS " +
                "BLOCK CC 2205 to 7308080808",
            receivedAt = LocalDateTime.of(2026, 11, 21, 20, 56).atZone(AppZone).toInstant()
        )

        val transaction = SmsParser.parse(message) ?: error("expected parse")
        assertEquals("Isiri Hospitalit", transaction.merchant)
        assertEquals("cat_health", transaction.category.id)
        assertEquals(LocalDateTime.of(2026, 11, 21, 20, 56), localDateTime(transaction.occurredAt))
    }

    @Test
    fun `icici card message uses the merchant after the second on`() {
        val message = SmsMessage(
            id = "icici_amazon_pay",
            sender = "AX-ICICIB-S",
            body = "INR 285.00 spent using ICICI Bank Card XX8002 on 18-Nov-26 on " +
                "AMAZON PAY IN G. Avl Limit: INR 2,13,270.00. If not you, call 1800 " +
                "2662/SMS BLOCK 8002 to 9215676766.",
            receivedAt = LocalDateTime.of(2026, 11, 18, 8, 0).atZone(AppZone).toInstant()
        )

        val transaction = SmsParser.parse(message) ?: error("expected parse")
        assertEquals("Amazon Pay In G", transaction.merchant)
        assertEquals(28_500L, transaction.amountMinor)
        assertEquals(Direction.EXPENSE, transaction.direction)
        assertEquals("cat_shopping", transaction.category.id)
    }

    @Test
    fun `hdfc pay star merchant is cleaned and categorised`() {
        val message = SmsMessage(
            id = "hdfc_myntra",
            sender = "AX-HDFCBK-S",
            body = "Spent Rs.1100 On HDFC Bank Card 2205 At PAY*MYNTRA On " +
                "2026-11-17:11:33:35.Not You? To Block+Reissue Call 18002586161/SMS " +
                "BLOCK CC 2205 to 7308080808",
            receivedAt = LocalDateTime.of(2026, 11, 17, 11, 34).atZone(AppZone).toInstant()
        )

        val transaction = SmsParser.parse(message) ?: error("expected parse")
        assertEquals("Myntra", transaction.merchant)
        assertEquals(110_000L, transaction.amountMinor)
        assertEquals("cat_shopping", transaction.category.id)
        assertEquals(LocalDateTime.of(2026, 11, 17, 11, 33), localDateTime(transaction.occurredAt))
    }

    @Test
    fun `credited message names the linked account instead of unknown`() {
        val message = SmsMessage(
            id = "icici_linked_credit",
            sender = "AX-ICICIB-S",
            body = "ICICI Bank Account XX870 is credited with Rs 50,000.00 on 17-Nov-26 " +
                "by Account linked to mobile number XXXXXX73222. IMPS Ref. no. " +
                "632111567197.",
            receivedAt = LocalDateTime.of(2026, 11, 17, 12, 5).atZone(AppZone).toInstant()
        )

        val transaction = SmsParser.parse(message) ?: error("expected parse")
        assertEquals("Account 73222", transaction.merchant)
        assertEquals(5_000_000L, transaction.amountMinor)
        assertEquals(Direction.NON_EXPENSE, transaction.direction)
    }

    @Test
    fun `hdfc card payment ending captures suffix and slash month date`() {
        val body = "HDFC Bank Cardmember, Payment of Rs 58235 was credited to your card " +
            "ending 2205 on 01/JAN/2026."
        val received = LocalDateTime.of(2026, 1, 2, 20, 25).atZone(AppZone).toInstant()

        val transaction = SmsParser.parse(
            SmsMessage(
                id = "probe",
                sender = "AX-HDFCBK-S",
                body = body,
                receivedAt = received
            )
        ) ?: error("expected the payment SMS to parse")

        assertEquals("2205", transaction.institution?.accountSuffix)
        assertEquals(Direction.NON_EXPENSE, transaction.direction)
        assertEquals(5_823_500L, transaction.amountMinor)
        assertEquals(
            java.time.LocalDate.of(2026, 1, 1),
            transaction.occurredAt.atZone(AppZone).toLocalDate()
        )
    }

    @Test
    fun `trailing merchant patterns reach the end of the message`() {
        val received = LocalDateTime.of(2026, 6, 30, 11, 2).atZone(AppZone).toInstant()
        val cases = listOf(
            "ICICI Bank Debit Card XX870 spent INR 499 at Kims Hospital B" to "Kims Hospital B",
            "ICICI Bank Debit Card XX870 spent INR 250 to Sharma Store" to "Sharma Store",
            "ICICI Bank Debit Card XX870 spent INR 300 towards Swiggy" to "Swiggy",
            "ICICI Bank Debit Card XX870 spent INR 499 on 30-Jun-26 on Amazon Pay" to "Amazon Pay",
            "ICICI Bank Debit Card XX870 spent INR 499 merchant: Cafe Coffee Day" to "Cafe Coffee Day",
            "ICICI Bank A/c XX870 credited INR 500 from Rahul Sharma" to "Rahul Sharma"
        )

        cases.forEachIndexed { index, (body, expected) ->
            val transaction = SmsParser.parse(
                SmsMessage(
                    id = "trailing-$index",
                    sender = "ICICIB",
                    body = body,
                    receivedAt = received
                )
            ) ?: error("expected '$body' to parse")
            assertEquals("merchant for '$body'", expected, transaction.merchant)
        }
    }

    @Test
    fun `same message produces the same id and fingerprint`() {
        val first = parse("sms_phonepe_health")
        val second = parse("sms_phonepe_health")

        assertEquals(first.id, second.id)
        assertEquals(first.sourceSms?.fingerprint, second.sourceSms?.fingerprint)
        assertNotNull(first.sourceSms?.fingerprint)
        assertTrue(first.institution?.accountSuffix == null || first.institution!!.accountSuffix!!.length in 3..4)
    }
}
