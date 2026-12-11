package com.rajpachori.expensemanager.data.reconcile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StatementVerdictTest {

    private fun statement(
        fileName: String = "hdfc-nov.pdf",
        rows: Int = 2,
        control: StatementControl? = StatementControl(true, "2 rows reconciled to the closing balance."),
    ) = ParsedStatement(
        fileName = fileName,
        kind = StatementKind.HDFC_SAVINGS,
        accountLast4 = "1234",
        periodStart = LocalDate.of(2026, 11, 1),
        periodEnd = LocalDate.of(2026, 11, 30),
        rows = List(rows) {
            StatementRow(
                date = LocalDate.of(2026, 11, 25),
                time = null,
                description = "SWIGGY",
                amountMinor = 85_000,
                direction = com.rajpachori.expensemanager.model.Direction.EXPENSE,
                reference = null,
                kind = StatementKind.HDFC_SAVINGS,
                accountLast4 = "1234",
            )
        },
        control = control,
    )

    private fun failure(name: String, message: String) = ReconcileOutcome(
        file = statement(fileName = name, rows = 0, control = null),
        parsedRows = 0,
        matched = 0,
        probable = 0,
        missing = 0,
        error = message,
    )

    @Test
    fun `a complete statement passes its parser verdict through`() {
        val verdict = StatementVerdicts.of(
            listOf(statement(control = StatementControl(true, "226 rows reconciled to the closing balance."))),
        ).single()

        assertTrue(verdict.ok)
        assertEquals("hdfc-nov.pdf", verdict.fileName)
        assertEquals("226 rows reconciled to the closing balance.", verdict.detail)
        assertEquals(2, verdict.rows)
    }

    @Test
    fun `a broken balance chain is reported with the parser's own sentence`() {
        val verdict = StatementVerdicts.of(
            listOf(statement(control = StatementControl(false, "Balance chain breaks on 2026-01-12."))),
        ).single()

        assertFalse(verdict.ok)
        assertEquals("Balance chain breaks on 2026-01-12.", verdict.detail)
    }

    @Test
    fun `files that never parsed are listed after the ones that did`() {
        val verdicts = StatementVerdicts.of(
            statements = listOf(statement(fileName = "savings.pdf")),
            failures = listOf(failure("icici.pdf", "Unsupported statement layout.")),
        )

        assertEquals(listOf("savings.pdf", "icici.pdf"), verdicts.map { it.fileName })
        assertTrue(verdicts[0].ok)
        assertFalse(verdicts[1].ok)
        assertEquals("Unsupported statement layout.", verdicts[1].detail)
    }

    @Test
    fun `a statement without a control is not treated as broken`() {
        // The check is an extra signal; rejecting what the parser accepted would be worse.
        assertTrue(StatementVerdicts.of(listOf(statement(control = null))).single().ok)
    }

    @Test
    fun `a failure without an error message still says something useful`() {
        val verdicts = StatementVerdicts.of(
            statements = emptyList(),
            failures = listOf(failure("blank.pdf", "").copy(error = null)),
        )

        assertEquals("This file could not be read.", verdicts.single().detail)
    }

    @Test
    fun `the summary counts what was read completely`() {
        val allGood = StatementVerdicts.of(
            listOf(statement(fileName = "a.pdf"), statement(fileName = "b.pdf")),
        )
        val oneBad = StatementVerdicts.of(
            listOf(
                statement(fileName = "a.pdf"),
                statement(fileName = "b.pdf"),
                statement(fileName = "c.pdf", control = StatementControl(false, "x")),
            ),
        )
        val noneGood = StatementVerdicts.of(
            statements = listOf(statement(fileName = "c.pdf", control = StatementControl(false, "x"))),
            failures = listOf(failure("d.pdf", "y")),
        )

        assertEquals("2 of 2 statements read completely", StatementVerdicts.summary(allGood))
        assertEquals(
            "2 of 3 statements read completely · 1 needs attention",
            StatementVerdicts.summary(oneBad),
        )
        assertEquals(
            "0 of 2 statements read completely · 2 need attention",
            StatementVerdicts.summary(noneGood),
        )
    }

    @Test
    fun `a single statement reads in the singular`() {
        assertEquals(
            "1 of 1 statement read completely",
            StatementVerdicts.summary(StatementVerdicts.of(listOf(statement()))),
        )
    }

    @Test
    fun `no selection says so instead of inventing a count`() {
        assertEquals("No statements selected.", StatementVerdicts.summary(emptyList()))
    }
}
