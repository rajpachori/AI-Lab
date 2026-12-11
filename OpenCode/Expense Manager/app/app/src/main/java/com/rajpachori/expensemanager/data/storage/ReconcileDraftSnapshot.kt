package com.rajpachori.expensemanager.data.storage

import com.rajpachori.expensemanager.data.accounts.AccountGateReport
import com.rajpachori.expensemanager.data.accounts.AccountKind
import com.rajpachori.expensemanager.data.accounts.AccountState
import com.rajpachori.expensemanager.data.accounts.UnresolvedAccountGroup
import com.rajpachori.expensemanager.data.reconcile.ParsedStatement
import com.rajpachori.expensemanager.data.reconcile.PendingAccount
import com.rajpachori.expensemanager.data.reconcile.ReconcileDraft
import com.rajpachori.expensemanager.data.reconcile.ReconcileOutcome
import com.rajpachori.expensemanager.data.reconcile.ReconcileStage
import com.rajpachori.expensemanager.data.reconcile.StatementControl
import com.rajpachori.expensemanager.data.reconcile.StatementKind
import com.rajpachori.expensemanager.data.reconcile.StatementRow
import com.rajpachori.expensemanager.model.Direction
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

/**
 * On-disk shape of the last reconciliation run (D81).
 *
 * Domain models stay annotation-free, exactly like [StoredTransaction]: this file maps
 * `ReconcileDraft` to plain data and back, so a schema change never reaches the UI layer.
 *
 * The PDF bytes and their `content://` URIs are deliberately absent — they expire — but the
 * parsed rows are kept, which is what a re-run needs. A version bump that cannot be read
 * returns null instead of throwing: losing an old draft is cheaper than crashing on launch.
 */
@Serializable
data class StoredReconcileDraft(
    val version: Int = ReconcileDraftCodec.CurrentVersion,
    val savedAtEpochMillis: Long,
    val from: String,
    val to: String,
    val stage: String,
    val outcomes: List<StoredOutcome> = emptyList(),
    val mismatches: List<StoredTransaction> = emptyList(),
    val pendingStatements: List<StoredStatement> = emptyList(),
    val pendingFailures: List<StoredOutcome> = emptyList(),
    val gate: StoredGate? = null,
    val newAccounts: List<StoredPendingAccount> = emptyList(),
)

@Serializable
data class StoredStatement(
    val fileName: String,
    val kind: String,
    val accountLast4: String,
    val periodStartEpochDay: Long? = null,
    val periodEndEpochDay: Long? = null,
    val rows: List<StoredStatementRow> = emptyList(),
    val skipped: Int = 0,
    val bank: String = "HDFC",
    val control: StoredControl? = null,
)

@Serializable
data class StoredStatementRow(
    val dateEpochDay: Long,
    val timeSecondOfDay: Int? = null,
    val description: String,
    val amountMinor: Long,
    val direction: String,
    val reference: String? = null,
    val kind: String,
    val accountLast4: String,
    val balanceMinor: Long? = null,
)

@Serializable
data class StoredControl(
    val ok: Boolean,
    val detail: String,
)

@Serializable
data class StoredOutcome(
    val file: StoredStatement,
    val parsedRows: Int,
    val matched: Int,
    val probable: Int,
    val missing: Int,
    val error: String? = null,
)

@Serializable
data class StoredGate(
    val exact: Int,
    val cashOrWallet: Int,
    val groups: List<StoredUnresolvedGroup> = emptyList(),
)

@Serializable
data class StoredUnresolvedGroup(
    val bank: String? = null,
    val kind: String? = null,
    val last4: String? = null,
    val state: String,
    val transactions: List<StoredTransaction> = emptyList(),
)

@Serializable
data class StoredPendingAccount(
    val bank: String,
    val kind: String,
    val last4: String,
)

object ReconcileDraftCodec {

    const val CurrentVersion = 1

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(draft: ReconcileDraft, savedAt: Instant = Instant.now()): String =
        json.encodeToString(toStored(draft, savedAt.toEpochMilli()))

    /** Null means the file is unreadable or from a newer build, not that it was empty. */
    fun decode(text: String): ReconcileDraft? = runCatching {
        val stored = json.decodeFromString<StoredReconcileDraft>(text)
        if (stored.version != CurrentVersion) null else toDomain(stored)
    }.getOrNull()

    private fun toStored(draft: ReconcileDraft, savedAt: Long) = StoredReconcileDraft(
        savedAtEpochMillis = savedAt,
        from = draft.from.toString(),
        to = draft.to.toString(),
        stage = draft.stage.name,
        outcomes = draft.outcomes.map(::outcomeToStored),
        mismatches = draft.mismatches.map(TransactionCodec::toStored),
        pendingStatements = draft.pendingStatements.map(::statementToStored),
        pendingFailures = draft.pendingFailures.map(::outcomeToStored),
        gate = draft.gate?.let(::gateToStored),
        newAccounts = draft.newAccounts.map {
            StoredPendingAccount(bank = it.bank, kind = it.kind.name, last4 = it.last4)
        },
    )

