package com.rajpachori.expensemanager.data

import com.rajpachori.expensemanager.model.Category

/** The 12 seeded categories from D15, in the order they should be offered. */
object Categories {
    val Health = Category("cat_health", "Health", "health")
    val Groceries = Category("cat_groceries", "Groceries", "groceries")
    val Food = Category("cat_food", "Food", "food")
    val Transport = Category("cat_transport", "Transport", "transport")
    val Shopping = Category("cat_shopping", "Shopping", "shopping")
    val Bills = Category("cat_bills", "Bills", "bills")
    val Rent = Category("cat_rent", "Rent", "rent")
    val Entertainment = Category("cat_entertainment", "Entertainment", "entertainment")
    val Education = Category("cat_education", "Education", "education")
    val Travel = Category("cat_travel", "Travel", "travel")
    val Transfers = Category("cat_transfers", "Transfers", "transfers")
    val Uncategorized = Category("cat_uncategorized", "Uncategorized", "uncategorized")

    val all: List<Category> = listOf(
        Health, Groceries, Food, Transport, Shopping, Bills,
        Rent, Entertainment, Education, Travel, Transfers, Uncategorized,
    )
}
