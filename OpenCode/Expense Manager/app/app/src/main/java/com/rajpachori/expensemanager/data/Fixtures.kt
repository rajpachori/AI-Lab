package com.rajpachori.expensemanager.data

import com.rajpachori.expensemanager.model.AppZone
import com.rajpachori.expensemanager.model.Category
import com.rajpachori.expensemanager.model.Direction
import com.rajpachori.expensemanager.model.Institution
import com.rajpachori.expensemanager.model.Instrument
import com.rajpachori.expensemanager.model.SourceSms
import com.rajpachori.expensemanager.model.Transaction
import java.time.LocalDateTime

/**
 * The v1 seed corpus. Real bank SMS does not exist on an emulator, so every screen
 * before S9 reads from here (D10). Amounts are hand-authored so that each month,
 * year and the root match docs/api-contract.md §3.2 exactly:
 *
 *   Jun 2026 .. Jan 2026 -> ₹4,91,320
 *   Dec 2025 .. Jun 2025 -> ₹4,00,825
 *   All                 -> ₹8,92,145
 *
 * One deliberate deviation from mockup 2: its 2025 month figures add up to
 * ₹4,60,825 while the mockup's own year row says ₹4,00,825 (a ₹60,000 gap).
 * The contract totals win, so Dec 2025 is authored as ₹12,100 instead of ₹72,100.
 * Recorded in docs/progress.md.
 */
object Fixtures {

    private fun tx(
        id: String,
        at: LocalDateTime,
        merchant: String,
        description: String?,
        rupees: Long,
        category: Category,
        direction: Direction = Direction.EXPENSE,
        instrument: Instrument = Instrument.UPI,
        institution: Institution? = null,
        smsSender: String? = null,
        smsBody: String? = null
    ): Transaction {
        val occurred = at.atZone(AppZone).toInstant()
        return Transaction(
            id = id,
            merchant = merchant,
            description = description,
            amountMinor = rupees * 100,
            direction = direction,
            instrument = instrument,
            category = category,
            institution = institution,
            occurredAt = occurred,
            notes = description.orEmpty(),
            sourceSms = smsBody?.let {
                SourceSms(sender = smsSender ?: "ICICIB", receivedAt = occurred.plusSeconds(120), body = it)
            }
        )
    }

    /** June 2026 — the month shown in mockups 3 and 4. Expenses total ₹1,31,963 after a refund. */
    private val june2026 = listOf(
        tx(
            "j26_kims", LocalDateTime.of(2026, 6, 30, 11, 2), "Kims Hospital B", "Medicine", 499,
            Categories.Health, instrument = Instrument.DEBIT_CARD, institution = Institutions.Icici,
            smsSender = "ICICIB",
            smsBody = "ICICI Bank Debit Card XX870 spent INR 499 at Kims Hospital B on 30-Jun 11:02 AM."
        ),
        tx(
            "j26_amazon_e",
            LocalDateTime.of(2026, 6, 29, 18, 40),
            "Amazon Pay In E",
            "Door safety instrument",
            455,
            Categories.Shopping,
            instrument = Instrument.WALLET,
            institution = Institutions.AmazonPay
        ),
        tx(
            "j26_amazon_g",
            LocalDateTime.of(2026, 6, 29, 13, 5),
            "Amazon Pay In G",
            "Isabgol",
            335,
            Categories.Health,
            instrument = Instrument.WALLET,
            institution = Institutions.AmazonPay
        ),
        tx(
            "j26_transfer",
            LocalDateTime.of(2026, 6, 29, 9, 15),
            "Anshita Pachori",
            "Transfer to Anshita for expenses",
            20_000,
            Categories.Transfers,
            direction = Direction.NON_EXPENSE,
            institution = Institutions.PhonePe
        ),
        tx(
            "j26_srisai", LocalDateTime.of(2026, 6, 28, 20, 10), "Sri Sai Medical",
            "Swarnima Kriti medicine", 849, Categories.Health, institution = Institutions.PhonePe,
            smsSender = "PHONEPE",
            smsBody = "PhonePe: You paid INR 849 to Sri Sai Medical on 28-Jun 8:10 PM. UPI Ref 410923."
        ),
        tx(
            "j26_refund", LocalDateTime.of(2026, 6, 27, 12, 0), "Amazon", "Refund for order", 455,
            Categories.Refund, direction = Direction.NON_EXPENSE,
            instrument = Instrument.CREDIT_CARD, institution = Institutions.Icici
        ),
        tx(
            "j26_rent",
            LocalDateTime.of(2026, 6, 5, 10, 0),
            "House Rent",
            "June rent",
            85_000,
            Categories.Rent,
            instrument = Instrument.NETBANKING,
            institution = Institutions.Hdfc
        ),
        tx(
            "j26_school",
            LocalDateTime.of(2026, 6, 3, 9, 0),
            "School Fees",
            "Term 2",
            40_000,
            Categories.Learning,
            instrument = Instrument.NETBANKING,
            institution = Institutions.Icici
        ),
        tx(
            "j26_grocery",
            LocalDateTime.of(2026, 6, 2, 19, 30),
            "Big Bazaar",
            "Monthly groceries",
            4_780,
            Categories.Groceries,
            instrument = Instrument.DEBIT_CARD,
            institution = Institutions.Hdfc
        ),
        tx(
            "j26_swiggy",
            LocalDateTime.of(2026, 6, 1, 20, 0),
            "Swiggy",
            "Dinner",
            500,
            Categories.Dining,
            institution = Institutions.PhonePe
        ),
        tx(
            "j26_salary", LocalDateTime.of(2026, 6, 1, 9, 0), "Salary — Jun", "Income", 60_000,
            Categories.Income, direction = Direction.NON_EXPENSE,
            instrument = Instrument.NETBANKING, institution = Institutions.Icici
        )
    )

