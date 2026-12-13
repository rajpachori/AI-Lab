package com.rajpachori.expensemanager.data.reconcile

import com.rajpachori.expensemanager.data.Fixtures
import com.rajpachori.expensemanager.data.accounts.AccountGateReport
import com.rajpachori.expensemanager.data.accounts.AccountKind
import com.rajpachori.expensemanager.data.accounts.AccountState
import com.rajpachori.expensemanager.data.accounts.UnresolvedAccountGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.YearMonth

class ReconcileDraftTest {

    private val first = Fixtures.transactions[0]
    private val second = Fixtures.transactions[1]

    private fun group(vararg rows: com.rajpachori.expensemanager.model.Transaction) =
        UnresolvedAccountGroup(
            bank = "SBI",
            kind = null,
            last4 = null,
            state = AccountState.MISSING,
            transactions = rows.toList(),
        )

    private fun draft(
        mismatches: List<com.rajpachori.expensemanager.model.Transaction> = listOf(first),
        groups: List<UnresolvedAccountGroup> = listOf(group(first, second)),
    ) = ReconcileDraft(
        from = YearMonth.of(2026, 11),
        to = YearMonth.of(2026, 11),
        gate = AccountGateReport(exact = 1, cashOrWallet = 0, groups = groups),
        mismatches = mismatches,
    )

    @Test
    fun `pruning drops mismatches for deleted transactions`() {
        val pruned = draft().pruned(setOf(first.id))

        assertEquals(listOf(first.id), pruned.mismatches.map { it.id })
    }

    @Test
    fun `pruning keeps only the rows that still exist in a gate group`() {
        val pruned = draft().pruned(setOf(second.id))

        assertEquals(listOf(second.id), pruned.gate?.groups?.single()?.transactions?.map { it.id })
    }

    @Test
    fun `a group whose rows all disappeared is removed`() {
        val pruned = draft(groups = listOf(group(first), group(second))).pruned(setOf(second.id))

        assertEquals(1, pruned.gate?.groups?.size)
        assertEquals("SBI", pruned.gate?.groups?.single()?.bank)
    }

    @Test
    fun `an account gate with no surviving rows is cleared`() {
        val pruned = draft(mismatches = emptyList()).pruned(emptySet())

        assertNull(pruned.gate)
    }

    @Test
    fun `an empty draft is never stored`() {
        var written: ReconcileDraft? = draft()
        val store = ReconcileDraftStore()
        store.onSave = { written = it }

        store.save(ReconcileDraft(from = YearMonth.of(2026, 11), to = YearMonth.of(2026, 11)))

        assertNull(store.draft)
        assertNull(written)
    }

    @Test
    fun `the restored run is claimed once`() {
        val store = ReconcileDraftStore()
        store.restore(draft())

        assertEquals(1, store.takePendingRestore()?.mismatches?.size)
        assertNull(store.takePendingRestore())
    }

    @Test
    fun `clearing the run also clears the stored copy`() {
        var written: ReconcileDraft? = draft()
        val store = ReconcileDraftStore()
        store.onSave = { written = it }
        store.save(draft())

        store.clear()

        assertNull(store.draft)
        assertNull(written)
    }

    // D98: the add-accounts dialog is opened by having accounts to confirm. A finished run
    // saves an empty list, and reading that as "show the dialog" popped an empty
    // `Add new accounts?` over an untouched screen, whose Cancel discarded the batch.
    @Test
    fun `nothing to confirm means no dialog`() {
        assertNull(pendingConfirmations(emptyList()) { false })
        assertNull(
            pendingConfirmations(listOf(PendingAccount("SBI", AccountKind.CREDIT_CARD, "9555"))) {
                true
            },
        )
    }

    @Test
    fun `only the accounts the catalogue does not know are offered`() {
        val known = PendingAccount("SBI", AccountKind.CREDIT_CARD, "9555")
        val unknown = PendingAccount("ICICI", AccountKind.SAVINGS, "4870")

        val offered = pendingConfirmations(listOf(known, unknown)) { it.key == known.key }

        assertEquals(listOf(unknown), offered)
    }
}