package com.rajpachori.expensemanager.data.reconcile

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition

/**
 * Extracts positioned words and text lines from a statement PDF. PdfBox is initialised
 * once per process; encrypted PDFs fail with a readable message instead of prompting.
 */
object PdfStatementReader {

    class EncryptedPdfException : Exception("This PDF is password-protected. Unlock it before importing.")

    /** One character with the geometry PdfBox reports for it. */
    internal data class Glyph(
        val character: String,
        val x: Float,
        val width: Float,
        val top: Float,
    )

    /**
     * Rebuilds words from positioned characters, with a blank separating words.
     *
     * A word's box is the **extent** of its characters, not the first and last one seen. Taking
     * them in emission order inverted the box whenever a fragment was not emitted left to
     * right, and an inverted box sorts into the wrong column: the SBI savings header's `CIF`
     * arrived after its own colon, so the band read `Number :CIF` and the account header was
     * invisible to the detector (D94).
     */
    internal fun wordsOf(glyphs: List<Glyph>): List<StatementWord> {
        val words = mutableListOf<StatementWord>()
        val buffer = StringBuilder()
        var left = Float.MAX_VALUE
        var right = -Float.MAX_VALUE
        var baseline = 0f

        fun flush() {
            if (buffer.isEmpty()) return
            words += StatementWord(buffer.toString(), left, right, baseline)
            buffer.clear()
            left = Float.MAX_VALUE
            right = -Float.MAX_VALUE
        }

        glyphs.forEach { glyph ->
            if (glyph.character.isBlank()) {
                flush()
            } else {
                if (buffer.isEmpty()) baseline = glyph.top
                left = minOf(left, glyph.x)
                right = maxOf(right, glyph.x + glyph.width)
                buffer.append(glyph.character)
            }
        }
        flush()
        return words
    }

    fun read(context: Context, uri: Uri): List<StatementPage> {
        PDFBoxResourceLoader.init(context.applicationContext)
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Could not open the selected file.")
        input.use { stream ->
            val document = try {
                PDDocument.load(stream)
            } catch (error: InvalidPasswordException) {
                throw EncryptedPdfException()
            }
            document.use { doc ->
                if (doc.isEncrypted) throw EncryptedPdfException()
                val stripper = PositionedStripper()
                // Every parser here rebuilds table rows and columns from x and top, which is
                // only meaningful in **visual** order. PDFBox otherwise emits text in
                // content-stream order, and on the SBI savings statement that glues a label
                // to the colon printed to its right - "CIF" and "Account" arrived as ":CIF"
                // and ":Account" with their box inverted, so the account header was invisible
                // and the file was reported as an unsupported layout (D94).
                stripper.sortByPosition = true
                stripper.getText(doc)
                return stripper.pages
            }
        }
    }

    private class PositionedStripper : PDFTextStripper() {
        val pages = mutableListOf<StatementPage>()
        private var words = mutableListOf<StatementWord>()
        private var pageWidth = 0f

        override fun startPage(page: PDPage) {
            super.startPage(page)
            words = mutableListOf()
            pageWidth = page.cropBox.width
        }

        override fun endPage(page: PDPage) {
            super.endPage(page)
            pages += StatementPage(
                width = pageWidth,
                height = page.cropBox.height,
                lines = groupLines(words),
                words = words.toList(),
            )
        }

        override fun writeString(text: String, textPositions: MutableList<TextPosition>) {
            if (textPositions.isEmpty()) return
            words += wordsOf(
                textPositions.map { position ->
                    Glyph(
                        character = position.unicode ?: "",
                        x = position.xDirAdj,
                        width = position.widthDirAdj,
                        top = position.yDirAdj,
                    )
                },
            )
        }

        private fun groupLines(words: List<StatementWord>): List<String> {
            if (words.isEmpty()) return emptyList()
            val lines = mutableListOf<String>()
            val current = mutableListOf<StatementWord>()
            var anchor = words.first().top
            words.sortedBy { it.top }.forEach { word ->
                if (kotlin.math.abs(word.top - anchor) > 3f && current.isNotEmpty()) {
                    lines += current.sortedBy { it.x0 }.joinToString(" ") { it.text }
                    current.clear()
                    anchor = word.top
                }
                current += word
            }
            if (current.isNotEmpty()) {
                lines += current.sortedBy { it.x0 }.joinToString(" ") { it.text }
            }
            return lines
        }
    }
}
