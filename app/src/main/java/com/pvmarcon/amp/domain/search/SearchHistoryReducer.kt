package com.pvmarcon.amp.domain.search

/**
 * Pure reducer for managing recent search queries.
 */
object SearchHistoryReducer {
    const val MAX_ITEMS = 10
    const val MIN_QUERY_LENGTH = 2

    fun add(current: List<String>, rawQuery: String): List<String> {
        val trimmed = rawQuery.trim()
        if (trimmed.length < MIN_QUERY_LENGTH) return current
        val deduplicated = current.filterNot { it.equals(trimmed, ignoreCase = true) }
        return (listOf(trimmed) + deduplicated).take(MAX_ITEMS)
    }

    fun remove(current: List<String>, query: String): List<String> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return current
        return current.filterNot { it.equals(trimmed, ignoreCase = true) }
    }

    fun clear(): List<String> = emptyList()
}
