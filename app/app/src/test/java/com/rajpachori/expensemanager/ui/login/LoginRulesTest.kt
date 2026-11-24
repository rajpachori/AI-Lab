package com.rajpachori.expensemanager.ui.login

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LoginRulesTest {

    @Test
    fun `mobile is required`() {
        assertEquals("Enter your mobile number", mobileError(""))
    }

    @Test
    fun `mobile must be ten digits`() {
        assertEquals("Enter a 10-digit mobile number", mobileError("987654321"))
        assertEquals("Enter a 10-digit mobile number", mobileError("98765432101"))
    }

    @Test
    fun `indian mobiles start with six to nine`() {
        assertEquals("Indian mobile numbers start with 6, 7, 8 or 9", mobileError("5876543210"))
        assertNull(mobileError("6876543210"))
        assertNull(mobileError("9876543210"))
    }

    @Test
    fun `otp is required and six digits`() {
        assertEquals("Enter the 6-digit OTP", otpError(""))
        assertEquals("The OTP is 6 digits", otpError("12345"))
    }

    @Test
    fun `wrong otp is rejected`() {
        assertEquals("That code is not correct. Try again.", otpError("000000"))
        assertNull(otpError(DebugOtp))
    }

    @Test
    fun `sanitizers drop non digits and cap length`() {
        assertEquals("9876543210", sanitizeMobile("+91 98765-43210"))
        assertEquals("9876543210", sanitizeMobile("09876543210"))
        assertEquals("9876543210", sanitizeMobile("9876543210999"))
        assertEquals("123456", sanitizeOtp("12 34 56 78"))
    }
}
