package com.rajpachori.expensemanager.data.export

import com.rajpachori.expensemanager.model.Transaction
import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Writes a real `.xlsx` workbook with plain `java.util.zip`, so no Office library is
 * added to the APK. One sheet ("Transactions"), a frozen bold header, ten columns,
 * an auto-filter and an optional net-total row (expense outflow only).
 */
object XlsxWriter {

    private const val CONTENT_TYPES = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
        "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
        "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
        "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
        "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>" +
        "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" +
        "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>" +
        "</Types>"

    private const val ROOT_RELS = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
        "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
        "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>" +
        "</Relationships>"

    private const val WORKBOOK = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
        "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" " +
        "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">" +
        "<sheets><sheet name=\"Transactions\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>"

    private const val WORKBOOK_RELS = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
        "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
        "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>" +
        "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>" +
        "</Relationships>"

    private const val STYLES = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
        "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
        "<fonts count=\"2\"><font><sz val=\"11\"/><name val=\"Calibri\"/></font>" +
        "<font><b/><sz val=\"11\"/><name val=\"Calibri\"/></font></fonts>" +
        "<fills count=\"3\"><fill><patternFill patternType=\"none\"/></fill>" +
        "<fill><patternFill patternType=\"gray125\"/></fill>" +
        "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFDBEAFE\"/><bgColor indexed=\"64\"/></patternFill></fill></fills>" +
        "<borders count=\"1\"><border/></borders>" +
        "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
        "<cellXfs count=\"4\">" +
        "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>" +
        "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\"/>" +
        "<xf numFmtId=\"4\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/>" +
        "<xf numFmtId=\"4\" fontId=\"1\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyNumberFormat=\"1\"/>" +
        "</cellXfs></styleSheet>"

    fun write(
        rows: List<Transaction>,
        includeTotal: Boolean = true,
        accountLabel: TransactionExports.AccountLabel = { null },
    ): ByteArray {
        val sheet = buildSheet(rows, includeTotal, accountLabel)
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            zip.write(CONTENT_TYPES.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("_rels/.rels"))
            zip.write(ROOT_RELS.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("xl/workbook.xml"))
            zip.write(WORKBOOK.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("xl/_rels/workbook.xml.rels"))
            zip.write(WORKBOOK_RELS.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("xl/styles.xml"))
            zip.write(STYLES.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml"))
            zip.write(sheet.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        return out.toByteArray()
    }

    private fun buildSheet(
        rows: List<Transaction>,
        includeTotal: Boolean,
        accountLabel: TransactionExports.AccountLabel,
    ): String = buildString {
        val lastRow = rows.size + 1 + if (includeTotal) 1 else 0
        val filterLast = rows.size + 1 // exclude the total row from the filter
        append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
        append("<dimension ref=\"A1:J$lastRow\"/>")
        append("<sheetViews><sheetView workbookViewId=\"0\">")
        append("<pane ySplit=\"1\" topLeftCell=\"A2\" activePane=\"bottomLeft\" state=\"frozen\"/>")
        append("</sheetView></sheetViews>")
        append("<cols>")
        append("<col min=\"1\" max=\"1\" width=\"12\" customWidth=\"1\"/>")
        append("<col min=\"2\" max=\"2\" width=\"10\" customWidth=\"1\"/>")
        append("<col min=\"3\" max=\"3\" width=\"12\" customWidth=\"1\"/>")
        append("<col min=\"4\" max=\"4\" width=\"26\" customWidth=\"1\"/>")
        append("<col min=\"5\" max=\"5\" width=\"12\" customWidth=\"1\"/>")
        append("<col min=\"6\" max=\"6\" width=\"18\" customWidth=\"1\"/>")
        append("<col min=\"7\" max=\"7\" width=\"9\" customWidth=\"1\"/>")
        append("<col min=\"8\" max=\"8\" width=\"16\" customWidth=\"1\"/>")
        append("<col min=\"9\" max=\"9\" width=\"18\" customWidth=\"1\"/>")
        append("<col min=\"10\" max=\"10\" width=\"30\" customWidth=\"1\"/>")
        append("</cols>")
        append("<sheetData>")

        append("<row r=\"1\">")
        TransactionExports.headers.forEachIndexed { index, header ->
            append(textCell(index, 1, header, style = 1))
        }
        append("</row>")

        rows.forEachIndexed { index, row ->
            val r = index + 2
            append("<row r=\"$r\">")
            append(textCell(0, r, TransactionExports.date(row)))
            append(textCell(1, r, TransactionExports.time(row)))
            append(textCell(2, r, TransactionExports.month(row)))
            append(textCell(3, r, row.merchant))
            append(numberCell(4, r, row.amountMinor, style = 2))
            append(textCell(5, r, TransactionExports.source(row, accountLabel)))
            append(textCell(6, r, TransactionExports.expense(row)))
            append(textCell(7, r, row.category.name))
            append(textCell(8, r, row.tag))
            append(textCell(9, r, row.notes))
            append("</row>")
        }

        if (includeTotal) {
            val totalRow = rows.size + 2
            append("<row r=\"$totalRow\">")
            append(textCell(0, totalRow, "Total", style = 1))
            append(textCell(1, totalRow, "", style = 1))
            append(textCell(2, totalRow, "", style = 1))
            append(textCell(3, totalRow, "Net", style = 1))
            append(numberCell(4, totalRow, rows.sumOf { it.contributionMinor }, style = 3))
            append(textCell(5, totalRow, "", style = 1))
            append(textCell(6, totalRow, "", style = 1))
            append(textCell(7, totalRow, "", style = 1))
            append(textCell(8, totalRow, "", style = 1))
            append(textCell(9, totalRow, "", style = 1))
            append("</row>")
        }

        append("</sheetData>")
        append("<autoFilter ref=\"A1:J$filterLast\"/>")
        append("</worksheet>")
    }

    private fun textCell(column: Int, row: Int, text: String, style: Int = 0): String {
        val ref = columnLetter(column) + row
        val styleAttr = if (style == 0) "" else " s=\"$style\""
        return "<c r=\"$ref\"$styleAttr t=\"inlineStr\"><is><t xml:space=\"preserve\">" +
            escapeXml(text) + "</t></is></c>"
    }

    private fun numberCell(column: Int, row: Int, amountMinor: Long, style: Int): String {
        val ref = columnLetter(column) + row
        val value = String.format(Locale.ROOT, "%.2f", amountMinor / 100.0)
        return "<c r=\"$ref\" s=\"$style\"><v>$value</v></c>"
    }

    private fun columnLetter(index: Int): String = ('A' + index).toString()

    private fun escapeXml(raw: String): String = buildString(raw.length + 16) {
        raw.forEach { char ->
            when {
                char == '&' -> append("&amp;")
                char == '<' -> append("&lt;")
                char == '>' -> append("&gt;")
                char == '"' -> append("&quot;")
                char == '\'' -> append("&apos;")
                char.code < 0x20 && char != '\t' && char != '\n' && char != '\r' -> Unit
                else -> append(char)
            }
        }
    }
}
