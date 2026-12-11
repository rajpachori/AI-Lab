package com.rajpachori.expensemanager.data.reconcile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The word geometry the parsers depend on (D94).
 *
 * Extraction order is not visual order, and this is where that became a user-visible bug: the
 * SBI savings statement prints its account header as `CIF Number : 80324478440`, the label left
 * of a colon. Emitted colon-first, the old box took its left edge from the colon and its right
 * edge from the last character of `CIF`, so the box inverted and the word sorted to the wrong
 * side of `Number`. The detector then saw no `cif number`, claimed no parser, and the statement
 * was reported unsupported.
 */
class PdfStatementReaderTest {

    private fun glyph(text: String, x: Float, width: Float = 7f, top: Float = 266.3f) =
        PdfStatementReader.Glyph(character = text, x = x, width = width, top = top)

    @Test
    fun `a word's box covers all of its characters`() {
        // The colon is printed to the right of the label but emitted first, exactly as the
        // real statement produced ":CIF".
        val words = PdfStatementReader.wordsOf(
            listOf(glyph(":", 442f, 3.1f), glyph("C", 348f), glyph("I", 355f), glyph("F", 362f)),
        )

        assertEquals(1, words.size)
        assertEquals(":CIF", words[0].text)
        assertEquals(348f, words[0].x0, 0.01f)
        assertEquals(445.1f, words[0].x1, 0.01f)
    }

    @Test
    fun `a glued label still sorts in front of the word to its right`() {
        val words = PdfStatementReader.wordsOf(
            listOf(
                glyph(":", 442f, 3.1f),
                glyph("C", 348f),
                glyph("I", 355f),
                glyph("F", 362f),
                glyph(" ", 402f, 4.6f),
                glyph("N", 366.9f),
                glyph("u", 373f),
                glyph("m", 380f),
            ),
        ).sortedBy { it.x0 }

        // Band text is built in x order, so the label has to come first for "cif number" to
        // exist at all.
        assertEquals(listOf(":CIF", "Num"), words.map { it.text })
        assertTrue(words.joinToString(" ") { it.text }.lowercase().contains("cif"))
    }

    @Test
    fun `a blank character separates words`() {
        val words = PdfStatementReader.wordsOf(
            listOf(
                glyph("N", 10f),
                glyph("o", 17f),
                glyph(" ", 24f, 4.6f),
                glyph("1", 30f),
            ),
        )

        assertEquals(listOf("No", "1"), words.map { it.text })
        assertEquals(10f, words[0].x0, 0.01f)
        assertEquals(24f, words[0].x1, 0.01f)
        assertEquals(30f, words[1].x0, 0.01f)
    }

    @Test
    fun `the baseline comes from the first character of the word`() {
        val words = PdfStatementReader.wordsOf(
            listOf(glyph("A", 10f, top = 266.3f), glyph("B", 17f, top = 266.0f)),
        )

        assertEquals(1, words.size)
        assertEquals(266.3f, words[0].top, 0.01f)
    }

    @Test
    fun `an empty position list yields no words`() {
        assertTrue(PdfStatementReader.wordsOf(emptyList()).isEmpty())
    }
}
