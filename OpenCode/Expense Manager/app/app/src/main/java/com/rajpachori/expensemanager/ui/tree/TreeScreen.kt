package com.rajpachori.expensemanager.ui.tree

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rajpachori.expensemanager.data.AppGraph
import com.rajpachori.expensemanager.data.backup.BackupRestoreOutcome
import com.rajpachori.expensemanager.data.backup.CreateBackupDocument
import com.rajpachori.expensemanager.data.backup.DriveBackupState
import com.rajpachori.expensemanager.data.backup.ExistingBackupInspection
import com.rajpachori.expensemanager.data.backup.ExistingBackupInspector
import com.rajpachori.expensemanager.data.backup.restoreBackupRows
import com.rajpachori.expensemanager.data.imports.HistoricFileRange
import com.rajpachori.expensemanager.data.imports.HistoricImporter
import com.rajpachori.expensemanager.data.imports.TableReader
import com.rajpachori.expensemanager.data.storage.DecodedSnapshot
import com.rajpachori.expensemanager.data.storage.TransactionCodec
import com.rajpachori.expensemanager.model.Category
import com.rajpachori.expensemanager.model.ExpenseSummary
import com.rajpachori.expensemanager.model.MonthTotal
import com.rajpachori.expensemanager.model.PeriodSelection
import com.rajpachori.expensemanager.model.Scope
import com.rajpachori.expensemanager.model.YearTotal
import com.rajpachori.expensemanager.ui.charts.CategoryDonutCard
import com.rajpachori.expensemanager.ui.charts.SpendingTrendCard
import com.rajpachori.expensemanager.ui.components.AddListIcon
import com.rajpachori.expensemanager.ui.components.CalendarIcon
import com.rajpachori.expensemanager.ui.components.CategoryBadge
import com.rajpachori.expensemanager.ui.components.ChevronDownIcon
import com.rajpachori.expensemanager.ui.components.FilterIcon
import com.rajpachori.expensemanager.ui.components.FolderIcon
import com.rajpachori.expensemanager.ui.components.HeaderChip
import com.rajpachori.expensemanager.ui.components.MenuIcon
import com.rajpachori.expensemanager.ui.components.MoreVertIcon
import com.rajpachori.expensemanager.ui.components.SearchIcon
import com.rajpachori.expensemanager.ui.components.TreeRow
import com.rajpachori.expensemanager.ui.components.WhiteStatusBarIcons
import com.rajpachori.expensemanager.ui.format.monthShortName
import com.rajpachori.expensemanager.ui.format.periodLabel
import com.rajpachori.expensemanager.ui.sms.hasReadSmsPermission
import com.rajpachori.expensemanager.ui.sms.rememberSmsPermissionState
import com.rajpachori.expensemanager.ui.theme.BrandBlue
import com.rajpachori.expensemanager.ui.theme.BrandBlueDeep
import com.rajpachori.expensemanager.ui.theme.CanvasBg
import com.rajpachori.expensemanager.ui.theme.ChipBlue
import com.rajpachori.expensemanager.ui.theme.ControlBlue
import com.rajpachori.expensemanager.ui.theme.DividerGrey
import com.rajpachori.expensemanager.ui.theme.ErrorRed
import com.rajpachori.expensemanager.ui.theme.ExpenseManagerTheme
import com.rajpachori.expensemanager.ui.theme.HeaderEnd
import com.rajpachori.expensemanager.ui.theme.HeaderStart
import com.rajpachori.expensemanager.ui.theme.Ink
import com.rajpachori.expensemanager.ui.theme.InkMuted
import com.rajpachori.expensemanager.ui.theme.Radius
import com.rajpachori.expensemanager.ui.theme.Sizes
import com.rajpachori.expensemanager.ui.theme.Spacing
import com.rajpachori.expensemanager.ui.theme.SurfaceCard
import java.time.Month
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Mockup 2. The tree is one scrollable list: All, then every year newest-first, with
 * the current year open (S6 product decision). Row taps open the period (TREE-06);
 * the chevron is the only expansion control, so opening a year never navigates.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TreeScreen(
    onOpenPeriod: (PeriodSelection) -> Unit,
    onOpenCategory: (Category, PeriodSelection) -> Unit,
    onAddTransaction: () -> Unit,
    onBulkImport: () -> Unit,
    onReconcile: () -> Unit,
    onAccounts: () -> Unit,
    onSearch: () -> Unit,
    onFilter: () -> Unit,
    onShowTerms: () -> Unit,
    viewModel: TreeViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val smsPermission = rememberSmsPermissionState()
    var disclosureVisible by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<DecodedSnapshot?>(null) }
    var pendingExistingChoice by remember { mutableStateOf<PendingExistingFile?>(null) }
    var pendingOverwrite by remember { mutableStateOf<Uri?>(null) }
    var pendingExcelRestore by remember { mutableStateOf<PendingExistingFile?>(null) }
    var backupDialogVisible by remember { mutableStateOf(false) }
    var autoPromptHandled by remember { mutableStateOf(false) }
    var smsScanning by remember { mutableStateOf(false) }
    var scanAnnounced by remember { mutableStateOf(false) }
    var pendingImportTable by remember { mutableStateOf<List<List<String>>?>(null) }
    var pendingImportRange by remember { mutableStateOf<HistoricFileRange?>(null) }
    var transactionImporting by remember { mutableStateOf(false) }
    val backupState by AppGraph.driveBackup.state.collectAsStateWithLifecycle()

    WhiteStatusBarIcons()

    LaunchedEffect(state.notice) {
        val message = state.notice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearNotice()
    }

    // SMS-01: disclose before the system permission dialog, and only once per install.
    LaunchedEffect(smsPermission.granted, smsPermission.disclosureShown) {
        if (!smsPermission.granted && !smsPermission.disclosureShown) {
            disclosureVisible = true
        }
    }

    // Prompt for Google Drive backup once, after the SMS disclosure is out of the way.
    LaunchedEffect(
        backupState.linked,
        smsPermission.granted,
        smsPermission.disclosureShown,
        disclosureVisible,
        backupDialogVisible
    ) {
        if (!autoPromptHandled &&
            !backupState.linked &&
            !disclosureVisible &&
            !backupDialogVisible &&
            (smsPermission.disclosureShown || smsPermission.granted) &&
            AppGraph.driveBackup.shouldPrompt()
        ) {
            autoPromptHandled = true
            AppGraph.driveBackup.markPrompted()
            backupDialogVisible = true
        }
    }

    suspend fun importSms() {
        smsScanning = true
        try {
            runCatching { AppGraph.smsImport.importFromInbox(context) }
                .onSuccess { result ->
                    if (result.imported > 0) {
                        viewModel.refresh(showLoading = false)
                        snackbarHostState.showSnackbar(
                            if (result.imported == 1) {
                                "Imported 1 transaction"
                            } else {
                                "Imported ${result.imported} transactions"
                            }
                        )
                    } else if (result.rejected > 0 && !scanAnnounced) {
                        scanAnnounced = true
                        snackbarHostState.showSnackbar(
                            "Found bank messages, but none looked like a transaction."
                        )
                    }
                }
                .onFailure {
                    snackbarHostState.showSnackbar("Could not read SMS. Try again.")
                }
        } finally {
            smsScanning = false
        }
    }

    // Coming back from the list, detail, permission dialog or settings: refresh totals
    // (TREE-08) and pick up newly arrived messages without a spinner.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refresh(showLoading = false)
        // Ask the system directly: the permission dialog resumes this activity, and a
        // stale state read here would otherwise skip the first import.
        if (context.hasReadSmsPermission() && viewModel.beginStartupImport()) {
            coroutineScope.launch { importSms() }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val restored = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                        it.readText()
                    }?.let(TransactionCodec::decodeSnapshot)
                }.getOrNull()
            }
            if (restored == null) {
                snackbarHostState.showSnackbar("That file is not a valid backup")
            } else {
                pendingRestore = restored
            }
        }
    }

    suspend fun readBackupBytes(uri: Uri): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull()
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        CreateBackupDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val linked = AppGraph.driveBackup.linkAndWrite(uri)
            snackbarHostState.showSnackbar(
                if (linked) "Excel backup enabled" else "Could not enable the backup"
            )
        }
    }

    val linkExistingLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val bytes = readBackupBytes(uri)
            if (bytes == null) {
                snackbarHostState.showSnackbar("Could not read that file")
                return@launch
            }
            when (val inspection = ExistingBackupInspector.inspect(bytes)) {
                ExistingBackupInspection.Empty -> {
                    val linked = AppGraph.driveBackup.linkAndWrite(uri)
                    snackbarHostState.showSnackbar(
                        if (linked) "Excel backup linked" else "Could not link that file"
                    )
                }

                is ExistingBackupInspection.HasRows -> {
                    pendingExistingChoice = PendingExistingFile(
                        uri = uri,
                        table = inspection.table,
                        rowCount = inspection.rowCount
                    )
                }

                ExistingBackupInspection.Invalid -> {
                    snackbarHostState.showSnackbar("That file is not a valid Excel backup")
                }
            }
        }
    }

    val restoreExistingLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val bytes = readBackupBytes(uri)
            if (bytes == null) {
                snackbarHostState.showSnackbar("Could not read that file")
                return@launch
            }
            when (val inspection = ExistingBackupInspector.inspect(bytes)) {
                ExistingBackupInspection.Empty -> {
                    snackbarHostState.showSnackbar("No transactions found in that file")
                }

                is ExistingBackupInspection.HasRows -> {
                    pendingExcelRestore = PendingExistingFile(
                        uri = uri,
                        table = inspection.table,
                        rowCount = inspection.rowCount
                    )
                }

                ExistingBackupInspection.Invalid -> {
                    snackbarHostState.showSnackbar("That file is not a valid Excel backup")
                }
            }
        }
    }

    val moveBackupLauncher = rememberLauncherForActivityResult(
        CreateBackupDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val moved = AppGraph.driveBackup.moveTo(uri)
            snackbarHostState.showSnackbar(
                if (moved) "Backup moved" else "Could not move the backup"
            )
        }
    }

    suspend fun restoreExistingBackup(file: PendingExistingFile) {
        var outcome: BackupRestoreOutcome? = null
        val linked = AppGraph.driveBackup.restoreAndLink(file.uri) {
            val restored = restoreBackupRows(
                table = file.table,
                repository = AppGraph.transactions,
                existingCategories = { AppGraph.categories.all() },
                addCategory = { AppGraph.categories.add(it) }
            )
            outcome = restored
            restored != null
        }
        if (outcome != null) AppGraph.markDemoCleared()
        viewModel.refresh(showLoading = false)
        if (viewModel.state.value.view == TreeView.CATEGORIES) {
            viewModel.loadCategoryTotals(showLoading = false)
        }
        val result = outcome
        val message = when {
            result == null -> "Could not import that backup"
            !linked -> "Restored ${result.rows} rows, but auto-backup could not be linked"
            else -> "Backup restored (${result.rows} rows)"
        }
        snackbarHostState.showSnackbar(message)
    }

    suspend fun overwriteExistingBackup(uri: Uri) {
        val linked = AppGraph.driveBackup.linkAndWrite(uri)
        snackbarHostState.showSnackbar(
            if (linked) "Excel backup linked" else "Could not link that file"
        )
    }

    suspend fun prepareImport(uri: Uri) {
        transactionImporting = true
        try {
            val result = withContext(Dispatchers.IO) {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("No input stream")
                val table = TableReader.read(bytes)
                val importer = HistoricImporter(
                    repository = AppGraph.transactions,
                    existingCategories = { AppGraph.categories.all() },
                    addCategory = { AppGraph.categories.add(it) },
                    prepareForRealData = { AppGraph.clearDemoIfNeeded() }
                )
                table to importer.fileRange(table)
            }
            pendingImportTable = result.first
            pendingImportRange = result.second
        } catch (error: Exception) {
            snackbarHostState.showSnackbar(
                "Could not read that file. Use a CSV or Excel export with the standard columns."
            )
        } finally {
            transactionImporting = false
        }
    }

    val importTransactionsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch { prepareImport(uri) }
        }
    }

    suspend fun importTransactions(table: List<List<String>>, until: YearMonth) {
        transactionImporting = true
        try {
            val result = withContext(Dispatchers.IO) {
                HistoricImporter(
                    repository = AppGraph.transactions,
                    existingCategories = { AppGraph.categories.all() },
                    addCategory = { AppGraph.categories.add(it) },
                    prepareForRealData = { AppGraph.clearDemoIfNeeded() }
                ).importTable(table, until)
            }
            if (result.imported > 0) {
                AppGraph.importCutoff.advanceTo(until.plusMonths(1).atDay(1))
            }
            viewModel.refresh(showLoading = false)
            if (viewModel.state.value.view == TreeView.CATEGORIES) {
                viewModel.loadCategoryTotals(showLoading = false)
            }
            val message = buildString {
                append(
                    if (result.imported == 1) {
                        "Imported 1 transaction"
                    } else {
                        "Imported ${result.imported} transactions"
                    }
                )
                if (result.removed > 0) append(", replaced ${result.removed} existing rows")
                if (result.errors > 0) append(", ${result.errors} rows skipped")
                if (result.imported > 0) {
                    append(". SMS import resumes from ${monthYearLabel(until.plusMonths(1))}")
                }
            }
            snackbarHostState.showSnackbar(message)
        } catch (error: Exception) {
            snackbarHostState.showSnackbar(
                "Could not import that file. Use a CSV or Excel export with the standard columns."
            )
        } finally {
            transactionImporting = false
        }
    }

    Scaffold(
        containerColor = CanvasBg,
        topBar = {
            TreeTopBar(
                onBackupSettings = { backupDialogVisible = true },
                onImportBackup = {
                    importLauncher.launch(
                        arrayOf("application/json", "text/plain", "application/octet-stream")
                    )
                },
                onImportTransactions = {
                    importTransactionsLauncher.launch(
                        arrayOf(
                            "text/csv",
                            "text/comma-separated-values",
                            "text/tab-separated-values",
                            "text/plain",
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                            "application/vnd.ms-excel",
                            "application/octet-stream"
                        )
                    )
                },
                onSearch = onSearch,
                onFilter = onFilter,
                onAdd = onAddTransaction,
                onBulkImport = onBulkImport,
                onReconcile = onReconcile,
                onAccounts = onAccounts,
                onShowTerms = onShowTerms
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                state.loading -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = ControlBlue
                )

                state.summary == null -> LoadError(
                    message = state.error ?: "Could not load totals.",
                    onRetry = viewModel::refresh,
                    modifier = Modifier.align(Alignment.Center)
                )

                else -> TreeContent(
                    state = state,
                    onOpen = { period ->
                        viewModel.select(period)
                        onOpenPeriod(period)
                    },
                    onToggleYear = viewModel::toggleYear,
                    onToggleAll = viewModel::toggleAll,
                    onHideYear = viewModel::hideYear,
                    onUnhideYear = viewModel::unhideYear,
                    onOpenCategory = onOpenCategory,
                    onSelectView = viewModel::setView,
                    onSelectCategoryPeriod = viewModel::setCategoryPeriod,
                    showSmsBanner = !smsPermission.granted && smsPermission.disclosureShown,
                    onEnableSms = smsPermission.enableSms
                )
            }

            if (smsScanning) {
                Surface(
                    modifier = Modifier.align(Alignment.Center),
                    color = Color.White,
                    shape = RoundedCornerShape(Radius.lg),
                    shadowElevation = 6.dp
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = Spacing.xxl, vertical = Spacing.xl),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(Spacing.md)
                    ) {
                        CircularProgressIndicator(color = ControlBlue)
                        Text(
                            text = "Importing bank SMS…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkMuted
                        )
                    }
                }
            }

            if (transactionImporting) {
                Surface(
                    modifier = Modifier.align(Alignment.Center),
                    color = Color.White,
                    shape = RoundedCornerShape(Radius.lg)
                ) {
                    Column(
                        modifier = Modifier.padding(Spacing.xxl),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(Spacing.md)
                    ) {
                        CircularProgressIndicator(color = ControlBlue)
                        Text(
                            text = "Importing transactions…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkMuted
                        )
                    }
                }
            }
        }
    }

    val pendingTable = pendingImportTable
    val pendingRange = pendingImportRange
    if (pendingTable != null && pendingRange != null) {
        var selectedYear by remember(pendingRange) {
            mutableIntStateOf(pendingRange.lastMonth.year)
        }
        var selectedMonth by remember(pendingRange) {
            mutableIntStateOf(pendingRange.lastMonth.monthValue)
        }
        val firstYear = pendingRange.firstMonth.year
        val lastYear = pendingRange.lastMonth.year
        val yearOptions = (lastYear downTo firstYear).toList()
        val minMonth = if (selectedYear == firstYear) pendingRange.firstMonth.monthValue else 1
        val maxMonth = if (selectedYear == lastYear) pendingRange.lastMonth.monthValue else 12
        val selected = YearMonth.of(selectedYear, selectedMonth)

        fun clearPending() {
            pendingImportTable = null
            pendingImportRange = null
        }

        fun startImport(until: YearMonth) {
            clearPending()
            coroutineScope.launch { importTransactions(pendingTable, until) }
        }

        AlertDialog(
            onDismissRequest = { clearPending() },
            title = {
                Text(
                    text = "Import transactions",
                    style = MaterialTheme.typography.titleLarge,
                    color = Ink
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    Text(
                        text = "This file covers ${monthRangeLabel(pendingRange)}. " +
                            "Choose the month up to which data should be imported. " +
                            "Data in that range will be replaced by the file; " +
                            "later months stay unchanged.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkMuted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Month",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkMuted
                            )
                            ImportPeriodDropdown(
                                text = monthName(selectedMonth),
                                options = (minMonth..maxMonth).toList(),
                                optionText = ::monthName,
                                onSelect = { selectedMonth = it }
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Year",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkMuted
                            )
                            ImportPeriodDropdown(
                                text = selectedYear.toString(),
                                options = yearOptions,
                                optionText = Int::toString,
                                onSelect = { year ->
                                    selectedYear = year
                                    val newMin = if (year == firstYear) {
                                        pendingRange.firstMonth.monthValue
                                    } else {
                                        1
                                    }
                                    val newMax = if (year == lastYear) {
                                        pendingRange.lastMonth.monthValue
                                    } else {
                                        12
                                    }
                                    if (selectedMonth !in newMin..newMax) {
                                        selectedMonth = newMax
                                    }
                                }
                            )
                        }
                    }
                    Text(
                        text = "Import up to ${monthName(selectedMonth)} $selectedYear",
                        style = MaterialTheme.typography.titleMedium,
                        color = Ink
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { startImport(selected) }) {
                    Text("Import", color = ControlBlue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { clearPending() }) {
                    Text("Cancel", color = InkMuted)
                }
            },
            containerColor = Color.White
        )
    }

    if (disclosureVisible) {
        SmsDisclosureDialog(
            onAllow = {
                smsPermission.markDisclosureShown()
                disclosureVisible = false
                smsPermission.enableSms()
            },
            onDismiss = {
                smsPermission.markDisclosureShown()
                disclosureVisible = false
            }
        )
    }

    val backup = pendingRestore
    if (backup != null) {
        val activeCount = backup.transactions.count { !it.deleted }
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = {
                Text(
                    text = "Import backup?",
                    style = MaterialTheme.typography.titleLarge,
                    color = Ink
                )
            },
            text = {
                Text(
                    text = "This replaces all transactions on this phone with $activeCount " +
                        "active rows from the file. The original SMS stays untouched.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkMuted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingRestore = null
                        coroutineScope.launch {
                            val restored = runCatching {
                                AppGraph.transactions.restoreBackup(
                                    backup.transactions,
                                    backup.hiddenYears
                                )
                                AppGraph.markDemoCleared()
                            }.isSuccess
                            viewModel.refresh(showLoading = false)
                            snackbarHostState.showSnackbar(
                                if (restored) "Backup imported" else "Could not import the backup"
                            )
                        }
                    }
                ) {
                    Text("Import", color = ControlBlue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null }) {
                    Text("Cancel", color = InkMuted)
                }
            },
            containerColor = Color.White
        )
    }

    pendingExistingChoice?.let { file ->
        AlertDialog(
            onDismissRequest = { pendingExistingChoice = null },
            title = {
                Text(
                    text = "Existing backup file",
                    style = MaterialTheme.typography.titleLarge,
                    color = Ink
                )
            },
            text = {
                Text(
                    text = "This Excel file already contains ${file.rowCount} transaction " +
                        "rows. Nothing is written to the file until you choose.\n\n" +
                        "Restore replaces the transactions on this phone with the file's rows.\n" +
                        "Keep local saves the transactions on this phone to a new file and " +
                        "leaves this file untouched.\n" +
                        "Overwrite replaces this file's contents with the transactions on " +
                        "this phone and asks you to confirm.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkMuted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingExistingChoice = null
                        coroutineScope.launch { restoreExistingBackup(file) }
                    }
                ) {
                    Text(
                        text = "Restore existing backup (replace local)",
                        color = ControlBlue,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            dismissButton = {
                Column {
                    TextButton(
                        onClick = {
                            pendingExistingChoice = null
                            createBackupLauncher.launch("Expense-Manager-Backup.xlsx")
                        }
                    ) {
                        Text("Keep local and save to new file", color = ControlBlue)
                    }
                    TextButton(
                        onClick = {
                            pendingExistingChoice = null
                            pendingOverwrite = file.uri
                        }
                    ) {
                        Text("Overwrite existing file", color = ErrorRed)
                    }
                    TextButton(onClick = { pendingExistingChoice = null }) {
                        Text("Cancel", color = InkMuted)
                    }
                }
            },
            containerColor = Color.White
        )
    }

    pendingOverwrite?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingOverwrite = null },
            title = {
                Text(
                    text = "Overwrite existing file?",
                    style = MaterialTheme.typography.titleLarge,
                    color = Ink
                )
            },
            text = {
                Text(
                    text = "This permanently replaces the chosen Excel file's current " +
                        "contents with the transactions on this phone. Its existing rows " +
                        "cannot be recovered afterwards.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkMuted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingOverwrite = null
                        coroutineScope.launch { overwriteExistingBackup(uri) }
                    }
                ) {
                    Text("Overwrite file", color = ErrorRed, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingOverwrite = null }) {
                    Text("Cancel", color = InkMuted)
                }
            },
            containerColor = Color.White
        )
    }

    pendingExcelRestore?.let { file ->
        AlertDialog(
            onDismissRequest = { pendingExcelRestore = null },
            title = {
                Text(
                    text = "Restore existing backup?",
                    style = MaterialTheme.typography.titleLarge,
                    color = Ink
                )
            },
            text = {
                Text(
                    text = "This replaces all transactions on this phone with ${file.rowCount} " +
                        "row${if (file.rowCount == 1) "" else "s"} from the chosen Excel file. " +
                        "The file itself is not overwritten now; future changes on this phone " +
                        "will be saved to it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkMuted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingExcelRestore = null
                        coroutineScope.launch { restoreExistingBackup(file) }
                    }
                ) {
                    Text("Restore", color = ControlBlue, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingExcelRestore = null }) {
                    Text("Cancel", color = InkMuted)
                }
            },
            containerColor = Color.White
        )
    }

    if (backupDialogVisible) {
        DriveBackupDialog(
            state = backupState,
            onDismiss = { backupDialogVisible = false },
            onCreate = {
                backupDialogVisible = false
                createBackupLauncher.launch("Expense-Manager-Backup.xlsx")
            },
            onUseExisting = {
                backupDialogVisible = false
                linkExistingLauncher.launch(
                    arrayOf(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "application/vnd.ms-excel",
                        "application/octet-stream"
                    )
                )
            },
            onRestoreExisting = {
                backupDialogVisible = false
                restoreExistingLauncher.launch(
                    arrayOf(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "application/vnd.ms-excel",
                        "application/octet-stream"
                    )
                )
            },
            onMove = {
                backupDialogVisible = false
                moveBackupLauncher.launch("Expense-Manager-Backup.xlsx")
            },
            onBackupNow = {
                coroutineScope.launch {
                    val ok = AppGraph.driveBackup.writeNow()
                    snackbarHostState.showSnackbar(
                        if (ok) "Backup updated" else "Could not update the backup"
                    )
                }
            },
            onUnlink = {
                AppGraph.driveBackup.unlink()
                backupDialogVisible = false
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Auto-backup stopped")
                }
            }
        )
    }
}

