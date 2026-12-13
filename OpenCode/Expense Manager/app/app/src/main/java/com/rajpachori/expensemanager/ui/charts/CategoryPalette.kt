package com.rajpachori.expensemanager.ui.charts

import androidx.compose.ui.graphics.Color
import com.rajpachori.expensemanager.model.Category
import com.rajpachori.expensemanager.ui.theme.ChartAmber
import com.rajpachori.expensemanager.ui.theme.ChartApricot
import com.rajpachori.expensemanager.ui.theme.ChartAqua
import com.rajpachori.expensemanager.ui.theme.ChartBlue
import com.rajpachori.expensemanager.ui.theme.ChartBrick
import com.rajpachori.expensemanager.ui.theme.ChartCoral
import com.rajpachori.expensemanager.ui.theme.ChartCyan
import com.rajpachori.expensemanager.ui.theme.ChartForest
import com.rajpachori.expensemanager.ui.theme.ChartGold
import com.rajpachori.expensemanager.ui.theme.ChartGreen
import com.rajpachori.expensemanager.ui.theme.ChartIndigo
import com.rajpachori.expensemanager.ui.theme.ChartLime
import com.rajpachori.expensemanager.ui.theme.ChartMagenta
import com.rajpachori.expensemanager.ui.theme.ChartMint
import com.rajpachori.expensemanager.ui.theme.ChartNavy
import com.rajpachori.expensemanager.ui.theme.ChartOlive
import com.rajpachori.expensemanager.ui.theme.ChartOrange
import com.rajpachori.expensemanager.ui.theme.ChartPeriwinkle
import com.rajpachori.expensemanager.ui.theme.ChartPink
import com.rajpachori.expensemanager.ui.theme.ChartPlum
import com.rajpachori.expensemanager.ui.theme.ChartRose
import com.rajpachori.expensemanager.ui.theme.ChartRust
import com.rajpachori.expensemanager.ui.theme.ChartSand
import com.rajpachori.expensemanager.ui.theme.ChartSky
import com.rajpachori.expensemanager.ui.theme.ChartSlate
import com.rajpachori.expensemanager.ui.theme.ChartSteel
import com.rajpachori.expensemanager.ui.theme.ChartTeal
import com.rajpachori.expensemanager.ui.theme.ChartViolet
import com.rajpachori.expensemanager.ui.theme.IncomeGreen
import kotlin.math.absoluteValue

private val chartPalette = listOf(
    ChartBlue, ChartTeal, ChartAmber, ChartViolet, ChartRose, ChartGreen,
    ChartIndigo, ChartCyan, ChartOrange, ChartPink, ChartMint, ChartSky,
    ChartNavy, ChartCoral, ChartPlum, ChartOlive, ChartGold, ChartSteel,
    ChartMagenta, ChartForest, ChartSand, ChartBrick, ChartAqua,
    ChartPeriwinkle, ChartApricot, ChartLime, ChartSlate, ChartRust, IncomeGreen,
)

/** Stable colour per built-in category; custom categories cycle through the palette. */
fun categoryColor(category: Category): Color = when (category.iconKey) {
    "bills" -> ChartRose
    "business" -> ChartNavy
    "charity" -> ChartCoral
    "dining" -> ChartAmber
    "entertainment" -> ChartPink
    "gifts" -> ChartMagenta
    "groceries" -> ChartGreen
    "health" -> ChartTeal
    "household" -> ChartOlive
    "income" -> IncomeGreen
    "insurance" -> ChartSteel
    "interior" -> ChartSand
    "investment" -> ChartForest
    "kids" -> ChartApricot
    "learning" -> ChartCyan
    "loan" -> ChartBrick
    "maintenance" -> ChartRust
    "others" -> ChartSky
    "personal_care" -> ChartPlum
    "refund" -> ChartAqua
    "rent" -> ChartIndigo
    "shopping" -> ChartViolet
    "transfers" -> ChartPeriwinkle
    "transport" -> ChartBlue
    "travel" -> ChartOrange
    "vehicle" -> ChartMint
    "wages" -> ChartGold
    "withdrawals" -> ChartLime
    "uncategorized" -> ChartSlate
    else -> chartPalette[category.id.hashCode().absoluteValue % chartPalette.size]
}

/**
 * The colour of one year's bar in the spending strip.
 *
 * Derived from the year rather than from the bar's position, so a year keeps its colour
 * when the strip scrolls a new year in or the list is filtered, and the chart needs no
 * second colour list: it indexes the same 28-colour palette the donut uses (D54).
 */
fun trendBarColor(year: Int): Color =
    chartPalette[Math.floorMod(year, chartPalette.size)]
