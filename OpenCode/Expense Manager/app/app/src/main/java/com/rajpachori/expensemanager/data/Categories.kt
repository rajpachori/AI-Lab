package com.rajpachori.expensemanager.data

import com.rajpachori.expensemanager.model.Category

/**
 * The workbook's 27 categories plus a first-class Income category, in the
 * alphabetical order the picker shows (D54/D56), followed by the internal
 * Uncategorized bucket.
 *
 * `Food` and `Education` were replaced by the workbook's `Dining` and `Learning`;
 * [legacyNames] keeps older stored rows resolving to the new categories.
 */
object Categories {
    val Bills = Category("cat_bills", "Bills", "bills")
    val Business = Category("cat_business", "Business", "business")
    val Charity = Category("cat_charity", "Charity", "charity")
    val Dining = Category("cat_dining", "Dining", "dining")
    val Entertainment = Category("cat_entertainment", "Entertainment", "entertainment")
    val Gifts = Category("cat_gifts", "Gifts", "gifts")
    val Groceries = Category("cat_groceries", "Groceries", "groceries")
    val Health = Category("cat_health", "Health", "health")
    val Household = Category("cat_household", "Household", "household")
    val Income = Category("cat_income", "Income", "income")
    val Insurance = Category("cat_insurance", "Insurance", "insurance")
    val Interior = Category("cat_interior", "Interior", "interior")
    val Investment = Category("cat_investment", "Investment", "investment")
    val Kids = Category("cat_kids", "Kids", "kids")
    val Learning = Category("cat_learning", "Learning", "learning")
    val Loan = Category("cat_loan", "Loan", "loan")
    val Maintenance = Category("cat_maintenance", "Maintenance", "maintenance")
    val Others = Category("cat_others", "Others", "others")
    val PersonalCare = Category("cat_personal_care", "Personal Care", "personal_care")
    val Refund = Category("cat_refund", "Refund", "refund")
    val Rent = Category("cat_rent", "Rent", "rent")
    val Shopping = Category("cat_shopping", "Shopping", "shopping")
    val Transfers = Category("cat_transfers", "Transfers", "transfers")
    val Transport = Category("cat_transport", "Transport", "transport")
    val Travel = Category("cat_travel", "Travel", "travel")
    val Vehicle = Category("cat_vehicle", "Vehicle", "vehicle")
    val Wages = Category("cat_wages", "Wages", "wages")
    val Withdrawals = Category("cat_withdrawals", "Withdrawals", "withdrawals")
    val Uncategorized = Category("cat_uncategorized", "Uncategorized", "uncategorized")

    val all: List<Category> = listOf(
        Bills, Business, Charity, Dining, Entertainment, Gifts, Groceries, Health,
        Household, Income, Insurance, Interior, Investment, Kids, Learning, Loan,
        Maintenance, Others, PersonalCare, Refund, Rent, Shopping, Transfers,
        Transport, Travel, Vehicle, Wages, Withdrawals, Uncategorized,
    )

    /** Old names that should now resolve to a workbook category. */
    private val legacyNames: Map<String, Category> = mapOf(
        "Food" to Dining,
        "Education" to Learning,
    )

    /** Exact name first (case-insensitive), then the two retired names. */
    fun byName(raw: String): Category? {
        val name = raw.trim()
        if (name.isEmpty()) return null
        return all.firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?: legacyNames.entries
                .firstOrNull { it.key.equals(name, ignoreCase = true) }
                ?.value
    }
}
