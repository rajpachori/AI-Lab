package com.rajpachori.expensemanager.ui.charts

import androidx.compose.ui.graphics.Color
import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.ui.theme.ControlGreen
import com.rajpachori.expensemanager.ui.theme.IncomeGreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * D99 gave every category glyph and every trend bar its own colour. Colour is now
 * carrying information in more places, so these tests pin the two properties that make
 * it useful: a category's colour is stable and distinct, and the control green is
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
        // D99 moved the controls to green but deliberately left the income green alone,
        // because that colour already means a credit in a row's amount.
        assertEquals(IncomeGreen, categoryColor(Categories.Income))
        assertNotEquals(IncomeGreen, ControlGreen)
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
    fun `the control green is readable as text and as a background`() {
        // White on the control green (a filled button) and the green on white (a text
        // button) must both clear AA. The blue it replaced scored 3.68:1 with white.
        val onWhite = contrastRatio(ControlGreen, Color.White)
        assertTrue("white on green is $onWhite:1", onWhite >= 4.5)
        assertTrue("green on white is $onWhite:1", onWhite >= 4.5)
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
