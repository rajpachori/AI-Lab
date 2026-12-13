package com.rajpachori.expensemanager.ui.reconcile

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rajpachori.expensemanager.data.AppGraph
import com.rajpachori.expensemanager.data.SourceAccount
import com.rajpachori.expensemanager.data.accounts.Account
import com.rajpachori.expensemanager.data.accounts.AccountKind
import com.rajpachori.expensemanager.data.accounts.AccountNumbers
import com.rajpachori.expensemanager.data.accounts.AccountState
import com.rajpachori.expensemanager.data.accounts.AccountGateReport
import com.rajpachori.expensemanager.data.accounts.IdentityGate
import com.rajpachori.expensemanager.data.accounts.UnresolvedAccountGroup
import com.rajpachori.expensemanager.data.export.TransactionExports
import com.rajpachori.expensemanager.data.export.XlsxWriter
import com.rajpachori.expensemanager.data.reconcile.ParsedStatement
import com.rajpachori.expensemanager.data.reconcile.PdfStatementReader
import com.rajpachori.expensemanager.data.reconcile.PendingAccount
import com.rajpachori.expensemanager.data.reconcile.ReconcileDraft
import com.rajpachori.expensemanager.data.reconcile.ReconcileOutcome
import com.rajpachori.expensemanager.data.reconcile.ReconcileSession
import com.rajpachori.expensemanager.data.reconcile.ReconcileStage
import com.rajpachori.expensemanager.data.reconcile.StatementDetector
import com.rajpachori.expensemanager.data.reconcile.StatementKind
import com.rajpachori.expensemanager.data.reconcile.StatementVerdicts
import com.rajpachori.expensemanager.data.reconcile.accountKind
import com.rajpachori.expensemanager.data.reconcile.label
import com.rajpachori.expensemanager.data.reconcile.pendingConfirmations
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Institution
import com.rajpachori.expensemanager.model.Instrument
import com.rajpachori.expensemanager.model.PaymentSource
import com.rajpachori.expensemanager.model.Transaction
import com.rajpachori.expensemanager.ui.components.BackArrowIcon
import com.rajpachori.expensemanager.ui.components.HeaderBackground
import com.rajpachori.expensemanager.ui.components.WhiteStatusBarIcons
import com.rajpachori.expensemanager.ui.format.formatInr
import com.rajpachori.expensemanager.ui.theme.ControlGreen
import com.rajpachori.expensemanager.ui.theme.CanvasBg
import com.rajpachori.expensemanager.ui.theme.ErrorRed
import com.rajpachori.expensemanager.ui.theme.IncomeGreen
import com.rajpachori.expensemanager.ui.theme.Ink
import com.rajpachori.expensemanager.ui.theme.InkMuted
import com.rajpachori.expensemanager.ui.theme.Spacing
import com.rajpachori.expensemanager.ui.theme.SurfaceCard
import com.rajpachori.expensemanager.ui.theme.SurfaceMuted
import com.rajpachori.expensemanager.ui.theme.WarningOrange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val monthLabel: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)
private val rowDateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)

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
    val restored by remember { mutableStateOf(AppGraph.reconcileDraft.draft) }
    // A run found on disk at launch is offered, not forced: the user may have moved on (D81).
    var pendingRestore by remember { mutableStateOf(AppGraph.reconcileDraft.pendingRestore) }
    var from by remember { mutableStateOf(restored?.from ?: now.minusMonths(1)) }
    var to by remember { mutableStateOf(restored?.to ?: now.minusMonths(1)) }
    var busy by remember { mutableStateOf(false) }
    var stage by remember { mutableStateOf<ReconcileStage?>(restored?.stage) }
    var outcomes by remember { mutableStateOf(restored?.outcomes ?: emptyList<ReconcileOutcome>()) }
    var mismatches by remember { mutableStateOf(restored?.mismatches ?: emptyList<Transaction>()) }
    var error by remember { mutableStateOf<String?>(null) }
    var pendingStatements by remember {
        mutableStateOf(restored?.pendingStatements ?: emptyList<ParsedStatement>())
    }
    var pendingFailures by remember {
        mutableStateOf(restored?.pendingFailures ?: emptyList<ReconcileOutcome>())
    }
    // The dialog is opened by Continue when there is something to confirm, never restored
    // from the draft: a saved run carries the accounts it *found*, and an empty list there
    // means "none", not "ask anyway" (D98).
    var newAccounts by remember { mutableStateOf<List<PendingAccount>?>(null) }
    var gate by remember { mutableStateOf(restored?.gate) }

    // Accounts read from the statements, waiting to be confirmed. Kept apart from the dialog
    // state so parsing can note them without popping a dialog over the completeness verdict
    // (D85); the dialog opens once the user continues.
    var foundAccounts by remember { mutableStateOf(restored?.newAccounts.orEmpty()) }

    // A gate row whose suffix is shorter than four digits cannot be confirmed until the user
    // supplies the rest (D90). These two carry that one account and the rows it will own.
    var completing by remember { mutableStateOf<PendingAccount?>(null) }
    var completingRows by remember { mutableStateOf<List<Transaction>>(emptyList()) }

    // Keep the run available after the screen goes away, so opening Menu → Accounts to
    // add a missing account no longer throws the batch away (D76), and so a crash mid-run
    // can be resumed (D81). A restored run is not overwritten until the user answers the
    // banner, or an untouched launch would delete the very draft it is offering.
    LaunchedEffect(from, to, stage, outcomes, mismatches, pendingStatements, pendingFailures, gate, foundAccounts) {
        if (stage == null && pendingRestore != null) return@LaunchedEffect
        AppGraph.reconcileDraft.save(
            ReconcileDraft(
                from = from,
                to = to,
                stage = stage ?: ReconcileStage.PARSED,
                outcomes = outcomes,
                mismatches = mismatches,
                pendingStatements = pendingStatements,
                pendingFailures = pendingFailures,
                gate = gate,
                newAccounts = foundAccounts,
            ),
        )
    }

    WhiteStatusBarIcons()

    fun inDuration(transaction: Transaction): Boolean {
        val date = transaction.occurredAt.atZone(AppZone).toLocalDate()
        return !date.isBefore(from.atDay(1)) && !date.isAfter(to.atEndOfMonth())
    }

    fun startMatching(statements: List<ParsedStatement>, failures: List<ReconcileOutcome>) {
        scope.launch {
            busy = true
            val snapshot = AppGraph.transactions.snapshot()
            val report = withContext(Dispatchers.IO) {
                val session = ReconcileSession(snapshot, AppGraph.accounts)
                val parsedOutcomes = failures.toMutableList()
                val rows = mutableListOf<Transaction>()
                statements.forEach { statement ->
                    val result = session.reconcile(statement, from, to)
                    parsedOutcomes += result.outcome
                    rows += result.mismatches
                }
                parsedOutcomes to rows
            }
            outcomes = report.first
            mismatches = report.second
            // The statements stay for a re-run, which is what F16-S04 needs; the failures
            // stay so a re-run reports them again instead of silently dropping them.
            gate = null
            stage = ReconcileStage.MATCHED
            busy = false
        }
    }

    fun checkGate(statements: List<ParsedStatement>, failures: List<ReconcileOutcome>) {
        scope.launch {
            busy = true
            val rows = AppGraph.transactions.snapshot().filter { !it.deleted && inDuration(it) }
            val report = IdentityGate.review(rows, AppGraph.accounts)
            busy = false
            gate = report
            if (report.isClear) {
                startMatching(statements, failures)
            } else {
                stage = ReconcileStage.GATED
            }
        }
    }

    fun afterParsing(parsed: List<ParsedStatement>, failures: List<ReconcileOutcome>) {
        val new = parsed.mapNotNull { statement ->
            val kind = statement.kind.accountKind
            val existing = AppGraph.accounts.find(statement.bank, kind, statement.accountLast4)
            if (existing == null) PendingAccount(statement.bank, kind, statement.accountLast4) else null
        }.distinctBy { it.key }

        pendingStatements = parsed
        pendingFailures = failures
        foundAccounts = new
        // The verdict comes first: a weak file is explained before matching spends time on
        // it, and before the user is asked to resolve accounts for rows it cannot match
        // (D85, F17-S01).
        stage = ReconcileStage.REVIEW
    }

    fun clearResults() {
        outcomes = emptyList()
        mismatches = emptyList()
        gate = null
        pendingStatements = emptyList()
        pendingFailures = emptyList()
        newAccounts = null
        foundAccounts = emptyList()
        stage = null
        AppGraph.reconcileDraft.clear()
    }

    fun assign(rows: List<Transaction>, account: Account) {
        scope.launch {
            busy = true
            withContext(Dispatchers.IO) {
                rows.forEach { transaction ->
                    val instrument = when {
                        transaction.instrument == Instrument.UNKNOWN ->
                            if (account.kind == AccountKind.CREDIT_CARD) {
                                Instrument.CREDIT_CARD
                            } else {
                                Instrument.BANK
                            }
                        account.kind == AccountKind.CREDIT_CARD -> Instrument.CREDIT_CARD
                        else -> transaction.instrument
                    }
                    AppGraph.transactions.patch(
                        transaction.id,
                        source = PaymentSource(
                            instrument = instrument,
                            institution = Institution(account.id, account.bank, account.last4),
                        ),
                    )
                }
            }
            busy = false
            checkGate(pendingStatements, pendingFailures)
        }
    }

    fun addAndAssign(
        rows: List<Transaction>,
        group: UnresolvedAccountGroup,
        kind: AccountKind?,
    ) {
        val bank = group.bank ?: return
        val last4 = group.last4 ?: return
        val resolvedKind = kind ?: group.kind ?: return
        // Fewer than four digits cannot identify an account (D90), so ask for the rest
        // instead of creating one from a mask.
        if (AccountNumbers.digitsOf(last4).orEmpty().length < AccountNumbers.LENGTH) {
            completingRows = rows
            completing = PendingAccount(bank, resolvedKind, last4)
            return
        }
        val account = AppGraph.accounts.confirm(bank, resolvedKind, last4) ?: return
        assign(rows, account)
    }

    fun assignCashOrWallet(rows: List<Transaction>, instrument: Instrument) {
        scope.launch {
            busy = true
            withContext(Dispatchers.IO) {
                rows.forEach { transaction ->
                    AppGraph.transactions.patch(
                        transaction.id,
                        source = PaymentSource(instrument, null),
                    )
                }
            }
            busy = false
            checkGate(pendingStatements, pendingFailures)
        }
    }

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(TransactionExports.XLSX_MIME),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = XlsxWriter.write(
                        mismatches,
                        includeTotal = false,
                        accountLabel = { row -> AppGraph.accountLabel(row) },
                    )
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
            gate = null
            newAccounts = null
            pendingStatements = emptyList()
            pendingFailures = emptyList()
            stage = null
            val parsed = withContext(Dispatchers.IO) {
                runCatching {
                    val statements = mutableListOf<ParsedStatement>()
                    val failures = mutableListOf<ReconcileOutcome>()
                    uris.forEach { uri ->
                        val name = displayName(context, uri)
                        try {
                            val pages = PdfStatementReader.read(context, uri)
                            val statement = StatementDetector.parse(name, pages)
                            if (statement == null) {
                                failures += unsupported(name, StatementDetector.diagnosis(pages))
                            } else {
                                statements += statement
                            }
                        } catch (failure: Exception) {
                            failures += failed(name, failure.message ?: "Could not read this PDF")
                        }
                    }
                    statements to failures
                }
            }
            parsed.onSuccess { (statements, failures) ->
                if (statements.isEmpty()) {
                    outcomes = failures
                    error = "No supported statements were read."
                } else {
                    afterParsing(statements, failures)
                }
            }.onFailure {
                error = "Could not reconcile the selected files. Try again."
            }
            busy = false
        }
    }

    newAccounts?.takeIf { it.isNotEmpty() }?.let { accounts ->
        PendingAccountsDialog(
            accounts = accounts,
            title = if (accounts.any { it.needsLastFour }) {
                "Complete the account"
            } else {
                "Add new accounts?"
            },
            intro = if (accounts.any { it.needsLastFour }) {
                "This statement does not print all four digits. Enter them from the card " +
                    "or statement - an SMS mask is not enough to identify an account."
            } else {
                "These accounts were found in the statements. Confirm them so they can be " +
                    "used for matching."
            },
            onConfirm = { resolved ->
                accounts.forEach { pending ->
                    resolved[pending.key]?.let { digits ->
                        AppGraph.accounts.confirm(pending.bank, pending.kind, digits)
                    }
                }
                newAccounts = null
                foundAccounts = emptyList()
                checkGate(pendingStatements, pendingFailures)
            },
            onCancel = {
                newAccounts = null
                foundAccounts = emptyList()
                pendingStatements = emptyList()
                pendingFailures = emptyList()
                stage = null
                scope.launch {
                    snackbarHostState.showSnackbar("Reconciliation cancelled")
                }
            },
        )
    }

    completing?.let { pending ->
        val rows = completingRows
        PendingAccountsDialog(
            accounts = listOf(pending),
            title = "Complete the account",
            intro = "This transaction came from a message that masked the account. Enter " +
                "the four digits from the card or statement so it can be matched.",
            onConfirm = { resolved ->
                completing = null
                completingRows = emptyList()
                val digits = resolved[pending.key] ?: return@PendingAccountsDialog
                val account = AppGraph.accounts.confirm(pending.bank, pending.kind, digits)
                if (account != null) assign(rows, account)
            },
            onCancel = {
                completing = null
                completingRows = emptyList()
            },
        )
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
            val unfinished = pendingRestore
            if (unfinished != null) {
                ResumeBanner(
                    draft = unfinished,
                    onResume = {
                        val run = AppGraph.reconcileDraft.takePendingRestore() ?: return@ResumeBanner
                        pendingRestore = null
                        from = run.from
                        to = run.to
                        outcomes = emptyList()
                        mismatches = emptyList()
                        gate = null
                        error = null
                        pendingStatements = run.statementsForRerun
                        pendingFailures = run.pendingFailures
                        // The stored list was built before those accounts were confirmed, so
                        // re-offering them asks the user to add what they already have.
                        foundAccounts = pendingConfirmations(run.newAccounts) { pending ->
                            AppGraph.accounts.find(pending.bank, pending.kind, pending.last4) != null
                        }.orEmpty()
                        newAccounts = null
                        stage = run.stage
                        // A draft stopped at the verdict only needs its statements back;
                        // every other stage re-runs the gate and matching (D81/D85).
                        if (run.stage != ReconcileStage.REVIEW) {
                            checkGate(run.statementsForRerun, run.pendingFailures)
                        }
                    },
                    onDiscard = {
                        AppGraph.reconcileDraft.takePendingRestore()
                        pendingRestore = null
                        clearResults()
                    },
                )
            }

            Text(
                text = "Choose the duration first",
                style = MaterialTheme.typography.titleMedium,
                color = Ink,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Only statement rows inside this range are matched. Every bank/card " +
                    "row must have a confirmed account before reconciliation can run.",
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
                enabled = !busy && gate == null,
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

            if (stage == ReconcileStage.REVIEW) {
                StatementReview(
                    statements = pendingStatements,
                    failures = pendingFailures,
                    busy = busy,
                    onContinue = {
                        newAccounts = pendingConfirmations(foundAccounts) { pending ->
                            AppGraph.accounts.find(pending.bank, pending.kind, pending.last4) != null
                        }
                        if (newAccounts == null) {
                            checkGate(pendingStatements, pendingFailures)
                        }
                    },
                    onChooseAgain = { clearResults() },
                )
            }

            val pendingGate = gate
            if (pendingGate != null && !pendingGate.isClear) {
                Text(
                    text = "Resolve accounts before reconciling",
                    style = MaterialTheme.typography.titleMedium,
                    color = Ink,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "${pendingGate.unresolved} bank/card rows need an account. " +
                        "Cash and wallet rows are outside reconciliation.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ErrorRed,
                )
                pendingGate.groups.forEach { group ->
                    ResolveGroupCard(
                        group = group,
                        accounts = AppGraph.accounts.all(),
                        onAssign = { rows, account -> assign(rows, account) },
                        onAdd = { rows, kind -> addAndAssign(rows, group, kind) },
                        onCash = { rows -> assignCashOrWallet(rows, Instrument.CASH) },
                        onWallet = { rows -> assignCashOrWallet(rows, Instrument.WALLET) },
                    )
                }
            }

            if (outcomes.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Results",
                        style = MaterialTheme.typography.titleMedium,
                        color = Ink,
                        fontWeight = FontWeight.SemiBold,
                    )
                    TextButton(onClick = { clearResults() }) {
                        Text("Clear", color = InkMuted)
                    }
                }
                if (pendingStatements.isNotEmpty()) {
                    // The statements are retained after matching, so coverage can be re-run
                    // against the same batch instead of picking the PDFs again (F16-S04).
                    OutlinedButton(
                        onClick = { checkGate(pendingStatements, pendingFailures) },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ControlGreen),
                    ) {
                        Text("Rerun matching", fontWeight = FontWeight.SemiBold)
                    }
                }
                outcomes.forEach { outcome -> OutcomeCard(outcome) }

                val statementRows = outcomes.filter { it.error == null }.sumOf { it.parsedRows }
                val matchedRows = outcomes.sumOf { it.matched }
                val probableRows = outcomes.sumOf { it.probable }
                val missingRows = outcomes.sumOf { it.missing }
                val incomplete = outcomes.any {
                    it.error == null && it.file.control?.ok == false
                }
                if (statementRows > 0) {
                    val percent = matchedRows * 100 / statementRows
                    Text(
                        text = "Coverage: $matchedRows / $statementRows statement rows " +
                            "($percent%)",
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (missingRows == 0 && probableRows == 0 && !incomplete) {
                            Ink
                        } else {
                            ErrorRed
                        },
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = when {
                            incomplete -> "Statement not fully parsed. Fix the parser before exporting."
                            missingRows == 0 && probableRows == 0 -> "Complete for this duration."
                            matchedRows == 0 && probableRows == 0 ->
                                "No transactions found on the statement's account for this " +
                                    "duration. Check that this is the account your SMS " +
                                    "transactions are recorded against."
                            else -> "$missingRows missing, $probableRows probable."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (missingRows == 0 && probableRows == 0 && !incomplete) {
                            InkMuted
                        } else {
                            ErrorRed
                        },
                    )
                }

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
                        enabled = !incomplete,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = ControlGreen),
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

