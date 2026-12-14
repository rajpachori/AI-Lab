package com.rajpachori.expensemanager.data.reconcile

import com.rajpachori.expensemanager.data.Categories
import com.rajpachori.expensemanager.data.accounts.Account
import com.rajpachori.expensemanager.data.accounts.AccountKind
import com.rajpachori.expensemanager.data.accounts.SimpleAccountDirectory
import com.rajpachori.expensemanager.data.export.TransactionExports
import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Institution
import com.rajpachori.expensemanager.model.Instrument
import com.rajpachori.expensemanager.model.SourceSms
import com.rajpachori.expensemanager.model.Transaction
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StatementReconcilerTest {

    private val directory = SimpleAccountDirectory(
        listOf(
            Account("savings", "HDFC", AccountKind.SAVINGS, "6479"),
            Account("card", "HDFC", AccountKind.CREDIT_CARD, "2205")
        )
    )

    private fun session(existing: List<Transaction>) = ReconcileSession(existing, directory)

    private fun transaction(
        id: String,
        date: LocalDate,
        merchant: String,
        amountMinor: Long,
        direction: Direction = Direction.EXPENSE,
        last4: String? = "2205",
        reference: String? = null,
        instrument: Instrument = Instrument.CREDIT_CARD
    ) = Transaction(
        id = id,
        merchant = merchant,
        description = null,
        amountMinor = amountMinor,
        direction = direction,
        instrument = instrument,
        category = Categories.Uncategorized,
        institution = Institution("hdfc", "HDFC", last4),
        occurredAt = date.atTime(18, 8).atZone(AppZone).toInstant(),
        sourceSms = reference?.let {
            SourceSms(
                sender = "HDFC",
                receivedAt = date.atTime(18, 8).atZone(AppZone).toInstant(),
                body = "body",
                reference = it
            )
        }
    )

    private fun row(
        date: LocalDate,
        description: String,
        amountMinor: Long,
        direction: Direction = Direction.EXPENSE,
        reference: String? = null
    ) = StatementRow(
        date = date,
        time = LocalTime.of(18, 8),
        description = description,
        amountMinor = amountMinor,
        direction = direction,
        reference = reference,
        kind = StatementKind.HDFC_CARD,
        accountLast4 = "2205"
    )

    private fun statement(rows: List<StatementRow>) = ParsedStatement(
        fileName = "card.pdf",
        kind = StatementKind.HDFC_CARD,
        accountLast4 = "2205",
        periodStart = LocalDate.of(2025, 11, 14),
        periodEnd = LocalDate.of(2025, 12, 13),
        rows = rows
    )

    @Test
    fun `matches same amount date and merchant`() {
        val existing = listOf(
            transaction("a", LocalDate.of(2025, 11, 16), "Life Style International", 725_214)
        )
        val session = session(existing)

        val result = session.reconcile(
            statement(listOf(row(LocalDate.of(2025, 11, 16), "EMI LIFE STYLE INTERNATIONAL", 725_214))),
            YearMonth.of(2025, 11),
            YearMonth.of(2025, 11)
        )

        assertEquals(1, result.outcome.matched)
        assertTrue(result.mismatches.isEmpty())
    }

    @Test
    fun `reference match survives a date gap`() {
        val existing = listOf(
            transaction(
                "a",
                LocalDate.of(2025, 11, 16),
                "Raj Darshan Pachori",
                3_500_000,
                last4 = "6479",
                reference = "509110743616"
            )
        )
        val savingsRow = StatementRow(
            date = LocalDate.of(2025, 11, 20),
            time = null,
            description = "IMPS RAJDARSHANPACHORI",
            amountMinor = 3_500_000,
            direction = Direction.EXPENSE,
            reference = "0000509110743616",
            kind = StatementKind.HDFC_SAVINGS,
            accountLast4 = "6479"
        )
        val session = session(existing)

        val result = session.reconcile(
            ParsedStatement(
                "savings.pdf",
                StatementKind.HDFC_SAVINGS,
                "6479",
                LocalDate.of(2025, 11, 1),
                LocalDate.of(2025, 11, 30),
                listOf(savingsRow)
            ),
            YearMonth.of(2025, 11),
            YearMonth.of(2025, 11)
        )

        assertEquals(1, result.outcome.matched)
    }

    @Test
    fun `probable match is exported with a note`() {
        val existing = listOf(
            transaction("a", LocalDate.of(2025, 11, 16), "Life Style International", 725_214)
        )
        val session = session(existing)

        val result = session.reconcile(
            statement(listOf(row(LocalDate.of(2025, 11, 19), "EMI LIFE STYLE INTERNATIONAL", 725_214))),
            YearMonth.of(2025, 11),
            YearMonth.of(2025, 11)
        )

        assertEquals(1, result.outcome.probable)
        assertEquals(1, result.mismatches.size)
        assertTrue(result.mismatches.single().notes.contains("Possible match"))
    }

    @Test
    fun `suffixless row is not matched before account resolution`() {
        val existing = listOf(
            transaction(
                "a",
                LocalDate.of(2026, 1, 2),
                "HDFC Bank Cardmember",
                5_823_500,
                direction = Direction.NON_EXPENSE,
                last4 = null
            )
        )
        val session = session(existing)

        val result = session.reconcile(
            ParsedStatement(
                "card.pdf",
                StatementKind.HDFC_CARD,
                "2205",
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 1, 15),
                listOf(
                    StatementRow(
                        date = LocalDate.of(2026, 1, 1),
                        time = LocalTime.of(8, 46),
                        description = "CREDIT CARD PAYMENTNet Banking (Ref# 00000000001201020518950)",
                        amountMinor = 5_823_500,
                        direction = Direction.NON_EXPENSE,
                        reference = "00000000001201020518950",
                        kind = StatementKind.HDFC_CARD,
                        accountLast4 = "2205"
                    )
                )
            ),
            YearMonth.of(2026, 1),
            YearMonth.of(2026, 1)
        )

        assertEquals(0, result.outcome.matched)
        assertEquals(1, result.outcome.missing)
    }

    @Test
    fun `card payment matches the card side`() {
        val existing = listOf(
            transaction(
                "card",
                LocalDate.of(2026, 2, 1),
                "HDFC Bank Cardmember",
                9_490_900,
                direction = Direction.NON_EXPENSE,
                last4 = "2205"
            )
        )
        val session = session(existing)

        val result = session.reconcile(
            statement(
                listOf(
                    row(
                        LocalDate.of(2026, 2, 1),
                        "CREDIT CARD PAYMENTNet Banking",
                        9_490_900,
                        Direction.NON_EXPENSE
                    )
                )
            ),
            YearMonth.of(2026, 2),
            YearMonth.of(2026, 2)
        )

        assertEquals(1, result.outcome.matched)
        assertTrue(result.mismatches.isEmpty())
    }

    @Test
    fun `card payment does not match the savings side of the transfer`() {
        val existing = listOf(
            transaction(
                "savings",
                LocalDate.of(2026, 2, 1),
                "HDFC Bank Credit Card Payment",
                9_490_900,
                direction = Direction.NON_EXPENSE,
                last4 = "6479",
                instrument = Instrument.BANK
            )
        )
        val session = session(existing)

        val result = session.reconcile(
            statement(
                listOf(
                    row(
                        LocalDate.of(2026, 2, 1),
                        "CREDIT CARD PAYMENTNet Banking",
                        9_490_900,
                        Direction.NON_EXPENSE
                    )
                )
            ),
            YearMonth.of(2026, 2),
            YearMonth.of(2026, 2)
        )

        assertEquals(0, result.outcome.matched)
        assertEquals(1, result.outcome.missing)
        assertEquals(1, result.mismatches.size)
    }

    @Test
    fun `suffixless bank row does not hide a missing card payment`() {
        val existing = listOf(
            transaction(
                "savings",
                LocalDate.of(2026, 2, 1),
                "HDFC Bank Credit Card Payment",
                9_490_900,
                direction = Direction.NON_EXPENSE,
                last4 = null,
                instrument = Instrument.BANK
            )
        )
        val session = session(existing)

        val result = session.reconcile(
            statement(
                listOf(
                    row(
                        LocalDate.of(2026, 2, 1),
                        "CREDIT CARD PAYMENTNet Banking",
                        9_490_900,
                        Direction.NON_EXPENSE
                    )
                )
            ),
            YearMonth.of(2026, 2),
            YearMonth.of(2026, 2)
        )

        assertEquals(0, result.outcome.matched)
        assertEquals(1, result.mismatches.size)
    }

    @Test
    fun `card payment is kept as non expense`() {
        val session = session(emptyList())

        val result = session.reconcile(
            statement(
                listOf(
                    row(
                        LocalDate.of(2025, 12, 1),
                        "CREDIT CARD PAYMENTNet Banking",
                        2_498_900,
                        Direction.NON_EXPENSE
                    )
                )
            ),
            YearMonth.of(2025, 12),
            YearMonth.of(2025, 12)
        )

        assertEquals(1, result.outcome.missing)
        val mismatch = result.mismatches.single()
        assertEquals(Direction.NON_EXPENSE, mismatch.direction)
        assertTrue(mismatch.notes.contains("Card payment"))
    }

    @Test
    fun `one app row is used only once across the queue`() {
        val existing = listOf(
            transaction("a", LocalDate.of(2025, 11, 16), "Life Style International", 725_214)
        )
        val session = session(existing)

        val result = session.reconcile(
            statement(
                listOf(
                    row(LocalDate.of(2025, 11, 16), "EMI LIFE STYLE INTERNATIONAL", 725_214),
                    row(LocalDate.of(2025, 11, 16), "EMI LIFE STYLE INTERNATIONAL", 725_214)
                )
            ),
            YearMonth.of(2025, 11),
            YearMonth.of(2025, 11)
        )

        assertEquals(1, result.outcome.matched)
        assertEquals(1, result.mismatches.size)
    }

    @Test
    fun `rows outside the chosen duration are ignored`() {
        val session = session(emptyList())

        val result = session.reconcile(
            statement(listOf(row(LocalDate.of(2025, 10, 31), "OUTSIDE", 10_000))),
            YearMonth.of(2025, 11),
            YearMonth.of(2025, 11)
        )

        assertEquals(0, result.outcome.parsedRows)
        assertTrue(result.mismatches.isEmpty())
    }

    // --- D86: the account kind comes from the statement kind, not from an HDFC check ---

    private val icici = SimpleAccountDirectory(
        listOf(
            Account("icici-savings", "ICICI", AccountKind.SAVINGS, "4870"),
            Account("icici-card", "ICICI", AccountKind.CREDIT_CARD, "8002")
        )
    )

    private fun iciciCardStatement(rows: List<StatementRow>) = ParsedStatement(
        fileName = "icici-card.pdf",
        kind = StatementKind.ICICI_CARD,
        accountLast4 = "8002",
        periodStart = LocalDate.of(2025, 12, 29),
        periodEnd = LocalDate.of(2026, 1, 28),
        rows = rows
    )

    private fun iciciRow(
        date: LocalDate,
        description: String,
        amountMinor: Long,
        direction: Direction = Direction.EXPENSE,
        kind: StatementKind = StatementKind.ICICI_CARD,
        last4: String = "8002"
    ) = StatementRow(
        date = date,
        time = null,
        description = description,
        amountMinor = amountMinor,
        direction = direction,
        reference = null,
        kind = kind,
        accountLast4 = last4
    )

    @Test
    fun `an ICICI card row resolves to the ICICI card account`() {
        // Before D86 the kind check was `== HDFC_CARD`, so this row would have been looked up
        // as a savings account and never matched.
        val existing = listOf(
            Transaction(
                id = "icici-card-row",
                merchant = "Amazon Pay",
                description = null,
                amountMinor = 34_880,
                direction = Direction.EXPENSE,
                instrument = Instrument.CREDIT_CARD,
                category = Categories.Uncategorized,
                institution = Institution("icici", "ICICI", "8002"),
                occurredAt = LocalDate.of(2026, 1, 23).atTime(12, 0).atZone(AppZone).toInstant()
            )
        )

        val result = ReconcileSession(existing, icici).reconcile(
            iciciCardStatement(
                listOf(iciciRow(LocalDate.of(2026, 1, 23), "AMAZON PAY IN GROCERY", 34_880))
            ),
            YearMonth.of(2026, 1),
            YearMonth.of(2026, 1)
        )

        assertEquals(1, result.outcome.matched)
        assertEquals(0, result.outcome.missing)
    }

    @Test
    fun `an unconfirmed ICICI account is reported by name`() {
        val result = ReconcileSession(emptyList(), icici).reconcile(
            iciciCardStatement(emptyList()).copy(accountLast4 = "9999"),
            YearMonth.of(2026, 1),
            YearMonth.of(2026, 1)
        )

        assertEquals("Account ICICI 9999 is not confirmed.", result.outcome.error)
    }

    @Test
    fun `an ICICI settlement line is treated as a card payment`() {
        val result = ReconcileSession(emptyList(), icici).reconcile(
            iciciCardStatement(
                listOf(
                    iciciRow(
                        LocalDate.of(2026, 1, 1),
                        "INFINITY PAYMENT RECEIVED, THANK YOU",
                        95_500,
                        Direction.NON_EXPENSE
                    )
                )
            ),
            YearMonth.of(2026, 1),
            YearMonth.of(2026, 1)
        )

        assertEquals(Direction.NON_EXPENSE, result.mismatches.single().direction)
        assertTrue(result.mismatches.single().notes.contains("Card payment"))
        assertEquals(Instrument.CREDIT_CARD, result.mismatches.single().instrument)
    }

    @Test
    fun `an ICICI savings transfer to a card is kept as non expense`() {
        val result = ReconcileSession(emptyList(), icici).reconcile(
            ParsedStatement(
                fileName = "icici-savings.pdf",
                kind = StatementKind.ICICI_SAVINGS,
                accountLast4 = "4870",
                periodStart = LocalDate.of(2026, 1, 1),
                periodEnd = LocalDate.of(2026, 1, 31),
                rows = listOf(
                    iciciRow(
                        LocalDate.of(2026, 1, 4),
                        "MMT/IMPS/600117154242/TOICICI/CARD PAYMENT",
                        45_000_00,
                        kind = StatementKind.ICICI_SAVINGS,
                        last4 = "4870"
                    )
                )
            ),
            YearMonth.of(2026, 1),
            YearMonth.of(2026, 1)
        )

        assertEquals(Direction.NON_EXPENSE, result.mismatches.single().direction)
        assertTrue(result.mismatches.single().notes.contains("own account"))
    }

    /**
     * The device report behind D87: every January row sat on `ICICI 870` because the SMS mask
     * was three digits, the statement named `4870`, and the two keys were compared as strings.
     * Matching found no candidate at all, so `matched` was 0 - the signature that separates a
     * wrong account from genuine row-level discrepancies.
     */
    @Test
    fun `rows on a three digit mask match the four digit statement account`() {
        val masked = Account("icici-masked", "ICICI", AccountKind.SAVINGS, "870")
        val directory = SimpleAccountDirectory(
            listOf(
                Account("icici-savings", "ICICI", AccountKind.SAVINGS, "4870"),
                masked
            )
        )
        val existing = listOf(
            Transaction(
                id = "jita-ram",
                merchant = "JITA RAM",
                description = null,
                amountMinor = 1_000,
                direction = Direction.EXPENSE,
                instrument = Instrument.UPI,
                category = Categories.Uncategorized,
                institution = Institution("icici", "ICICI", "870"),
                occurredAt = LocalDate.of(2026, 1, 1).atTime(9, 30).atZone(AppZone).toInstant()
            )
        )

        val result = ReconcileSession(existing, directory).reconcile(
            ParsedStatement(
                fileName = "icici-savings.pdf",
                kind = StatementKind.ICICI_SAVINGS,
                accountLast4 = "4870",
                periodStart = LocalDate.of(2026, 1, 1),
                periodEnd = LocalDate.of(2026, 1, 31),
                rows = listOf(
                    iciciRow(
                        LocalDate.of(2026, 1, 1),
                        "JITA RAM UPI/JITA RAM/paytmqr6ujqkc@/NO REMARKS/YES BANK L/0",
                        1_000,
                        kind = StatementKind.ICICI_SAVINGS,
                        last4 = "4870"
                    )
                )
            ),
            YearMonth.of(2026, 1),
            YearMonth.of(2026, 1)
        )

        assertEquals(1, result.outcome.matched)
        assertEquals(0, result.outcome.missing)
    }

    @Test
    fun `a two digit mask still finds the account`() {
        val directory = SimpleAccountDirectory(
            listOf(Account("icici-savings", "ICICI", AccountKind.SAVINGS, "4870"))
        )
        val existing = listOf(
            Transaction(
                id = "short-mask",
                merchant = "Blinkit",
                description = null,
                amountMinor = 45_300,
                direction = Direction.EXPENSE,
                instrument = Instrument.UPI,
                category = Categories.Uncategorized,
                institution = Institution("icici", "ICICI", "70"),
                occurredAt = LocalDate.of(2026, 1, 1).atTime(9, 30).atZone(AppZone).toInstant()
            )
        )

        val result = ReconcileSession(existing, directory).reconcile(
            ParsedStatement(
                fileName = "icici-savings.pdf",
                kind = StatementKind.ICICI_SAVINGS,
                accountLast4 = "4870",
                periodStart = LocalDate.of(2026, 1, 1),
                periodEnd = LocalDate.of(2026, 1, 31),
                rows = listOf(
                    iciciRow(
                        LocalDate.of(2026, 1, 1),
                        "blinkit.rzp@hdf UPI",
                        45_300,
                        kind = StatementKind.ICICI_SAVINGS,
                        last4 = "4870"
                    )
                )
            ),
            YearMonth.of(2026, 1),
            YearMonth.of(2026, 1)
        )

        assertEquals(1, result.outcome.matched)
    }

    @Test
    fun `a mask that is not a tail of the account does not match`() {
        val directory = SimpleAccountDirectory(
            listOf(Account("icici-savings", "ICICI", AccountKind.SAVINGS, "4870"))
        )
        val existing = listOf(
            Transaction(
                id = "other-account",
                merchant = "Blinkit",
                description = null,
                amountMinor = 45_300,
                direction = Direction.EXPENSE,
                instrument = Instrument.UPI,
                category = Categories.Uncategorized,
                institution = Institution("icici", "ICICI", "9999"),
                occurredAt = LocalDate.of(2026, 1, 1).atTime(9, 30).atZone(AppZone).toInstant()
            )
        )

        val result = ReconcileSession(existing, directory).reconcile(
            ParsedStatement(
                fileName = "icici-savings.pdf",
                kind = StatementKind.ICICI_SAVINGS,
                accountLast4 = "4870",
                periodStart = LocalDate.of(2026, 1, 1),
                periodEnd = LocalDate.of(2026, 1, 31),
                rows = listOf(
                    iciciRow(
                        LocalDate.of(2026, 1, 1),
                        "blinkit.rzp@hdf UPI",
                        45_300,
                        kind = StatementKind.ICICI_SAVINGS,
                        last4 = "4870"
                    )
                )
            ),
            YearMonth.of(2026, 1),
            YearMonth.of(2026, 1)
        )

        assertEquals(0, result.outcome.matched)
        assertEquals(1, result.outcome.missing)
    }

    @Test
    fun `a short mask on a different bank is not a match`() {
        val directory = SimpleAccountDirectory(
            listOf(Account("hdfc-savings", "HDFC", AccountKind.SAVINGS, "6479"))
        )
        val existing = listOf(
            Transaction(
                id = "icici-row",
                merchant = "Blinkit",
                description = null,
                amountMinor = 45_300,
                direction = Direction.EXPENSE,
                instrument = Instrument.UPI,
                category = Categories.Uncategorized,
                institution = Institution("icici", "ICICI", "479"),
                occurredAt = LocalDate.of(2026, 1, 1).atTime(9, 30).atZone(AppZone).toInstant()
            )
        )

        val result = ReconcileSession(existing, directory).reconcile(
            ParsedStatement(
                fileName = "hdfc-savings.pdf",
                kind = StatementKind.HDFC_SAVINGS,
                accountLast4 = "6479",
                periodStart = LocalDate.of(2026, 1, 1),
                periodEnd = LocalDate.of(2026, 1, 31),
                rows = listOf(
                    StatementRow(
                        date = LocalDate.of(2026, 1, 1),
                        time = null,
                        description = "blinkit.rzp@hdf UPI",
                        amountMinor = 45_300,
                        direction = Direction.EXPENSE,
                        reference = null,
                        kind = StatementKind.HDFC_SAVINGS,
                        accountLast4 = "6479"
                    )
                )
            ),
            YearMonth.of(2026, 1),
            YearMonth.of(2026, 1)
        )

        assertEquals(0, result.outcome.matched)
        assertEquals(1, result.outcome.missing)
    }

    @Test
    fun `one trailing digit is too weak to identify an account`() {
        val directory = SimpleAccountDirectory(
            listOf(Account("icici-savings", "ICICI", AccountKind.SAVINGS, "4870"))
        )
        val existing = listOf(
            Transaction(
                id = "single-digit",
                merchant = "Blinkit",
                description = null,
                amountMinor = 45_300,
                direction = Direction.EXPENSE,
                instrument = Instrument.UPI,
                category = Categories.Uncategorized,
                institution = Institution("icici", "ICICI", "0"),
                occurredAt = LocalDate.of(2026, 1, 1).atTime(9, 30).atZone(AppZone).toInstant()
            )
        )

        val result = ReconcileSession(existing, directory).reconcile(
            ParsedStatement(
                fileName = "icici-savings.pdf",
                kind = StatementKind.ICICI_SAVINGS,
                accountLast4 = "4870",
                periodStart = LocalDate.of(2026, 1, 1),
                periodEnd = LocalDate.of(2026, 1, 31),
                rows = listOf(
                    iciciRow(
                        LocalDate.of(2026, 1, 1),
                        "blinkit.rzp@hdf UPI",
                        45_300,
                        kind = StatementKind.ICICI_SAVINGS,
                        last4 = "4870"
                    )
                )
            ),
            YearMonth.of(2026, 1),
            YearMonth.of(2026, 1)
        )

        assertEquals(0, result.outcome.matched)
    }

    /**
     * A savings statement prints no clock on most lines. The mismatch row must record that,
     * or the export claims `12:00 AM` for a time nobody knows (D89).
     */
    @Test
    fun `a statement row with no time is marked as time missing`() {
        val result = ReconcileSession(emptyList(), icici).reconcile(
            ParsedStatement(
                fileName = "icici-savings.pdf",
                kind = StatementKind.ICICI_SAVINGS,
                accountLast4 = "4870",
                periodStart = LocalDate.of(2026, 1, 1),
                periodEnd = LocalDate.of(2026, 1, 31),
                rows = listOf(
                    iciciRow(
                        LocalDate.of(2026, 1, 5),
                        "MMT/IMPS/1234",
                        45_300,
                        kind = StatementKind.ICICI_SAVINGS,
                        last4 = "4870"
                    )
                )
            ),
            YearMonth.of(2026, 1),
            YearMonth.of(2026, 1)
        )

        val mismatch = result.mismatches.single()
        assertTrue(mismatch.timeMissing)
        assertEquals("", TransactionExports.time(mismatch))
    }

    @Test
    fun `a statement row with a time keeps it`() {
        val result = ReconcileSession(emptyList(), icici).reconcile(
            ParsedStatement(
                fileName = "icici-card.pdf",
                kind = StatementKind.ICICI_CARD,
                accountLast4 = "8002",
                periodStart = LocalDate.of(2026, 1, 1),
                periodEnd = LocalDate.of(2026, 1, 31),
                rows = listOf(
                    iciciRow(
                        LocalDate.of(2026, 1, 5),
                        "AMAZON",
                        45_300
                    ).copy(time = LocalTime.of(16, 55))
                )
            ),
            YearMonth.of(2026, 1),
            YearMonth.of(2026, 1)
        )

        val mismatch = result.mismatches.single()
        assertEquals(false, mismatch.timeMissing)
        assertEquals("4:55 PM", TransactionExports.time(mismatch))
    }

    private fun sbiCard(accountLast4: String) = SimpleAccountDirectory(
        listOf(Account("sbi-$accountLast4", "SBI", AccountKind.CREDIT_CARD, accountLast4))
    )

    private fun sbiTransaction(
        id: String,
        date: LocalDate,
        merchant: String,
        amountMinor: Long,
        last4: String
    ) = Transaction(
        id = id,
        merchant = merchant,
        description = null,
        amountMinor = amountMinor,
        direction = Direction.EXPENSE,
        instrument = Instrument.CREDIT_CARD,
        category = Categories.Uncategorized,
        institution = Institution("sbi", "SBI", last4),
        occurredAt = date.atTime(18, 8).atZone(AppZone).toInstant()
    )

    private fun sbiCardStatement(masked: String, rows: List<StatementRow>) = ParsedStatement(
        fileName = "sbi-card.pdf",
        kind = StatementKind.SBI_CARD,
        accountLast4 = masked,
        periodStart = LocalDate.of(2026, 1, 23),
        periodEnd = LocalDate.of(2026, 2, 22),
        rows = rows
    )

    private fun sbiCardRow(
        date: LocalDate,
        description: String,
        amountMinor: Long
    ) = StatementRow(
        date = date,
        time = null,
        description = description,
        amountMinor = amountMinor,
        direction = Direction.EXPENSE,
        reference = null,
        kind = StatementKind.SBI_CARD,
        accountLast4 = "55"
    )

    @Test
    fun `an SBI card statement resolves through the two digits it prints`() {
        // The card statement masks the number as XXXX XXXX XXXX XX55, so the catalogue is
        // searched for the one card whose four digits end with them (D90, D92).
        val existing = listOf(
            sbiTransaction("a", LocalDate.of(2026, 2, 2), "Example Merchant", 132_000, "2655")
        )
        val session = ReconcileSession(existing, sbiCard("2655"))

        val result = session.reconcile(
            sbiCardStatement(
                "55",
                listOf(sbiCardRow(LocalDate.of(2026, 2, 2), "UPI-EXAMPLE MERCHANT", 132_000))
            ),
            YearMonth.of(2026, 2),
            YearMonth.of(2026, 2)
        )

        assertEquals(null, result.outcome.error)
        assertEquals(1, result.outcome.matched)
    }

    @Test
    fun `two cards ending in the same two digits stay a manual decision`() {
        val directory = SimpleAccountDirectory(
            listOf(
                Account("one", "SBI", AccountKind.CREDIT_CARD, "2655"),
                Account("two", "SBI", AccountKind.CREDIT_CARD, "7755")
            )
        )
        val session = ReconcileSession(emptyList(), directory)

        val result = session.reconcile(
            sbiCardStatement(
                "55",
                listOf(sbiCardRow(LocalDate.of(2026, 2, 2), "UPI-EXAMPLE MERCHANT", 132_000))
            ),
            YearMonth.of(2026, 2),
            YearMonth.of(2026, 2)
        )

        assertEquals(
            "More than one SBI account ends in 55. Its four digits are needed to tell " +
                "them apart.",
            result.outcome.error
        )
    }

    @Test
    fun `a card the catalogue does not hold is still reported unconfirmed`() {
        val session = ReconcileSession(emptyList(), sbiCard("2655"))

        val result = session.reconcile(
            sbiCardStatement(
                "99",
                listOf(sbiCardRow(LocalDate.of(2026, 2, 2), "UPI-EXAMPLE MERCHANT", 132_000))
            ),
            YearMonth.of(2026, 2),
            YearMonth.of(2026, 2)
        )

        assertEquals("Account SBI 99 is not confirmed.", result.outcome.error)
    }

    @Test
    fun `a mismatch from a mask-resolved statement carries the four digits`() {
        // Storing the printed "55" would leave a row that the identity gate then has to ask
        // about again, so the resolved account's digits are used instead (D92).
        val session = ReconcileSession(emptyList(), sbiCard("2655"))

        val result = session.reconcile(
            sbiCardStatement(
                "55",
                listOf(sbiCardRow(LocalDate.of(2026, 2, 2), "UPI-EXAMPLE MERCHANT", 132_000))
            ),
            YearMonth.of(2026, 2),
            YearMonth.of(2026, 2)
        )

        val mismatch = result.mismatches.single()
        assertEquals("2655", mismatch.institution?.accountSuffix)
        assertEquals("stmt_sbi_2655", mismatch.institution?.id)
        assertEquals("SBI", mismatch.institution?.name)
    }

    /**
     * D95. The statement prints `XXXX XXXX XXXX XX55`, so the row carries `55` while the SMS
     * carries `2655`. The digits were compared one way only, so `55` was checked against
     * itself, the card never confirmed anything, and every exact row on the card was reported
     * as a *possible* match even though the app held the same transaction on the same day for
     * the same amount.
     */
    @Test
    fun `an sbi card mask confirms an exact amount on the same day`() {
        val session = ReconcileSession(
            listOf(
                sbiTransaction(
                    "a",
                    LocalDate.of(2026, 1, 22),
                    "Hallisanthevegetables",
                    68_000,
                    "2655"
                )
            ),
            sbiCard("2655")
        )

        val result = session.reconcile(
            sbiCardStatement(
                "55",
                listOf(sbiCardRow(LocalDate.of(2026, 1, 22), "HALLI SANTHE VEGETABLE IN", 68_000))
            ),
            YearMonth.of(2026, 1),
            YearMonth.of(2026, 1)
        )

        assertEquals(1, result.outcome.matched)
        assertEquals(0, result.outcome.probable)
        assertEquals(0, result.outcome.missing)
        assertTrue(result.mismatches.isEmpty())
    }

    @Test
    fun `every exact row on the card is matched, not merely possible`() {
        // The four rows that were all reported as possible on the same statement.
        val existing = listOf(
            sbiTransaction("a", LocalDate.of(2026, 2, 13), "Nnrsupermarket", 21_000, "2655"),
            sbiTransaction("b", LocalDate.of(2026, 2, 18), "Trentlimited", 39_900, "2655"),
            sbiTransaction("c", LocalDate.of(2026, 2, 18), "Zudioaunitoftrent", 95_600, "2655"),
            sbiTransaction("d", LocalDate.of(2026, 2, 21), "Ramdevmedical", 17_500, "2655")
        )
        val session = ReconcileSession(existing, sbiCard("2655"))

        val result = session.reconcile(
            sbiCardStatement(
                "55",
                listOf(
                    sbiCardRow(LocalDate.of(2026, 2, 13), "NNR SUPER MARKET IN", 21_000),
                    sbiCardRow(LocalDate.of(2026, 2, 18), "TRENT LIMITED IN", 39_900),
                    sbiCardRow(LocalDate.of(2026, 2, 18), "ZUDIO A UNIT OF TRENT IN", 95_600),
                    sbiCardRow(LocalDate.of(2026, 2, 21), "UPI-RAMDEV MEDICAL", 17_500)
                )
            ),
            YearMonth.of(2026, 2),
            YearMonth.of(2026, 2)
        )

        assertEquals(4, result.outcome.matched)
        assertEquals(0, result.outcome.probable)
    }

    @Test
    fun `a squashed sms merchant is evidence on its own`() {
        // The statement keeps its spaces, the SMS does not, so word overlap is empty and only
        // the letters can confirm the payee (D95).
        val session = ReconcileSession(
            listOf(
                sbiTransaction(
                    "a",
                    LocalDate.of(2026, 2, 6),
                    "Urbanhometel",
                    1_656_000,
                    "2655"
                )
            ),
            sbiCard("2655")
        )

        val result = session.reconcile(
            sbiCardStatement(
                "55",
                listOf(sbiCardRow(LocalDate.of(2026, 2, 6), "UPI-URBAN HOMETEL", 1_656_000))
            ),
            YearMonth.of(2026, 2),
            YearMonth.of(2026, 2)
        )

        assertEquals(1, result.outcome.matched)
    }

    @Test
    fun `the same amount on another card is never a candidate`() {
        // The mask evidence has to stay scoped to the resolved account: confirming a row
        // against a different card would hide a genuinely missing transaction.
        val session = ReconcileSession(
            listOf(
                sbiTransaction("a", LocalDate.of(2026, 2, 13), "Nnrsupermarket", 21_000, "9999")
            ),
            sbiCard("2655")
        )

        val result = session.reconcile(
            sbiCardStatement(
                "55",
                listOf(sbiCardRow(LocalDate.of(2026, 2, 13), "NNR SUPER MARKET IN", 21_000))
            ),
            YearMonth.of(2026, 2),
            YearMonth.of(2026, 2)
        )

        assertEquals(0, result.outcome.matched)
        assertEquals(0, result.outcome.probable)
        assertEquals(1, result.outcome.missing)
    }

    @Test
    fun `a row the app does not hold stays missing`() {
        // The two genuinely absent rows on the reference statement: nothing on the card
        // within a week carries those amounts.
        val session = ReconcileSession(
            listOf(
                sbiTransaction("a", LocalDate.of(2026, 2, 11), "Croma", 1_899_900, "2655")
            ),
            sbiCard("2655")
        )

        val result = session.reconcile(
            sbiCardStatement(
                "55",
                listOf(
                    sbiCardRow(LocalDate.of(2026, 2, 11), "SAI KRISHNA SERVICE ST IN", 43_467),
                    sbiCardRow(LocalDate.of(2026, 2, 21), "UPI-Avighna Enterprises", 199_325)
                )
            ),
            YearMonth.of(2026, 2),
            YearMonth.of(2026, 2)
        )

        assertEquals(0, result.outcome.matched)
        assertEquals(0, result.outcome.probable)
        assertEquals(2, result.outcome.missing)
    }

    @Test
    fun `the digits, the amount and the day confirm a row whatever the payee says`() {
        // This is the rule the whole project already uses, and D95 does not change it: the
        // same account, an exact amount and the same day are enough to confirm a row, because
        // the statement and the SMS describe the same account. What the merchant does is
        // rank competing candidates and lift a weaker row to *possible*; it is not a veto.
        //
        // Pinned deliberately, so that turning the card digits back on cannot be mistaken for
        // a rule change. The honest consequence: a coincidence of amount, day and card would
        // be confirmed rather than reported - the same risk savings statements have always had.
        val session = ReconcileSession(
            listOf(
                sbiTransaction("a", LocalDate.of(2026, 2, 11), "Croma", 43_467, "2655")
            ),
            sbiCard("2655")
        )

        val result = session.reconcile(
            sbiCardStatement(
                "55",
                listOf(sbiCardRow(LocalDate.of(2026, 2, 11), "SAI KRISHNA SERVICE ST IN", 43_467))
            ),
            YearMonth.of(2026, 2),
            YearMonth.of(2026, 2)
        )

        assertEquals(1, result.outcome.matched)
        assertEquals(0, result.outcome.missing)
    }

    @Test
    fun `an unrelated payee three days out is only possible`() {
        // Beyond the two-day window the digits and the amount cannot confirm anything on
        // their own, and the payee does not agree, so the row stays for review.
        val session = ReconcileSession(
            listOf(
                sbiTransaction("a", LocalDate.of(2026, 2, 8), "Croma", 43_467, "2655")
            ),
            sbiCard("2655")
        )

        val result = session.reconcile(
            sbiCardStatement(
                "55",
                listOf(sbiCardRow(LocalDate.of(2026, 2, 11), "SAI KRISHNA SERVICE ST IN", 43_467))
            ),
            YearMonth.of(2026, 2),
            YearMonth.of(2026, 2)
        )

        assertEquals(0, result.outcome.matched)
        assertEquals(1, result.outcome.probable)
    }
}
