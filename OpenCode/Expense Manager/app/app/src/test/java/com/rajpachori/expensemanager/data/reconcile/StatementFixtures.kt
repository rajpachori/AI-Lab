package com.rajpachori.expensemanager.data.reconcile

/**
 * Synthetic statement geometry for the ICICI layouts.
 *
 * Column positions mirror the real statements so the x-range arithmetic is genuinely
 * exercised, but every account number, narration and amount is invented: no real statement
 * text is committed (the statement-profile rule). Positions are the ones measured on the
 * reference PDFs and recorded in D86.
 */
object StatementFixtures {

    fun word(text: String, x0: Float, top: Float, x1: Float = x0 + 20f) =
        StatementWord(text = text, x0 = x0, x1 = x1, top = top)

    /**
     * ICICI savings: `dd.MM.yyyy`, remarks wrapping above and below the date line, a table
     * header on every page and a three-line footer.
     */
    fun iciciSavingsPage(
        secondBalance: String = "26868.44",
        secondAmount: String? = "55.00",
        includeFooter: Boolean = true,
    ): StatementPage {
        val words = mutableListOf<StatementWord>()

        // Header block.
        words += word("Statement", 68f, 105f)
        words += word("of", 112.3f, 105f)
        words += word("Transactions", 122.8f, 105f)
        words += word("in", 176.7f, 105f)
        words += word("Account", 186.3f, 105f)
        words += word("no.", 221.1f, 105f)
        words += word("016901534870", 235.6f, 105f)
        words += word("in", 295.5f, 105f)
        words += word("INR", 305.1f, 105f)
        words += word("for", 321.7f, 105f)
        words += word("the", 335.6f, 105f)
        words += word("period", 350.7f, 105f)
        words += word("January", 378.4f, 105f)
        words += word("1,", 412f, 105f)
        words += word("2026", 421.3f, 105f)
        words += word("-", 442.8f, 105f)
        words += word("November", 448.7f, 105f)
        words += word("30,", 491.4f, 105f)
        words += word("2026", 503.1f, 105f)

        // Table header, repeated on every page.
        words += word("Transaction", 60f, 223f)
        words += word("Withdrawal", 399f, 223f)
        words += word("Deposit", 474f, 223f)
        words += word("Balance", 532f, 223f)
        words += word("S", 24f, 228f)
        words += word("No.", 31f, 228f)
        words += word("Cheque", 122f, 228f)
        words += word("Number", 154f, 228f)
        words += word("Transaction", 247f, 228f)
        words += word("Remarks", 297f, 228f)
        words += word("Date", 74f, 233f)
        words += word("Amount", 396f, 233f)
        words += word("(INR)", 430f, 233f)
        words += word("Amount", 462f, 233f)
        words += word("(INR)", 496f, 233f)
        words += word("(INR)", 538f, 233f)

        // Row 1 — withdrawal, one remark line above its date line.
        words += word("SWIGGY", 192f, 247.9f)
        words += word("1", 30.1f, 253f)
        words += word("01.01.2026", 61.4f, 253f, 103.6f)
        words += word("10.00", 431.9f, 253f, 453f)
        words += word("26813.44", 535.5f, 253f, 571f)
        words += word("UPI/SWIGGY/paytmqr@/NO", 192f, 258f)
        words += word("REMARKS/YES", 192f, 268f)

        // Row 2 — deposit, narration above and below the date line.
        words += word("SALARY", 192f, 297.9f)
        words += word("2", 30.1f, 303f)
        words += word("01.01.2026", 61.4f, 303f, 103.6f)
        if (secondAmount != null) {
            words += word(secondAmount, 497.9f, 303f, 519f)
        }
        words += word(secondBalance, 535.5f, 303f, 571f)
        words += word("NEFT/CREDIT", 192f, 308f)

        // Row 3 — a long narration whose last line sits nearer row 3 than row 2.
        words += word("LONG", 192f, 347.9f)
        words += word("3", 30.1f, 353f)
        words += word("01.01.2026", 61.4f, 353f, 103.6f)
        words += word("70.00", 431.9f, 353f, 453f)
        words += word("26798.44", 535.5f, 353f, 571f)
        words += word("NARRATION/LINE/ONE", 192f, 358f)
        words += word("NARRATION/LINE/TWO", 192f, 368f)
        words += word("END", 192f, 378f)

        if (includeFooter) {
            words += word("www.icici.bank.in", 230f, 778f)
            words += word("Dial", 322f, 778f)
            words += word("your", 336.9f, 778f)
            words += word("Bank", 353.3f, 778f)
            words += word("Never", 191.3f, 817f)
            words += word("share", 210.2f, 817f)
            words += word("your", 237f, 817f)
            words += word("OTP", 257.1f, 817f)
        }

        return pageOf(words)
    }

