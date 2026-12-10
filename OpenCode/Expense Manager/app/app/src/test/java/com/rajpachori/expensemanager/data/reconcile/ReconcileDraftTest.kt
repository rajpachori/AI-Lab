package com.rajpachori.expensemanager.data.reconcile

import com.rajpachori.expensemanager.data.accounts.AccountGateReport
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class ReconcileDraftTest {

    private fun draft(gate: AccountGateReport? = null) = ReconcileDraft(
        from = YearMonth.of(2026, 1),
        to = YearMonth.of(2026, 1),
        outcomes = emptyList(),
        mismatches = emptyList(),
        pendingStatements = emptyList(),
        pendingFailures = emptyList(),
        gate = gate,
    )

    @Test
    fun `a run with nothing in it is not retained`() {
        assertTrue(draft().isEmpty)

        val store = ReconcileDraftStore()
        store.save(draft())

        assertFalse(store.hasDraft)
        assertNull(store.draft)
    }

    @Test
    fun `a run waiting on account resolution is retained`() {
        val pending = draft(AccountGateReport(exact = 4, cashOrWallet = 1, groups = emptyList()))

        val store = ReconcileDraftStore()
        store.save(pending)

        assertTrue(store.hasDraft)
        assertNotNull(store.draft)
        assertFalse(store.draft!!.isEmpty)
    }

    @Test
    fun `clearing forgets the run`() {
        val store = ReconcileDraftStore()
        store.save(draft(AccountGateReport(exact = 0, cashOrWallet = 0, groups = emptyList())))
        assertTrue(store.hasDraft)

        store.clear()

        assertFalse(store.hasDraft)
        assertNull(store.draft)
    }
}
