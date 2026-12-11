package com.rajpachori.expensemanager.ui.transactions

import android.content.ClipData
import android.content.ClipboardManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.rajpachori.expensemanager.data.AppGraph
import com.rajpachori.expensemanager.data.export.PdfExporter
import com.rajpachori.expensemanager.data.export.TransactionExports
import com.rajpachori.expensemanager.data.export.XlsxWriter
import com.rajpachori.expensemanager.model.Transaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The actions behind the copy/statement icon: copy the visible rows to the clipboard,
 * or save exactly those rows as Excel or PDF through the system document picker.
 * The rows provider is evaluated when the user acts, so it always matches the list
 * currently on screen after filtering.
 */
class TransactionExportActions(
    val copy: () -> Unit,
    val exportExcel: () -> Unit,
    val exportPdf: () -> Unit,
)

@Composable
fun rememberTransactionExportActions(
    rowsProvider: () -> List<Transaction>,
    subtitleProvider: () -> String,
    onMessage: (String) -> Unit,
): TransactionExportActions {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accountLabel: TransactionExports.AccountLabel = { row -> AppGraph.accountLabel(row) }

    fun write(
        uri: Uri?,
        successMessage: String,
        build: (List<Transaction>) -> ByteArray,
    ) {
        if (uri == null) return
        val rows = rowsProvider()
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = build(rows)
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                        ?: error("No output stream")
                }.isSuccess
            }
            onMessage(if (saved) successMessage else "Could not save the file")
        }
    }

    val excelLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(TransactionExports.XLSX_MIME),
    ) { uri ->
        write(uri, "Excel file saved") { rows ->
            XlsxWriter.write(rows, accountLabel = accountLabel)
        }
    }
    val pdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(TransactionExports.PDF_MIME),
    ) { uri ->
        write(uri, "PDF file saved") { rows ->
            PdfExporter.write(rows, subtitleProvider(), accountLabel = accountLabel)
        }
    }

    return TransactionExportActions(
        copy = {
            val rows = rowsProvider()
            if (rows.isEmpty()) {
                onMessage("Nothing to copy")
            } else {
                val clipboard = context.getSystemService(ClipboardManager::class.java)
                clipboard?.setPrimaryClip(
                    ClipData.newPlainText("Transactions", TransactionExports.tsv(rows, accountLabel)),
                )
                onMessage(
                    if (rows.size == 1) "Copied 1 transaction" else "Copied ${rows.size} transactions",
                )
            }
        },
        exportExcel = {
            excelLauncher.launch(
                TransactionExports.fileName(subtitleProvider(), "xlsx"),
            )
        },
        exportPdf = {
            pdfLauncher.launch(
                TransactionExports.fileName(subtitleProvider(), "pdf"),
            )
        },
    )
}
