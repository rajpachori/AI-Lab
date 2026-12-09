package com.rajpachori.expensemanager.ui.format

import kotlin.math.abs
import kotlin.math.roundToLong

const val RUPEE = "\u20B9"

/**
 * Money is stored as integer paise (decisions.md D16). This is the only place
 * it becomes text, so the Indian grouping rule lives in exactly one function.
 *
 * 89214500 -> "₹8,92,145"   49900 -> "₹499"   123456 -> "₹1,234.56"
 */
fun formatInr(amountMinor: Long): String {
    val negative = amountMinor < 0
    val absolute = abs(amountMinor)
    val rupees = absolute / 100
    val paise = absolute % 100

    val body = buildString {
        append(RUPEE)
        append(groupIndian(rupees))
        if (paise != 0L) {
            append('.')
            append(paise.toString().padStart(2, '0'))
        }
    }
    return if (negative) "-$body" else body
}

/**
 * Plain amount for exports and PDF text: no currency symbol, always two decimals,
 * Indian grouping. 129900 -> "1,299.00"
 */
fun formatAmountPlain(amountMinor: Long): String {
    val negative = amountMinor < 0
    val absolute = abs(amountMinor)
    val rupees = absolute / 100
    val paise = absolute % 100
    val body = groupIndian(rupees) + "." + paise.toString().padStart(2, '0')
    return if (negative) "-$body" else body
}

/**
 * Whole-rupee total for the home tree: no symbol, paise rounded to the nearest rupee.
 * 138570 -> "1,385"; 50050 -> "501"
 */
fun formatWholeRupees(amountMinor: Long): String {
    val rounded = (amountMinor / 100.0).roundToLong()
    val body = groupIndian(abs(rounded))
    return if (rounded < 0) "-$body" else body
}

/**
 * Parses user input such as "1,234.5", "₹1234" or "1234" into integer paise.
 * Anything that is not a number returns null.
 */
fun parseAmountInput(text: String): Long? =
    text.replace(",", "")
        .replace(RUPEE, "")
        .trim()
        .toBigDecimalOrNull()
        ?.movePointRight(2)
        ?.setScale(0, java.math.RoundingMode.HALF_UP)
        ?.toLong()

/**
 * Indian digit grouping: last three digits, then pairs.
 * 892145 -> 8,92,145   400825 -> 4,00,825   1234 -> 1,234
 */
internal fun groupIndian(value: Long): String {
    val digits = value.toString()
    if (digits.length <= 3) return digits

    val lastThree = digits.takeLast(3)
    var rest = digits.dropLast(3)
    val chunks = mutableListOf<String>()
    while (rest.length > 2) {
        chunks.add(0, rest.takeLast(2))
        rest = rest.dropLast(2)
    }
    if (rest.isNotEmpty()) chunks.add(0, rest)

    return chunks.joinToString(",") + "," + lastThree
}
