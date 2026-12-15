package com.rajpachori.expensemanager.data.imports

import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/**
 * Reads a tabular file (CSV/TSV or XLSX) into rows of strings. The XLSX path handles
 * the common cases produced by Excel and Google Sheets: shared strings, inline strings,
 * formula results and numeric cells. It is intentionally read-only and dependency-free.
 */
object TableReader {

    fun read(bytes: ByteArray): List<List<String>> {
        val isZip = bytes.size >= 2 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()
        return if (isZip) XlsxTableReader.read(bytes) else CsvTableReader.read(bytes)
    }
}

internal object CsvTableReader {

    fun read(bytes: ByteArray): List<List<String>> {
        val text = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
        if (text.isBlank()) return emptyList()
        val delimiter = detectDelimiter(text)
        return parse(text, delimiter)
    }

    private fun detectDelimiter(text: String): Char {
        val firstLine = text.lineSequence().firstOrNull().orEmpty()
        val commas = firstLine.count { it == ',' }
        val tabs = firstLine.count { it == '\t' }
        val semicolons = firstLine.count { it == ';' }
        return when {
            tabs >= commas && tabs >= semicolons && tabs > 0 -> '\t'
            semicolons > commas -> ';'
            else -> ','
        }
    }

    private fun parse(text: String, delimiter: Char): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val row = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var index = 0

        fun endField() {
            row.add(field.toString().trim())
            field.clear()
        }

        fun endRow() {
            endField()
            if (row.any { it.isNotEmpty() }) rows.add(row.toList())
            row.clear()
        }

        while (index < text.length) {
            val char = text[index]
            when {
                inQuotes -> when {
                    char == '"' && index + 1 < text.length && text[index + 1] == '"' -> {
                        field.append('"')
                        index++
                    }

                    char == '"' -> inQuotes = false

                    else -> field.append(char)
                }

                char == '"' -> inQuotes = true

                char == delimiter -> endField()

                char == '\r' -> Unit

                char == '\n' -> endRow()

                else -> field.append(char)
            }
            index++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) endRow()
        return rows
    }
}

internal object XlsxTableReader {

    fun read(bytes: ByteArray): List<List<String>> {
        val entries = unzip(bytes)
        val sharedStrings = entries["xl/sharedStrings.xml"]?.let(::parseSharedStrings).orEmpty()
        val sheetNames = entries.keys
            .filter { it.startsWith("xl/worksheets/") && it.endsWith(".xml") }
            .sorted()
        if (sheetNames.isEmpty()) return emptyList()

        // Pick the sheet that actually contains a transaction header; a workbook may
        // keep a hidden summary sheet alongside the real ledger.
        val parsed = sheetNames.map { name ->
            name to parseSheet(entries.getValue(name), sharedStrings)
        }
        val withHeader = parsed.filter { (_, rows) ->
            TransactionHeader.headerRowIndex(rows) >= 0
        }
        return (
            withHeader.maxByOrNull { (_, rows) -> rows.size }
                ?: parsed.firstOrNull()
                ?: return emptyList()
            ).second
    }

    private fun unzip(bytes: ByteArray): Map<String, ByteArray> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name] = zip.readBytes()
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return entries
    }

    private fun document(bytes: ByteArray): org.w3c.dom.Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = false
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            // NOSONAR: SAX parser feature identifiers are names, not network endpoints.
            runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) } // NOSONAR
            runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) } // NOSONAR
        }
        return factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val root = document(bytes).documentElement ?: return emptyList()
        val items = root.getElementsByTagName("si")
        return (0 until items.length).map { index ->
            val element = items.item(index) as? Element ?: return@map ""
            val texts = element.getElementsByTagName("t")
            buildString {
                for (textIndex in 0 until texts.length) {
                    append(texts.item(textIndex).textContent.orEmpty())
                }
            }
        }
    }

    private fun parseSheet(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val root = document(bytes).documentElement ?: return emptyList()
        val rowNodes = root.getElementsByTagName("row")
        val rows = mutableListOf<MutableList<String>>()

        for (rowIndex in 0 until rowNodes.length) {
            val rowElement = rowNodes.item(rowIndex) as? Element ?: continue
            val target = rowElement.getAttribute("r").toIntOrNull()?.minus(1) ?: rows.size
            while (rows.size <= target) rows.add(mutableListOf())
            val cells = rowElement.getElementsByTagName("c")
            for (cellIndex in 0 until cells.length) {
                val cell = cells.item(cellIndex) as? Element ?: continue
                val column = columnIndex(cell.getAttribute("r"))
                val value = cellValue(cell, sharedStrings)
                val row = rows[target]
                while (row.size <= column) row.add("")
                row[column] = value
            }
        }

        return rows
            .map { row ->
                val last = row.indexOfLast { it.isNotEmpty() }
                if (last < 0) emptyList() else row.subList(0, last + 1).toList()
            }
            .dropLastWhile { it.isEmpty() }
    }

    private fun cellValue(cell: Element, sharedStrings: List<String>): String {
        val type = cell.getAttribute("t")
        return when (type) {
            "inlineStr" -> {
                val texts = cell.getElementsByTagName("t")
                buildString {
                    for (index in 0 until texts.length) append(texts.item(index).textContent.orEmpty())
                }
            }

            "s" -> {
                val raw = firstTagText(cell, "v")
                raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
            }

            "str" -> firstTagText(cell, "v")

            "b" -> if (firstTagText(cell, "v") == "1") "TRUE" else "FALSE"

            else -> firstTagText(cell, "v")
        }
    }

    private fun firstTagText(element: Element, tag: String): String {
        val nodes = element.getElementsByTagName(tag)
        return if (nodes.length == 0) "" else nodes.item(0).textContent.orEmpty()
    }

    private fun columnIndex(reference: String): Int {
        if (reference.isEmpty()) return 0
        var value = 0
        for (char in reference) {
            if (!char.isLetter()) break
            value = value * 26 + (char.uppercaseChar() - 'A' + 1)
        }
        return (value - 1).coerceAtLeast(0)
    }
}
