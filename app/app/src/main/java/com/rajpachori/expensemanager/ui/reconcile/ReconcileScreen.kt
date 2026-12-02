package com.rajpachori.expensemanager.ui.reconcile

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.rajpachori.expensemanager.data.export.XlsxWriter
import com.rajpachori.expensemanager.data.reconcile.ParsedStatement
import com.rajpachori.expensemanager.data.reconcile.PdfStatementReader
import com.rajpachori.expensemanager.data.reconcile.ReconcileOutcome
import com.rajpachori.expensemanager.data.reconcile.ReconcileSession
import com.rajpachori.expensemanager.data.reconcile.StatementDetector
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Transaction
import com.rajpachori.expensemanager.ui.components.BackArrowIcon
import com.rajpachori.expensemanager.ui.components.HeaderBackground
import com.rajpachori.expensemanager.ui.components.WhiteStatusBarIcons
import com.rajpachori.expensemanager.ui.theme.BrandBlue
import com.rajpachori.expensemanager.ui.theme.CanvasBg
import com.rajpachori.expensemanager.ui.theme.ErrorRed
import com.rajpachori.expensemanager.ui.theme.Ink
import com.rajpachori.expensemanager.ui.theme.InkMuted
import com.rajpachori.expensemanager.ui.theme.Spacing
import com.rajpachori.expensemanager.ui.theme.SurfaceCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val monthLabel: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReconcileScreen(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val now = remember { YearMonth.now(AppZone) }
    val options = remember(now) {
        buildList {
            var month = YearMonth.of(2015, 1)
            while (month <= now) {
                add(month)
                month = month.plusMonths(1)
            }
        }.reversed()
    }
    var from by remember { mutableStateOf(now.minusMonths(1)) }
    var to by remember { mutableStateOf(now.minusMonths(1)) }
    var busy by remember { mutableStateOf(false) }
    var outcomes by remember { mutableStateOf<List<ReconcileOutcome>>(emptyList()) }
    var mismatches by remember { mutableStateOf<List<Transaction>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }

    WhiteStatusBarIcons()

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(TransactionExports.XLSX_MIME),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = XlsxWriter.write(mismatches, includeTotal = false)
                    context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                        ?: error("No output stream")
                }.isSuccess
            }
            snackbarHostState.showSnackbar(
                if (saved) "Mismatch Excel saved" else "Could not save the Excel file",
            )
        }
    }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            error = null
            outcomes = emptyList()
            mismatches = emptyList()
            val report = withContext(Dispatchers.IO) {
                runCatching {
                    val session = ReconcileSession(AppGraph.transactions.snapshot())
                    val parsedOutcomes = mutableListOf<ReconcileOutcome>()
                    val allMismatches = mutableListOf<Transaction>()
                    uris.forEach { uri ->
                        val name = displayName(context, uri)
                        try {
                            val pages = PdfStatementReader.read(context, uri)
                            val statement = StatementDetector.parse(name, pages)
                            if (statement == null) {
                                parsedOutcomes += unsupported(name)
                            } else {
                                val result = session.reconcile(statement, from, to)
                                parsedOutcomes += result.outcome
                                allMismatches += result.mismatches
                            }
                        } catch (failure: Exception) {
                            parsedOutcomes += failed(name, failure.message ?: "Could not read this PDF")
                        }
                    }
                    parsedOutcomes to allMismatches
                }
            }
            report.onSuccess { (parsed, rows) ->
                outcomes = parsed
                mismatches = rows
            }.onFailure {
                error = "Could not reconcile the selected files. Try again."
            }
            busy = false
        }
    }

    Scaffold(
        containerColor = CanvasBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            HeaderBackground {
                TopAppBar(
                    title = {
                        Text(
                            text = "Reconcile statements",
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
                text = "Choose the duration first",
                style = MaterialTheme.typography.titleMedium,
                color = Ink,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Only statement rows inside this range are matched. Select the savings " +
                    "and card PDFs together; one mismatch Excel is produced for all of them.",
                style = MaterialTheme.typography.bodyMedium,
                color = InkMuted,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                MonthDropdown(
                    label = "From",
                    selected = from,
                    options = options,
                    modifier = Modifier.weight(1f),
                    onSelect = {
                        from = it
                        if (to < from) to = from
                    },
                )
                MonthDropdown(
                    label = "To",
                    selected = to,
                    options = options,
                    modifier = Modifier.weight(1f),
                    onSelect = {
                        to = it
                        if (from > to) from = to
                    },
                )
            }

            Button(
                onClick = { picker.launch(arrayOf("application/pdf")) },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.height(18.dp),
                        color = Color.White,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text("Select PDF statements", fontWeight = FontWeight.SemiBold)
                }
            }

            error?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ErrorRed,
                )
            }

            if (outcomes.isNotEmpty()) {
                Text(
                    text = "Results",
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink,
                    fontWeight = FontWeight.SemiBold,
                )
                outcomes.forEach { outcome -> OutcomeCard(outcome) }

                Text(
                    text = if (mismatches.isEmpty()) {
                        "No mismatches found for this duration."
                    } else {
                        "${mismatches.size} mismatch rows ready for review."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (mismatches.isEmpty()) InkMuted else Ink,
                )

                if (mismatches.isNotEmpty()) {
                    Button(
                        onClick = {
                            saveLauncher.launch(
                                "Mismatches_${from.format(DateTimeFormatter.ofPattern("yyyyMM"))}" +
                                    "_${to.format(DateTimeFormatter.ofPattern("yyyyMM"))}.xlsx",
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
                    ) {
                        Text("Save mismatch Excel", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(Modifier.height(Spacing.sm))
            Text(
                text = "Matched rows are never changed. The Excel uses the standard import " +
                    "columns with CATEGORY = Uncategorized.",
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MonthDropdown(
    label: String,
    selected: YearMonth,
    options: List<YearMonth>,
    modifier: Modifier = Modifier,
    onSelect: (YearMonth) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = open,
        onExpandedChange = { open = it },
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = selected.format(monthLabel),
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) },
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.format(monthLabel)) },
                    onClick = {
                        open = false
                        onSelect(option)
                    },
                )
            }
        }
    }
}

@Composable
private fun OutcomeCard(outcome: ReconcileOutcome) {
    Surface(
        color = SurfaceCard,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = outcome.file.fileName,
                style = MaterialTheme.typography.titleSmall,
                color = Ink,
                fontWeight = FontWeight.SemiBold,
            )
            if (outcome.error != null) {
                Text(
                    text = outcome.error,
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorRed,
                )
            } else {
                Text(
                    text = "${outcome.file.kind.name.replace('_', ' ')} · " +
                        "ending ${outcome.file.accountLast4}",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted,
                )
                Text(
                    text = "${outcome.parsedRows} rows · ${outcome.matched} matched · " +
                        "${outcome.probable} probable · ${outcome.missing} missing",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Ink,
                )
            }
        }
    }
}

private fun displayName(context: Context, uri: Uri): String {
    context.contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME),
        null,
        null,
        null,
    )?.use { cursor ->
        if (cursor.moveToFirst()) {
            return cursor.getString(0) ?: "statement.pdf"
        }
    }
    return uri.lastPathSegment ?: "statement.pdf"
}

private fun unsupported(name: String) = ReconcileOutcome(
    file = ParsedStatement(
        fileName = name,
        kind = com.rajpachori.expensemanager.data.reconcile.StatementKind.HDFC_SAVINGS,
        accountLast4 = "",
        periodStart = null,
        periodEnd = null,
        rows = emptyList(),
    ),
    parsedRows = 0,
    matched = 0,
    probable = 0,
    missing = 0,
    error = "Unsupported statement layout. HDFC savings and HDFC credit card are supported.",
)

private fun failed(name: String, message: String) = ReconcileOutcome(
    file = ParsedStatement(
        fileName = name,
        kind = com.rajpachori.expensemanager.data.reconcile.StatementKind.HDFC_SAVINGS,
        accountLast4 = "",
        periodStart = null,
        periodEnd = null,
        rows = emptyList(),
    ),
    parsedRows = 0,
    matched = 0,
    probable = 0,
    missing = 0,
    error = message,
)
