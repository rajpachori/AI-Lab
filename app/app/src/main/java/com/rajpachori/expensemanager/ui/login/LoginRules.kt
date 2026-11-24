package com.rajpachori.expensemanager.ui.login

/** Debug-build OTP (D13). Replaced by the real provider in S11. */
const val DebugOtp = "123456"

const val MobileLength = 10
const val OtpLength = 6

/** Matches `resendAfterSeconds` in the API contract. */
const val ResendCooldownSeconds = 30

/**
 * Pure validation so it can be tested without Compose (PRD LOG-02, LOG-03, LOG-07).
 * Returns the message to show, or null when valid.
 */
fun mobileError(raw: String): String? = when {
    raw.isEmpty() -> "Enter your mobile number"
    raw.length != MobileLength -> "Enter a 10-digit mobile number"
    raw.first() !in '6'..'9' -> "Indian mobile numbers start with 6, 7, 8 or 9"
    else -> null
}

fun otpError(raw: String): String? = when {
    raw.isEmpty() -> "Enter the 6-digit OTP"
    raw.length != OtpLength -> "The OTP is 6 digits"
    raw != DebugOtp -> "That code is not correct. Try again."
    else -> null
}

/** Keeps digits only and caps the length, so paste cannot smuggle in junk. */
fun sanitizeMobile(input: String): String {
    val digits = input.filter { it.isDigit() }
    // A pasted "+91 98765 43210" or "098765 43210" is the same number, not junk.
    val national = when {
        digits.length > MobileLength && digits.startsWith("91") -> digits.drop(2)
        digits.length == MobileLength + 1 && digits.startsWith("0") -> digits.drop(1)
        else -> digits
    }
    return national.take(MobileLength)
}

fun sanitizeOtp(input: String): String =
    input.filter { it.isDigit() }.take(OtpLength)
