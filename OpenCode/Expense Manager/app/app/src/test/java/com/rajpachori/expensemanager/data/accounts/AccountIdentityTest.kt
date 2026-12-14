package com.rajpachori.expensemanager.data.accounts

import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Institution
import com.rajpachori.expensemanager.model.Instrument
import com.rajpachori.expensemanager.model.Transaction
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountIdentityTest {

    private val directory = SimpleAccountDirectory(
        listOf(
            Account("savings", "HDFC", AccountKind.SAVINGS, "6479"),
            Account("card", "HDFC", AccountKind.CREDIT_CARD, "2205")
        )
    )

    private fun transaction(
        id: String = "t",
        bank: String? = "HDFC",
        last4: String? = "2205",
        instrument: Instrument = Instrument.CREDIT_CARD
    ) = Transaction(
        id = id,
        merchant = "Shop",
        description = null,
        amountMinor = 10_000,
        direction = Direction.EXPENSE,
        instrument = instrument,
        category = Categories.Uncategorized,
        institution = bank?.let { Institution("acct", it, last4) },
        occurredAt = Instant.EPOCH
    )

    @Test
    fun `bank names are normalised`() {
        assertEquals("HDFC", BankNames.normalize("HDFC Bank"))
        assertEquals("HDFC", BankNames.normalize("AX-HDFCBK-S"))
        assertEquals("SBI", BankNames.normalize("SBIN"))
        assertEquals("ICICI", BankNames.normalize("ICICI Bank"))
        assertNull(BankNames.normalize("  "))
    }

    @Test
    fun `exact account is recognised`() {
        val result = AccountResolver.classify(transaction(), directory)

        assertEquals(AccountState.EXACT, result.state)
        assertEquals("HDFC Card 2205", result.account?.displayName)
    }

    @Test
    fun `missing last four is flagged`() {
        val result = AccountResolver.classify(transaction(last4 = null), directory)

        assertEquals(AccountState.MISSING, result.state)
    }

    @Test
    fun `unknown account is flagged`() {
        val result = AccountResolver.classify(transaction(last4 = "9999"), directory)

        assertEquals(AccountState.UNKNOWN, result.state)
    }

    @Test
    fun `same last four with two kinds is ambiguous without a type`() {
        val ambiguous = SimpleAccountDirectory(
            listOf(
                Account("s", "HDFC", AccountKind.SAVINGS, "6479"),
                Account("c", "HDFC", AccountKind.CREDIT_CARD, "6479")
            )
        )
        val result = AccountResolver.classify(
            transaction(last4 = "6479", instrument = Instrument.UNKNOWN),
            ambiguous
        )

        assertEquals(AccountState.AMBIGUOUS, result.state)
        assertEquals(2, result.candidates.size)
    }

    @Test
    fun `cash and wallet are outside reconciliation`() {
        val cash = AccountResolver.classify(
            transaction(bank = null, last4 = null, instrument = Instrument.CASH),
            directory
        )
        val wallet = AccountResolver.classify(
            transaction(bank = null, last4 = null, instrument = Instrument.WALLET),
            directory
        )

        assertEquals(AccountState.CASH_WALLET, cash.state)
        assertEquals(AccountState.CASH_WALLET, wallet.state)
    }

    @Test
    fun `gate blocks on bank only and ignores cash`() {
        val report = IdentityGate.review(
            listOf(
                transaction(id = "exact"),
                transaction(id = "missing", last4 = null, instrument = Instrument.BANK),
                transaction(id = "cash", bank = null, last4 = null, instrument = Instrument.CASH)
            ),
            directory
        )

        assertFalse(report.isClear)
        assertEquals(1, report.exact)
        assertEquals(1, report.cashOrWallet)
        assertEquals(1, report.unresolved)
        assertEquals(AccountState.MISSING, report.groups.single().state)
    }

    @Test
    fun `gate is clear when every bank row has an account`() {
        val report = IdentityGate.review(
            listOf(
                transaction(id = "card"),
                transaction(
                    id = "savings",
                    last4 = "6479",
                    instrument = Instrument.BANK
                )
            ),
            directory
        )

        assertTrue(report.isClear)
    }

    @Test
    fun `custom account label overrides the default display name`() {
        val account = Account(
            "sbi",
            "SBI",
            AccountKind.SAVINGS,
            "1234",
            label = "SBI Salary"
        )

        assertEquals("SBI Salary", account.displayName)
    }

    @Test
    fun `card source displays the word card`() {
        val card = transaction()
        val savings = transaction(last4 = "6479", instrument = Instrument.BANK)

        assertEquals("HDFC Card 2205", com.rajpachori.expensemanager.data.SourceAccount.of(card).label)
        assertEquals("HDFC 6479", com.rajpachori.expensemanager.data.SourceAccount.of(savings).label)
    }

    /**
     * D90: the gate applies the same tail rule as matching. Before this, `870` only resolved
     * when a truncated account of its own had been confirmed - which is how the phantom
     * account went unnoticed.
     */
    @Test
    fun `a three digit mask resolves to the account it is a tail of`() {
        val result = AccountResolver.classify(
            transaction(last4 = "870", instrument = Instrument.BANK),
            SimpleAccountDirectory(
                listOf(Account("icici", "HDFC", AccountKind.SAVINGS, "4870"))
            )
        )

        assertEquals(AccountState.EXACT, result.state)
        assertEquals("4870", result.account?.last4)
    }

    @Test
    fun `a two digit mask resolves to the account it is a tail of`() {
        val result = AccountResolver.classify(
            transaction(last4 = "55", instrument = Instrument.CREDIT_CARD),
            SimpleAccountDirectory(
                listOf(Account("sbi", "HDFC", AccountKind.CREDIT_CARD, "2655"))
            )
        )

        assertEquals(AccountState.EXACT, result.state)
    }

    @Test
    fun `two accounts ending in the same digits are ambiguous, not guessed`() {
        val result = AccountResolver.classify(
            transaction(last4 = "870", instrument = Instrument.BANK),
            SimpleAccountDirectory(
                listOf(
                    Account("a", "HDFC", AccountKind.SAVINGS, "4870"),
                    Account("b", "HDFC", AccountKind.SAVINGS, "3870")
                )
            )
        )

        assertEquals(AccountState.AMBIGUOUS, result.state)
        assertEquals(2, result.candidates.size)
    }

    @Test
    fun `an exact short account still wins over a longer tail`() {
        val result = AccountResolver.classify(
            transaction(last4 = "870", instrument = Instrument.BANK),
            SimpleAccountDirectory(
                listOf(
                    Account("short", "HDFC", AccountKind.SAVINGS, "870"),
                    Account("full", "HDFC", AccountKind.SAVINGS, "4870")
                )
            )
        )

        assertEquals(AccountState.EXACT, result.state)
        assertEquals("870", result.account?.last4)
    }

    @Test
    fun `a mask on another bank is not recognised`() {
        val result = AccountResolver.classify(
            transaction(bank = "ICICI", last4 = "870", instrument = Instrument.BANK),
            SimpleAccountDirectory(
                listOf(Account("icici", "HDFC", AccountKind.SAVINGS, "4870"))
            )
        )

        assertEquals(AccountState.UNKNOWN, result.state)
    }

    @Test
    fun `the gate clears a row whose mask belongs to a confirmed account`() {
        val report = IdentityGate.review(
            listOf(transaction(last4 = "870", instrument = Instrument.BANK)),
            SimpleAccountDirectory(
                listOf(Account("icici", "HDFC", AccountKind.SAVINGS, "4870"))
            )
        )

        assertTrue(report.isClear)
    }

    @Test
    fun `a short masked row resolves to the account for display and export`() {
        val directory = SimpleAccountDirectory(
            listOf(Account("icici", "HDFC", AccountKind.SAVINGS, "4870"))
        )
        val resolved = directory.accountFor(
            transaction(last4 = "870", instrument = Instrument.BANK)
        )

        assertEquals("HDFC 4870", resolved?.displayName)
    }

    @Test
    fun `an ambiguous short mask resolves to nothing rather than the wrong account`() {
        val directory = SimpleAccountDirectory(
            listOf(
                Account("a", "HDFC", AccountKind.SAVINGS, "4870"),
                Account("b", "HDFC", AccountKind.SAVINGS, "3870")
            )
        )
        val resolved = directory.accountFor(
            transaction(last4 = "870", instrument = Instrument.BANK)
        )

        assertEquals(null, resolved)
    }
}
