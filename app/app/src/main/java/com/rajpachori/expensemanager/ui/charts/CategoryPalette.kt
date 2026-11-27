package com.rajpachori.expensemanager.ui.charts

import androidx.compose.ui.graphics.Color
import com.rajpachori.expensemanager.model.Category
import com.rajpachori.expensemanager.ui.theme.ChartAmber
import com.rajpachori.expensemanager.ui.theme.ChartBlue
import com.rajpachori.expensemanager.ui.theme.ChartCyan
import com.rajpachori.expensemanager.ui.theme.ChartGreen
import com.rajpachori.expensemanager.ui.theme.ChartIndigo
import com.rajpachori.expensemanager.ui.theme.ChartOrange
import com.rajpachori.expensemanager.ui.theme.ChartPink
import com.rajpachori.expensemanager.ui.theme.ChartRose
import com.rajpachori.expensemanager.ui.theme.ChartSlate
import com.rajpachori.expensemanager.ui.theme.ChartTeal
import com.rajpachori.expensemanager.ui.theme.ChartViolet
import kotlin.math.absoluteValue

private val chartPalette = listOf(
    ChartBlue,
    ChartTeal,
    ChartAmber,
    ChartViolet,
    ChartRose,
    ChartGreen,
    ChartIndigo,
    ChartCyan,
    ChartOrange,
    ChartPink,
)

/** Stable colour per built-in category; custom categories cycle through the palette. */
fun categoryColor(category: Category): Color = when (category.iconKey) {
    "health" -> ChartTeal
    "groceries" -> ChartGreen
    "food" -> ChartAmber
    "transport" -> ChartBlue
    "shopping" -> ChartViolet
    "bills" -> ChartRose
    "rent" -> ChartIndigo
    "entertainment" -> ChartPink
    "education" -> ChartCyan
    "travel" -> ChartOrange
    "transfers" -> ChartSlate
    "uncategorized" -> ChartSlate
    else -> chartPalette[category.id.hashCode().absoluteValue % chartPalette.size]
}
