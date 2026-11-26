package com.rajpachori.expensemanager.data.export

import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Transaction
import com.rajpachori.expensemanager.ui.format.formatAmountPlain
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.floor

/**
 * A small, dependency-free PDF 1.4 writer. It lays out a landscape A4 table with the
 * built-in Helvetica fonts, paginates long lists, and draws a net-total row. Being pure
 * Kotlin (no android.graphics) keeps it unit-testable.
 *
 * The PDF uses "Rs" instead of the rupee glyph because the standard PDF fonts are
 * WinAnsi and do not contain U+20B9.
 */
object PdfExporter {

    private const val PAGE_WIDTH = 842f
    private const val PAGE_HEIGHT = 595f
    private const val MARGIN = 36f
    private const val TITLE_Y = 556f
    private const val SUBTITLE_Y = 538f
    private const val GENERATED_Y = 523f
    private const val TABLE_TOP = 500f
    private const val TABLE_HEADER_HEIGHT = 20f
    private const val ROW_HEIGHT = 17f
    private const val FOOTER_Y = 26f
    private const val ROWS_PER_PAGE = 22

    private val columns = floatArrayOf(36f, 100f, 250f, 370f, 450f, 505f, 585f, 806f)
    private val headers = listOf("Date", "Merchant", "Description", "Category", "Direction", "Amount", "Notes")