    private fun toDomain(stored: StoredReconcileDraft) = ReconcileDraft(
        from = YearMonth.parse(stored.from),
        to = YearMonth.parse(stored.to),
        // A draft written by a build with a different stage set must not crash the launch:
        // the worst case is reopening at PARSED, which offers the statements again (D85).
        stage = runCatching { ReconcileStage.valueOf(stored.stage) }
            .getOrDefault(ReconcileStage.PARSED),
        outcomes = stored.outcomes.map(::outcomeToDomain),
        mismatches = stored.mismatches.map(TransactionCodec::toDomain),
        pendingStatements = stored.pendingStatements.map(::statementToDomain),
        pendingFailures = stored.pendingFailures.map(::outcomeToDomain),
        gate = stored.gate?.let(::gateToDomain),
        newAccounts = stored.newAccounts.map {
            PendingAccount(bank = it.bank, kind = AccountKind.valueOf(it.kind), last4 = it.last4)
        },
    )

    private fun statementToStored(statement: ParsedStatement) = StoredStatement(
        fileName = statement.fileName,
        kind = statement.kind.name,
        accountLast4 = statement.accountLast4,
        periodStartEpochDay = statement.periodStart?.toEpochDay(),
        periodEndEpochDay = statement.periodEnd?.toEpochDay(),
        rows = statement.rows.map {
            StoredStatementRow(
                dateEpochDay = it.date.toEpochDay(),
                timeSecondOfDay = it.time?.toSecondOfDay(),
                description = it.description,
                amountMinor = it.amountMinor,
                direction = it.direction.name,
                reference = it.reference,
                kind = it.kind.name,
                accountLast4 = it.accountLast4,
                balanceMinor = it.balanceMinor,
            )
        },
        skipped = statement.skipped,
        bank = statement.bank,
        control = statement.control?.let { StoredControl(ok = it.ok, detail = it.detail) },
    )

    private fun statementToDomain(stored: StoredStatement) = ParsedStatement(
        fileName = stored.fileName,
        kind = StatementKind.valueOf(stored.kind),
        accountLast4 = stored.accountLast4,
        periodStart = stored.periodStartEpochDay?.let(LocalDate::ofEpochDay),
        periodEnd = stored.periodEndEpochDay?.let(LocalDate::ofEpochDay),
        rows = stored.rows.map {
            StatementRow(
                date = LocalDate.ofEpochDay(it.dateEpochDay),
                time = it.timeSecondOfDay?.let { second -> LocalTime.ofSecondOfDay(second.toLong()) },
                description = it.description,
                amountMinor = it.amountMinor,
                direction = Direction.valueOf(it.direction),
                reference = it.reference,
                kind = StatementKind.valueOf(it.kind),
                accountLast4 = it.accountLast4,
                balanceMinor = it.balanceMinor,
            )
        },
        skipped = stored.skipped,
        bank = stored.bank,
        control = stored.control?.let { StatementControl(ok = it.ok, detail = it.detail) },
    )

    private fun outcomeToStored(outcome: ReconcileOutcome) = StoredOutcome(
        file = statementToStored(outcome.file),
        parsedRows = outcome.parsedRows,
        matched = outcome.matched,
        probable = outcome.probable,
        missing = outcome.missing,
        error = outcome.error,
    )

    private fun outcomeToDomain(stored: StoredOutcome) = ReconcileOutcome(
        file = statementToDomain(stored.file),
        parsedRows = stored.parsedRows,
        matched = stored.matched,
        probable = stored.probable,
        missing = stored.missing,
        error = stored.error,
    )

    private fun gateToStored(gate: AccountGateReport) = StoredGate(
        exact = gate.exact,
        cashOrWallet = gate.cashOrWallet,
        groups = gate.groups.map { group ->
            StoredUnresolvedGroup(
                bank = group.bank,
                kind = group.kind?.name,
                last4 = group.last4,
                state = group.state.name,
                transactions = group.transactions.map(TransactionCodec::toStored),
            )
        },
    )

    private fun gateToDomain(gate: StoredGate) = AccountGateReport(
        exact = gate.exact,
        cashOrWallet = gate.cashOrWallet,
        groups = gate.groups.map { group ->
            UnresolvedAccountGroup(
                bank = group.bank,
                kind = group.kind?.let(AccountKind::valueOf),
                last4 = group.last4,
                state = AccountState.valueOf(group.state),
                transactions = group.transactions.map(TransactionCodec::toDomain),
            )
        },
    )
}
