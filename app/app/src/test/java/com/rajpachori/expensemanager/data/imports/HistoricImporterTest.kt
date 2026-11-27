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

    @Test
    fun `place desc and account headers are accepted`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())
        val aliasHeader = "DATE,TIME,MONTH,PLACE/DESC,AMOUNT,ACCOUNT,EXPENSE,CATEGORY,TAGS,NOTE"
        val table = TableReader.read(
            (
                listOf(aliasHeader) +
                    "18-11-2026,11:00 AM,Nov 2026,Cafe,250,CASH Spends,Yes,FOOD & DRINKS,,"
                ).joinToString("\n").toByteArray(),
        )

        val result = importer(repository).importTable(table)

        assertEquals(1, result.imported)
        val row = repository.transactions(Scope.ALL).single()
        assertEquals("Cafe", row.merchant)
        assertEquals(Instrument.CASH, row.instrument)
        assertEquals("Food", row.category.name)
    }

    @Test
    fun `identical rows in one file are kept`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())
        val row = "18-11-2026,,Nov 2026,Chai,20,Cash,Yes,Food,,"

        val result = importer(repository).importTable(table(row, row))

        assertEquals(2, result.imported)
        assertEquals(2, repository.transactions(Scope.ALL).size)
    }

    @Test
    fun `bank account labels keep their name and suffix`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())

        importer(repository).importTable(
            table("18-11-2026,,Nov 2026,Shop,100,CitiBank credit 3721,Yes,Shopping,,"),
        )

        val row = repository.transactions(Scope.ALL).single()
        assertEquals("CitiBank", row.institution?.name)
        assertEquals("3721", row.institution?.accountSuffix)
        assertEquals(Instrument.CREDIT_CARD, row.instrument)
    }

    @Test
    fun `month column disambiguates mixed date orders and fixes year typos`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())

        importer(repository).importTable(
            table(
                "10/4/2015,,Oct 2015,US Order,100,Cash,Yes,Food,,",
                "10/13/2015,,Oct 2015,US Order Two,100,Cash,Yes,Food,,",
                "19/6/3016,,Jun 2016,Typo Year,100,Cash,Yes,Food,,",
            ),
        )

        val dates = repository.transactions(Scope.ALL)
            .associate { it.merchant to it.occurredAt.atZone(AppZone).toLocalDate() }
        assertEquals(java.time.LocalDate.of(2015, 10, 4), dates["US Order"])
        assertEquals(java.time.LocalDate.of(2015, 10, 13), dates["US Order Two"])
        assertEquals(java.time.LocalDate.of(2016, 6, 19), dates["Typo Year"])
    }

    @Test
    fun `merge skips a same-day same-amount existing row even when the time differs`() = runBlocking {
        val existing = Transaction(
            id = "existing",
            merchant = "Cafe",
            description = null,
            amountMinor = 25_000,
            direction = Direction.EXPENSE,
            instrument = Instrument.CASH,
            category = Categories.Food,
            institution = null,
            occurredAt = LocalDateTime.of(2024, 1, 15, 10, 30).atZone(AppZone).toInstant(),
        )
        val repository = FakeTransactionRepository(listOf(existing))

        val result = importer(repository).importTable(
            table("15-01-2024,,Jan 2024,Cafe,250,Cash,Yes,Food,,"),
        )

        assertEquals(0, result.imported)
        assertEquals(1, result.skipped)
        assertEquals(1, repository.transactions(Scope.ALL).size)
    }

    @Test
    fun `replace mode erases existing rows and loads the file`() = runBlocking {
        val existing = Transaction(
            id = "existing",
            merchant = "Old",
            description = null,
            amountMinor = 10_000,
            direction = Direction.EXPENSE,
            instrument = Instrument.CASH,
            category = Categories.Food,
            institution = null,
            occurredAt = LocalDateTime.of(2024, 1, 10, 10, 0).atZone(AppZone).toInstant(),
        )
        val repository = FakeTransactionRepository(listOf(existing))

        val result = importer(repository).importTable(
            table("15-01-2024,,Jan 2024,New,100,Cash,Yes,Food,,"),
            HistoricImportMode.REPLACE,
        )

        assertEquals(1, result.imported)
        val rows = repository.transactions(Scope.ALL)
        assertEquals(1, rows.size)
        assertEquals("New", rows.single().merchant)
    }

    @Test
    fun `replace mode keeps months outside the overlap`() = runBlocking {
        val old = Transaction(
            id = "old",
            merchant = "Old January",
            description = null,
            amountMinor = 10_000,
            direction = Direction.EXPENSE,
            instrument = Instrument.CASH,
            category = Categories.Food,
            institution = null,
            occurredAt = LocalDateTime.of(2024, 1, 10, 10, 0).atZone(AppZone).toInstant(),
        )
        val future = old.copy(
            id = "future",
            merchant = "Future April",
            occurredAt = LocalDateTime.of(2025, 4, 10, 10, 0).atZone(AppZone).toInstant(),
        )
        val repository = FakeTransactionRepository(listOf(old, future))

        val result = importer(repository).importTable(
            table("15-01-2024,,Jan 2024,New January,100,Cash,Yes,Food,,"),
            HistoricImportMode.REPLACE,
        )

        assertEquals(1, result.imported)
        val merchants = repository.transactions(Scope.ALL).map { it.merchant }
        assertEquals(listOf("Future April", "New January"), merchants)
    }

    @Test
    fun `overlap reports intersecting ranges and ignores separate ranges`() = runBlocking {
        val existing = Transaction(
            id = "existing",
            merchant = "Old",
            description = null,
            amountMinor = 10_000,
            direction = Direction.EXPENSE,
            instrument = Instrument.CASH,
            category = Categories.Food,
            institution = null,
            occurredAt = LocalDateTime.of(2024, 1, 10, 10, 0).atZone(AppZone).toInstant(),
        )
        val existingLatest = existing.copy(
            id = "existing_latest",
            merchant = "Newer",
            occurredAt = LocalDateTime.of(2025, 3, 31, 10, 0).atZone(AppZone).toInstant(),
        )
        val repository = FakeTransactionRepository(listOf(existing, existingLatest))
        val importer = importer(repository)

        val overlap = importer.findOverlap(
            table(
                "15-01-2024,,Jan 2024,New Start,100,Cash,Yes,Food,,",
                "15-03-2025,,Mar 2025,New End,100,Cash,Yes,Food,,",
            ),
        )
        assertEquals(java.time.LocalDate.of(2024, 1, 10), overlap?.existingFrom)
        assertEquals(java.time.LocalDate.of(2025, 3, 31), overlap?.existingTo)
        assertEquals(java.time.LocalDate.of(2025, 3, 15), overlap?.fileTo)
        assertEquals(java.time.LocalDate.of(2024, 1, 1), overlap?.overlapFrom)
        assertEquals(java.time.LocalDate.of(2025, 3, 31), overlap?.overlapTo)

        val separate = importer.findOverlap(
            table("15-03-2020,,Mar 2020,Old File,100,Cash,Yes,Food,,"),
        )
        assertEquals(null, separate)
    }
}
