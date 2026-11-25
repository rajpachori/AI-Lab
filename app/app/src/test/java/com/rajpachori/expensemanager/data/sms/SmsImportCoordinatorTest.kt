package com.rajpachori.expensemanager.data.sms

import com.rajpachori.expensemanager.data.FakeTransactionRepository
import com.rajpachori.expensemanager.model.Scope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SmsImportCoordinatorTest {

    private class FakeDemo(initial: Boolean = false) : DemoDataState {
        override var demoCleared: Boolean = initial
            private set

        override fun markDemoCleared() {
            demoCleared = true
        }
    }

    private fun coordinator(
        repository: FakeTransactionRepository = FakeTransactionRepository(),
        demo: FakeDemo = FakeDemo(),
    ) = SmsImportCoordinator(
        repository = repository,
        importer = SmsImporter(repository),
        demoData = demo,
    )

    @Test
    fun `first real import clears the demo fixtures`() = runBlocking {
        val repository = FakeTransactionRepository()
        val demo = FakeDemo()
        val coordinator = coordinator(repository, demo)
        assertEquals(71, repository.transactions(Scope.ALL).size)

        val result = coordinator.importMessages(SmsCorpus.financial)

        assertEquals(12, result.imported)
        assertTrue(demo.demoCleared)
        assertEquals(12, repository.transactions(Scope.ALL).size)
        assertFalse(repository.transactions(Scope.ALL).any { it.id == "j26_kims" })
    }

    @Test
    fun `empty inbox keeps the seeded data`() = runBlocking {
        val repository = FakeTransactionRepository()
        val demo = FakeDemo()

        val result = coordinator(repository, demo).importMessages(emptyList())

        assertEquals(0, result.imported)
        assertFalse(demo.demoCleared)
        assertEquals(71, repository.transactions(Scope.ALL).size)
    }

    @Test
    fun `inbox with only non-financial messages keeps the seeded data`() = runBlocking {
        val repository = FakeTransactionRepository()
        val demo = FakeDemo()
        val noise = SmsCorpus.messages.filter { it.id in setOf("sms_otp", "sms_promo", "sms_personal") }

        val result = coordinator(repository, demo).importMessages(noise)

        assertEquals(0, result.imported)
        assertEquals(3, result.rejected)
        assertFalse(demo.demoCleared)
        assertEquals(71, repository.transactions(Scope.ALL).size)
    }

    @Test
    fun `second import is additive and preserves edits`() = runBlocking {
        val repository = FakeTransactionRepository()
        val demo = FakeDemo()
        val coordinator = coordinator(repository, demo)
        coordinator.importMessages(SmsCorpus.financial)
        val imported = repository.transactions(Scope.ALL).first()

        repository.patch(imported.id, notes = "Edited by hand")
        val second = coordinator.importMessages(SmsCorpus.financial)

        assertEquals(0, second.imported)
        assertEquals(12, second.duplicates)
        assertEquals("Edited by hand", repository.transaction(imported.id)?.notes)
        assertTrue(demo.demoCleared)
    }

    @Test
    fun `window starts twelve months back`() {
        assertEquals(
            LocalDate.of(2025, 11, 25),
            coordinator().windowStart(LocalDate.of(2026, 11, 25)),
        )
    }
}