    /**
     * ICICI card: `dd/MM/yyyy` and a separate serial column, no clock, a `CR` marker to the
     * right of the amount, and reward points sitting between the description and the amount.
     */
    fun iciciCardPage(
        secondAmount: String? = "348.80",
        includeBank: Boolean = true,
    ): StatementPage {
        val words = mutableListOf<StatementWord>()

        words += word("CREDIT", 74.7f, 56.2f)
        words += word("CARD", 110f, 56.2f)
        words += word("STATEMENT", 140f, 56.2f)
        if (includeBank) {
            words += word("ICICI", 40f, 68f)
            words += word("Bank", 68f, 68f)
        }
        words += word("Statement", 40f, 788f)
        words += word("period", 88f, 788f)
        words += word(":", 118f, 788f)
        words += word("December", 125f, 788f)
        words += word("29,", 160f, 788f)
        words += word("2025", 175f, 788f)
        words += word("to", 192f, 788f)
        words += word("January", 200f, 788f)
        words += word("28,", 235f, 788f)
        words += word("2026", 250f, 788f)

        words += word("Date", 207.8f, 376.2f)
        words += word("SerNo.", 262.4f, 376.2f)
        words += word("Amount", 521.9f, 376.2f)
        words += word("4315XXXXXXXX8002", 207.8f, 398.3f, 285.5f)

        // Row 1 — a payment received, marked CR.
        words += word("01/01/2026", 207.8f, 411.7f, 239.1f)
        words += word("12616048998", 252.3f, 411.7f, 290.6f)
        words += word("INFINITY", 305.3f, 411.7f)
        words += word("PAYMENT", 330.6f, 411.7f)
        words += word("RECEIVED", 360.1f, 411.7f)
        words += word("0", 452.2f, 411.7f, 455.7f)
        words += word("955.00", 528.6f, 411.7f, 547.4f)
        words += word("CR", 548.9f, 411.7f, 556.9f)

        // Row 2 — a purchase.
        words += word("23/01/2026", 207.8f, 424.7f, 239.1f)
        words += word("12749363609", 252.3f, 424.7f, 290.6f)
        words += word("AMAZON", 305.3f, 424.7f)
        words += word("PAY", 332.7f, 424.7f)
        words += word("17", 450.5f, 424.7f, 457.4f)
        if (secondAmount != null) {
            words += word(secondAmount, 538.1f, 424.7f, 556.9f)
        }

        return pageOf(words)
    }

