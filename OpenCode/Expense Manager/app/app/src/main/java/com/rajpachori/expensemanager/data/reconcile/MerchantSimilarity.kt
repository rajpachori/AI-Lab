package com.rajpachori.expensemanager.data.reconcile

import java.util.Locale
import kotlin.math.min

/**
 * How much a statement description and a stored merchant name look like the same payee.
 *
 * Two measures, because banks and SMS disagree about where the spaces go.
 *
 * **Whole words** ([tokenSimilarity]) is the original rule: share at least this fraction of
 * the shorter side's words. It is right for the statement text that keeps its spaces -
 * `HALLI SANTHE VEGETABLE IN` - and for a bank that prints the payer's name.
 *
 * **Letters only** ([squashedSimilarity]) exists because an SBI card SMS writes the merchant
 * as one squashed word: `Hallisanthevegetables` against `HALLI SANTHE VEGETABLE IN`. Splitting
 * on whitespace gives one token on one side and four on the other, so nothing is shared and
 * the merchant scored exactly zero on every row - not low, zero - which left the card digits
 * to carry the whole verdict on their own (D95). Squashing both sides removes the spaces
 * rather than trusting them, and the longest **contiguous** run of letters they share still
 * sees the payee.
 *
 * Contiguous, not merely in order: scattered letters would let two unrelated payees look
 * alike. `UPI-AVIGHNA ENTERPRISES` and `Decathlon Sports` share enough letters in order to
 * clear the threshold, but nothing in a row, and a rule that accepts one is not measuring the
 * payee at all. The run is what a truncated SMS keeps - `Bigtreeentertainmentp` against
 * `UPI-BIGTREE ENTERTAINMERIVATE LIMITED` holds 17 of its 21 letters in one run.
 *
 * The squashed measure is only used when both sides hold enough letters to mean anything, so
 * a four-letter fragment cannot line up with a long description by chance.
 */
internal object MerchantSimilarity {

    private val NOISE = setOf(
        "IMPS", "NEFT", "RTGS", "UPI", "POS", "ACH", "ACHD", "IB", "BILLPAY",
        "PAY", "PAYMENT", "DR", "CR", "REF", "NO", "TXN", "SB", "IN", "REQPAY",
        "EAW", "NWD", "EMI", "CARD", "CREDIT", "DEBIT", "BANK", "LTD", "PVT",
        "BENGALURU", "BANGALORE", "MUMBAI", "DELHI", "GURGAON", "NOIDA",
        "CHENNAI", "KOLKATA", "HYDERABAD", "PUNE", "INDIA",
    )

    /** Below this many letters the squashed comparison is noise, not evidence. */
    private const val SQUASHED_MIN = 6

    /** Descriptions are already short; this only bounds the cost of a long one. */
    private const val SQUASHED_LIMIT = 48

    fun similarity(a: String, b: String): Double {
        val words = tokenSimilarity(a, b)
        if (words >= 1.0) return words
        return maxOf(words, squashedSimilarity(a, b))
    }

    /** The fraction of the shorter side's meaningful words that both sides share. */
    fun tokenSimilarity(a: String, b: String): Double {
        val left = tokens(a)
        val right = tokens(b)
        if (left.isEmpty() || right.isEmpty()) return 0.0
        val shared = left.intersect(right).size
        return shared.toDouble() / min(left.size, right.size)
    }

    /**
     * The fraction of the shorter side's letters that the two hold in one unbroken run, so
     * spacing and punctuation are ignored without letting scattered letters count as a name.
     */
    fun squashedSimilarity(a: String, b: String): Double {
        val left = squashed(a)
        val right = squashed(b)
        if (left.length < SQUASHED_MIN || right.length < SQUASHED_MIN) return 0.0
        val common = longestCommonRun(left, right)
        return common.toDouble() / min(left.length, right.length)
    }

    fun tokens(text: String): Set<String> = text
        .uppercase(Locale.ROOT)
        .replace(Regex("[^A-Z0-9 ]"), " ")
        .split(Regex("\\s+"))
        .filter { it.length >= 2 && !it.all { character -> character.isDigit() } }
        .filterNot { it in NOISE }
        .toSet()

    private fun squashed(text: String): String = text
        .uppercase(Locale.ROOT)
        .filter { it.isLetterOrDigit() }
        .take(SQUASHED_LIMIT)

    private fun longestCommonRun(a: String, b: String): Int {
        if (a.isEmpty() || b.isEmpty()) return 0
        var previous = IntArray(b.length + 1)
        var current = IntArray(b.length + 1)
        var longest = 0
        a.forEach { left ->
            for (index in b.indices) {
                if (left == b[index]) {
                    current[index + 1] = previous[index] + 1
                    if (current[index + 1] > longest) longest = current[index + 1]
                } else {
                    current[index + 1] = 0
                }
            }
            val swap = previous
            previous = current
            current = swap
            current.fill(0)
        }
        return longest
    }
}
