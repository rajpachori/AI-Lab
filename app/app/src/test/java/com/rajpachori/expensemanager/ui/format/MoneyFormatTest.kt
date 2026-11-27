package com.rajpachori.expensemanager.ui.format

import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyFormatTest {

    @Test
    fun `formats mockup totals with indian grouping`() {
        assertEquals("₹8,92,145", formatInr(89_214_500))
        assertEquals("₹4,91,320", formatInr(49_132_000))
        assertEquals("₹4,00,825", formatInr(40_082_500))
        assertEquals("₹1,31,963", formatInr(13_196_300))
    }

    @Test
    fun `formats small amounts without separators`() {
        assertEquals("₹0", formatInr(0))
        assertEquals("₹499", formatInr(49_900))
        assertEquals("₹60,000", formatInr(6_000_000))
    }

    @Test
    fun `shows paise only when present`() {
        assertEquals("₹1,234.56", formatInr(123_456))
        assertEquals("₹1,234.50", formatInr(123_450))
        assertEquals("₹1,234", formatInr(123_400))
    }

    @Test
    fun `keeps the sign for negative amounts`() {
        assertEquals("-₹20,000", formatInr(-2_000_000))
    }

    @Test
    fun `groups boundaries correctly`() {
        assertEquals("999", groupIndian(999))
        assertEquals("1,000", groupIndian(1_000))
        assertEquals("10,000", groupIndian(10_000))
        assertEquals("1,00,000", groupIndian(100_000))
        assertEquals("10,00,000", groupIndian(1_000_000))
        assertEquals("10,00,00,00,000", groupIndian(10_000_000_000))
    }

    @Test
    fun `plain amount always has two decimals and no symbol`() {
        assertEquals("1,299.00", formatAmountPlain(129_900))
        assertEquals("0.50", formatAmountPlain(50))
        assertEquals("-20,000.00", formatAmountPlain(-2_000_000))
    }

    @Test
    fun `whole rupee totals drop paise and the symbol`() {
        assertEquals("1,386", formatWholeRupees(138_570))
        assertEquals("501", formatWholeRupees(50_050))
        assertEquals("0", formatWholeRupees(49))
        assertEquals("-1,386", formatWholeRupees(-138_570))
    }

    @Test
    fun `parses amounts typed with commas or the rupee sign`() {
        assertEquals(129_900L, parseAmountInput("1299"))
        assertEquals(129_900L, parseAmountInput("1,299"))
        assertEquals(129_950L, parseAmountInput("₹1,299.50"))
        assertEquals(50L, parseAmountInput("0.50"))
        assertEquals(null, parseAmountInput(""))
        assertEquals(null, parseAmountInput("abc"))
    }
}