    /**
     * SBI savings: two date columns, right-aligned debit/credit/balance, a printed closing
     * summary and a page footer. The columns and the line offsets mirror the reference
     * statement (D91); every account number, description and amount is invented.
     *
     * The third row deliberately prints a value date months after its transaction date, the
     * way the real statement's PMSBY and PMJJBY renewals do, so a test can prove the
     * transaction date is the one kept.
     */
    fun sbiSavingsPage(
        secondBalance: String = "41,947.42",
        secondCredit: String? = "500.00",
        broughtForward: String = "41,467.42",
        debitCount: String = "2",
        creditCount: String = "1",
        totalDebits: String = "1,020.00",
        totalCredits: String = "500.00",
        closing: String = "40,947.42",
        includeSummary: Boolean = true,
        bankMentions: Boolean = false,
    ): StatementPage {
        val words = mutableListOf<StatementWord>()

        // Header block, above the table as the real statement prints it on its second page.
        words += word("CIF", 60f, 60f)
        words += word("Number", 80f, 60f)
        words += word(":", 122f, 60f)
        words += word("80324478440", 130f, 60f)
        words += word("Account", 60f, 75f)
        words += word("Number", 105f, 75f)
        words += word(":", 147f, 75f)
        words += word("10416365525", 155f, 75f)
        words += word("Statement", 60f, 90f)
        words += word("From", 108f, 90f)
        words += word(":", 133f, 90f)
        words += word("01-01-2026", 140f, 90f)
        words += word("to", 200f, 90f)
        words += word("30-11-2026", 212f, 90f)
        if (bankMentions) {
            // An SBI statement's own descriptions name the other banks.
            words += word("NEFT*HDFC0000240*HDFCH0129", 138f, 110f)
            words += word("TOICICI", 138f, 120f)
            words += word("Statement", 138f, 130f)
            words += word("of", 186f, 130f)
            words += word("Account", 194f, 130f)
        }

        sbiRow(
            words = words,
            top = 204.8f,
            date = "01/01/2026",
            valueDate = "01/01/2026",
            above = listOf("WDL TFR"),
            onLine = "SBIY0000000000000000000001/P/",
            below = listOf("ACME STORES", "BENGALURU"),
            debit = "20.00",
            credit = null,
            balance = "41,447.42",
        )
        sbiRow(
            words = words,
            top = 263.8f,
            date = "02/01/2026",
            valueDate = "02/01/2026",
            above = listOf("DEP TFR"),
            onLine = "SBIY0000000000000000000002/P/",
            below = listOf("SALARY CREDIT"),
            debit = null,
            credit = secondCredit,
            balance = secondBalance,
        )
        sbiRow(
            words = words,
            top = 322.8f,
            date = "03/01/2026",
            valueDate = "15/07/2026",
            above = listOf("DEBIT"),
            onLine = "ATMCard annual fee",
            below = listOf("REF 478679*2133"),
            debit = "1,000.00",
            credit = null,
            balance = "40,947.42",
        )

        if (includeSummary) {
            // The headings band is what tells the parser the summary has started.
            words += word("Brought", 22f, 380f)
            words += word("Forward", 60f, 380f)
            words += word("Dr", 124f, 380f)
            words += word("Count", 139f, 380f)
            words += word("Cr", 179f, 380f)
            words += word("Count", 194f, 380f)
            words += word("Total", 243f, 380f)
            words += word("Debits", 271f, 380f)
            words += word("Total", 339f, 380f)
            words += word("Credits(", 367f, 380f)
            words += word("Closing", 460f, 379f)
            words += word("Balance", 500f, 379f)

            words += word("$broughtForward" + "CR", 39.5f, 400f, 98.5f)
            words += word(debitCount, 147.6f, 400f, 153.1f)
            words += word(creditCount, 202.5f, 400f, 208.1f)
            words += word(totalDebits, 254.8f, 400f, 313.2f)
            words += word(totalCredits, 356.3f, 400f, 414.7f)
            words += word("$closing" + "CR", 483f, 400f, 542f)
        }

        words += word("Page", 269f, 500f)
        words += word("no.", 295.1f, 500f)
        words += word("1", 313f, 500f)

        return pageOf(words)
    }

    /** One SBI transaction band: the description sits above, on and below its date line. */
    private fun sbiRow(
        words: MutableList<StatementWord>,
        top: Float,
        date: String,
        valueDate: String,
        above: List<String>,
        onLine: String,
        below: List<String>,
        debit: String?,
        credit: String?,
        balance: String,
    ) {
        val descriptionX = 138f

        above.forEachIndexed { index, line ->
            words += word(line, descriptionX, top - 7.3f - ((above.size - 1 - index) * 9.3f))
        }
        words += word(date, 27.5f, top, 67.5f)
        words += word(valueDate, 82.5f, top, 122.5f)
        words += word(onLine, descriptionX, top)

        // An empty money cell prints a dash at the cell's left edge.
        words += word("-", 303.7f, top, 306.3f)
        if (debit != null) {
            words += word(debit, 355.3f, top, 385.3f)
            words += word("-", 446.2f, top, 448.8f)
        } else {
            words += word("-", 366.2f, top, 368.8f)
            credit?.let { words += word(it, 429.7f, top, 465.3f) }
        }
        words += word(balance, 512.2f, top, 547.8f)

        below.forEachIndexed { index, line ->
            words += word(line, descriptionX, top + 2f + (index * 9.3f))
        }
    }

    /** HDFC savings, used only to prove the detector still routes HDFC files to HDFC. */
    fun hdfcSavingsPage(narration: String = "IMPS-RAJ"): StatementPage {
        val words = mutableListOf<StatementWord>()
        words += word("AccountNo", 33f, 120f)
        words += word(":", 60f, 120f)
        words += word("50100041046479", 70f, 120f)
        words += word("StatementFrom", 33f, 130f)
        words += word(":", 60f, 130f)
        words += word("01/04/2025", 70f, 130f)
        words += word("To", 120f, 130f)
        words += word("16/02/2026", 130f, 130f)
        words += word("HDFC", 33f, 140f)
        words += word("Bank", 55f, 140f)
        words += word("01/04/25", 33f, 251f)
        words += word(narration, 68f, 251f)
        words += word("35,000.00", 500f, 251f)
        words += word("109,587.25", 590f, 251f)
        return pageOf(words)
    }

