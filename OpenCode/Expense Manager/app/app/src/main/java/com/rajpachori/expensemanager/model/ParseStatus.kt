package com.rajpachori.expensemanager.model

/**
 * Mirrors `ParseStatus` in docs/api-contract.md §2.
 * NEEDS_REVIEW rows are shown but never auto-categorised (AC-11).
 */
enum class ParseStatus { PARSED, NEEDS_REVIEW, FAILED }
