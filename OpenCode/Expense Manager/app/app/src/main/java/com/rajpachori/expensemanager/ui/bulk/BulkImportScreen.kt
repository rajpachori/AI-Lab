package com.rajpachori.expensemanager.ui.bulk

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rajpachori.expensemanager.data.AppGraph
import com.rajpachori.expensemanager.data.export.TransactionExports
import com.rajpachori.expensemanager.data.imports.BulkImportMatcher
import com.rajpachori.expensemanager.data.imports.HistoricImporter
import com.rajpachori.expensemanager.data.imports.TableReader
import com.rajpachori.expensemanager.model.Transaction
import com.rajpachori.expensemanager.ui.components.BackArrowIcon
import com.rajpachori.expensemanager.ui.components.HeaderBackground
import com.rajpachori.expensemanager.ui.components.WhiteStatusBarIcons
import com.rajpachori.expensemanager.ui.theme.ControlGreen
import com.rajpachori.expensemanager.ui.theme.CanvasBg
import com.rajpachori.expensemanager.ui.theme.ErrorRed
import com.rajpachori.expensemanager.ui.theme.Ink
import com.rajpachori.expensemanager.ui.theme.InkMuted
import com.rajpachori.expensemanager.ui.theme.Spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class BulkReady(
    val rows: List<Transaction>,
    val unique: List<Transaction>,
    val errors: Int,
    val duplicates: Int,
)

/**
 * Adds many rows from an Excel/CSV file without replacing anything (D60). If the file
 * overlaps rows already stored, the user chooses whether to skip or add the repeats.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BulkImportScreen(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf<BulkReady?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    WhiteStatusBarIcons()

    fun importer() = HistoricImporter(
        repository = AppGraph.transactions,
        existingCategories = { AppGraph.categories.all() },
        addCategory = { AppGraph.categories.add(it) },
        prepareForRealData = { AppGraph.clearDemoIfNeeded() },
    )

    suspend fun commit(rows: List<Transaction>, skipped: Int, errors: Int) {
        busy = true
        runCatching {
            AppGraph.clearDemoIfNeeded()
            AppGraph.transactions.addAll(rows)
        }.onSuccess { added ->
            ready = null
            message = buildString {
                append(if (added == 1) "Added 1 transaction" else "Added $added transactions")
                if (skipped > 0) append(", skipped $skipped duplicates")
                if (errors > 0) append(", $errors rows skipped")
            }
        }.onFailure {
            error = "Could not add the transactions. Try again."
        }
        busy = false
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            error = null
            message = null
            val parsed = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)
                        ?.use { it.readBytes() }
                        ?: error("No input stream")
                    importer().parseRows(TableReader.read(bytes))
                }.getOrNull()
            }
            if (parsed == null) {
                error = "Could not read that file. Use an Excel or CSV export with the standard columns."
            } else if (parsed.rows.isEmpty()) {
                error = "No importable rows found" +
                    if (parsed.errors > 0) " ($parsed errors skipped)." else "."
            } else {
                val existing = AppGraph.transactions.snapshot()
                val split = BulkImportMatcher.split(existing, parsed.rows)
                if (split.duplicates == 0) {
                    commit(parsed.rows, skipped = 0, errors = parsed.errors)
                } else {
                    ready = BulkReady(
                        rows = parsed.rows,
                        unique = split.unique,
                        errors = parsed.errors,
                        duplicates = split.duplicates,
                    )
                }
            }
            busy = false
        }
    }

    val pending = ready
    if (pending != null && pending.duplicates > 0) {
        AlertDialog(
            onDismissRequest = { ready = null },
            title = { Text("Rows already exist") },
            text = {
                Text(
                    "The file contains ${pending.duplicates} " +
                        "transaction${if (pending.duplicates == 1) "" else "s"} that already " +
                        "match rows in the app. Add them again or skip them?",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            commit(pending.unique, pending.duplicates, pending.errors)
                        }
                    },
                ) {
                    Text("Skip duplicates", color = ControlGreen, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                Column {
                    TextButton(
                        onClick = {
                            scope.launch { commit(pending.rows, 0, pending.errors) }
                        },
                    ) {
                        Text("Add anyway", color = Ink)
                    }
                    TextButton(onClick = { ready = null }) {
                        Text("Cancel", color = InkMuted)
                    }
                }
            },
            containerColor = Color.White,
        )
    }

    Scaffold(
        containerColor = CanvasBg,
        topBar = {
            HeaderBackground {
                TopAppBar(
                    title = {
                        Text(
                            text = "Bulk transactions",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            BackArrowIcon(tint = Color.White)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = Color.White,
                        navigationIconContentColor = Color.White,
                    ),
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(Spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            Text(
                text = "Add missing transactions",
                style = MaterialTheme.typography.titleMedium,
                color = Ink,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Choose an Excel or CSV file with the same columns as Import " +
                    "Transactions. Rows are added; nothing is replaced and no month is asked.",
                style = MaterialTheme.typography.bodyMedium,
                color = InkMuted,
            )

            Button(
                onClick = {
                    picker.launch(
                        arrayOf(
                            TransactionExports.XLSX_MIME,
                            "text/csv",
                            "text/comma-separated-values",
                            "text/tab-separated-values",
                            "text/plain",
                        ),
                    )
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = ControlGreen),
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.height(18.dp),
                        color = Color.White,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text("Choose file", fontWeight = FontWeight.SemiBold)
                }
            }

            message?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Ink,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = Spacing.sm),
                )
            }

            error?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ErrorRed,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = Spacing.sm),
                )
            }

            Spacer(Modifier.height(Spacing.sm))
            Text(
                text = "Expected columns: DATE, TIME, MONTH, MERCHANT, AMOUNT, SOURCE, " +
                    "EXPENSE, CATEGORY, TAGS, NOTE.",
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Spacing.lg),
            )
        }
    }
}