/**
 * The completeness verdict, shown before matching starts (F17-S01, D85). It explains why a
 * file will block the mismatch Excel instead of leaving the user to discover it at export
 * time, and it never blocks matching: the row-level results are how a weak statement gets
 * diagnosed in the first place.
 */
@Composable
private fun StatementReview(
    statements: List<ParsedStatement>,
    failures: List<ReconcileOutcome>,
    busy: Boolean,
    onContinue: () -> Unit,
    onChooseAgain: () -> Unit,
) {
    val verdicts = remember(statements, failures) {
        StatementVerdicts.of(statements, failures)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SurfaceCard,
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier.padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(
                text = "Check the statements first",
                style = MaterialTheme.typography.titleMedium,
                color = Ink,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = StatementVerdicts.summary(verdicts),
                style = MaterialTheme.typography.bodyMedium,
                color = InkMuted,
            )

            verdicts.forEach { verdict ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    Text(
                        text = if (verdict.ok) "✓" else "✗",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (verdict.ok) IncomeGreen else ErrorRed,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = verdict.fileName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Ink,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = verdict.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (verdict.ok) InkMuted else ErrorRed,
                        )
                        // The line the check stopped on (F17-S02, D96). The parser records it
                        // while the printed words are still available, so the verdict can
                        // name it instead of leaving a count to argue with.
                        verdict.offending?.let { line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodySmall,
                                color = InkMuted,
                            )
                        }
                    }
                }
            }

            if (verdicts.any { !it.ok }) {
                // The hard stop stays on the export (D64/D67); saying so here is what makes
                // an incomplete statement actionable rather than mysterious.
                Text(
                    text = "An incomplete statement cannot be exported as a mismatch " +
                        "Excel, even if matching runs.",
                    style = MaterialTheme.typography.bodySmall,
                    color = WarningOrange,
                )
            }

            Button(
                onClick = onContinue,
                enabled = !busy && statements.isNotEmpty(),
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
                    Text("Continue to matching", fontWeight = FontWeight.SemiBold)
                }
            }
            TextButton(onClick = onChooseAgain, enabled = !busy) {
                Text("Choose files again", color = InkMuted)
            }
        }
    }
}

