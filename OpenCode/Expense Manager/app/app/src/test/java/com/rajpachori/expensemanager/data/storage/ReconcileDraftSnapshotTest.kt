package com.rajpachori.expensemanager.data.storage

import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.data.Fixtures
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
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Direction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth

class ReconcileDraftSnapshotTest {

    private val folder: File = Files.createTempDirectory("draft").toFile()

    private fun statement(fileName: String = "hdfc-nov.pdf", last4: String = "1234") =
        ParsedStatement(
            fileName = fileName,
            kind = StatementKind.HDFC_SAVINGS,
            accountLast4 = last4,
            periodStart = LocalDate.of(2026, 11, 1),
            periodEnd = LocalDate.of(2026, 11, 30),
            rows = listOf(
                StatementRow(
                    date = LocalDate.of(2026, 11, 25),
                    time = LocalTime.of(18, 42, 15),
                    description = "SWIGGY",
                    amountMinor = 85_000,
                    direction = Direction.EXPENSE,
                    reference = "REF123",
                    kind = StatementKind.HDFC_SAVINGS,
                    accountLast4 = last4,
                    balanceMinor = 4_500_000,
                ),
                StatementRow(
                    date = LocalDate.of(2026, 11, 26),
                    time = null,
                    description = "AMAZON",
                    amountMinor = 120_000,
                    direction = Direction.EXPENSE,
                    reference = null,
                    kind = StatementKind.HDFC_SAVINGS,
                    accountLast4 = last4,
                ),
            ),
            skipped = 1,
            bank = "HDFC",
            control = StatementControl(ok = false, detail = "1 row did not parse"),
        )

    private val mismatch = Fixtures.transactions.first { it.id == "j26_kims" }

    private val gate = AccountGateReport(
        exact = 12,
        cashOrWallet = 3,
        groups = listOf(
            UnresolvedAccountGroup(
                bank = "SBI",
                kind = null,
                last4 = null,
                state = AccountState.MISSING,
                transactions = listOf(mismatch),
            ),
        ),
    )

    private fun draft(
        stage: ReconcileStage = ReconcileStage.MATCHED,
        gate: AccountGateReport? = null,
    ) = ReconcileDraft(
        from = YearMonth.of(2026, 11),
        to = YearMonth.of(2026, 11),
        stage = stage,
        outcomes = listOf(
            ReconcileOutcome(
                file = statement(),
                parsedRows = 2,
                matched = 1,
                probable = 0,
                missing = 1,
            ),
        ),
        mismatches = listOf(mismatch),
        pendingStatements = if (stage == ReconcileStage.MATCHED) emptyList() else listOf(statement()),
        pendingFailures = emptyList(),
        gate = gate,
        newAccounts = listOf(PendingAccount("SBI", AccountKind.SAVINGS, "5678")),
    )

    @Test
    fun `a draft round trips through the snapshot`() {
        val original = draft(gate = gate)

        val restored = ReconcileDraftCodec.decode(ReconcileDraftCodec.encode(original))

        assertEquals(original, restored)
    }

    @Test
    fun `statement rows keep their time, reference and balance`() {
        val restored = ReconcileDraftCodec.decode(ReconcileDraftCodec.encode(draft())) ?: error("expected draft")
        val rows = restored.outcomes.single().file.rows

        assertEquals(LocalTime.of(18, 42, 15), rows[0].time)
        assertEquals("REF123", rows[0].reference)
        assertEquals(4_500_000L, rows[0].balanceMinor)
        assertNull(rows[1].time)
        assertNull(rows[1].balanceMinor)
    }

    @Test
    fun `an unreadable file is reported as null, not as an empty draft`() {
        assertNull(ReconcileDraftCodec.decode("{ not json"))
    }

    @Test
    fun `a snapshot from a newer build is ignored`() {
        val text = ReconcileDraftCodec.encode(draft())
            .replace("\"version\":1", "\"version\":99")

        assertNull(ReconcileDraftCodec.decode(text))
    }

