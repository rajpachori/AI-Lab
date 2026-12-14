package com.rajpachori.expensemanager.data

import android.content.SharedPreferences
import com.rajpachori.expensemanager.model.Category
import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class StoredCategory(
    val id: String,
    val name: String,
    val iconKey: String = "custom"
)

/**
 * Built-in categories plus user-created ones. Custom categories live in preferences
 * (and therefore Android Auto Backup); transactions also carry their category name,
 * so restored rows still display correctly even without the catalogue.
 *
 * v0.13.0 discards the pre-workbook custom catalogue once: older imports had created
 * categories such as "Cash With", "Kids Expenses" and "Auto" that filled the picker
 * (D59). Categories created after the purge are kept.
 */
class CategoryStore(
    private val preferences: SharedPreferences
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val custom: MutableList<Category> = load()

    init {
        if (!preferences.getBoolean(KEY_OLD_CLEARED, false)) {
            custom.clear()
            persist()
            preferences.edit().putBoolean(KEY_OLD_CLEARED, true).apply()
        }
    }

    fun all(): List<Category> = Categories.all + custom.filterNot { Categories.byName(it.name) != null }

    fun find(id: String): Category? = all().firstOrNull { it.id == id }

    /** Null when the name is blank or already exists (case-insensitive). */
    fun add(rawName: String): Category? {
        val name = rawName.trim()
        if (name.isBlank()) return null
        if (all().any { it.name.equals(name, ignoreCase = true) }) return null
        if (Categories.byName(name) != null) return null

        val category = Category(
            id = "cat_custom_" + UUID.randomUUID().toString().take(8),
            name = name,
            iconKey = "custom"
        )
        custom += category
        persist()
        return category
    }

    private fun load(): MutableList<Category> {
        val raw = preferences.getString(KEY_CUSTOM, null) ?: return mutableListOf()
        return runCatching {
            json.decodeFromString<List<StoredCategory>>(raw)
                .map { Category(it.id, it.name, it.iconKey) }
                .toMutableList()
        }.getOrDefault(mutableListOf())
    }

    private fun persist() {
        val stored = custom.map { StoredCategory(it.id, it.name, it.iconKey) }
        preferences.edit()
            .putString(KEY_CUSTOM, json.encodeToString(stored))
            .apply()
    }

    private companion object {
        const val KEY_CUSTOM = "custom_categories"
        const val KEY_OLD_CLEARED = "custom_categories_v2_cleared"
    }
}