/**
 * Offers a run recovered from disk after process death (D81). Shown instead of the stale
 * results, because the transaction set may have changed while the app was closed.
 */
@Composable
private fun ResumeBanner(
    draft: ReconcileDraft,
    onResume: () -> Unit,
    onDiscard: () -> Unit,
) {
    val statements = draft.statementsForRerun
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SurfaceMuted,
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier.padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text(
                text = "Unfinished reconciliation",
                style = MaterialTheme.typography.titleMedium,
                color = Ink,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = buildString {
                    append(monthLabel.format(draft.from))
                    if (draft.from != draft.to) append(" – ").append(monthLabel.format(draft.to))
                    append(" · ")
                    append(if (statements.size == 1) "1 statement" else "${statements.size} statements")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = InkMuted,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = ControlGreen),
                ) {
                    Text("Resume", fontWeight = FontWeight.SemiBold)
                }
                TextButton(onClick = onDiscard) {
                    Text("Discard", color = InkMuted)
                }
            }
        }
    }
}

/**
 * Confirms accounts found in a statement, asking for the last four digits when the statement
 * did not print them (D90). One dialog serves both the review list and a single gate row, so
 * the rule and the wording only exist once.
 */
@Composable
private fun PendingAccountsDialog(
    accounts: List<PendingAccount>,
    title: String,
    intro: String,
    onConfirm: (Map<String, String>) -> Unit,
    onCancel: () -> Unit,
) {
    // The field starts empty even when the statement printed a partial mask. Pre-filling it
    // with "870" left no room to type the leading digit, and the SBI card's two-digit mask
    // made that impossible rather than merely awkward; the supporting text already says
    // which digits the answer has to end with (D92).
    var inputs by remember(accounts) {
        mutableStateOf(accounts.associate { it.key to "" })
    }
    var error by remember(accounts) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(title, color = Ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(
                    text = intro,
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkMuted,
                )
                accounts.forEach { pending ->
                    Text(
                        text = "• ${pending.display}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Ink,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (pending.needsLastFour) {
                        OutlinedTextField(
                            value = inputs[pending.key].orEmpty(),
                            onValueChange = { value ->
                                inputs = inputs + (
                                    pending.key to value
                                        .filter { it.isDigit() }
                                        .take(AccountNumbers.LENGTH)
                                    )
                            },
                            label = { Text("All four digits") },
                            supportingText = {
                                Text(
                                    "Must end with ${pending.last4}. Copy them from the " +
                                        "card or statement, never from an SMS.",
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                error?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorRed,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val resolved = mutableMapOf<String, String>()
                    var problem: String? = null
                    accounts.forEach { pending ->
                        val typed = inputs[pending.key].orEmpty()
                        val mask = AccountNumbers.digitsOf(pending.last4).orEmpty()
                        when {
                            typed.length != AccountNumbers.LENGTH -> problem =
                                "Enter all four digits for ${pending.display}."
                            mask.isNotEmpty() && !typed.endsWith(mask) -> problem =
                                "The four digits for ${pending.display} must end with $mask."
                            else -> resolved[pending.key] = typed
                        }
                    }
                    val blocking = problem
                    if (blocking == null) onConfirm(resolved) else error = blocking
                },
            ) {
                Text("Add and continue", color = ControlGreen, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text("Cancel", color = InkMuted) }
        },
        containerColor = Color.White,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ResolveGroupCard(
    group: UnresolvedAccountGroup,
    accounts: List<Account>,
    onAssign: (List<Transaction>, Account) -> Unit,
    onAdd: (List<Transaction>, AccountKind?) -> Unit,
    onCash: (List<Transaction>) -> Unit,
    onWallet: (List<Transaction>) -> Unit,
) {
    var selected by remember(group) {
        mutableStateOf(group.transactions.map { it.id }.toSet())
    }
    val smsOpen = remember(group) { mutableStateMapOf<String, Boolean>() }
    val selectedRows = group.transactions.filter { it.id in selected }
    val candidates = accounts.filter { account ->
        (group.bank == null || account.bank == group.bank) &&
            (group.kind == null || account.kind == group.kind) &&
            (group.last4 == null || account.last4 == group.last4)
    }
    val typeLabel = when (group.kind) {
        AccountKind.SAVINGS -> "savings"
        AccountKind.CREDIT_CARD -> "card"
        null -> "type unknown"
    }
    Surface(
        color = SurfaceCard,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            val label = buildString {
                append(group.bank ?: "Unknown bank")
                group.last4?.let { append(" $it") }
            }
            Text(
                text = "$label · $typeLabel · ${group.transactions.size} rows",
                style = MaterialTheme.typography.titleSmall,
                color = Ink,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = when (group.state) {
                    AccountState.MISSING -> "Missing the last 4 digits"
                    AccountState.UNKNOWN -> "This account is not in the catalogue"
                    AccountState.AMBIGUOUS -> "More than one account matches"
                    else -> ""
                },
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                TextButton(
                    onClick = { selected = group.transactions.map { it.id }.toSet() },
                ) {
                    Text("Select all", color = ControlGreen)
                }
                TextButton(onClick = { selected = emptySet() }) {
                    Text("Clear", color = InkMuted)
                }
                Text(
                    text = "${selectedRows.size} selected",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted,
                )
            }

            group.transactions.sortedBy { it.occurredAt }.forEach { transaction ->
                val checked = transaction.id in selected
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { isChecked ->
                            selected = if (isChecked) {
                                selected + transaction.id
                            } else {
                                selected - transaction.id
                            }
                        },
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = rowDateFormat.format(
                                transaction.occurredAt.atZone(AppZone).toLocalDate(),
                            ) + " · " + transaction.merchant,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Ink,
                        )
                        Text(
                            text = "${formatInr(transaction.amountMinor)} · " +
                                "${transaction.direction.accessibleLabel} · " +
                                SourceAccount.of(
                                    transaction,
                                    AppGraph.accounts.accountFor(transaction)?.displayName,
                                ).label,
                            style = MaterialTheme.typography.bodySmall,
                            color = InkMuted,
                        )
                        transaction.sourceSms?.body?.takeIf { it.isNotBlank() }?.let { body ->
                            val open = smsOpen[transaction.id] != false
                            TextButton(
                                onClick = { smsOpen[transaction.id] = !open },
                                contentPadding = PaddingValues(0.dp),
                            ) {
                                Text(
                                    text = if (open) "Hide SMS" else "Show SMS",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ControlGreen,
                                )
                            }
                            if (open) {
                                Surface(
                                    color = SurfaceMuted,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = Spacing.sm),
                                ) {
                                    Column(modifier = Modifier.padding(Spacing.sm)) {
                                        Text(
                                            text = "SMS from ${transaction.sourceSms.sender}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = InkMuted,
                                        )
                                        Text(
                                            text = body,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Ink,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                candidates.forEach { account ->
                    OutlinedButton(
                        onClick = { onAssign(selectedRows, account) },
                        enabled = selectedRows.isNotEmpty(),
                    ) {
                        Text(account.displayName, color = ControlGreen)
                    }
                }
                if (group.state == AccountState.UNKNOWN && group.bank != null && group.last4 != null) {
                    if (group.kind != null) {
                        OutlinedButton(
                            onClick = { onAdd(selectedRows, group.kind) },
                            enabled = selectedRows.isNotEmpty(),
                        ) {
                            Text(
                                "Add ${if (group.kind == AccountKind.CREDIT_CARD) "card" else "account"}",
                                color = ControlGreen,
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onAdd(selectedRows, AccountKind.SAVINGS) },
                            enabled = selectedRows.isNotEmpty(),
                        ) {
                            Text("Add as savings", color = ControlGreen)
                        }
                        OutlinedButton(
                            onClick = { onAdd(selectedRows, AccountKind.CREDIT_CARD) },
                            enabled = selectedRows.isNotEmpty(),
                        ) {
                            Text("Add as card", color = ControlGreen)
                        }
                    }
                }
                OutlinedButton(
                    onClick = { onCash(selectedRows) },
                    enabled = selectedRows.isNotEmpty(),
                ) {
                    Text("Cash", color = InkMuted)
                }
                OutlinedButton(
                    onClick = { onWallet(selectedRows) },
                    enabled = selectedRows.isNotEmpty(),
                ) {
                    Text("Wallet", color = InkMuted)
                }
            }
            if (candidates.isEmpty() && group.state == AccountState.MISSING) {
                Text(
                    text = "No confirmed ${group.bank ?: "bank"} account yet. " +
                        "Add it from Menu → Accounts, then run reconciliation again.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorRed,
                )
            }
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
                    text = "${outcome.file.kind.label} · " +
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
                if (outcome.matched == 0 && outcome.probable == 0 && outcome.parsedRows > 0) {
                    Text(
                        text = "Nothing on this account matched. Check that the statement " +
                            "and your transactions use the same account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorRed,
                    )
                }
                outcome.file.control?.let { control ->
                    if (!control.ok) {
                        Text(
                            text = "Statement not fully parsed: ${control.detail}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ErrorRed,
                        )
                        control.offending?.let { line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodySmall,
                                color = InkMuted,
                            )
                        }
                    }
                }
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

private fun unsupported(name: String, reason: String) = ReconcileOutcome(
    file = ParsedStatement(
        fileName = name,
        kind = StatementKind.HDFC_SAVINGS,
        accountLast4 = "",
        periodStart = null,
        periodEnd = null,
        rows = emptyList(),
    ),
    parsedRows = 0,
    matched = 0,
    probable = 0,
    missing = 0,
    // Both halves are generated rather than written out: the list comes from StatementKind
    // so it cannot go stale again, and the reason names what the detector saw, so a stale
    // APK can be told apart from the wrong PDF without another round trip (D92).
    error = "Unsupported statement layout. $reason Supported: " +
        StatementKind.entries.joinToString { it.label } + ".",
)

private fun failed(name: String, message: String) = ReconcileOutcome(
    file = ParsedStatement(
        fileName = name,
        kind = StatementKind.HDFC_SAVINGS,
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
