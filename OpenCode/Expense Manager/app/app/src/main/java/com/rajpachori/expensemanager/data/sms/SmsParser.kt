package com.rajpachori.expensemanager.data.sms

import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.data.Institutions
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Category
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Institution
import com.rajpachori.expensemanager.model.Instrument
import com.rajpachori.expensemanager.model.ParseStatus
import com.rajpachori.expensemanager.model.SourceSms
import com.rajpachori.expensemanager.model.Transaction
import com.rajpachori.expensemanager.model.normalizedReference
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month
import java.util.Locale

/**
 * Rule-based SMS parser for the eight v1 institutions (D08).
 *
 * It only ever reads fields that are present: a missing merchant becomes
 * "Unknown merchant", and a body with no clock time keeps the message's own received
 * time-of-day instead of midnight (D78). A missing merchant or clock time still
 * downgrades the row to [ParseStatus.NEEDS_REVIEW]. Nothing is guessed from unrelated
 * text (SMS-05, AC-11).
 */
object SmsParser {

    const val UnknownMerchant = "Unknown merchant"

    private val senderInstitutions: Map<String, Institution> = mapOf(
        "ICICIB" to Institutions.Icici,
        "ICICIBK" to Institutions.Icici,
        "ICICIBN" to Institutions.Icici,
        "ICICIC" to Institutions.Icici,
        "ICICIA" to Institutions.Icici,
        "ICICI" to Institutions.Icici,
        "HDFCBK" to Institutions.Hdfc,
        "HDFCBN" to Institutions.Hdfc,
        "HDFCCC" to Institutions.Hdfc,
        "HDFCB" to Institutions.Hdfc,
        "HDFC" to Institutions.Hdfc,
        "SBIINB" to Institutions.Sbi,
        "SBIBK" to Institutions.Sbi,
        "SBIMSG" to Institutions.Sbi,
        "SBIUPI" to Institutions.Sbi,
        "SBICRD" to Institutions.Sbi,
        "SBICARD" to Institutions.Sbi,
        "SBI" to Institutions.Sbi,
        "AXISBK" to Institutions.Axis,
        "AXISBNK" to Institutions.Axis,
        "AXISBN" to Institutions.Axis,
        "AXIS" to Institutions.Axis,
        "KOTAKB" to Institutions.Kotak,
        "KOTAK" to Institutions.Kotak,
        "KKBK" to Institutions.Kotak,
        "AMZNPY" to Institutions.AmazonPay,
        "AMAZONPAY" to Institutions.AmazonPay,
        "AMZNPAY" to Institutions.AmazonPay,
        "AMAZON" to Institutions.AmazonPay,
        "PHONEPE" to Institutions.PhonePe,
        "PHONPE" to Institutions.PhonePe,
        "GOOGLEPAY" to Institutions.GPay,
        "GPAYIN" to Institutions.GPay,
        "GPAY" to Institutions.GPay,
        "GOOGLE" to Institutions.GPay,
    )

    /**
     * Indian SMS addresses usually arrive as `AX-HDFCBK-S` or `VM-HDFCBN-S`:
     * operator prefix, six-character DLT header, single-letter suffix. Taking the
     * longest alphabetic token extracts the header; matching then falls back to
     * containment so variants like `HDFCBN` resolve to HDFC.
     */
    private fun senderHeader(sender: String): String {
        val tokens = sender.uppercase(Locale.ROOT)
            .split(Regex("[^A-Z0-9]+"))
            .filter { it.isNotBlank() }
        return tokens
            .filter { token -> token.any { it.isLetter() } }
            .maxByOrNull { it.length }
            .orEmpty()
    }

    internal fun resolveInstitution(sender: String): Institution? {
        val header = senderHeader(sender)
        if (header.isBlank()) return null

        senderInstitutions[header]?.let { return it }
        return senderInstitutions.entries
            .sortedByDescending { it.key.length }
            .firstOrNull { (alias, _) -> alias.length >= 4 && header.contains(alias) }
            ?.value
    }

