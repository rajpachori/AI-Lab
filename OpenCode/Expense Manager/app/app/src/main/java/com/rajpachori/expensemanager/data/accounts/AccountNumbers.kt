package com.rajpachori.expensemanager.data.accounts

/**
 * An account identity is `bank + type + last four`, and the four digits are not negotiable
 * (D90).
 *
 * Banks mask different amounts: an SMS prints `XX870`, a statement prints `...4870`, an SBI
 * card prints `XXXX XXXX XXXX XX55`. Only the statement's four digits identify an account, so
 * a shorter mask is never promoted to an account of its own - it is either completed from the
 * statement or asked for. A mask of two or three digits is still enough to *recognise* an
 * account that already exists, which is what keeps a truncated SMS row matchable.
 */
object AccountNumbers {

    /** An identity is exactly this many digits. */
    const val LENGTH = 4

    /** One trailing digit is too weak to recognise an account on its own. */
    private const val MIN_MASK = 2

    /** The digits in any stored or printed form, or null when there are none. */
    fun digitsOf(raw: String?): String? =
        raw.orEmpty().filter { it.isDigit() }.takeIf { it.isNotEmpty() }

    /**
     * The four digits of a stored or printed identity, discarding anything before them:
     * a legacy suffix that holds a whole account number normalises to its last four. Null
     * when fewer than four digits are known, because those cannot identify an account.
     */
    fun lastFour(raw: String?): String? {
        val digits = digitsOf(raw) ?: return null
        return if (digits.length < LENGTH) null else digits.takeLast(LENGTH)
    }

    /**
     * A suffix as typed by the user into an add-account dialog: exactly four digits. A
     * longer entry is a mistake to correct, not a card number to truncate silently.
     */
    fun confirmed(raw: String?): String? {
        val digits = digitsOf(raw) ?: return null
        return if (digits.length == LENGTH) digits else null
    }

    /**
     * Does a masked suffix belong to the account whose last four digits are [fullLast4]?
     *
     * `870` belongs to `4870` and `55` belongs to `2655`. A mask longer than the account
     * cannot be a tail of it, and a single digit never counts.
     */
    fun maskMatches(fullLast4: String, masked: String?): Boolean {
        val full = digitsOf(fullLast4) ?: return false
        val mask = digitsOf(masked) ?: return false
        if (mask == full) return true
        if (mask.length > full.length) return false
        if (mask.length < MIN_MASK) return false
        return full.endsWith(mask)
    }
}
