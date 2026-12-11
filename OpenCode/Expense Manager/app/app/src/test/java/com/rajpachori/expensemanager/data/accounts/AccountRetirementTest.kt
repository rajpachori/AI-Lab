package com.rajpachori.expensemanager.data.accounts

import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Institution
import com.rajpachori.expensemanager.model.Instrument
import com.rajpachori.expensemanager.model.Transaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * `ICICI 870` exists only because a shortened SMS mask was once accepted as an account. It is
 * dropped once every row it holds resolves to a confirmed four-digit account, and kept - never
 * deleted - while a row would be stranded without it (D90).
 */
class AccountRetirementTest {

    private val short = Account("short", "ICICI", AccountKind.SAVINGS, "870")
    private val full = Account("full", "ICICI", AccountKind.SAVINGS, "4870")

    private fun row(
        id: String,
        last4: String?,
        deleted: Boolean = false,
        bank: String = "ICICI",
    ) = Transaction(
        id = id,
        merchant = "Shop",
        description = null,
        amountMinor = 10_000,
        direction = Direction.EXPENSE,
        instrument = Instrument.UPI,
        category = Categories.Uncategorized,
        institution = Institution("icici", bank, last4),
        occurredAt = Instant.EPOCH,
        deleted = deleted,
    )

    @Test
    fun `an empty short account is retired`() {
        val retired = AccountRetirement.retired(
            listOf(short, full),
            listOf(row("a", "4870")),
        )

        assertEquals(listOf(short), retired)
    }

    @Test
    fun `a short account whose rows can move to the real account is retired`() {
        val retired = AccountRetirement.retired(
            listOf(short, full),
            listOf(row("a", "870"), row("b", "870")),
        )

        assertEquals(listOf(short), retired)
    }

    @Test
    fun `a short account with no four digit counterpart is kept`() {
        val kept = AccountRetirement.keep(
            listOf(short),
            listOf(row("a", "870")),
        )

        assertTrue(short in kept)
    }

    @Test
    fun `a short account is kept when two accounts end the same way`() {
        val accounts = listOf(
            short,
            full,
            Account("other", "ICICI", AccountKind.SAVINGS, "3870"),
        )
        val kept = AccountRetirement.keep(accounts, listOf(row("a", "870")))

        assertTrue(short in kept)
    }

    @Test
    fun `a row on another bank does not keep this account alive`() {
        val accounts = listOf(short, full)
        val rows = listOf(row("mine", "870"), row("theirs", "870", bank = "HDFC"))

        val retired = AccountRetirement.retired(accounts, rows)

        assertTrue(short in retired)
    }

    @Test
    fun `a row deleted by the user does not keep the account alive`() {
        val retired = AccountRetirement.retired(
            listOf(short, full),
            listOf(row("a", "870", deleted = true)),
        )

        assertEquals(listOf(short), retired)
    }

    @Test
    fun `a four digit account is never retired`() {
        val retired = AccountRetirement.retired(listOf(full), emptyList())

        assertTrue(retired.isEmpty())
    }

    @Test
    fun `retired and keep are complementary`() {
        val accounts = listOf(short, full)
        val rows = listOf(row("a", "870"))

        val kept = AccountRetirement.keep(accounts, rows)
        val retired = AccountRetirement.retired(accounts, rows)

        assertEquals(accounts.toSet(), (kept + retired).toSet())
        assertFalse(kept.any { it in retired })
    }
}
