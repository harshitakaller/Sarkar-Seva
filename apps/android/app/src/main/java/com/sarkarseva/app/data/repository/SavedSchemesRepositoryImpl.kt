package com.sarkarseva.app.data.repository

import android.content.SharedPreferences
import com.sarkarseva.app.domain.model.SavedSchemeItem
import com.sarkarseva.app.domain.repository.SavedSchemesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant

class SavedSchemesRepositoryImpl(
    private val prefs: SharedPreferences,
    private val json: Json,
) : SavedSchemesRepository {

    private val state = MutableStateFlow(loadStored())

    override fun observeSavedSchemes(): Flow<List<SavedSchemeItem>> = state.asStateFlow()

    override suspend fun saveScheme(item: SavedSchemeItem): Result<Unit> = runCatching {
        val current = state.value
        if (current.any { it.slug == item.slug || it.id == item.id }) return@runCatching
        val record = if (item.savedAt.isBlank()) {
            item.copy(savedAt = Instant.now().toString())
        } else {
            item
        }
        val updated = listOf(record) + current
        persist(updated)
    }

    override suspend fun removeScheme(idOrSlug: String): Result<Unit> = runCatching {
        val updated = state.value.filterNot { it.id == idOrSlug || it.slug == idOrSlug }
        persist(updated)
    }

    private fun persist(items: List<SavedSchemeItem>) {
        prefs.edit().putString(KEY_SAVED_SCHEMES, json.encodeToString(items)).apply()
        state.value = items
    }

    private fun loadStored(): List<SavedSchemeItem> {
        val raw = prefs.getString(KEY_SAVED_SCHEMES, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<SavedSchemeItem>>(raw) }
            .getOrDefault(emptyList())
    }

    companion object {
        private const val KEY_SAVED_SCHEMES = "sarkarseva_saved_schemes"
    }
}