    private val may2026 = listOf(
        tx(
            "m26_rent",
            LocalDateTime.of(2026, 5, 5, 10, 0),
            "House Rent",
            "May rent",
            45_000,
            Categories.Rent,
            instrument = Instrument.NETBANKING,
            institution = Institutions.Hdfc
        ),
        tx(
            "m26_grocery",
            LocalDateTime.of(2026, 5, 3, 18, 0),
            "Big Bazaar",
            "Monthly groceries",
            12_450,
            Categories.Groceries,
            instrument = Instrument.DEBIT_CARD,
            institution = Institutions.Hdfc
        ),
        tx(
            "m26_fuel",
            LocalDateTime.of(2026, 5, 10, 8, 30),
            "Indian Oil",
            "Fuel",
            4_000,
            Categories.Transport,
            institution = Institutions.GPay
        ),
        tx(
            "m26_airtel",
            LocalDateTime.of(2026, 5, 7, 11, 0),
            "Airtel",
            "Broadband",
            1_000,
            Categories.Bills,
            instrument = Instrument.NETBANKING,
            institution = Institutions.Axis
        ),
        tx(
            "m26_swiggy",
            LocalDateTime.of(2026, 5, 17, 21, 0),
            "Swiggy",
            "Dinner",
            8_000,
            Categories.Dining,
            institution = Institutions.PhonePe
        ),
        tx(
            "m26_amazon",
            LocalDateTime.of(2026, 5, 22, 14, 0),
            "Amazon",
            "Household order",
            12_000,
            Categories.Shopping,
            instrument = Instrument.CREDIT_CARD,
            institution = Institutions.Icici
        )
    )

    private val april2026 = listOf(
        tx(
            "a26_rent",
            LocalDateTime.of(2026, 4, 5, 10, 0),
            "House Rent",
            "April rent",
            45_000,
            Categories.Rent,
            instrument = Instrument.NETBANKING,
            institution = Institutions.Hdfc
        ),
        tx(
            "a26_grocery",
            LocalDateTime.of(2026, 4, 4, 18, 30),
            "Big Bazaar",
            "Monthly groceries",
            11_320,
            Categories.Groceries,
            instrument = Instrument.DEBIT_CARD,
            institution = Institutions.Hdfc
        ),
        tx(
            "a26_fuel",
            LocalDateTime.of(2026, 4, 12, 9, 0),
            "Indian Oil",
            "Fuel",
            4_000,
            Categories.Transport,
            institution = Institutions.GPay
        ),
        tx(
            "a26_electricity",
            LocalDateTime.of(2026, 4, 9, 12, 0),
            "BESCOM",
            "Electricity bill",
            2_000,
            Categories.Bills,
            instrument = Instrument.UPI,
            institution = Institutions.Kotak
        ),
        tx(
            "a26_amazon",
            LocalDateTime.of(2026, 4, 20, 16, 0),
            "Amazon",
            "Summer clothes",
            14_000,
            Categories.Shopping,
            instrument = Instrument.CREDIT_CARD,
            institution = Institutions.Icici
        )
    )

