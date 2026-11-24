package com.rajpachori.expensemanager.model

/**
 * @param accountSuffix masked only — last 3–4 digits, never a full number (contract §3.1, §8).
 */
data class Institution(
    val id: String,
    val name: String,
    val accountSuffix: String?,
)