    /** HDFC card, used only for the detector routing test. */
    fun hdfcCardPage(): StatementPage {
        val words = mutableListOf<StatementWord>()
        words += word("Credit", 40f, 80f)
        words += word("Card", 70f, 80f)
        words += word("No.", 95f, 80f)
        words += word("5522111122223333", 120f, 80f)
        words += word("HDFC", 40f, 90f)
        words += word("Bank", 62f, 90f)
        words += word("01/04/2025|", 40f, 200f)
        words += word("10:00", 120f, 200f)
        words += word("SWIGGY", 160f, 200f)
        words += word("C", 340f, 200f)
        words += word("425.00", 360f, 200f)
        return pageOf(words)
    }

    private fun pageOf(words: List<StatementWord>) = StatementPage(
        width = 595f,
        height = 842f,
        lines = StatementColumns.bands(words).map { StatementColumns.text(it) },
        words = words,
    )

    private fun cardPageOf(words: List<StatementWord>) = StatementPage(
        width = 611f,
        height = 1008f,
        lines = StatementColumns.bands(words).map { StatementColumns.text(it) },
        words = words,
    )

    /**
     * SBI credit card: three-word dates, a letter marker after the amount, and the account
     * summary as the only thing to cross-check against. The columns mirror the reference
     * statement (D92); every card number, description and amount is invented.
     *
     * [withWrap] adds the second line of a wrapped merchant name, which on the real
     * statement sits one line under its own date line.
     */
    fun sbiCardPage(
        thirdAmount: String? = "1,320.00",
        thirdMarker: String = "D",
        printedDebits: String = "2,000.00",
        printedCredits: String = "5,000.00",
        printedFees: String = "0.00",
        includeSummary: Boolean = true,
        maskedCard: String = "XX55",
        withWrap: Boolean = true,
    ): StatementPage {
        val words = mutableListOf<StatementWord>()

        // Header block: the masked number is what identifies the card, and the bank's own
        // name is what keeps the file away from the HDFC and ICICI branches (D92).
        words += word("GSTIN", 18.8f, 46.5f)
        words += word("of", 40.1f, 46.5f)
        words += word("SBI", 48.1f, 46.5f)
        words += word("Card", 59.8f, 46.5f)
        words += word(":", 76f, 46.5f)
        words += word("06AAECS5981K1ZV", 79.8f, 46.5f, 140.6f)
        words += word("Credit", 323.4f, 61.5f)
        words += word("Card", 347.8f, 61.5f)
        words += word("Number", 367.2f, 61.5f)
        words += word("XXXX", 316.7f, 82.7f, 335.3f)
        words += word("XXXX", 337.5f, 82.7f, 356.2f)
        words += word("XXXX", 358.4f, 82.7f, 377f)
        words += word(maskedCard, 379.2f, 82.7f, 400f)
        words += word("*Total", 322.3f, 104f)
        words += word("Amount", 347.1f, 104f)
        words += word("Due", 377.9f, 104f)

        words += word("ACCOUNT", 22f, 277.9f)
        words += word("SUMMARY", 70f, 277.9f)
        words += word("Previous", 29.8f, 311f)
        words += word("Balance", 59.1f, 311f)
        words += word("Payments,", 112f, 305.5f)
        words += word("Credits", 129.9f, 321.7f)
        words += word("Purchases", 191.1f, 314.9f)
        words += word("Debits", 211.8f, 323f)
        words += word("Fee,", 278.7f, 314.1f)
        words += word("Taxes", 293.5f, 314.1f)
        words += word("Total", 356.8f, 311f)
        words += word("Outstanding", 374.5f, 311f)

        val fees = if (includeSummary) printedFees else null
        // Every figure except the outstanding one is chosen so the fixture agrees with
        // itself: the summary is the control, and the outstanding figure is not one (D92).
        val outstanding = if (fees == null) {
            null
        } else {
            val previous = 7_000_00L
            val credits = minor(printedCredits)
            val debits = minor(printedDebits)
            minorOf(previous - credits + debits + minor(printedFees))
        }
        if (fees != null) {
            words += word("7,000.00", 36.4f, 340.9f, 72.6f)
            words += word(printedCredits, 118.9f, 340.9f, 155.1f)
            words += word(printedDebits, 202.9f, 340.9f, 239.1f)
            words += word(fees, 289.3f, 340.9f, 305.1f)
            words += word(outstanding!!, 368.5f, 340.9f, 404.7f)
        }

        words += word("Transaction", 178.4f, 439.2f)
        words += word("Details", 222.9f, 439.2f)
        words += word("Amount", 371f, 439.2f)
        words += word("Date", 35.2f, 439.2f)
        words += word("Statement", 167.5f, 447.9f)
        words += word("Period:", 199.9f, 447.9f)
        words += word("23", 223f, 447.9f)
        words += word("Jan", 232.9f, 447.9f)
        words += word("26", 243.7f, 447.9f)
        words += word("to", 253.6f, 447.9f)
        words += word("22", 261.7f, 447.9f)
        words += word("Feb", 271.6f, 447.9f)
        words += word("26", 284.3f, 447.9f)

        cardRow(
            words = words,
            top = 467.6f,
            date = listOf("01" to 26.1f, "Feb" to 37.4f, "26" to 52f),
            description = "PAYMENT RECEIVED VIA UPI",
            wrap = if (withWrap) "TRANSACTIONS FOR CARDHOLDER" else null,
            amount = "5,000.00",
            marker = "C",
        )
        cardRow(
            words = words,
            top = 491.2f,
            date = listOf("22" to 27.2f, "Jan" to 38.5f, "26" to 50.9f),
            description = "ACME STORES BENGALURU",
            wrap = null,
            amount = "680.00",
            marker = "D",
        )
        cardRow(
            words = words,
            top = 503f,
            date = listOf("02" to 27.2f, "Feb" to 38.5f, "26" to 50.9f),
            description = "UPI-EXAMPLE MERCHANT",
            wrap = null,
            amount = thirdAmount,
            marker = thirdMarker,
        )

        return cardPageOf(words)
    }

