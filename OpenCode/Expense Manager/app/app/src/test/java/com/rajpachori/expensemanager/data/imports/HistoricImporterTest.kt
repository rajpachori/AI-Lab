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
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

class HistoricImporterTest {

    private val header =
        "DATE,TIME,MONTH,MERCHANT,AMOUNT,SOURCE,EXPENSE,CATEGORY,TAGS,NOTE"

    private fun importer(
        repository: FakeTransactionRepository,
        extraCategories: MutableList<Category> = mutableListOf(),
    ): HistoricImporter {
        val all = mutableListOf(
            Categories.Health,
            Categories.Dining,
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
        assertEquals(false, row.timeMissing)
    }

    @Test
    fun `a row with no time column is flagged instead of claiming midnight`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())
        importer(repository).importTable(
            table("01-08-2015,,Aug 2015,Old Store,250,Cash,Yes,Insurance,,Policy"),
        )

        val row = repository.transactions(Scope.ALL).single()

        assertEquals(LocalDateTime.of(2015, 8, 1, 0, 0), row.occurredAt.atZone(AppZone).toLocalDateTime())
        assertEquals(true, row.timeMissing)
    }

    @Test
    fun `expense no becomes non expense`() = runBlocking {        val repository = FakeTransactionRepository(emptyList())

        importer(repository).importTable(
            table(
                "18-11-2026,9:00 AM,Nov 2026,Salary,50000,Bank account,No,Salary,,",
                "18-11-2026,10:00 AM,Nov 2026,Moved,1000,ICICI 870,No,Transfers,,",
            ),
        )

        val rows = repository.transactions(Scope.ALL)
        assertEquals(Direction.NON_EXPENSE, rows.first { it.merchant == "Salary" }.direction)
        assertEquals(Direction.NON_EXPENSE, rows.first { it.merchant == "Moved" }.direction)
        assertEquals(Categories.Transfers, rows.first { it.merchant == "Moved" }.category)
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
    fun `second import replaces the same month without duplicating`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())
        val importer = importer(repository)
        val rows = table("18-11-2026,9:00 AM,Nov 2026,Cafe,250,Cash,Yes,Food,,")

        assertEquals(1, importer.importTable(rows).imported)
        val second = importer.importTable(rows)
        assertEquals(1, second.imported)
        assertEquals(1, second.removed)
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
        assertEquals("Dining", row.category.name)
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
    fun `serial dates are reconciled with the month column`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())

        importer(repository).importTable(
            table(
                "42042,,Jul 2015,Swapped,100,Cash,Yes,Dining,,",
                "42705,,Dec 2015,Wrong Year,100,Cash,Yes,Dining,,",
                "42659,,Nov 2016,One Month Off,100,Cash,Yes,Dining,,",
                "42198,,Jul 2015,Correct,100,Cash,Yes,Dining,,",
            ),
        )

        val dates = repository.transactions(Scope.ALL)
            .associate { it.merchant to it.occurredAt.atZone(AppZone).toLocalDate() }
        assertEquals(LocalDate.of(2015, 7, 2), dates["Swapped"])
        assertEquals(LocalDate.of(2015, 12, 1), dates["Wrong Year"])
        assertEquals(LocalDate.of(2016, 11, 16), dates["One Month Off"])
        assertEquals(LocalDate.of(2015, 7, 13), dates["Correct"])
    }

    @Test
    fun `reimport removes phantom rows left before the file range`() = runBlocking {
        val phantom = Transaction(
            id = "hist_phantom",
            merchant = "Shop",
            description = null,
            amountMinor = 49_000,
            direction = Direction.EXPENSE,
            instrument = Instrument.CASH,
            category = Categories.Groceries,
            institution = null,
            occurredAt = LocalDateTime.of(2015, 1, 7, 10, 0).atZone(AppZone).toInstant(),
        )
        val unrelated = phantom.copy(
            id = "hist_unrelated",
            merchant = "Other",
            occurredAt = LocalDateTime.of(2015, 1, 8, 10, 0).atZone(AppZone).toInstant(),
        )
        val repository = FakeTransactionRepository(listOf(phantom, unrelated))

        importer(repository).importTable(
            table("01-07-2015,10:00 AM,Jul 2015,Shop,490,Cash,Yes,Groceries,,"),
            YearMonth.of(2025, 12),
        )

        val rows = repository.transactions(Scope.ALL)
        assertTrue(rows.none { it.id == "hist_phantom" })
        assertTrue(rows.any { it.id == "hist_unrelated" })
        val shop = rows.first { it.merchant == "Shop" }
        assertEquals(LocalDate.of(2015, 7, 1), shop.occurredAt.atZone(AppZone).toLocalDate())
    }

    @Test
    fun `imports only rows up to the chosen month`() = runBlocking {
        val repository = FakeTransactionRepository(emptyList())

        val result = importer(repository).importTable(
            table(
                "15-01-2024,,Jan 2024,January,100,Cash,Yes,Food,,",
                "15-03-2025,,Mar 2025,March,100,Cash,Yes,Food,,",
            ),
            YearMonth.of(2024, 1),
        )

        assertEquals(1, result.imported)
        assertEquals(listOf("January"), repository.transactions(Scope.ALL).map { it.merchant })
    }

    @Test
    fun `replaces through the chosen month and keeps later existing rows`() = runBlocking {
        val old = Transaction(
            id = "old",
            merchant = "Old January",
            description = null,
            amountMinor = 10_000,
            direction = Direction.EXPENSE,
            instrument = Instrument.CASH,
            category = Categories.Dining,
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
            table(
                "15-01-2024,,Jan 2024,New January,100,Cash,Yes,Food,,",
                "15-03-2025,,Mar 2025,File March,100,Cash,Yes,Food,,",
            ),
            YearMonth.of(2025, 3),
        )

        assertEquals(2, result.imported)
        assertEquals(1, result.removed)
        val merchants = repository.transactions(Scope.ALL).map { it.merchant }
        assertEquals(setOf("Future April", "New January", "File March"), merchants.toSet())
        assertEquals(3, merchants.size)
    }

    @Test
    fun `file range covers the earliest and latest month`() = runBlocking {
        val range = importer(FakeTransactionRepository(emptyList())).fileRange(
            table(
                "15-07-2015,,Jul 2015,Start,100,Cash,Yes,Food,,",
                "15-03-2025,,Mar 2025,End,100,Cash,Yes,Food,,",
            ),
        )

        assertEquals(YearMonth.of(2015, 7), range?.firstMonth)
        assertEquals(YearMonth.of(2025, 3), range?.lastMonth)
    }
}