    @Test
    fun `the file store writes, reads and clears`() {
        val storage = ReconcileDraftFileStorage(File(folder, "reconcile-draft.json"))
        val original = draft(gate = gate)

        storage.save(original)

        assertEquals(original, storage.load())
        storage.clear()
        assertNull(storage.load())
    }

    @Test
    fun `an empty draft deletes the stored file`() {
        val file = File(folder, "reconcile-draft.json")
        val storage = ReconcileDraftFileStorage(file)
        storage.save(draft())

        storage.save(
            ReconcileDraft(from = YearMonth.of(2026, 11), to = YearMonth.of(2026, 11)),
        )

        assertEquals(false, file.exists())
        assertNull(storage.load())
    }

    @Test
    fun `a draft older than the window is discarded`() {
        val storage = ReconcileDraftFileStorage(File(folder, "old.json"))
        val savedAt = LocalDateTime.of(2026, 10, 1, 9, 0).atZone(AppZone).toInstant()
        File(folder, "old.json").writeText(ReconcileDraftCodec.encode(draft(), savedAt))

        assertNull(storage.load(now = savedAt.plus(Duration.ofDays(31))))
        assertEquals(false, File(folder, "old.json").exists())
    }

    @Test
    fun `a draft inside the window is restored`() {
        val storage = ReconcileDraftFileStorage(File(folder, "recent.json"))
        val savedAt = LocalDateTime.of(2026, 10, 1, 9, 0).atZone(AppZone).toInstant()
        val original = draft()
        File(folder, "recent.json").writeText(ReconcileDraftCodec.encode(original, savedAt))

        assertEquals(original, storage.load(now = savedAt.plus(Duration.ofDays(3))))
    }

    @Test
    fun `matched drafts offer their statements for a re-run`() {
        val matched = draft(stage = ReconcileStage.MATCHED)

        assertEquals(
            listOf("hdfc-nov.pdf"),
            matched.statementsForRerun.map { it.fileName },
        )
    }

    @Test
    fun `a half parsed draft offers the pending statements`() {
        val parsed = draft(stage = ReconcileStage.PARSED, gate = gate)

        assertEquals(listOf("hdfc-nov.pdf"), parsed.statementsForRerun.map { it.fileName })
        assertEquals(1, parsed.newAccounts.size)
        assertEquals(AccountKind.SAVINGS, parsed.newAccounts.single().kind)
        assertEquals("SBI 5678", parsed.newAccounts.single().display)
    }

    // --- D85: the completeness verdict comes before matching ---

    @Test
    fun `a draft waiting on the verdict still offers its statements`() {
        val review = draft(stage = ReconcileStage.REVIEW)

        assertEquals(listOf("hdfc-nov.pdf"), review.statementsForRerun.map { it.fileName })
    }

    @Test
    fun `the verdict stage survives a round trip`() {
        val review = draft(stage = ReconcileStage.REVIEW)

        val restored = ReconcileDraftCodec.decode(ReconcileDraftCodec.encode(review))

        assertEquals(ReconcileStage.REVIEW, restored?.stage)
        assertEquals(review.pendingStatements.size, restored?.pendingStatements?.size)
    }

    @Test
    fun `a draft saved with an unknown stage reopens at the start instead of crashing`() {
        val review = draft(stage = ReconcileStage.REVIEW)
        val encoded = ReconcileDraftCodec.encode(review)
        // A build that once wrote a stage this build does not know about.
        val tampered = encoded.replace("\"REVIEW\"", "\"SOMETHING_NEWER\"")

        val restored = ReconcileDraftCodec.decode(tampered)

        assertEquals(ReconcileStage.PARSED, restored?.stage)
        assertEquals(listOf("hdfc-nov.pdf"), restored?.statementsForRerun?.map { it.fileName })
    }
}
