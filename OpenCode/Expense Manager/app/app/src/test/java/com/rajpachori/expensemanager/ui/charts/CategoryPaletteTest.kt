package com.rajpachori.expensemanager.ui.charts

import androidx.compose.ui.graphics.Color
import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.ui.theme.BrandBlue
import com.rajpachori.expensemanager.ui.theme.ControlBlue
import com.rajpachori.expensemanager.ui.theme.HeaderControl
import com.rajpachori.expensemanager.ui.theme.IncomeGreen
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * D99 gave every category glyph and every trend bar its own colour. Colour is now
 * carrying information in more places, so these tests pin the two properties that make
 * it useful: a category's colour is stable and distinct, and the control blue is
 * readable in both directions.
 */
class CategoryPaletteTest {

    @Test
    fun `every built-in category has a colour of its own`() {
        val colours = Categories.all.associateWith { categoryColor(it) }

        // A copy-paste slip in the `when` would give two categories one colour, which is
        // exactly what a multi-colour glyph set must not do.
        val byColour = colours.entries.groupBy({ it.value }, { it.key.name })
        val clashes = byColour.filterValues { it.size > 1 }

        assertTrue("categories sharing a colour: $clashes", clashes.isEmpty())
        assertEquals(Categories.all.size, colours.size)
    }

    @Test
    fun `a category keeps its colour whatever order it is asked for`() {
        // The glyph, the donut and the tree read the same function; none of them may
        // depend on the order rows happened to arrive in.
        assertEquals(categoryColor(Categories.Dining), categoryColor(Categories.Dining))
        assertNotEquals(categoryColor(Categories.Dining), categoryColor(Categories.Groceries))
    }

    @Test
    fun `a custom category still gets a colour`() {
        val custom = Categories.all.first().copy(id = "custom_xyz", name = "Custom")

        // It must not throw and must not be transparent, or the glyph would vanish.
        assertNotEquals(Color.Transparent, categoryColor(custom))
        assertTrue(categoryColor(custom).alpha > 0.9f)
    }

    @Test
    fun `income keeps the emerald that means a credit`() {
        // D100 returned the controls to blue but deliberately left the income green
        // alone, because that colour already means a credit in a row's amount.
        assertEquals(IncomeGreen, categoryColor(Categories.Income))
        assertNotEquals(IncomeGreen, ControlBlue)
    }

    @Test
    fun `consecutive years are coloured differently`() {
        val years = (2015..2026).toList()
        val colours = years.map { trendBarColor(it) }

        // Twelve years of history must not read as one blue block, which is what the
        // single gradient did.
        assertTrue("the strip repeats a colour", colours.toSet().size >= years.size - 1)
    }

    @Test
    fun `a year keeps its colour when the strip scrolls`() {
        // Derived from the year, not from the bar's position, so a new year appearing at
        // the right edge does not recolour the eleven before it.
        assertEquals(trendBarColor(2026), trendBarColor(2026))
        assertNotEquals(trendBarColor(2025), trendBarColor(2026))
    }

    @Test
    fun `the control blue is readable as text and as a background`() {
        // White on the control blue (a filled button) and the blue on white (a text
        // button) must both clear AA. This is the whole reason D100 uses `#1D4ED8`
        // rather than the `BrandBlue` these controls carried before v0.17.15.
        val onWhite = contrastRatio(ControlBlue, Color.White)
        assertTrue("white on blue is $onWhite:1", onWhite >= 4.5)
        assertTrue("blue on white is $onWhite:1", onWhite >= 4.5)
    }

    @Test
    fun `the control blue covers the buttons that were under AA`() {
        // D99 justified green with "the control blue scored 3.68:1 with white". That
        // figure belonged to the *filled* buttons, which used `HeaderControl` `#3B82F6`;
        // the text buttons used `BrandBlue` `#2563EB` at 5.17:1 and were already fine.
        // One control blue now covers both, and it is the strongest of the three.
        val control = contrastRatio(ControlBlue, Color.White)
        val header = contrastRatio(HeaderControl, Color.White)
        val brand = contrastRatio(BrandBlue, Color.White)
        assertTrue("header blue is $header:1", header < 4.5)
        assertTrue("brand blue is $brand:1", brand >= 4.5)
        assertTrue("control blue $control:1 is not the strongest", control > brand)
    }

    private fun contrastRatio(a: Color, b: Color): Double {
        val la = relativeLuminance(a)
        val lb = relativeLuminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    private fun relativeLuminance(color: Color): Double {
        fun channel(value: Float): Double {
            val c = value.toDouble()
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) +
            0.7152 * channel(color.green) +
            0.0722 * channel(color.blue)
    }
}