    private val dateFormat = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale("en", "IN"))
    private val generatedFormat = DateTimeFormatter.ofPattern("dd MMM yyyy, h:mm a", Locale("en", "IN"))

    fun write(
        rows: List<Transaction>,
        subtitle: String,
        generatedAt: Instant = Instant.now(),
    ): ByteArray {
        val chunks = if (rows.isEmpty()) listOf(emptyList()) else rows.chunked(ROWS_PER_PAGE)
        val pages = chunks.mapIndexed { index, chunk ->
            pageContent(
                rows = chunk,
                pageNumber = index + 1,
                pageCount = chunks.size,
                subtitle = subtitle,
                generatedAt = generatedAt,
                showTotal = index == chunks.lastIndex,
            )
        }
        return assemble(pages)
    }

    private fun pageContent(
        rows: List<Transaction>,
        pageNumber: Int,
        pageCount: Int,
        subtitle: String,
        generatedAt: Instant,
        showTotal: Boolean,
    ): String = buildString {
        append("q\n")

        // Title block
        text(14f, bold = true, x = MARGIN, y = TITLE_Y, value = "Expense Manager")
        text(9.5f, x = MARGIN, y = SUBTITLE_Y, value = subtitle)
        text(
            7.5f,
            x = MARGIN,
            y = GENERATED_Y,
            value = "Generated " + generatedFormat.format(generatedAt.atZone(AppZone)),
            gray = 0.45f,
        )

        // Table header
        fill(0.04f, 0.40f, 1.0f, MARGIN, TABLE_TOP, PAGE_WIDTH - MARGIN * 2, TABLE_HEADER_HEIGHT)
        headers.forEachIndexed { index, header ->
            text(8.5f, bold = true, x = columns[index] + 3f, y = TABLE_TOP + 14f, value = header, white = true)
        }

        var y = TABLE_TOP - ROW_HEIGHT
        rows.forEachIndexed { index, row ->
            if (index % 2 == 1) {
                fill(0.965f, 0.973f, 1.0f, MARGIN, y, PAGE_WIDTH - MARGIN * 2, ROW_HEIGHT)
            }
            val baseline = y + 5f
            text(8f, x = columns[0] + 3f, y = baseline, value = TransactionExports.date(row))
            text(8f, x = columns[1] + 3f, y = baseline, value = fit(row.merchant, columns[1], columns[2] - 6f, 8f))
            text(
                8f,
                x = columns[2] + 3f,
                y = baseline,
                value = fit(row.description.orEmpty(), columns[2], columns[3] - 6f, 8f),
            )
            text(8f, x = columns[3] + 3f, y = baseline, value = fit(row.category.name, columns[3], columns[4] - 6f, 8f))
            text(
                8f,
                x = columns[4] + 3f,
                y = baseline,
                value = fit(TransactionExports.directionLabel(row), columns[4], columns[5] - 6f, 8f),
            )
            rightText(
                8f,
                x = columns[6] - 4f,
                y = baseline,
                value = "Rs " + formatAmountPlain(row.amountMinor),
            )
            text(
                8f,
                x = columns[6] + 3f,
                y = baseline,
                value = fit(row.notes, columns[6], columns[7] - 6f, 8f),
            )
            y -= ROW_HEIGHT
        }

        if (showTotal) {
            fill(0.86f, 0.92f, 0.99f, MARGIN, y, PAGE_WIDTH - MARGIN * 2, ROW_HEIGHT + 2f)
            text(8.5f, bold = true, x = columns[2] + 3f, y = y + 5f, value = "Net total (expenses minus refunds)")
            rightText(
                8.5f,
                bold = true,
                x = columns[6] - 4f,
                y = y + 5f,
                value = "Rs " + formatAmountPlain(rows.sumOf { it.contributionMinor }),
            )
        }

        // Footer
        line(0.85f, MARGIN, 38f, PAGE_WIDTH - MARGIN)
        text(
            7.5f,
            x = MARGIN,
            y = FOOTER_Y,
            value = "Page $pageNumber of $pageCount",
            gray = 0.45f,
        )
        rightText(
            7.5f,
            x = PAGE_WIDTH - MARGIN,
            y = FOOTER_Y,
            value = "Expense Manager",
            gray = 0.45f,
        )

        append("Q\n")
    }

    private fun fit(value: String, startX: Float, width: Float, size: Float): String {
        val cleaned = TransactionExports.clean(value)
        val maxChars = floor(width / (size * 0.5f)).toInt().coerceAtLeast(1)
        if (cleaned.length <= maxChars) return cleaned
        if (maxChars <= 3) return cleaned.take(maxChars)
        return cleaned.take(maxChars - 3) + "..."
    }

    private fun StringBuilder.text(
        size: Float,
        x: Float,
        y: Float,
        value: String,
        bold: Boolean = false,
        white: Boolean = false,
        gray: Float? = null,
    ) {
        if (value.isEmpty()) return
        if (white) {
            append("1 1 1 rg\n")
        } else if (gray != null) {
            append("$gray $gray $gray rg\n")
        } else {
            append("0.10 0.12 0.16 rg\n")
        }
        append("BT /${if (bold) "F2" else "F1"} $size Tf 1 0 0 1 ${x.fmt()} ${y.fmt()} Tm (")
        append(escape(value))
        append(") Tj ET\n")
    }

    private fun StringBuilder.rightText(
        size: Float,
        x: Float,
        y: Float,
        value: String,
        bold: Boolean = false,
        gray: Float? = null,
    ) {
        val width = value.length * size * if (bold) 0.55f else 0.5f
        text(size, x = x - width, y = y, value = value, bold = bold, gray = gray)
    }

    private fun StringBuilder.fill(
        red: Float,
        green: Float,
        blue: Float,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
    ) {
        append("$red $green $blue rg\n")
        append("${x.fmt()} ${y.fmt()} ${width.fmt()} ${height.fmt()} re f\n")
    }

    private fun StringBuilder.line(
        gray: Float,
        x: Float,
        y: Float,
        endX: Float,
    ) {
        append("$gray $gray $gray RG 0.5 w\n")
        append("${x.fmt()} ${y.fmt()} m ${endX.fmt()} ${y.fmt()} l S\n")
    }

    private fun escape(value: String): String = buildString(value.length + 8) {
        value.forEach { char ->
            when {
                char == '\\' -> append("\\\\")
                char == '(' -> append("\\(")
                char == ')' -> append("\\)")
                char.code in 32..126 || char.code in 160..255 -> append(char)
                char == '\u20B9' -> append("Rs")
                else -> append('?')
            }
        }
    }

    private fun Float.fmt(): String =
        if (this == toLong().toFloat()) toLong().toString() else String.format(Locale.ROOT, "%.2f", this)

    private fun assemble(pages: List<String>): ByteArray {
        val objects = mutableListOf<String>()
        val kids = pages.indices.map { "${5 + it * 2} 0 R" }.joinToString(" ")

        objects += "<< /Type /Catalog /Pages 2 0 R >>"
        objects += "<< /Type /Pages /Kids [$kids] /Count ${pages.size} >>"
        objects += "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>"
        objects += "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>"

        pages.forEachIndexed { index, content ->
            val pageObject = 5 + index * 2
            val contentObject = pageObject + 1
            objects += "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 ${PAGE_WIDTH.toInt()} ${PAGE_HEIGHT.toInt()}] " +
                "/Resources << /Font << /F1 3 0 R /F2 4 0 R >> >> /Contents $contentObject 0 R >>"
            val bytes = content.toByteArray(Charsets.ISO_8859_1)
            objects += "<< /Length ${bytes.size} >>\nstream\n$content\nendstream"
        }

        val out = ByteArrayOutputStream()
        fun write(text: String) = out.write(text.toByteArray(Charsets.ISO_8859_1))

        write("%PDF-1.4\n")
        write("%\u00E2\u00E3\u00CF\u00D3\n")

        val offsets = IntArray(objects.size + 1)
        objects.forEachIndexed { index, body ->
            offsets[index + 1] = out.size()
            write("${index + 1} 0 obj\n$body\nendobj\n")
        }

        val xrefOffset = out.size()
        write("xref\n0 ${objects.size + 1}\n")
        write("0000000000 65535 f \n")
        for (index in 1..objects.size) {
            write(String.format(Locale.ROOT, "%010d 00000 n \n", offsets[index]))
        }
        write("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xrefOffset\n%%EOF\n")
        return out.toByteArray()
    }
}