private data class PendingExistingFile(
    val uri: Uri,
    val table: List<List<String>>,
    val rowCount: Int
)

@Composable
private fun DriveBackupDialog(
    state: DriveBackupState,
    onDismiss: () -> Unit,
    onCreate: () -> Unit,
    onUseExisting: () -> Unit,
    onRestoreExisting: () -> Unit,
    onMove: () -> Unit,
    onBackupNow: () -> Unit,
    onUnlink: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Google Drive backup",
                style = MaterialTheme.typography.titleLarge,
                color = Ink
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (state.linked) {
                    Text(
                        text = "Auto-backup is on. Every change is written to your chosen " +
                            "Excel file a few seconds later. Restore it with Import " +
                            "Transactions or Bulk transactions.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkMuted
                    )
                    state.lastError?.let { error ->
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ErrorRed
                        )
                    }
                    TextButton(onClick = onRestoreExisting) {
                        Text("Restore from existing Excel file", color = ControlBlue)
                    }
                    TextButton(onClick = onMove) {
                        Text("Move backup to another folder or Drive", color = ControlBlue)
                    }
                    TextButton(onClick = onUnlink) {
                        Text("Stop auto-backup", color = ErrorRed)
                    }
                } else {
                    Text(
                        text = "Choose an Excel file in Google Drive once. Every change is " +
                            "then saved automatically. You can move it to another folder or " +
                            "Drive later.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkMuted
                    )
                    TextButton(onClick = onUseExisting) {
                        Text("Link an existing Excel file", color = ControlBlue)
                    }
                    TextButton(onClick = onRestoreExisting) {
                        Text("Restore from existing Excel file", color = ControlBlue)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = if (state.linked) onBackupNow else onCreate
            ) {
                Text(
                    text = if (state.linked) "Backup now" else "Create new Excel file",
                    color = ControlBlue,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = InkMuted) }
        },
        containerColor = Color.White
    )
}

