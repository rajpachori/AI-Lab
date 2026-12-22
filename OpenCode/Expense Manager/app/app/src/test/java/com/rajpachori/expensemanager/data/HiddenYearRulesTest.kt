package com.rajpachori.expensemanager.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure year-visibility rules for the "Hide years from Home roll-ups" cycle
 * (HIDE-01..HIDE-15, D129, Q7/Q9).
 */
class HiddenYearRulesTest {

    @Test
    fun `visible years drop hidden ones and stay newest first`() {
        assertEquals(
            listOf(2026, 2024),
            HiddenYearRules.visibleYears(listOf(2026, 2025, 2024), setOf(2025))
        )
    }

    @Test
    fun `repeated stored years are listed once`() {
        assertEquals(listOf(2026), HiddenYearRules.visibleYears(listOf(2026, 2026), emptySet()))
    }

    @Test
    fun `a year can be hidden while another visible year remains`() {
        assertTrue(HiddenYearRules.canHide(2025, listOf(2026, 2025), emptySet()))
        assertEquals(setOf(2025), HiddenYearRules.hide(2025, listOf(2026, 2025), emptySet()))
    }

    @Test
    fun `hiding the last visible year is refused`() {
        assertFalse(HiddenYearRules.canHide(2026, listOf(2026, 2025), setOf(2025)))
        assertNull(HiddenYearRules.hide(2026, listOf(2026, 2025), setOf(2025)))
    }

    @Test
    fun `a hidden or unstored year cannot be hidden`() {
        assertFalse(HiddenYearRules.canHide(2025, listOf(2026, 2025), setOf(2025)))
        assertFalse(HiddenYearRules.canHide(2020, listOf(2026, 2025), emptySet()))
        assertNull(HiddenYearRules.hide(2020, listOf(2026, 2025), emptySet()))
    }

    @Test
    fun `hiding keeps the hidden entries it already had`() {
        assertEquals(
            setOf(2024, 2025),
            HiddenYearRules.hide(2025, listOf(2026, 2025, 2024), setOf(2024))
        )
    }

    @Test
    fun `unhiding removes only the requested year`() {
        assertEquals(setOf(2024), HiddenYearRules.unhide(2025, setOf(2025, 2024)))
    }

    @Test
    fun `hidden rows list only hidden years that still have transactions`() {
        assertEquals(
            listOf(2024),
            HiddenYearRules.hiddenWithTransactions(setOf(2025, 2024), listOf(2026, 2024))
        )
    }

    @Test
    fun `hidden entries without transactions stay stored but are not listed`() {
        // Q7: the entry is retained, so a later import into 2022 stays hidden.
        val hidden = setOf(2022)
        assertTrue(HiddenYearRules.hiddenWithTransactions(hidden, listOf(2026)).isEmpty())

        assertEquals(
            listOf(2022),
            HiddenYearRules.hiddenWithTransactions(hidden, listOf(2026, 2022))
        )
        assertFalse(2022 in HiddenYearRules.visibleYears(listOf(2026, 2022), hidden))
    }

    @Test
    fun `zero visible years keep the hidden set unchanged`() {
        // Q9: the guard only refuses a Hide action; data changes never auto-unhide.
        val hidden = setOf(2026)
        assertTrue(HiddenYearRules.visibleYears(listOf(2026), hidden).isEmpty())
        assertNull(HiddenYearRules.hide(2026, listOf(2026, 2025), hidden))
    }
}
