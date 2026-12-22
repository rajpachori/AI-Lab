package com.rajpachori.expensemanager.data.storage

import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.data.FakeTransactionRepository
import com.rajpachori.expensemanager.data.Fixtures
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.SourceSms
import com.rajpachori.expensemanager.model.Transaction
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TransactionFileStorageTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private fun storage(): Pair<TransactionFileStorage, File> {
        val file = File(temporaryFolder.newFolder(), "transactions.json")
        return TransactionFileStorage(file) to file
    }

    private val kim: Transaction = Fixtures.transactions.first { it.id == "j26_kims" }.copy(
        notes = "Lunch with family",
        tag = "Family",
        category = Categories.Dining,
        userEdited = true,
        sourceSms = SourceSms(
            sender = "ICICIB",
            receivedAt = Fixtures.transactions.first { it.id == "j26_kims" }.occurredAt,
            body = "ICICI Bank Debit Card XX870 spent INR 499 at Kims Hospital B.",
            messageId = "sms_1",
            reference = "123456789012",
            fingerprint = "abc123"
        )
    )

    @Test
    fun `round trip preserves edits, provenance and tombstones`() {
        val (storage, _) = storage()
        val deleted = kim.copy(id = "j26_deleted", deleted = true)

        storage.save(listOf(kim, deleted))
        val loaded = storage.load()

        assertEquals(2, loaded?.size)
        assertEquals(kim, loaded?.first())
        assertTrue(loaded?.last()?.deleted == true)
        assertEquals("123456789012", loaded?.first()?.sourceSms?.reference)
        assertEquals(Direction.EXPENSE, loaded?.first()?.direction)
        assertEquals("Family", loaded?.first()?.tag)
    }

    @Test
    fun `a new storage instance sees the previous write`() {
        val (storage, file) = storage()
        storage.save(listOf(kim))

        val reopened = TransactionFileStorage(file).load()

        assertEquals(listOf(kim), reopened)
    }

    @Test
    fun `corrupt file is reported as unreadable, not empty`() {
        val (_, file) = storage()
        file.writeText("{not json")

        assertNull(TransactionFileStorage(file).load())
        assertNull(TransactionFileStorage(file).loadSnapshot())
    }

    @Test
    fun `a snapshot path that cannot be read reports null from loadSnapshot`() {
        // The path exists but is a directory, so readText() throws: HIDE-10 persistence must
        // report it as unreadable (null) and never as an empty snapshot.
        val folder = temporaryFolder.newFolder()
        val path = File(folder, "transactions.json")
        assertTrue(path.mkdirs())

        val storage = TransactionFileStorage(path)

        assertNull(storage.loadSnapshot())
        assertNull(storage.load())
    }

    @Test
    fun `empty snapshot is valid`() {
        val (storage, _) = storage()
        storage.save(emptyList())

        assertEquals(emptyList<Transaction>(), storage.load())
    }

    @Test
    fun `restore replaces the set and keeps tombstones`() = runBlocking {
        val (storage, file) = storage()
        val repository = FakeTransactionRepository(emptyList()) { rows -> storage.save(rows) }
        val deleted = kim.copy(id = "gone", deleted = true)

        repository.restoreAll(listOf(kim, deleted))

        assertEquals(2, repository.snapshot().size)
        val reopened = FakeTransactionRepository(TransactionFileStorage(file).load().orEmpty())
        assertEquals(kim, reopened.transaction(kim.id))
        assertNull(reopened.transaction(deleted.id))
    }

    @Test
    fun `repository mutations are written through and survive a new repository`() = runBlocking {
        val (storage, file) = storage()
        val repository = FakeTransactionRepository(emptyList()) { rows -> storage.save(rows) }

        repository.addAll(listOf(kim))
        repository.patch(kim.id, notes = "Edited note", category = Categories.Rent, tag = "Work")

        val reopened = FakeTransactionRepository(TransactionFileStorage(file).load().orEmpty()) { rows ->
            storage.save(rows)
        }
        val persisted = reopened.transaction(kim.id)!!
        assertEquals("Edited note", persisted.notes)
        assertEquals("cat_rent", persisted.category.id)
        assertEquals("Work", persisted.tag)
        assertTrue(persisted.userEdited)

        reopened.delete(kim.id)

        val afterDelete = FakeTransactionRepository(TransactionFileStorage(file).load().orEmpty())
        assertNull(afterDelete.transaction(kim.id))
        assertTrue(afterDelete.transactions().isEmpty())
    }

    // --- D129 / HIDE-10: hidden Home years persistence ---

    @Test
    fun `hidden years round trip through the snapshot file`() {
        val (storage, file) = storage()
        storage.save(listOf(kim), setOf(2025))

        val reopened = TransactionFileStorage(file).loadSnapshot()

        assertEquals(setOf(2025), reopened?.hiddenYears)
        assertEquals(listOf(kim), reopened?.transactions)
        assertEquals(listOf(kim), TransactionFileStorage(file).load())
    }

    @Test
    fun `a file written without hidden years loads as all years visible`() {
        val (_, file) = storage()
        file.writeText("""{"version":1,"transactions":[]}""")

        val snapshot = TransactionFileStorage(file).loadSnapshot()

        assertEquals(emptyList<Transaction>(), snapshot?.transactions)
        assertTrue(snapshot?.hiddenYears?.isEmpty() == true)
    }

    @Test
    fun `visibility and row writes keep each other across reopening the repository`() = runBlocking {
        val (storage, file) = storage()
        var currentHidden = emptySet<Int>()
        var latestRows = Fixtures.transactions
        val repository = FakeTransactionRepository(
            initial = latestRows,
            onVisibilityChanged = { hidden ->
                currentHidden = hidden
                storage.save(latestRows, currentHidden)
            },
            onChanged = { rows ->
                latestRows = rows
                storage.save(rows, currentHidden)
            }
        )

        assertTrue(repository.hideYear(2025))
        repository.patch("d25_kims", notes = "Edited while hidden")

        val saved = TransactionFileStorage(file).loadSnapshot()!!
        assertEquals(setOf(2025), saved.hiddenYears)
        val reopened = FakeTransactionRepository(saved.transactions, saved.hiddenYears)
        assertEquals(setOf(2025), reopened.hiddenYears())
        assertEquals("Edited while hidden", reopened.transaction("d25_kims")?.notes)
        assertEquals(listOf(2026), reopened.summary().years.map { it.year })
        assertEquals(49_177_500L, reopened.summary().totalMinor)

        repository.unhideYear(2025)
        val afterUnhide = TransactionFileStorage(file).loadSnapshot()!!
        assertTrue(afterUnhide.hiddenYears.isEmpty())
        assertEquals(
            "Edited while hidden",
            afterUnhide.transactions.first { it.id == "d25_kims" }.notes
        )
        val reopenedUnhide = FakeTransactionRepository(afterUnhide.transactions, afterUnhide.hiddenYears)
        assertEquals(listOf(2026, 2025), reopenedUnhide.summary().years.map { it.year })
        assertEquals(89_260_000L, reopenedUnhide.summary().totalMinor)

        repository.restoreBackup(Fixtures.transactions, setOf(2026))
        val afterBackup = TransactionFileStorage(file).loadSnapshot()!!
        assertEquals(setOf(2026), afterBackup.hiddenYears)
        val reopenedBackup = FakeTransactionRepository(afterBackup.transactions, afterBackup.hiddenYears)
        assertEquals(setOf(2026), reopenedBackup.hiddenYears())
        assertEquals(listOf(2025), reopenedBackup.summary().years.map { it.year })
    }
}
