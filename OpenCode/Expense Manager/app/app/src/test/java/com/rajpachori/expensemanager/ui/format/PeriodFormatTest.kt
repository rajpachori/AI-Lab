package com.rajpachori.expensemanager.ui.format

import com.rajpachori.expensemanager.model.PeriodSelection
import org.junit.Assert.assertEquals
import org.junit.Test

class PeriodFormatTest {

    @Test
    fun `all time label matches the list subtitle style`() {
        assertEquals("All Time", periodLabel(PeriodSelection.All))
    }

    @Test
    fun `year label is just the year`() {
        assertEquals("2026", periodLabel(PeriodSelection.year(2026)))
    }

    @Test
    fun `month label puts the short month before the year`() {
        assertEquals("Jun 2026", periodLabel(PeriodSelection.month(2026, 6)))
        assertEquals("Dec 2025", periodLabel(PeriodSelection.month(2025, 12)))
    }
}
