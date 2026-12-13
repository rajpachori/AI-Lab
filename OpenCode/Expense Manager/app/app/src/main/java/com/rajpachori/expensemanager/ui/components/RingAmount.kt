package com.rajpachori.expensemanager.ui.components

import com.rajpachori.expensemanager.ui.format.formatInr

/**
 * How large the ring's total is drawn.
 *
 * The ring shrank from 228dp to 180dp (D99), which took the widest chord the amount can
 * sit on from about 204dp to about 149dp. At `headlineLarge` (26sp) a ten-character
 * total such as `₹41,002.99` already fills that, and an All-Time total
 * (`₹1,52,39,057`) is longer still - so the style steps down with the string rather
 * than clipping. Character count is a coarse proxy for width, which is why the cut is
 * generous: Manrope's digits are about 0.58em, so nine characters at 26sp come to about
 * 135dp and stay inside the chord.
 */
internal enum class RingAmountSize {
    /** `headlineLarge` - a short total such as `₹625`. */
    LARGE,

    /** `headlineMedium` - anything longer, including every total with a decimal. */
    MEDIUM,
}

internal fun ringAmountSize(formatted: String): RingAmountSize =
    if (formatted.length <= 9) RingAmountSize.LARGE else RingAmountSize.MEDIUM

/** The ring's own entry point: sizes the string the ring is about to print. */
internal fun ringAmountSize(amountMinor: Long): RingAmountSize =
    ringAmountSize(formatInr(amountMinor))
