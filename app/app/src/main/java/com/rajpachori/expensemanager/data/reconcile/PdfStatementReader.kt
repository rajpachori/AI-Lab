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
            val buffer = StringBuilder()
            var x0 = 0f
            var x1 = 0f
            var top = 0f

            fun flush() {
                if (buffer.isNotEmpty()) {
                    words += StatementWord(buffer.toString(), x0, x1, top)
                    buffer.clear()
                }
            }

            textPositions.forEach { position ->
                val character = position.unicode
                if (character.isBlank()) {
                    flush()
                } else {
                    if (buffer.isEmpty()) {
                        x0 = position.xDirAdj
                        top = position.yDirAdj
                    }
                    buffer.append(character)
                    x1 = position.xDirAdj + position.widthDirAdj
                }
            }
            flush()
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
