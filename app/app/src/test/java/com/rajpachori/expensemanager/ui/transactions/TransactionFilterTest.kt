package com.rajpachori.expensemanager.ui.transactions

import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Category
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Instrument
import com.rajpachori.expensemanager.model.ParseStatus
import com.rajpachori.expensemanager.model.Transaction
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TransactionFilterTest {

    private fun transaction(
        id: String,
        merchant: String = "Shop",
        amountMinor: Long = 10_000,
        direction: Direction = Direction.EXPENSE,
        category: Category = Categories.Dining,
        date: LocalDate = LocalDate.of(2026, 11, 10),
        status: ParseStatus = ParseStatus.PARSED,
    ) = Transaction(
        id = id,
        merchant = merchant,
        description = null,
        amountMinor = amountMinor,
        direction = direction,
        instrument = Instrument.UNKNOWN,
        category = category,
        institution = null,
        occurredAt = date.atStartOfDay(AppZone).toInstant(),
        parseStatus = status,
    )

    @Test
    fun `empty filter matches everything`() {
        val filter = TransactionFilter()

        assertFalse(filter.isActive)
        assertTrue(filter.matches(transaction("a")))
    }

    @Test
    fun `matches direction and category`() {
        val filter = TransactionFilter(
            direction = Direction.EXPENSE,
            categoryId = Categories.Dining.id,
        )

        assertTrue(filter.matches(transaction("a", direction = Direction.EXPENSE)))
        assertFalse(filter.matches(transaction("b", direction = Direction.NON_EXPENSE)))
        assertFalse(
            filter.matches(
                transaction("c", category = Categories.Health),
            ),
        )
    }

    @Test
    fun `date range is inclusive`() {
        val filter = TransactionFilter(
            from = LocalDate.of(2026, 11, 10),
            to = LocalDate.of(2026, 11, 20),
        )

        assertTrue(filter.matches(transaction("a", date = LocalDate.of(2026, 11, 10))))
        assertTrue(filter.matches(transaction("b", date = LocalDate.of(2026, 11, 20))))
        assertFalse(filter.matches(transaction("c", date = LocalDate.of(2026, 11, 9))))
        assertFalse(filter.matches(transaction("d", date = LocalDate.of(2026, 11, 21))))
    }

    @Test
    fun `amount range is inclusive`() {
        val filter = TransactionFilter(minMinor = 10_000, maxMinor = 50_000)

        assertTrue(filter.matches(transaction("a", amountMinor = 10_000)))
        assertTrue(filter.matches(transaction("b", amountMinor = 50_000)))
        assertFalse(filter.matches(transaction("c", amountMinor = 9_999)))
        assertFalse(filter.matches(transaction("d", amountMinor = 50_001)))
    }

    @Test
    fun `needs review only hides confident rows`() {
        val filter = TransactionFilter(needsReviewOnly = true)

        assertTrue(
            filter.matches(transaction("a", status = ParseStatus.NEEDS_REVIEW)),
        )
        assertFalse(filter.matches(transaction("b", status = ParseStatus.PARSED)))
    }
}
