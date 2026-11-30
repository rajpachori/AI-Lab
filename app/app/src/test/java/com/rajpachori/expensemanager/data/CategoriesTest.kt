package com.rajpachori.expensemanager.data

import org.junit.Assert.assertEquals
import org.junit.Test

class CategoriesTest {

    @Test
    fun `contains the 28 categories plus uncategorized`() {
        assertEquals(29, Categories.all.size)
        assertEquals(Categories.Uncategorized, Categories.all.last())
        assertEquals(Categories.Income, Categories.all.first { it.name == "Income" })
    }

    @Test
    fun `is alphabetical before uncategorized`() {
        val names = Categories.all.dropLast(1).map { it.name }
        assertEquals(names.sorted(), names)
    }

    @Test
    fun `ids and names are unique`() {
        assertEquals(Categories.all.size, Categories.all.map { it.id }.toSet().size)
        assertEquals(Categories.all.size, Categories.all.map { it.name.lowercase() }.toSet().size)
    }

    @Test
    fun `retired names resolve to dining and learning`() {
        assertEquals(Categories.Dining, Categories.byName("Food"))
        assertEquals(Categories.Learning, Categories.byName("Education"))
        assertEquals(Categories.Dining, Categories.byName("dining"))
        assertEquals(Categories.PersonalCare, Categories.byName("PERSONAL CARE"))
    }
}
