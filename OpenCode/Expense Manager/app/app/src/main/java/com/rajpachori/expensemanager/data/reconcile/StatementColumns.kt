package com.rajpachori.expensemanager.data.reconcile

import java.math.RoundingMode
import java.util.Locale

/**
 * Rebuilds table rows from positioned words.
 *
 * The HDFC parsers could assume one text line is one transaction. The ICICI layouts cannot
 * (D86): a row's narration wraps *above and below* the line that carries its date and
 * amounts, so a row has to be rebuilt from vertical bands rather than from text lines, and
 * columns have to be found by x rather than by character offset.
 */
object StatementColumns {

    /** Words within this many points of each other share a line. */
    private const val BAND_TOLERANCE = 3f

    /** A printed money cell: `1,53,191.67`, `348.80`, `10.00`. */
    val moneyPattern = Regex("""^[\d,]+\.\d{2}$""")

    fun bands(
        words: List<StatementWord>,
        tolerance: Float = BAND_TOLERANCE,
    ): List<List<StatementWord>> {
        if (words.isEmpty()) return emptyList()
        val sorted = words.sortedBy { it.top }
        val bands = mutableListOf<MutableList<StatementWord>>()
        var current = mutableListOf<StatementWord>()
        var anchor = sorted.first().top
        sorted.forEach { word ->
            if (kotlin.math.abs(word.top - anchor) > tolerance && current.isNotEmpty()) {
                bands += current
                current = mutableListOf()
                anchor = word.top
            }
            current += word
        }
        if (current.isNotEmpty()) bands += current
        return bands.map { it.sortedBy { word -> word.x0 } }
    }

    fun text(band: List<StatementWord>): String =
        band.joinToString(" ") { it.text }.replace(Regex("\\s+"), " ").trim()

    /**
     * Page text rebuilt band by band. Joining the raw words instead interleaves columns that
     * share a height, which broke the period and account-header patterns.
     */
    fun textOf(bands: List<List<StatementWord>>): String = bands.joinToString("\n") { text(it) }

    fun wordsIn(band: List<StatementWord>, fromX: Float, toX: Float): List<StatementWord> =
        band.filter { it.x0 >= fromX && it.x0 < toX }

    fun textIn(band: List<StatementWord>, fromX: Float, toX: Float): String =
        wordsIn(band, fromX, toX).joinToString(" ") { it.text }
            .replace(Regex("\\s+"), " ")
            .trim()

    /** Money cells right of [fromX], left to right. */
    fun moneyIn(band: List<StatementWord>, fromX: Float): List<StatementWord> =
        band.filter { it.x0 >= fromX && moneyPattern.matches(it.text) }

    fun toMinor(text: String): Long? = text
        .replace(",", "")
        .toBigDecimalOrNull()
        ?.movePointRight(2)
        ?.setScale(0, RoundingMode.HALF_UP)
        ?.toLong()

    fun containsAny(text: String, vararg needles: String): Boolean {
        val lower = text.lowercase(Locale.ROOT)
        return needles.any { lower.contains(it) }
    }

    fun containsAll(text: String, vararg needles: String): Boolean {
        val lower = text.lowercase(Locale.ROOT)
        return needles.all { lower.contains(it) }
    }
}
