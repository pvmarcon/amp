package com.pvmarcon.amp.data.local.prefs

import android.content.Context
import com.pvmarcon.amp.domain.search.SearchHistoryReducer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SearchHistoryStore @Inject constructor(
    @ApplicationContext context: Context,
    private val json: Json
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    private val _recentSearches = MutableStateFlow(loadPersisted())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    fun add(query: String) {
        updateHistory { current -> SearchHistoryReducer.add(current, query) }
    }

    fun remove(query: String) {
        updateHistory { current -> SearchHistoryReducer.remove(current, query) }
    }

    fun clear() {
        updateHistory { SearchHistoryReducer.clear() }
    }

    private inline fun updateHistory(transform: (List<String>) -> List<String>) {
        synchronized(lock) {
            val current = _recentSearches.value
            val updated = transform(current)
            if (updated == current) return
            _recentSearches.value = updated
            if (updated.isEmpty()) {
                prefs.edit().remove(KEY_RECENT_QUERIES).apply()
            } else {
                val serialized = json.encodeToString(updated)
                prefs.edit().putString(KEY_RECENT_QUERIES, serialized).apply()
            }
        }
    }

    private fun loadPersisted(): List<String> {
        val raw = prefs.getString(KEY_RECENT_QUERIES, null) ?: return emptyList()
        return runCatching {
            json.decodeFromString<List<String>>(raw)
                .map { it.trim() }
                .filter { it.length >= SearchHistoryReducer.MIN_QUERY_LENGTH }
                .take(SearchHistoryReducer.MAX_ITEMS)
        }.getOrDefault(emptyList())
    }

    private companion object {
        const val PREFS_NAME = "amp_search_history"
        const val KEY_RECENT_QUERIES = "recent_queries"
    }
}