@Composable
private fun SmsDisclosureDialog(
    onAllow: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Read your bank SMS?",
                style = MaterialTheme.typography.titleLarge,
                color = Ink
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    text = "Expense Manager reads transaction messages from supported " +
                        "banks, cards and payment apps so expenses are added for you.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkMuted
                )
                Text(
                    text = "• Messages stay on this phone; nothing is uploaded.\n" +
                        "• Supported bank messages from 2024 onwards are read.\n" +
                        "• OTPs, offers and personal messages are ignored.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkMuted
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onAllow) {
                Text("Allow SMS access", color = ControlBlue, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Not now", color = InkMuted) }
        },
        containerColor = Color.White
    )
}

@Composable
private fun SmsOffBanner(onEnable: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = ChipBlue,
        shape = RoundedCornerShape(Radius.md)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SMS access is off. Enable it or import a file from the menu.",
                style = MaterialTheme.typography.bodyMedium,
                color = BrandBlueDeep,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onEnable) {
                Text("Enable", color = ControlBlue, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun TreeContent(
    state: TreeUiState,
    onOpen: (PeriodSelection) -> Unit,
    onToggleYear: (Int) -> Unit,
    onToggleAll: () -> Unit,
    onHideYear: (Int) -> Unit,
    onUnhideYear: (Int) -> Unit,
    onOpenCategory: (Category, PeriodSelection) -> Unit,
    onSelectView: (TreeView) -> Unit,
    onSelectCategoryPeriod: (PeriodSelection) -> Unit,
    showSmsBanner: Boolean = false,
    onEnableSms: () -> Unit = {}
) {
    val summary = state.summary ?: return

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Spacing.lg,
            end = Spacing.lg,
            top = Spacing.sm,
            bottom = Spacing.xxxl
        ),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        if (showSmsBanner) {
            item(key = "sms-banner") {
                SmsOffBanner(onEnable = onEnableSms)
            }
        }

        item(key = "view-toggle") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = Spacing.xs),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                HeaderChip(
                    label = "Trends",
                    selected = state.view == TreeView.PERIODS,
                    onClick = { onSelectView(TreeView.PERIODS) }
                )
                HeaderChip(
                    label = "Categories",
                    selected = state.view == TreeView.CATEGORIES,
                    onClick = { onSelectView(TreeView.CATEGORIES) }
                )
            }
        }

        if (state.view == TreeView.PERIODS) {
            item(key = "trend-chart") {
                SpendingTrendCard(
                    points = state.trend,
                    onSelectYear = { point ->
                        onOpen(PeriodSelection.year(point.year))
                    }
                )
            }
        } else {
            item(key = "category-period") {
                CategoryPeriodSelector(
                    period = state.categoryPeriod,
                    years = summary.years,
                    onSelect = onSelectCategoryPeriod
                )
            }
            item(key = "category-chart") {
                CategoryDonutCard(
                    totals = state.categories,
                    periodLabel = periodLabel(state.categoryPeriod)
                )
            }
        }

        item(key = "all") {
            val allSelected = if (state.view == TreeView.CATEGORIES) {
                true
            } else {
                state.selected.scope == Scope.ALL
            }
            TreeRow(
                label = "All",
                amountMinor = if (state.view == TreeView.CATEGORIES) {
                    state.categories.sumOf { it.amountMinor }
                } else {
                    summary.totalMinor
                },
                level = 0,
                // In the period tree only the currently chosen period is dark; the
                // category view has no period selection, so its All row stays active.
                selected = allSelected,
                expandable = state.view == TreeView.PERIODS && summary.years.isNotEmpty(),
                expanded = state.expandedYears.isNotEmpty(),
                leadingIcon = {
                    FolderIcon(tint = if (allSelected) Color.White else BrandBlue)
                },
                onToggleExpand = onToggleAll,
                onClick = {
                    onOpen(
                        if (state.view == TreeView.CATEGORIES) {
                            state.categoryPeriod
                        } else {
                            PeriodSelection.All
                        }
                    )
                }
            )
        }

        if (state.view == TreeView.CATEGORIES) {
            when {
                state.categoriesLoading -> item(key = "categories-loading") {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(Spacing.xxl)
                            .size(24.dp),
                        color = ControlBlue
                    )
                }

                state.categories.isEmpty() -> item(key = "categories-empty") {
                    Text(
                        text = "No categorised expenses yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkMuted,
                        modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.xl)
                    )
                }

                else -> items(
                    items = state.categories,
                    key = { total -> "category-${total.category.id}" }
                ) { total ->
                    TreeRow(
                        label = total.category.name,
                        amountMinor = total.amountMinor,
                        level = 0,
                        leadingIcon = { CategoryBadge(total.category, size = 22.dp) },
                        onClick = { onOpenCategory(total.category, state.categoryPeriod) }
                    )
                }
            }
        } else {
            if (summary.years.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = "No transactions yet. Enable SMS or import a file from the menu.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkMuted,
                        modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.xl)
                    )
                }
            }

            summary.years.forEachIndexed { index, year ->
                item(key = "year-${year.year}") {
                    val selectedYear = state.selected.scope == Scope.YEAR &&
                        state.selected.year == year.year
                    var menuOpen by remember { mutableStateOf(false) }
                    TreeRow(
                        label = year.year.toString(),
                        amountMinor = year.amountMinor,
                        level = 1,
                        selected = selectedYear,
                        expandable = true,
                        expanded = year.year in state.expandedYears,
                        leadingIcon = {
                            CalendarIcon(
                                tint = if (selectedYear) Color.White else BrandBlue
                            )
                        },
                        trailingContent = {
                            Box {
                                IconButton(
                                    onClick = { menuOpen = true },
                                    modifier = Modifier.size(Sizes.touchTarget)
                                ) {
                                    MoreVertIcon(
                                        tint = if (selectedYear) Color.White else InkMuted,
                                        modifier = Modifier.semantics {
                                            contentDescription = "More options for ${year.year}"
                                        }
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuOpen,
                                    onDismissRequest = { menuOpen = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Hide year", color = Ink) },
                                        onClick = {
                                            menuOpen = false
                                            onHideYear(year.year)
                                        }
                                    )
                                }
                            }
                        },
                        onToggleExpand = { onToggleYear(year.year) },
                        onClick = { onOpen(PeriodSelection.year(year.year)) }
                    )
                }

                if (year.year in state.expandedYears) {
                    items(
                        items = year.months,
                        key = { month -> "month-${year.year}-${month.month}" }
                    ) { month ->
                        val selectedMonth = state.selected.scope == Scope.MONTH &&
                            state.selected.year == year.year &&
                            state.selected.month == month.month
                        TreeRow(
                            label = monthShortName(month.month),
                            amountMinor = month.amountMinor,
                            level = 2,
                            selected = selectedMonth,
                            leadingIcon = {
                                CalendarIcon(
                                    tint = if (selectedMonth) Color.White else BrandBlue
                                )
                            },
                            onClick = { onOpen(PeriodSelection.month(year.year, month.month)) }
                        )
                    }
                }
            }

            // HIDE-06 / Q5 / Q7: shown only when at least one hidden year has stored rows.
            if (state.hiddenYearRows.isNotEmpty()) {
                item(key = "hidden-years-header") {
                    Text(
                        text = "Hidden years",
                        style = MaterialTheme.typography.titleSmall,
                        color = InkMuted,
                        modifier = Modifier.padding(horizontal = Spacing.xs, vertical = Spacing.xs)
                    )
                }
                items(
                    items = state.hiddenYearRows,
                    key = { year -> "hidden-year-$year" }
                ) { year ->
                    HiddenYearRow(year = year, onShow = { onUnhideYear(year) })
                }
            }
        }

        item(key = "bottom") { Spacer(Modifier.height(Spacing.sm)) }
    }
}

