package com.rajpachori.expensemanager.data.imports

import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.data.FakeTransactionRepository
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Category
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Instrument
import com.rajpachori.expensemanager.model.Scope
import com.rajpachori.expensemanager.model.Transaction
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class HistoricImporterTest {

    private val header =
        "DATE,TIME,MONTH,MERCHANT,AMOUNT,SOURCE,EXPENSE,CATEGORY,TAGS,NOTE"

    private fun importer(
        repository: FakeTransactionRepository,
        extraCategories: MutableList<Category> = mutableListOf(),
    ): HistoricImporter {
        val all = mutableListOf(
            Categories.Health,
            Categories.Food,
            Categories.Transfers,
            Categories.Uncategorized,
        )
        all += extraCategories
        return HistoricImporter(
            repository = repository,
            existingCategories = { all.toList() },
            addCategory = { name ->
                Category("cat_custom_${name.lowercase()}", name, "custom").also { all += it }
            },
        )
    }

    private fun table(vararg rows: String): List<List<String>> =
        TableReader.read((listOf(header) + rows).joinToString("\n").toByteArray())

    @Test
    fun `imports a ten year old row with a new custom category`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())
        val result = importer(repository).importTable(
            table("01-08-2015,10:15 AM,Aug 2015,Old Store,\"1,250.50\",Cash,Yes,Insurance,Family,Policy"),
        )

        assertEquals(1, result.imported)
        val row = repository.transactions(Scope.ALL).single()
        assertEquals("Old Store", row.merchant)
        assertEquals(125_050L, row.amountMinor)
        assertEquals(Direction.EXPENSE, row.direction)
        assertEquals(Instrument.CASH, row.instrument)
        assertEquals("Insurance", row.category.name)
        assertEquals("Family", row.tag)
        assertEquals("Policy", row.notes)
        assertEquals(
            LocalDateTime.of(2015, 8, 1, 10, 15),
            row.occurredAt.atZone(AppZone).toLocalDateTime(),
        )
    }

    @Test
    fun `expense no becomes income unless it is a transfer`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())

        importer(repository).importTable(
            table(
                "18-11-2026,9:00 AM,Nov 2026,Salary,50000,Bank account,No,Salary,,",
                "18-11-2026,10:00 AM,Nov 2026,Moved,1000,ICICI 870,No,Transfers,,",
            ),
        )

        val rows = repository.transactions(Scope.ALL)
        assertEquals(Direction.INCOME, rows.first { it.merchant == "Salary" }.direction)
        assertEquals(Direction.TRANSFER, rows.first { it.merchant == "Moved" }.direction)
    }

    @Test
    fun `known institution and suffix are preserved`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())

        importer(repository).importTable(
            table("18-11-2026,9:00 AM,Nov 2026,Shop,100,ICICI 8002,Yes,Shopping,,"),
        )

        val row = repository.transactions(Scope.ALL).single()
        assertEquals("ICICI", row.institution?.name)
        assertEquals("8002", row.institution?.accountSuffix)
    }

    @Test
    fun `second import skips the same row`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())
        val importer = importer(repository)
        val rows = table("18-11-2026,9:00 AM,Nov 2026,Cafe,250,Cash,Yes,Food,,")

        assertEquals(1, importer.importTable(rows).imported)
        val second = importer.importTable(rows)
        assertEquals(0, second.imported)
        assertEquals(1, second.skipped)
        assertEquals(1, repository.transactions(Scope.ALL).size)
    }

    @Test
    fun `invalid rows are counted and skipped`() = runBlocking {
        val result = importer(FakeTransactionRepository(emptyList())).importTable(
            table("not-a-date,9:00 AM,Nov 2026,Bad,250,Cash,Yes,Food,,"),
        )

        assertEquals(0, result.imported)
        assertEquals(1, result.errors)
    }

    @Test
    fun `excel serial date and fraction time are understood`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())

        importer(repository).importTable(
            table("42370.5,,Jan 2016,Serial,100,Cash,Yes,Food,,"),
        )

        val row = repository.transactions(Scope.ALL).single()
        assertEquals(
            LocalDateTime.of(2016, 1, 1, 12, 0),
            row.occurredAt.atZone(AppZone).toLocalDateTime(),
        )
    }

    @Test
    fun `uncategorised rows are flagged for review`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())

        importer(repository).importTable(
            table("18-11-2026,9:00 AM,Nov 2026,Mystery,100,Cash,Yes,,,"),
        )

        val row = repository.transactions(Scope.ALL).single()
        assertEquals(Categories.Uncategorized.id, row.category.id)
        assertNotNull(row.parseStatus)
        assertTrue(row.parseStatus.name == "NEEDS_REVIEW")
    }
}