    private val march2026 = listOf(
        tx(
            "mar26_rent",
            LocalDateTime.of(2026, 3, 5, 10, 0),
            "House Rent",
            "March rent",
            45_000,
            Categories.Rent,
            instrument = Instrument.NETBANKING,
            institution = Institutions.Hdfc
        ),
        tx(
            "mar26_grocery",
            LocalDateTime.of(2026, 3, 3, 18, 0),
            "Big Bazaar",
            "Monthly groceries",
            10_910,
            Categories.Groceries,
            instrument = Instrument.DEBIT_CARD,
            institution = Institutions.Hdfc
        ),
        tx(
            "mar26_fuel",
            LocalDateTime.of(2026, 3, 14, 8, 0),
            "Indian Oil",
            "Fuel",
            3_500,
            Categories.Transport,
            institution = Institutions.GPay
        ),
        tx(
            "mar26_swiggy",
            LocalDateTime.of(2026, 3, 21, 21, 30),
            "Swiggy",
            "Dinner",
            4_500,
            Categories.Dining,
            institution = Institutions.PhonePe
        ),
        tx(
            "mar26_doctor",
            LocalDateTime.of(2026, 3, 11, 17, 0),
            "Dr Mehta Clinic",
            "Consultation",
            5_000,
            Categories.Health,
            instrument = Instrument.UPI,
            institution = Institutions.PhonePe
        )
    )

    private val february2026 = listOf(
        tx(
            "f26_rent",
            LocalDateTime.of(2026, 2, 5, 10, 0),
            "House Rent",
            "February rent",
            45_000,
            Categories.Rent,
            instrument = Instrument.NETBANKING,
            institution = Institutions.Hdfc
        ),
        tx(
            "f26_grocery",
            LocalDateTime.of(2026, 2, 3, 19, 0),
            "Big Bazaar",
            "Monthly groceries",
            8_000,
            Categories.Groceries,
            instrument = Instrument.DEBIT_CARD,
            institution = Institutions.Hdfc
        ),
        tx(
            "f26_fuel",
            LocalDateTime.of(2026, 2, 15, 9, 30),
            "Indian Oil",
            "Fuel",
            4_000,
            Categories.Transport,
            institution = Institutions.GPay
        ),
        tx(
            "f26_airtel",
            LocalDateTime.of(2026, 2, 7, 11, 0),
            "Airtel",
            "Broadband part payment",
            677,
            Categories.Bills,
            instrument = Instrument.NETBANKING,
            institution = Institutions.Axis
        ),
        tx(
            "f26_amazon",
            LocalDateTime.of(2026, 2, 18, 15, 0),
            "Amazon",
            "Kitchen appliance",
            14_000,
            Categories.Shopping,
            instrument = Instrument.CREDIT_CARD,
            institution = Institutions.Icici
        )
    )

    private val january2026 = listOf(
        tx(
            "jan26_rent",
            LocalDateTime.of(2026, 1, 5, 10, 0),
            "House Rent",
            "January rent",
            40_000,
            Categories.Rent,
            instrument = Instrument.NETBANKING,
            institution = Institutions.Hdfc
        ),
        tx(
            "jan26_grocery",
            LocalDateTime.of(2026, 1, 4, 18, 0),
            "Big Bazaar",
            "Monthly groceries",
            10_000,
            Categories.Groceries,
            instrument = Instrument.DEBIT_CARD,
            institution = Institutions.Hdfc
        ),
        tx(
            "jan26_fuel",
            LocalDateTime.of(2026, 1, 13, 8, 30),
            "Indian Oil",
            "Fuel",
            3_000,
            Categories.Transport,
            institution = Institutions.GPay
        ),
        tx(
            "jan26_amazon",
            LocalDateTime.of(2026, 1, 20, 13, 0),
            "Amazon",
            "Books and stationery",
            7_000,
            Categories.Shopping,
            instrument = Instrument.CREDIT_CARD,
            institution = Institutions.Icici
        )
    )

    private val december2025 = listOf(
        tx(
            "d25_kims",
            LocalDateTime.of(2025, 12, 18, 10, 30),
            "Kims Hospital B",
            "Pharmacy",
            1_100,
            Categories.Health,
            instrument = Instrument.DEBIT_CARD,
            institution = Institutions.Icici
        ),
        tx(
            "d25_grocery",
            LocalDateTime.of(2025, 12, 6, 18, 0),
            "Big Bazaar",
            "Monthly groceries",
            6_000,
            Categories.Groceries,
            instrument = Instrument.DEBIT_CARD,
            institution = Institutions.Hdfc
        ),
        tx(
            "d25_fuel",
            LocalDateTime.of(2025, 12, 12, 9, 0),
            "Indian Oil",
            "Fuel",
            3_000,
            Categories.Transport,
            institution = Institutions.GPay
        ),
        tx(
            "d25_swiggy",
            LocalDateTime.of(2025, 12, 25, 21, 0),
            "Swiggy",
            "Dinner",
            2_000,
            Categories.Dining,
            institution = Institutions.PhonePe
        ),
        tx(
            "d25_salary", LocalDateTime.of(2025, 12, 1, 9, 0), "Salary — Dec", "Income", 60_000,
            Categories.Income, direction = Direction.NON_EXPENSE,
            instrument = Instrument.NETBANKING, institution = Institutions.Icici
        )
    )

