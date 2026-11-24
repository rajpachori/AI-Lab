package com.rajpachori.expensemanager.model

/**
 * @param iconKey stable key resolved to a local drawable (contract §3.3) — never a URL.
 */
data class Category(
    val id: String,
    val name: String,
    val iconKey: String,
)
