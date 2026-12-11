package com.rajpachori.expensemanager.data.reconcile

import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.data.accounts.Account
import com.rajpachori.expensemanager.data.accounts.AccountDirectory
import com.rajpachori.expensemanager.data.accounts.AccountNumbers
import com.rajpachori.expensemanager.data.accounts.BankNames
import com.rajpachori.expensemanager.data.accounts.accountKind
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Institution
import com.rajpachori.expensemanager.model.Instrument
import com.rajpachori.expensemanager.model.ParseStatus
import com.rajpachori.expensemanager.model.Transaction
import java.time.LocalTime
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

data class StatementMatchResult(
    val outcome: ReconcileOutcome,
    val mismatches: List<Transaction>,
)

/**
 * Matches statement rows against stored transactions. The same app row can be used by
 * only one statement row across the whole queue, so two statements cannot both claim
 * the same transaction. Stored rows are never modified.
 */
class ReconcileSession(
    private val existing: List<Transaction>,
    private val directory: AccountDirectory,
) {
    private val used = mutableSetOf<String>()

    fun reconcile(
        statement: ParsedStatement,
        from: YearMonth,
        to: YearMonth,
    ): StatementMatchResult {
        val account = when (val resolution = resolve(statement)) {
            is AccountResolution.Found -> resolution.account
            AccountResolution.Missing -> return StatementMatchResult(
                outcome = ReconcileOutcome(
                    file = statement,
                    parsedRows = 0,
                    matched = 0,
                    probable = 0,
                    missing = 0,
                    error = "Account ${statement.bank} ${statement.accountLast4} is not " +
                        "confirmed.",
                ),
                mismatches = emptyList(),
            )

            is AccountResolution.Ambiguous -> return StatementMatchResult(
                outcome = ReconcileOutcome(
                    file = statement,
                    parsedRows = 0,
                    matched = 0,
                    probable = 0,
                    missing = 0,
                    error = "More than one ${statement.bank} account ends in " +
                        "${statement.accountLast4}. Its four digits are needed to tell " +
                        "them apart.",
                ),
                mismatches = emptyList(),
            )
        }

        val start = from.atDay(1)
        val end = to.atEndOfMonth()
        val rows = statement.rows
            .filter { !it.date.isBefore(start) && !it.date.isAfter(end) }
            .map { row -> normalise(row) }

        var matched = 0
        var probable = 0
        var missing = 0
        val mismatches = mutableListOf<Transaction>()

        rows.forEach { row ->
            val best = if (isCardPayment(row)) {
                paymentCandidate(row, account)
            } else {
                bestCandidate(row, account)
            }
            when {
                best != null && best.score >= MATCH_SCORE && best.strong -> {
                    used += best.transaction.id
                    matched++
                }

                best != null && best.probable -> {
                    probable++
                    mismatches += toTransaction(
                        row,
                        account,
                        "Possible match: ${best.transaction.merchant} on " +
                            "${best.transaction.occurredAt.atZone(AppZone).toLocalDate()} " +
                            "for ₹${best.transaction.amountMinor / 100.0}",
                    )
                }

                else -> {
                    missing++
                    mismatches += toTransaction(row, account, noteFor(row))
                }
            }
        }

        return StatementMatchResult(
            outcome = ReconcileOutcome(
                file = statement,
                parsedRows = rows.size,
                matched = matched,
                probable = probable,
                missing = missing,
            ),
            mismatches = mismatches,
        )
    }

    private data class Candidate(
        val transaction: Transaction,
        val score: Int,
        val strong: Boolean,
        val probable: Boolean,
    )

    /** Which account a statement belongs to, once its printed digits are resolved. */
    private sealed interface AccountResolution {
        data class Found(val account: Account) : AccountResolution
        data object Missing : AccountResolution
        data class Ambiguous(val candidates: List<Account>) : AccountResolution
    }

    /**
     * A statement normally prints all four digits and is found exactly. An SBI card prints
     * only the tail - `XXXX XXXX XXXX XX55` - so it is resolved the way a short SMS mask is
     * (D90): against the single account whose four digits end with it. Two accounts ending in
     * those digits stay a manual decision rather than a guess, because matching the wrong
     * card would report a whole statement as missing.
     */
    private fun resolve(statement: ParsedStatement): AccountResolution {
        val kind = statement.kind.accountKind
        directory.find(statement.bank, kind, statement.accountLast4)
            ?.let { return AccountResolution.Found(it) }
        val masked = statement.accountLast4
        val matches = directory.all().filter {
            it.bank == statement.bank &&
                it.kind == kind &&
                AccountNumbers.maskMatches(it.last4, masked)
        }
        return when {
            matches.size == 1 -> AccountResolution.Found(matches.single())
            matches.isEmpty() -> AccountResolution.Missing
            else -> AccountResolution.Ambiguous(matches)
        }
    }

    private fun bestCandidate(row: StatementRow, account: Account): Candidate? {
        val candidates = existing.asSequence()
            .filterNot { it.deleted || it.id in used }
            .filter { belongsTo(it, account) }
            .filter { transaction ->
                val date = transaction.occurredAt.atZone(AppZone).toLocalDate()
                abs(ChronoUnit.DAYS.between(row.date, date)) <= 7
            }
            .mapNotNull { transaction -> score(row, transaction) }
            .sortedByDescending { it.score }
            .toList()
        return candidates.firstOrNull()
    }

    /**
     * A card payment has no merchant in common with the SMS ("CREDIT CARD PAYMENT"
     * versus "HDFC Bank Cardmember"). Match it on direction, amount, a two-day window
     * and the same card. A savings-account debit for the same amount is a different
     * side of the transfer, so it must not hide a missing card-side row.
     */
    private fun paymentCandidate(row: StatementRow, account: Account): Candidate? {
        val match = existing.asSequence()
            .filterNot { it.deleted || it.id in used }
            .filter { belongsTo(it, account) }
            .filter { it.direction == Direction.NON_EXPENSE && it.amountMinor == row.amountMinor }
            .mapNotNull { transaction ->
                val date = transaction.occurredAt.atZone(AppZone).toLocalDate()
                val days = abs(ChronoUnit.DAYS.between(row.date, date))
                if (days <= 2) transaction to days else null
            }
            .sortedBy { it.second }
            .firstOrNull()
            ?: return null
        return Candidate(match.first, score = 100, strong = true, probable = false)
    }

    /**
     * Does a stored row belong to the account the statement names? Resolving through the
     * catalogue is the normal path; the suffix comparison covers a masked SMS suffix that is
     * shorter than the statement's four digits (D87).
     */
    private fun belongsTo(transaction: Transaction, account: Account): Boolean {
        if (directory.accountFor(transaction)?.key == account.key) return true
        val masked = transaction.institution?.accountSuffix.orEmpty()
        if (masked.isBlank()) return false
        if (BankNames.normalize(transaction.institution?.name) != account.bank) return false
        if (transaction.accountKind() != account.kind) return false
        return suffixMatches(account.last4, masked)
    }

    private fun score(row: StatementRow, transaction: Transaction): Candidate? {
        val date = transaction.occurredAt.atZone(AppZone).toLocalDate()
        val days = abs(ChronoUnit.DAYS.between(row.date, date))
        val amountDiff = abs(row.amountMinor - transaction.amountMinor)
        val exactAmount = amountDiff == 0L
        val closeAmount = amountDiff <= maxOf(100L, row.amountMinor / 100)
        if (!exactAmount && !closeAmount) return null

        val reference = referenceMatches(row.reference, transaction.sourceSms?.reference)
        val last4 = row.accountLast4.isNotBlank() &&
            suffixMatches(row.accountLast4, transaction.institution?.accountSuffix)
        val similarity = similarity(row.description, transaction.merchant)

        var score = 0
        if (reference) score += 120
        if (exactAmount) score += 50 else score += 30
        score += when (days) {
            0L -> 30
            1L -> 25
            2L -> 18
            3L -> 10
            else -> 4
        }
        if (last4) score += 20
        score += (similarity * 40).roundToInt()
        if (row.direction == transaction.direction) score += 5

        val strong = reference ||
            (exactAmount && days <= 2 && (last4 || similarity >= 0.4)) ||
            (exactAmount && days == 0L && similarity >= 0.6)
        val probable = score >= 55 &&
            (similarity >= 0.3 || reference || (exactAmount && days <= 3))

        return Candidate(transaction, score, strong, probable)
    }

    private fun normalise(row: StatementRow): StatementRow {
        if (!row.kind.isCard &&
            row.direction == Direction.EXPENSE &&
            isOwnTransfer(row.description)
        ) {
            return row.copy(direction = Direction.NON_EXPENSE)
        }
        return row
    }

    private fun noteFor(row: StatementRow): String = when {
        isCardPayment(row) -> "Card payment (settlement) — review"
        !row.kind.isCard && isOwnTransfer(row.description) ->
            "Transfer to own account/card — review"
        else -> "No match in app"
    }

    /** A settlement line: the savings debit and the card credit are two sides, not spending. */
    private fun isCardPayment(row: StatementRow): Boolean =
        row.kind.isCard &&
            listOf("CREDIT CARD PAYMENT", "PAYMENT RECEIVED", "AUTOPAY")
                .any { row.description.contains(it, ignoreCase = true) }

    private fun isOwnTransfer(description: String): Boolean {
        val upper = description.uppercase(Locale.ROOT)
        return listOf(
            "TOOWN", "SBICARDS", "HDFCWI", "IBBILLPAY", "CREDIT CARD",
            "CC PAYMENT", "TOICICI", "TOHDFC", "TOSBI", "TOAXIS", "TOKOTAK",
        ).any { upper.contains(it) }
    }

    private fun referenceMatches(a: String?, b: String?): Boolean {
        val left = a?.filter { it.isDigit() }.orEmpty()
        val right = b?.filter { it.isDigit() }.orEmpty()
        if (left.length < 8 || right.length < 8) return false
        val length = min(min(left.length, right.length), 12)
        return left.takeLast(length) == right.takeLast(length)
    }

    private fun similarity(a: String, b: String): Double {
        val left = tokens(a)
        val right = tokens(b)
        if (left.isEmpty() || right.isEmpty()) return 0.0
        val shared = left.intersect(right).size
        return shared.toDouble() / min(left.size, right.size)
    }

    private fun tokens(text: String): Set<String> = text
        .uppercase(Locale.ROOT)
        .replace(Regex("[^A-Z0-9 ]"), " ")
        .split(Regex("\\s+"))
        .filter { it.length >= 2 && !it.all { c -> c.isDigit() } && it !in NOISE }
        .toSet()

    private fun toTransaction(row: StatementRow, account: Account, note: String): Transaction {
        val merchant = cleanMerchant(row)
        val institution = Institution(
            id = "stmt_${account.bank.lowercase(Locale.ROOT)}_${account.last4}",
            name = account.bank,
            accountSuffix = account.last4,
        )
        val detail = buildString {
            append(note)
            row.reference?.takeIf { it.isNotBlank() }?.let { append(" · ref $it") }
            append(" · ").append(row.description.take(160))
        }
        return Transaction(
            id = "stmt_" + UUID.randomUUID().toString().replace("-", "").take(14),
            merchant = merchant,
            description = null,
            amountMinor = row.amountMinor,
            direction = row.direction,
            instrument = if (row.kind.isCard) {
                Instrument.CREDIT_CARD
            } else {
                Instrument.BANK
            },
            category = Categories.Uncategorized,
            institution = institution,
            occurredAt = row.date.atTime(row.time ?: LocalTime.MIDNIGHT)
                .atZone(AppZone).toInstant(),
            // A savings statement prints no clock on most lines. Claiming midnight would
            // put a fabricated time in the mismatch Excel (D89).
            timeMissing = row.time == null,
            notes = detail,
            tag = "",
            parseStatus = ParseStatus.NEEDS_REVIEW,
        )
    }

    private fun cleanMerchant(row: StatementRow): String {
        if (row.kind.isCard) {
            return row.description.replace(Regex("^EMI\\s+", RegexOption.IGNORE_CASE), "")
                .take(60)
                .ifBlank { "Card transaction" }
        }
        val cleaned = row.description
            .replace(Regex("[^A-Za-z0-9 ]"), " ")
            .replace(Regex("\\b\\d{4,}\\b"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return cleaned.take(60).ifBlank { "Bank transaction" }
    }

    private companion object {
        const val MATCH_SCORE = 70
        val NOISE = setOf(
            "IMPS", "NEFT", "RTGS", "UPI", "POS", "ACH", "ACHD", "IB", "BILLPAY",
            "PAY", "PAYMENT", "DR", "CR", "REF", "NO", "TXN", "SB", "IN", "REQPAY",
            "EAW", "NWD", "EMI", "CARD", "CREDIT", "DEBIT", "BANK", "LTD", "PVT",
            "BENGALURU", "BANGALORE", "MUMBAI", "DELHI", "GURGAON", "NOIDA",
            "CHENNAI", "KOLKATA", "HYDERABAD", "PUNE", "INDIA",
        )
    }
}