    private val november2025 = listOf(
        tx(
            "n25_rent",
            LocalDateTime.of(2025, 11, 5, 10, 0),
            "House Rent",
            "November rent",
            40_000,
            Categories.Rent,
            instrument = Instrument.NETBANKING,
            institution = Institutions.Hdfc
        ),
        tx(
            "n25_grocery",
            LocalDateTime.of(2025, 11, 3, 18, 0),
            "Big Bazaar",
            "Monthly groceries",
            12_420,
            Categories.Groceries,
            instrument = Instrument.DEBIT_CARD,
            institution = Institutions.Hdfc
        ),
        tx(
            "n25_fuel",
            LocalDateTime.of(2025, 11, 11, 8, 0),
            "Indian Oil",
            "Fuel",
            4_000,
            Categories.Transport,
            institution = Institutions.GPay
        ),
        tx(
            "n25_electricity",
            LocalDateTime.of(2025, 11, 8, 12, 0),
            "BESCOM",
            "Electricity bill",
            5_000,
            Categories.Bills,
            instrument = Instrument.UPI,
            institution = Institutions.Kotak
        ),
        tx(
            "n25_swiggy",
            LocalDateTime.of(2025, 11, 22, 21, 0),
            "Swiggy",
            "Dinner",
            5_000,
            Categories.Dining,
            institution = Institutions.PhonePe
        )
    )

    private val october2025 = listOf(
        tx(
            "o25_rent",
            LocalDateTime.of(2025, 10, 5, 10, 0),
            "House Rent",
            "October rent",
            40_000,
            Categories.Rent,
            instrument = Instrument.NETBANKING,
            institution = Institutions.Hdfc
        ),
        tx(
            "o25_grocery",
            LocalDateTime.of(2025, 10, 3, 18, 0),
            "Big Bazaar",
            "Monthly groceries",
            11_050,
            Categories.Groceries,
            instrument = Instrument.DEBIT_CARD,
            institution = Institutions.Hdfc
        ),
        tx(
            "o25_fuel",
            LocalDateTime.of(2025, 10, 12, 8, 30),
            "Indian Oil",
            "Fuel",
            4_000,
            Categories.Transport,
            institution = Institutions.GPay
        ),
        tx(
            "o25_amazon",
            LocalDateTime.of(2025, 10, 19, 16, 0),
            "Amazon",
            "Festive shopping",
            10_000,
            Categories.Shopping,
            instrument = Instrument.CREDIT_CARD,
            institution = Institutions.Icici
        ),
        tx(
            "o25_swiggy",
            LocalDateTime.of(2025, 10, 24, 21, 0),
            "Swiggy",
            "Dinner",
            5_000,
            Categories.Dining,
            institution = Institutions.PhonePe
        )
    )

    private val september2025 = listOf(
        tx(
            "s25_rent",
            LocalDateTime.of(2025, 9, 5, 10, 0),
            "House Rent",
            "September rent",
            40_000,
            Categories.Rent,
            instrument = Instrument.NETBANKING,
            institution = Institutions.Hdfc
        ),
        tx(
            "s25_grocery",
            LocalDateTime.of(2025, 9, 3, 18, 0),
            "Big Bazaar",
            "Monthly groceries",
            10_300,
            Categories.Groceries,
            instrument = Instrument.DEBIT_CARD,
            institution = Institutions.Hdfc
        ),
        tx(
            "s25_fuel",
            LocalDateTime.of(2025, 9, 13, 8, 0),
            "Indian Oil",
            "Fuel",
            3_000,
            Categories.Transport,
            institution = Institutions.GPay
        ),
        tx(
            "s25_amazon",
            LocalDateTime.of(2025, 9, 20, 15, 0),
            "Amazon",
            "Phone accessories",
            8_000,
            Categories.Shopping,
            instrument = Instrument.CREDIT_CARD,
            institution = Institutions.Icici
        ),
        tx(
            "s25_swiggy",
            LocalDateTime.of(2025, 9, 26, 21, 0),
            "Swiggy",
            "Dinner",
            4_000,
            Categories.Dining,
            institution = Institutions.PhonePe
        )
    )

