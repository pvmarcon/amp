package com.pvmarcon.amp.domain.search

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchHistoryReducerTest {

    @Test
    fun `add trims whitespace and prepends query to front`() {
        val initial = listOf("Jazz", "Rock")

        val result = SearchHistoryReducer.add(initial, "  Synthwave  ")

        assertEquals(listOf("Synthwave", "Jazz", "Rock"), result)
    }

    @Test
    fun `add ignores blank and single-character queries`() {
        val initial = listOf("Jazz", "Rock")

        assertEquals(initial, SearchHistoryReducer.add(initial, ""))
        assertEquals(initial, SearchHistoryReducer.add(initial, "   "))
        assertEquals(initial, SearchHistoryReducer.add(initial, "a"))
        assertEquals(initial, SearchHistoryReducer.add(initial, "  a  "))
    }

    @Test
    fun `add accepts two-character queries`() {
        val result = SearchHistoryReducer.add(emptyList(), "U2")

        assertEquals(listOf("U2"), result)
    }

    @Test
    fun `add deduplicates case-insensitively and moves query to index 0`() {
        val initial = listOf("Rock", "Electronic", "Jazz")

        val result = SearchHistoryReducer.add(initial, "  jazz ")

        assertEquals(listOf("jazz", "Rock", "Electronic"), result)
    }

    @Test
    fun `add caps list at MAX_ITEMS dropping oldest entries`() {
        val initial = (1..SearchHistoryReducer.MAX_ITEMS).map { "Query $it" }

        val result = SearchHistoryReducer.add(initial, "Newest Query")

        assertEquals(SearchHistoryReducer.MAX_ITEMS, result.size)
        assertEquals("Newest Query", result.first())
        assertEquals("Query 9", result.last())
    }

    @Test
    fun `remove deletes matching query case-insensitively`() {
        val initial = listOf("Rock", "Electronic", "Jazz")

        val result = SearchHistoryReducer.remove(initial, "  electronic  ")

        assertEquals(listOf("Rock", "Jazz"), result)
    }

    @Test
    fun `remove returns unchanged list when query is missing or blank`() {
        val initial = listOf("Rock", "Jazz")

        assertEquals(initial, SearchHistoryReducer.remove(initial, "Ambient"))
        assertEquals(initial, SearchHistoryReducer.remove(initial, "   "))
    }

    @Test
    fun `clear returns empty list`() {
        assertEquals(emptyList<String>(), SearchHistoryReducer.clear())
    }
}