    private val amountPattern = Regex(
        """(?:INR|Rs\.?|₹)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE,
    )

    private val referencePattern = Regex(
        """(?:UPI\s+Ref(?:erence)?(?:\s*(?:No\.?|:))?|Ref(?:erence)?(?:\s*(?:No\.?|:))?|RRN\s*:?)\s*([0-9][0-9 ]{4,}[0-9]|[A-Za-z0-9]{6,})""",
        RegexOption.IGNORE_CASE,
    )

    private val accountSuffixPattern = Regex(
        """(?:X{2,}|\*{2,})(\d{3,4})\b|\b(?:Card|CC|A/c|Account)\s*(?:X{2,}|\*{2,})?(\d{3,4})\b|\b(?:card\s+)?ending\s+(\d{3,4})\b""",
        RegexOption.IGNORE_CASE,
    )

    private val atPattern = Regex(
        """\bat\s+[._-]*([A-Za-z0-9@*][A-Za-z0-9@._&'* -]*?)(?:\s+(?:on|dated|credited|debited|using|via|for|Ref|UPI)\b|\s*[.,;]|\s*$)""",
        RegexOption.IGNORE_CASE,
    )
    private val toPattern = Regex(
        """\bto\s+[._-]*([A-Za-z0-9@*][A-Za-z0-9@._&'* -]*?)(?:\s+(?:on|dated|credited|debited|using|via|for|Ref|UPI)\b|\s*[.,;]|\s*$)""",
        RegexOption.IGNORE_CASE,
    )
    private val fromPattern = Regex(
        """\bfrom\s+[._-]*([A-Za-z0-9@*][A-Za-z0-9@._&'* -]*?)(?:\s+(?:on|dated|credited|debited|using|via|for|Ref|UPI)\b|\s*[.,;]|\s*$)""",
        RegexOption.IGNORE_CASE,
    )
    private val towardsPattern = Regex(
        """\b(?:towards|for)\s+[._-]*([A-Za-z0-9@*][A-Za-z0-9@._&'* -]*?)(?:\s+(?:on|dated|using|via|for|Ref|UPI)\b|\s*[.,;]|\s*$)""",
        RegexOption.IGNORE_CASE,
    )
    /**
     * Cards often write "spent ... on 18-Nov-26 on AMAZON PAY IN G": the second
     * "on" is the merchant, the first is the date. Anchoring on a date before it
     * keeps date text from being mistaken for a merchant.
     */
    private val dateThenMerchantPattern = Regex(
        """\bon\s+\d{1,2}[-/][A-Za-z0-9]{2,9}[-/]\d{2,4}(?::\d{2}(?::\d{2})?)?\s+(?:on|at)\s+""" +
            """[._-]*([A-Za-z0-9@*][A-Za-z0-9@._&'* -]*?)""" +
            """(?:\s+(?:on|dated|using|via|for|Ref|UPI|Avl|Available)\b|\s*[.,;]|\s*$)""",
        RegexOption.IGNORE_CASE,
    )
    /**
     * Some credits only name the sender's linked account:
     * "by Account linked to mobile number XXXXXX73222".
     */
    private val linkedAccountPattern = Regex(
        """\b(?:by|from|to)\s+(?:an?\s+)?account\s+linked\s+to\s+mobile\s+""" +
            """(?:number\s+)?[Xx*]+(\d{3,6})""",
        RegexOption.IGNORE_CASE,
    )
    private val creditedPartyPattern = Regex(
        """\b([A-Za-z0-9@*][A-Za-z0-9@._&'* -]{2,60}?)\s+credited\b""",
        RegexOption.IGNORE_CASE,
    )
    private val merchantLabelPattern = Regex(
        """\b(?:merchant|payee|beneficiary|name)\s*[:\-]\s*([A-Za-z0-9@][A-Za-z0-9@ &.'-]*?)(?:\s+(?:on|dated|using|via|Ref)\b|\s*[.,]|\s*$)""",
        RegexOption.IGNORE_CASE,
    )
    private val infoPattern = Regex(
        """\bInfo\s*[:\-]\s*([^.\n]+)""",
        RegexOption.IGNORE_CASE,
    )
    private val upiHandlePattern = Regex(
        """\b([A-Za-z0-9._-]{2,}@[A-Za-z]{2,})\b""",
        RegexOption.IGNORE_CASE,
    )

    private val isoDateTime = Regex(
        """(?<!\d)(\d{4})-(\d{1,2})-(\d{1,2})(?:[T :](\d{1,2}):(\d{2})(?::\d{2})?)?(?!\d)""",
        RegexOption.IGNORE_CASE,
    )
    private val dateWithMonthName = Regex(
        """(?<!\d)(\d{1,2})-([A-Za-z]{3})-(\d{2,4})(?:\s+(?:at\s+)?(\d{1,2}):(\d{2})\s*(AM|PM))?""",
        RegexOption.IGNORE_CASE,
    )
    private val spaceDate = Regex(
        """(?<!\d)(\d{1,2})\s+([A-Za-z]{3}),?\s+(\d{2,4})(?:\s+(?:at\s+)?(\d{1,2}):(\d{2})\s*(AM|PM))?""",
        RegexOption.IGNORE_CASE,
    )
    private val compactDate = Regex(
        """(?<!\d)(\d{1,2})([A-Za-z]{3})(\d{2,4})(?:\s+(?:at\s+)?(\d{1,2}):(\d{2})\s*(AM|PM))?""",
        RegexOption.IGNORE_CASE,
    )
    private val slashDate = Regex(
        """(?<!\d)(\d{1,2})/(\d{1,2})/(\d{2,4})(?:\s+(?:at\s+)?(\d{1,2}):(\d{2})\s*(AM|PM))?""",
        RegexOption.IGNORE_CASE,
    )
    private val slashMonthNameDate = Regex(
        """(?<!\d)(\d{1,2})/([A-Za-z]{3})/(\d{2,4})(?:\s+(?:at\s+)?(\d{1,2}):(\d{2})\s*(AM|PM))?""",
        RegexOption.IGNORE_CASE,
    )
    private val numericDate = Regex(
        """(?<!\d)(\d{1,2})-(\d{1,2})-(\d{2,4})(?:\s+(?:at\s+)?(\d{1,2}):(\d{2})\s*(AM|PM))?(?!\d)""",
        RegexOption.IGNORE_CASE,
    )
    private val dateWithoutYear = Regex(
        """(?<!\d)(\d{1,2})-([A-Za-z]{3})(?:\s+(?:at\s+)?(\d{1,2}):(\d{2})\s*(AM|PM))?""",
        RegexOption.IGNORE_CASE,
    )

    /** True when the sender belongs to one of the eight supported institutions (SMS-03, SMS-13). */
    fun isSupportedSender(sender: String): Boolean = resolveInstitution(sender) != null

    /**
     * The four things an SMS can describe. Only DEBIT is an expense; the others are
     * Non Expense and are distinguished by their category (D55).
     */
    private enum class SmsKind { DEBIT, CREDIT, REFUND, TRANSFER }

    /** Returns null for anything that is not a supported financial transaction. */
    fun parse(message: SmsMessage): Transaction? {
        val institution = resolveInstitution(message.sender) ?: return null
        val body = message.body
        val lower = body.lowercase(Locale.ROOT)

        // OTP and marketing traffic must never become a transaction (SMS-04).
        if (lower.contains("otp")) return null
        if (containsAny(lower, "cashback", "discount", "coupon", "offer") &&
            !containsAny(lower, "debited", "spent", "paid", "credited", "transferred")
        ) {
            return null
        }

        val amountMinor = parseAmountMinor(body) ?: return null
        val kind = parseKind(lower) ?: return null
        val direction = if (kind == SmsKind.DEBIT) Direction.EXPENSE else Direction.NON_EXPENSE

        val merchant = extractMerchant(body, kind) ?: UnknownMerchant
        val category = categoryFor(merchant, kind)
        val timestamp = parseTimestamp(body, message.receivedAt)
        val reference = extractReference(body)
        val suffix = extractAccountSuffix(body)
        val fingerprint = fingerprintOf(message)
        val dedupKey = reference?.let { "ref:${it.normalizedReference()}" } ?: "fp:$fingerprint"

        val needsReview = category == Categories.Uncategorized ||
            merchant == UnknownMerchant ||
            timestamp.timeMissing ||
            timestamp.dateMissing

        return Transaction(
            id = "sms_" + sha256(dedupKey).take(12),
            merchant = merchant,
            description = null,
            amountMinor = amountMinor,
            direction = direction,
            instrument = parseInstrument(lower),
            category = category,
            institution = institution.copy(accountSuffix = suffix),
            occurredAt = timestamp.occurredAt,
            notes = "",
            parseStatus = if (needsReview) ParseStatus.NEEDS_REVIEW else ParseStatus.PARSED,
            timeMissing = timestamp.timeMissing,
            sourceSms = SourceSms(
                sender = message.sender,
                receivedAt = message.receivedAt,
                body = body,
                messageId = message.id,
                reference = reference,
                fingerprint = fingerprint,
            ),
        )
    }

    private fun parseAmountMinor(body: String): Long? {
        val raw = amountPattern.find(body)?.groupValues?.get(1) ?: return null
        return raw.replace(",", "").toBigDecimalOrNull()?.movePointRight(2)?.toLong()
    }

    private fun parseKind(lower: String): SmsKind? {
        if (containsAny(lower, "refund", "reversal", "reversed")) return SmsKind.REFUND
        if (containsAny(lower, "transferred", "transfer to", "trf to")) return SmsKind.TRANSFER

        val debitAt = firstIndexOfAny(
            lower,
            "debited",
            "debit",
            "spent",
            "paid",
            "purchase",
            "withdrawn",
            "used for",
            "sent",
            "dr.",
            "transaction of",
        )
        val creditAt = firstIndexOfAny(lower, "credited", "credit of", "deposited", "received in")

        return when {
            debitAt < 0 && creditAt < 0 -> null
            debitAt < 0 -> SmsKind.CREDIT
            creditAt < 0 -> SmsKind.DEBIT
            // ICICI often says "debited ... SAMEER NIMJE credited": the first verb wins.
            debitAt < creditAt -> SmsKind.DEBIT
            else -> SmsKind.CREDIT
        }
    }

    private fun firstIndexOfAny(text: String, vararg needles: String): Int =
        needles.map { text.indexOf(it) }.filter { it >= 0 }.minOrNull() ?: -1

    private fun extractMerchant(body: String, kind: SmsKind): String? {
        merchantLabelPattern.find(body)?.let { match ->
            cleanMerchant(match.groupValues[1])?.let { return it }
        }
        if (kind == SmsKind.DEBIT) {
            creditedPartyPattern.find(body)?.let { match ->
                cleanMerchant(match.groupValues[1])?.let { return it }
            }
        }

        dateThenMerchantPattern.find(body)?.let { match ->
            cleanMerchant(match.groupValues[1])?.let { return it }
        }

        linkedAccountPattern.find(body)?.let { match ->
            return "Account " + match.groupValues[1]
        }

        val patterns = when (kind) {
            SmsKind.CREDIT -> listOf(fromPattern, atPattern, towardsPattern, toPattern)
            else -> listOf(atPattern, toPattern, towardsPattern, fromPattern)
        }
        patterns.forEach { pattern ->
            pattern.findAll(body).forEach { match ->
                val candidate = cleanMerchant(match.groupValues[1])
                if (candidate != null) return candidate
            }
        }

        infoPattern.find(body)?.let { match ->
            merchantFromInfo(match.groupValues[1])?.let { return it }
        }

        upiHandlePattern.find(body)?.let { match ->
            return match.groupValues[1]
        }
        return null
    }

    /** HDFC/ICICI often put the payee in `Info: UPI/P2M/123456/SWIGGY`. */
    private fun merchantFromInfo(raw: String): String? {
        val segments = raw.split('/', '|')
            .map { it.trim() }
            .filter { segment -> segment.length >= 3 && segment.any { it.isLetter() } }
        val candidate = segments.lastOrNull() ?: return null
        return cleanMerchant(candidate)
    }

    private fun cleanMerchant(raw: String): String? {
        val candidate = raw.trim().trim('.', ',', ';', ':', '_')
            .replace(Regex("\\s+"), " ")
            .replaceFirst(Regex("""^(?:VPA|UPI)\s+""", RegexOption.IGNORE_CASE), "")
            .replaceFirst(Regex("""^(?:PAY|AMZN|UPI|POS|ECOM)\*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+(?:using|via|through)$""", RegexOption.IGNORE_CASE), "")
            .trim()
        if (candidate.length < 2 || candidate.length > 60) return null
        if (candidate.count { it.isLetter() } < 2) return null
        val lower = candidate.lowercase(Locale.ROOT)
        if (lower.startsWith("a/c") || lower.startsWith("your") || lower == "account") return null
        if (lower.startsWith("rs") || lower.startsWith("inr") || lower.startsWith("₹")) return null
        if (lower in setOf("upi", "vpa", "neft", "imps", "ref", "reference", "dispute")) return null
        if (lower.contains("xx") || lower.contains("account") || lower.contains("inr")) return null
        if (candidate.all { it.isDigit() }) return null

        val letters = candidate.filter { it.isLetter() }
        if (letters.length >= 3 && letters.all { it.isUpperCase() }) {
            return candidate.lowercase(Locale.ROOT).split(" ").joinToString(" ") { word ->
                word.replaceFirstChar { it.titlecase(Locale.ROOT) }
            }
        }
        return candidate
    }

    private fun categoryFor(merchant: String, kind: SmsKind): Category = when (kind) {
        SmsKind.TRANSFER -> Categories.Transfers
        SmsKind.REFUND -> Categories.Refund
        SmsKind.CREDIT -> Categories.Income
        SmsKind.DEBIT -> debitCategory(merchant)
    }

    private fun debitCategory(merchant: String): Category {
        val text = merchant.lowercase(Locale.ROOT)
        return when {
            containsAny(text, "kims", "apollo", "medical", "hospital", "pharmacy", "clinic", "health") ->
                Categories.Health
            containsAny(text, "big bazaar", "dmart", "grofers", "grocer", "reliance fresh") ->
                Categories.Groceries
            containsAny(text, "swiggy", "zomato", "restaurant", "cafe", "food") -> Categories.Dining
            containsAny(text, "indian oil", "fuel", "petrol", "diesel", "hp petrol") -> Categories.Transport
            containsAny(text, "amazon", "flipkart", "myntra", "shopping") -> Categories.Shopping
            containsAny(text, "airtel", "jio", "bescom", "electricity", "broadband", "bill") ->
                Categories.Bills
            containsAny(text, "rent") -> Categories.Rent
            containsAny(text, "school", "fees", "college", "tuition") -> Categories.Learning
            containsAny(text, "netflix", "bookmyshow", "pvr", "cinema") -> Categories.Entertainment
            containsAny(text, "irctc", "flight", "hotel", "travel") -> Categories.Travel
            else -> Categories.Uncategorized
        }
    }

    private fun parseInstrument(lower: String): Instrument = when {
        lower.contains("debit card") -> Instrument.DEBIT_CARD
        lower.contains("credit card") -> Instrument.CREDIT_CARD
        lower.contains("upi") || lower.contains("phonepe") || lower.contains("google pay") ->
            Instrument.UPI
        lower.contains("wallet") -> Instrument.WALLET
        lower.contains("neft") || lower.contains("imps") || lower.contains("net banking") ->
            Instrument.NETBANKING
        else -> Instrument.BANK
    }

    private fun extractReference(body: String): String? =
        referencePattern.find(body)?.groupValues?.get(1)?.takeIf { it.length >= 6 }

    private fun extractAccountSuffix(body: String): String? =
        accountSuffixPattern.find(body)
            ?.groupValues
            ?.drop(1)
            ?.firstOrNull { it.isNotBlank() }

    private data class ParsedTimestamp(
        val occurredAt: Instant,
        val timeMissing: Boolean,
        val dateMissing: Boolean,
    )

    private fun parseTimestamp(body: String, receivedAt: Instant): ParsedTimestamp {
        isoDateTime.find(body)?.let { match ->
            return buildTimestamp(
                day = match.groupValues[3],
                monthNumber = match.groupValues[2],
                year = match.groupValues[1],
                hour = match.groupValues[4],
                minute = match.groupValues[5],
                meridiem = "",
                receivedAt = receivedAt,
            )
        }
        dateWithMonthName.find(body)?.let { match ->
            return buildTimestamp(
                day = match.groupValues[1],
                monthName = match.groupValues[2],
                year = match.groupValues[3],
                hour = match.groupValues[4],
                minute = match.groupValues[5],
                meridiem = match.groupValues[6],
                receivedAt = receivedAt,
            )
        }
        spaceDate.find(body)?.let { match ->
            return buildTimestamp(
                day = match.groupValues[1],
                monthName = match.groupValues[2],
                year = match.groupValues[3],
                hour = match.groupValues[4],
                minute = match.groupValues[5],
                meridiem = match.groupValues[6],
                receivedAt = receivedAt,
            )
        }
        compactDate.find(body)?.let { match ->
            return buildTimestamp(
                day = match.groupValues[1],
                monthName = match.groupValues[2],
                year = match.groupValues[3],
                hour = match.groupValues[4],
                minute = match.groupValues[5],
                meridiem = match.groupValues[6],
                receivedAt = receivedAt,
            )
        }
        slashDate.find(body)?.let { match ->
            return buildTimestamp(
                day = match.groupValues[1],
                monthNumber = match.groupValues[2],
                year = match.groupValues[3],
                hour = match.groupValues[4],
                minute = match.groupValues[5],
                meridiem = match.groupValues[6],
                receivedAt = receivedAt,
            )
        }
        slashMonthNameDate.find(body)?.let { match ->
            return buildTimestamp(
                day = match.groupValues[1],
                monthName = match.groupValues[2],
                year = match.groupValues[3],
                hour = match.groupValues[4],
                minute = match.groupValues[5],
                meridiem = match.groupValues[6],
                receivedAt = receivedAt,
            )
        }
        numericDate.find(body)?.let { match ->
            return buildTimestamp(
                day = match.groupValues[1],
                monthNumber = match.groupValues[2],
                year = match.groupValues[3],
                hour = match.groupValues[4],
                minute = match.groupValues[5],
                meridiem = match.groupValues[6],
                receivedAt = receivedAt,
            )
        }
        dateWithoutYear.find(body)?.let { match ->
            return buildTimestamp(
                day = match.groupValues[1],
                monthName = match.groupValues[2],
                hour = match.groupValues[3],
                minute = match.groupValues[4],
                meridiem = match.groupValues[5],
                receivedAt = receivedAt,
            )
        }
        return ParsedTimestamp(
            occurredAt = receivedAt,
            timeMissing = false,
            dateMissing = true,
        )
    }

    private fun buildTimestamp(
        day: String,
        monthName: String? = null,
        monthNumber: String? = null,
        year: String? = null,
        hour: String = "",
        minute: String = "",
        meridiem: String = "",
        receivedAt: Instant,
    ): ParsedTimestamp {
        val month = when {
            monthName != null -> Month.entries
                .firstOrNull { it.name.startsWith(monthName.uppercase(Locale.ROOT)) }
                ?: return ParsedTimestamp(receivedAt, false, true)
            else -> monthNumber?.toIntOrNull()?.takeIf { it in 1..12 }?.let(Month::of)
                ?: return ParsedTimestamp(receivedAt, false, true)
        }

        val dayOfMonth = day.toIntOrNull()?.takeIf { it in 1..31 }
            ?: return ParsedTimestamp(receivedAt, false, true)

        val receivedLocal = receivedAt.atZone(AppZone)
        val explicitYear = year?.toIntOrNull()?.let { if (it < 100) 2000 + it else it }
        val resolvedYear = explicitYear ?: run {
            val thisYear = receivedLocal.year
            val candidate = runCatching { LocalDate.of(thisYear, month, dayOfMonth) }.getOrNull()
            if (candidate != null && candidate.isAfter(receivedLocal.toLocalDate().plusDays(1))) {
                thisYear - 1
            } else {
                thisYear
            }
        }

        val time = if (hour.isBlank()) {
            // A bank body often carries only a date. The message's own arrival time is
            // far closer to the truth than midnight, and it keeps same-day rows ordered
            // (D78). The row still goes to Needs Review because the body had no clock.
            receivedLocal.toLocalTime().withSecond(0).withNano(0)
        } else {
            val parsedHour = hour.toIntOrNull() ?: return ParsedTimestamp(receivedAt, true, false)
            val parsedMinute = minute.toIntOrNull() ?: 0
            val adjusted = when (meridiem.uppercase(Locale.ROOT)) {
                "PM" -> if (parsedHour % 12 == 0) 12 else parsedHour % 12 + 12
                "AM" -> if (parsedHour == 12) 0 else parsedHour % 12
                else -> parsedHour
            }
            LocalTime.of(adjusted.coerceIn(0, 23), parsedMinute.coerceIn(0, 59))
        }

        val date = runCatching { LocalDate.of(resolvedYear, month, dayOfMonth) }.getOrNull()
            ?: return ParsedTimestamp(receivedAt, false, true)
        val occurredAt = LocalDateTime.of(date, time).atZone(AppZone).toInstant()
        return ParsedTimestamp(
            occurredAt = occurredAt,
            timeMissing = hour.isBlank(),
            dateMissing = false,
        )
    }

    private fun containsAny(text: String, vararg needles: String): Boolean =
        needles.any { text.contains(it) }

    private fun fingerprintOf(message: SmsMessage): String =
        sha256("${message.sender.uppercase(Locale.ROOT)}|${message.receivedAt.toEpochMilli()}|${message.body}")

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