    private val august2025 = listOf(
        tx(
            "au25_rent",
            LocalDateTime.of(2025, 8, 5, 10, 0),
            "House Rent",
            "August rent",
            40_000,
            Categories.Rent,
            instrument = Instrument.NETBANKING,
            institution = Institutions.Hdfc
        ),
        tx(
            "au25_grocery",
            LocalDateTime.of(2025, 8, 3, 18, 0),
            "Big Bazaar",
            "Monthly groceries",
            9_700,
            Categories.Groceries,
            instrument = Instrument.DEBIT_CARD,
            institution = Institutions.Hdfc
        ),
        tx(
            "au25_fuel",
            LocalDateTime.of(2025, 8, 11, 8, 0),
            "Indian Oil",
            "Fuel",
            3_000,
            Categories.Transport,
            institution = Institutions.GPay
        ),
        tx(
            "au25_amazon",
            LocalDateTime.of(2025, 8, 21, 14, 0),
            "Amazon",
            "Home supplies",
            6_000,
            Categories.Shopping,
            instrument = Instrument.CREDIT_CARD,
            institution = Institutions.Icici
        ),
        tx(
            "au25_swiggy",
            LocalDateTime.of(2025, 8, 27, 21, 0),
            "Swiggy",
            "Dinner",
            4_000,
            Categories.Dining,
            institution = Institutions.PhonePe
        )
    )

    private val july2025 = listOf(
        tx(
            "jl25_rent",
            LocalDateTime.of(2025, 7, 5, 10, 0),
            "House Rent",
            "July rent",
            40_000,
            Categories.Rent,
            instrument = Instrument.NETBANKING,
            institution = Institutions.Hdfc
        ),
        tx(
            "jl25_grocery",
            LocalDateTime.of(2025, 7, 3, 18, 0),
            "Big Bazaar",
            "Monthly groceries",
            9_255,
            Categories.Groceries,
            instrument = Instrument.DEBIT_CARD,
            institution = Institutions.Hdfc
        ),
        tx(
            "jl25_fuel",
            LocalDateTime.of(2025, 7, 12, 8, 0),
            "Indian Oil",
            "Fuel",
            3_000,
            Categories.Transport,
            institution = Institutions.GPay
        ),
        tx(
            "jl25_amazon",
            LocalDateTime.of(2025, 7, 19, 15, 0),
            "Amazon",
            "Household order",
            5_000,
            Categories.Shopping,
            instrument = Instrument.CREDIT_CARD,
            institution = Institutions.Icici
        ),
        tx(
            "jl25_swiggy",
            LocalDateTime.of(2025, 7, 25, 21, 0),
            "Swiggy",
            "Dinner",
            4_000,
            Categories.Dining,
            institution = Institutions.PhonePe
        )
    )

    private val june2025 = listOf(
        tx(
            "j25_rent",
            LocalDateTime.of(2025, 6, 5, 10, 0),
            "House Rent",
            "June rent",
            40_000,
            Categories.Rent,
            instrument = Instrument.NETBANKING,
            institution = Institutions.Hdfc
        ),
        tx(
            "j25_grocery",
            LocalDateTime.of(2025, 6, 3, 18, 0),
            "Big Bazaar",
            "Monthly groceries",
            10_000,
            Categories.Groceries,
            instrument = Instrument.DEBIT_CARD,
            institution = Institutions.Hdfc
        ),
        tx(
            "j25_fuel",
            LocalDateTime.of(2025, 6, 11, 8, 0),
            "Indian Oil",
            "Fuel",
            3_000,
            Categories.Transport,
            institution = Institutions.GPay
        ),
        tx(
            "j25_amazon",
            LocalDateTime.of(2025, 6, 20, 14, 0),
            "Amazon",
            "Household order",
            6_000,
            Categories.Shopping,
            instrument = Instrument.CREDIT_CARD,
            institution = Institutions.Icici
        ),
        tx(
            "j25_swiggy",
            LocalDateTime.of(2025, 6, 26, 21, 0),
            "Swiggy",
            "Dinner",
            4_000,
            Categories.Dining,
            institution = Institutions.PhonePe
        )
    )

    val transactions: List<Transaction> =
        june2026 + may2026 + april2026 + march2026 + february2026 + january2026 +
            december2025 + november2025 + october2025 + september2025 + august2025 +
            july2025 + june2025
}