@Composable
private fun HiddenYearRow(year: Int, onShow: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(Sizes.treeRowHeight)
            .semantics { contentDescription = "$year, hidden year" },
        color = SurfaceCard,
        shape = RoundedCornerShape(Radius.md),
        border = BorderStroke(1.dp, DividerGrey)
    ) {
        Row(
            modifier = Modifier.padding(start = Spacing.sm + 20.dp, end = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CalendarIcon(tint = InkMuted)
            Spacer(Modifier.width(Spacing.md))
            Text(
                text = year.toString(),
                style = MaterialTheme.typography.bodyLarge,
                color = InkMuted,
                maxLines = 1
            )
            Spacer(Modifier.width(Spacing.sm))
            Text(
                text = "Hidden",
                style = MaterialTheme.typography.labelSmall,
                color = InkMuted,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onShow) {
                Text("Show", color = ControlBlue, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun CategoryPeriodSelector(
    period: PeriodSelection,
    years: List<YearTotal>,
    onSelect: (PeriodSelection) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    val visibleYear = period.year ?: years.firstOrNull()?.year

    Box {
        Row(
            modifier = Modifier
                .clickable { open = true }
                .padding(horizontal = Spacing.xs, vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Text(
                text = "Period:",
                style = MaterialTheme.typography.titleMedium,
                color = InkMuted
            )
            Text(
                text = periodLabel(period),
                style = MaterialTheme.typography.titleMedium,
                color = BrandBlue
            )
            ChevronDownIcon(tint = BrandBlue, size = 14.dp)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("All Time") },
                onClick = {
                    open = false
                    onSelect(PeriodSelection.All)
                }
            )
            years.forEach { year ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = year.year.toString(),
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    onClick = {
                        open = false
                        onSelect(PeriodSelection.year(year.year))
                    }
                )
                if (year.year == visibleYear) {
                    year.months.forEach { month ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = monthShortName(month.month),
                                    modifier = Modifier.padding(start = 20.dp)
                                )
                            },
                            onClick = {
                                open = false
                                onSelect(PeriodSelection.month(year.year, month.month))
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TreeTopBar(
    onBackupSettings: () -> Unit,
    onImportBackup: () -> Unit,
    onImportTransactions: () -> Unit,
    onSearch: () -> Unit,
    onFilter: () -> Unit,
    onAdd: () -> Unit,
    onBulkImport: () -> Unit,
    onReconcile: () -> Unit,
    onAccounts: () -> Unit,
    onShowTerms: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    var addMenuOpen by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(
                RoundedCornerShape(
                    bottomStart = Radius.xl,
                    bottomEnd = Radius.xl
                )
            )
            .background(
                Brush.verticalGradient(listOf(HeaderStart, HeaderEnd))
            )
    ) {
        TopAppBar(
            title = {
                Text(
                    text = "Expense Manager",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.combinedClickable(
                        onClick = {},
                        onLongClick = onImportBackup
                    )
                )
            },
            navigationIcon = {
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        MenuIcon(
                            tint = Color.White,
                            modifier = Modifier.semantics { contentDescription = "Menu" }
                        )
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Google Drive backup", color = Ink) },
                            onClick = {
                                menuOpen = false
                                onBackupSettings()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Import transactions", color = Ink) },
                            onClick = {
                                menuOpen = false
                                onImportTransactions()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Reconcile statements", color = Ink) },
                            onClick = {
                                menuOpen = false
                                onReconcile()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Accounts", color = Ink) },
                            onClick = {
                                menuOpen = false
                                onAccounts()
                            }
                        )
                        HorizontalDivider(color = DividerGrey)
                        DropdownMenuItem(
                            text = { Text("Privacy & terms", color = Ink) },
                            onClick = {
                                menuOpen = false
                                onShowTerms()
                            }
                        )
                    }
                }
            },
            actions = {
                IconButton(onClick = onSearch) {
                    SearchIcon(
                        tint = Color.White,
                        modifier = Modifier.semantics { contentDescription = "Search" }
                    )
                }
                IconButton(onClick = onFilter) {
                    FilterIcon(
                        tint = Color.White,
                        modifier = Modifier.semantics { contentDescription = "Filter" }
                    )
                }
                Box {
                    IconButton(onClick = { addMenuOpen = true }) {
                        AddListIcon(
                            tint = Color.White,
                            modifier = Modifier.semantics { contentDescription = "Add transaction" }
                        )
                    }
                    DropdownMenu(
                        expanded = addMenuOpen,
                        onDismissRequest = { addMenuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Single transaction", color = Ink) },
                            onClick = {
                                addMenuOpen = false
                                onAdd()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Bulk transactions", color = Ink) },
                            onClick = {
                                addMenuOpen = false
                                onBulkImport()
                            }
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                titleContentColor = Color.White,
                navigationIconContentColor = Color.White,
                actionIconContentColor = Color.White
            )
        )
    }
}

private val importMonthFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM yyyy", Locale("en", "IN"))

private val monthNameFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("LLLL", Locale("en", "IN"))

private fun monthName(month: Int): String = monthNameFormat.format(Month.of(month))

private fun monthYearLabel(month: YearMonth): String = importMonthFormat.format(month)

private fun monthRangeLabel(range: HistoricFileRange): String = "${importMonthFormat.format(range.firstMonth)} – " +
    importMonthFormat.format(range.lastMonth)

@Composable
private fun ImportPeriodDropdown(
    text: String,
    options: List<Int>,
    optionText: (Int) -> String,
    onSelect: (Int) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { open = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = text, color = ControlBlue, maxLines = 1)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(optionText(option)) },
                    onClick = {
                        open = false
                        onSelect(option)
                    }
                )
            }
        }
    }
}

@Composable
private fun LoadError(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(Spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = InkMuted
        )
        TextButton(onClick = onRetry) { Text("Retry") }
    }
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun TreeContentPreview() {
    val preview = ExpenseSummary(
        scope = Scope.ALL,
        totalMinor = 89_214_500L,
        years = listOf(
            YearTotal(
                year = 2026,
                amountMinor = 49_132_000L,
                months = listOf(
                    MonthTotal(6, 13_196_300L),
                    MonthTotal(5, 8_245_000L),
                    MonthTotal(4, 7_632_000L)
                )
            ),
            YearTotal(year = 2025, amountMinor = 40_082_500L, months = emptyList())
        )
    )
    ExpenseManagerTheme {
        Scaffold(
            containerColor = CanvasBg,
            topBar = { TreeTopBar({}, {}, {}, {}, {}, {}, {}, {}, {}, {}) }
        ) { padding ->
            Box(Modifier.padding(padding)) {
                TreeContent(
                    state = TreeUiState(
                        summary = preview,
                        expandedYears = setOf(2026),
                        loading = false
                    ),
                    onOpen = {},
                    onToggleYear = {},
                    onToggleAll = {},
                    onHideYear = {},
                    onUnhideYear = {},
                    onOpenCategory = { _, _ -> },
                    onSelectView = {},
                    onSelectCategoryPeriod = {}
                )
            }
        }
    }
}
