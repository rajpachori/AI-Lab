package com.rajpachori.expensemanager.data.sms

import com.rajpachori.expensemanager.data.Institutions
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Instrument
import com.rajpachori.expensemanager.model.ParseStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime

class SmsParserTest {

    private fun message(id: String): SmsMessage =
        SmsCorpus.messages.first { it.id == id }

    private fun parse(id: String) =
        SmsParser.parse(message(id)) ?: error("expected $id to parse")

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

        assertEquals(Direction.REFUND, transaction.direction)
        assertEquals(129_900L, transaction.amountMinor)
        assertEquals(Instrument.CREDIT_CARD, transaction.instrument)
        assertEquals("Amazon", transaction.merchant)
        assertEquals("cat_shopping", transaction.category.id)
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
        assertEquals("cat_food", transaction.category.id)
        assertEquals(Instrument.UPI, transaction.instrument)
    }

    @Test
    fun `transfer stays a transfer and is categorised as such`() {
        val transaction = parse("sms_hdfc_transfer")

        assertEquals(Direction.TRANSFER, transaction.direction)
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

        assertEquals(Direction.INCOME, transaction.direction)
        assertEquals(SmsParser.UnknownMerchant, transaction.merchant)
        assertEquals("cat_uncategorized", transaction.category.id)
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
            receivedAt = message("sms_icici_kims").receivedAt,
        )

        assertNull(SmsParser.parse(message))
    }

    @Test
    fun `yearless date across new year resolves to the previous year`() {
        val message = SmsMessage(
            id = "sms_december",
            sender = "HDFCBK",
            body = "HDFC Bank: INR 1,000.00 debited from A/c XX112 on 30-Dec 10:00 AM to Big Bazaar.",
            receivedAt = LocalDateTime.of(2027, 1, 2, 9, 0).atZone(AppZone).toInstant(),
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
            receivedAt = LocalDateTime.of(2026, 6, 10, 13, 30).atZone(AppZone).toInstant(),
        )

        val transaction = SmsParser.parse(message) ?: error("expected parse")
        assertEquals(ParseStatus.NEEDS_REVIEW, transaction.parseStatus)
        assertEquals(
            LocalDateTime.of(2026, 6, 10, 13, 30),
            localDateTime(transaction.occurredAt),
        )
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
