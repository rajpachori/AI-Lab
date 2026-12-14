package com.rajpachori.expensemanager.data.sms

import com.rajpachori.expensemanager.model.AppZone
import java.time.Instant
import java.time.LocalDateTime

/**
 * The v1 SMS corpus: real-shaped templates for the eight supported institutions
 * (D08), plus OTP, promotional and personal messages that must be rejected.
 *
 * These are deliberately separate from `Fixtures.transactions`: the fixtures keep
 * the mockup screens stable, while this corpus proves the parser and import path.
 * Dates are in IST because that is the only timezone this product uses (D12).
 */
object SmsCorpus {

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): Instant = LocalDateTime.of(year, month, day, hour, minute).atZone(AppZone).toInstant()

    private fun message(
        id: String,
        sender: String,
        body: String,
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int
    ) = SmsMessage(
        id = id,
        sender = sender,
        body = body,
        receivedAt = at(year, month, day, hour, minute)
    )

    val messages: List<SmsMessage> = listOf(
        // ICICI — debit card spend, with reference and masked card.
        message(
            id = "sms_icici_kims",
            sender = "ICICIB",
            body = "ICICI Bank Debit Card XX870 spent INR 499 at Kims Hospital B on 30-Jun 11:02 AM. " +
                "Avl Bal INR 1,23,456.00. Ref 123456789012.",
            year = 2026,
            month = 6,
            day = 30,
            hour = 11,
            minute = 2
        ),
        // ICICI — refund on a credit card, direction must not become income.
        message(
            id = "sms_icici_refund",
            sender = "ICICIB",
            body = "ICICI Bank Credit Card XX123: Refund of INR 1,299 from Amazon credited on " +
                "27-Jun-26 12:05 PM. Ref 998877665544.",
            year = 2026,
            month = 6,
            day = 27,
            hour = 12,
            minute = 5
        ),
        // HDFC — net-banking rent payment.
        message(
            id = "sms_hdfc_rent",
            sender = "HDFCBK",
            body = "HDFC Bank: Rs.85,000.00 debited from A/c XX112 on 05-06-26 10:00 AM to " +
                "HOUSE RENT. Ref 223344556677.",
            year = 2026,
            month = 6,
            day = 5,
            hour = 10,
            minute = 0
        ),
        // SBI — fuel, slash date.
        message(
            id = "sms_sbi_fuel",
            sender = "SBIINB",
            body = "SBI: INR 4,000.00 debited from A/c XX449 on 13/01/26 08:30 AM to Indian Oil. " +
                "Ref: 334455667788",
            year = 2026,
            month = 1,
            day = 13,
            hour = 8,
            minute = 30
        ),
        // Axis — electricity bill, month-name date with year.
        message(
            id = "sms_axis_electricity",
            sender = "AXISBK",
            body = "Axis Bank: INR 2,000.00 debited from A/c XX203 on 09-Apr-26 12:00 PM to " +
                "BESCOM. UPI Ref 445566778899.",
            year = 2026,
            month = 4,
            day = 9,
            hour = 12,
            minute = 0
        ),
        // Kotak — previous-year bill, all-uppercase merchant cleaned for display.
        message(
            id = "sms_kotak_electricity",
            sender = "KOTAKB",
            body = "Kotak Bank: Rs 5,000 debited from your account XX771 on 08-11-25 12:00 PM to " +
                "BESCOM. Ref 556677889900.",
            year = 2025,
            month = 11,
            day = 8,
            hour = 12,
            minute = 0
        ),
        // Amazon Pay — wallet/UPI payment.
        message(
            id = "sms_amazonpay_shopping",
            sender = "AMZNPY",
            body = "Amazon Pay: You have paid INR 455 to Amazon Pay In E on 29-Jun-26 06:40 PM. " +
                "UPI Ref 667788990011.",
            year = 2026,
            month = 6,
            day = 29,
            hour = 18,
            minute = 40
        ),
        // PhonePe — no year in the date; must infer the current year.
        message(
            id = "sms_phonepe_health",
            sender = "PHONEPE",
            body = "PhonePe: You paid INR 849 to Sri Sai Medical on 28-Jun 8:10 PM. UPI Ref 410923.",
            year = 2026,
            month = 6,
            day = 28,
            hour = 20,
            minute = 10
        ),
        // Google Pay — rupee glyph amount.
        message(
            id = "sms_gpay_food",
            sender = "GPAY",
            body = "Google Pay: ₹500 paid to Swiggy on 01-06-26 08:00 PM. UPI Ref 778899001122.",
            year = 2026,
            month = 6,
            day = 1,
            hour = 20,
            minute = 0
        ),
        // HDFC — own-account transfer: displayed, never counted as spending.
        message(
            id = "sms_hdfc_transfer",
            sender = "HDFCBK",
            body = "HDFC Bank: INR 20,000.00 transferred from A/c XX112 to Anshita Pachori on " +
                "29-06-26 09:15 AM. Ref 889900112233.",
            year = 2026,
            month = 6,
            day = 29,
            hour = 9,
            minute = 15
        ),
        // Unknown merchant/category: still imported, flagged Needs Review (AC-11).
        message(
            id = "sms_gpay_unknown",
            sender = "GPAY",
            body = "Google Pay: ₹250 paid to Sharma Store on 02-05-26 07:45 PM. UPI Ref 998877665511.",
            year = 2026,
            month = 5,
            day = 2,
            hour = 19,
            minute = 45
        ),
        // Income with no counterparty: importable, but needs a human category.
        message(
            id = "sms_hdfc_salary",
            sender = "HDFCBK",
            body = "HDFC Bank: INR 60,000.00 credited to A/c XX112 on 01-06-26 09:00 AM. " +
                "Ref 112233445566.",
            year = 2026,
            month = 6,
            day = 1,
            hour = 9,
            minute = 0
        ),
        // Non-financial: OTP, marketing and a personal message.
        message(
            id = "sms_otp",
            sender = "ICICIB",
            body = "123456 is your OTP for ICICI Bank login. Do not share it with anyone.",
            year = 2026,
            month = 6,
            day = 30,
            hour = 11,
            minute = 0
        ),
        message(
            id = "sms_promo",
            sender = "HDFCBK",
            body = "HDFC Bank: Get 10% cashback on your next Amazon purchase. T&C apply.",
            year = 2026,
            month = 6,
            day = 29,
            hour = 10,
            minute = 0
        ),
        message(
            id = "sms_personal",
            sender = "9876543210",
            body = "Hey, are we still meeting at 6 near the cafe?",
            year = 2026,
            month = 6,
            day = 29,
            hour = 15,
            minute = 30
        )
    )

    private val noiseIds = setOf("sms_otp", "sms_promo", "sms_personal")

    /** Only the messages the parser is expected to turn into rows. */
    val financial: List<SmsMessage> = messages.filterNot { it.id in noiseIds }
}