    /**
     * A second page of the same statement. The reference statement's second page prints its
     * amount column about nine points right of the first page's, which is why the parser
     * finds the marker relative to the amount rather than at a fixed x (D92).
     */
    fun sbiCardNextPage(
        amount: String? = "737.00",
        printedDebits: String = "737.00",
        printedCredits: String = "0.00",
        includeSummary: Boolean = true,
    ): StatementPage {
        val words = mutableListOf<StatementWord>()

        words += word("XXXX", 316.7f, 82.7f, 335.3f)
        words += word("XXXX", 337.5f, 82.7f, 356.2f)
        words += word("XXXX", 358.4f, 82.7f, 377f)
        words += word("XX55", 379.2f, 82.7f, 400f)

        words += word("ACCOUNT", 22f, 90f)
        words += word("SUMMARY", 70f, 90f)
        if (includeSummary) {
            words += word("0.00", 36.4f, 100f, 72.6f)
            words += word(printedCredits, 118.9f, 100f, 155.1f)
            words += word(printedDebits, 202.9f, 100f, 239.1f)
            words += word("0.00", 289.3f, 100f, 305.1f)
            words += word(printedDebits, 368.5f, 100f, 404.7f)
        }

        words += word("18", 26.1f, 133.1f, 35.2f)
        words += word("Feb", 37.4f, 133.1f, 49.7f)
        words += word("26", 52f, 133.1f, 61f)
        words += word("TRENT", 70.7f, 133.1f, 95.6f)
        words += word("LIMITED", 95.6f, 133.1f, 130f)
        amount?.let { words += word(it, 389.5f, 133.1f, 414.4f) }
        words += word("D", 422.3f, 133.1f, 427.8f)

        return cardPageOf(words)
    }

    /** One card row: the date as three words, the description, the amount and its marker. */
    private fun cardRow(
        words: MutableList<StatementWord>,
        top: Float,
        date: List<Pair<String, Float>>,
        description: String,
        wrap: String?,
        amount: String?,
        marker: String,
    ) {
        date.forEach { (text, x0) -> words += word(text, x0, top, x0 + 10f) }
        words += word(description, 70.7f, top, 250f)
        amount?.let { words += word(it, 380.1f, top, 405f) }
        words += word(marker, 414.7f, top, 420.2f)
        wrap?.let { words += word(it, 70.7f, top + 11.8f, 235.6f) }
    }

    private fun minor(text: String): Long =
        StatementColumns.toMinor(text) ?: 0L

    private fun minorOf(minor: Long): String {
        val sign = if (minor < 0) "-" else ""
        val absolute = kotlin.math.abs(minor)
        return "$sign${absolute / 100}.${(absolute % 100).toString().padStart(2, '0')}"
    }
}
