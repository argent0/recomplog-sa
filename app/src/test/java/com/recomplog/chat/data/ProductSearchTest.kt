package com.recomplog.chat.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductSearchTest {
    private val session =
        listOf(
            DraftProduct(name = "House Yogurt", referenceUnit = "g"),
            DraftProduct(name = "Oats", referenceUnit = "g"),
        )
    private val cache =
        listOf(
            CatalogProduct(hostId = 1, name = "Morixe Instant Oats", referenceUnit = "g", unitKind = "mass"),
            CatalogProduct(hostId = 2, name = "Milk", referenceUnit = "ml", unitKind = "volume"),
            CatalogProduct(hostId = 3, name = "Oats", referenceUnit = "g", unitKind = "mass"),
        )

    @Test
    fun emptyQueryListsSessionOnly() {
        val hits = ProductSearch.suggest("", session, cache)
        assertEquals(listOf("House Yogurt", "Oats"), hits.map { it.name })
        assertTrue(hits.all { it.fromSession })
    }

    @Test
    fun sessionWinsOverCacheSameName() {
        val hits = ProductSearch.suggest("oat", session, cache)
        val oats = hits.filter { it.name.equals("Oats", ignoreCase = true) }
        assertEquals(1, oats.size)
        assertTrue(oats[0].fromSession)
        assertTrue(hits.any { it.name == "Morixe Instant Oats" })
    }

    @Test
    fun prefixRanksAheadOfContains() {
        val hits = ProductSearch.suggest("oat", session, cache)
        assertEquals("Oats", hits.first().name)
    }

    @Test
    fun resolveExactIgnoresQuotes() {
        val hit = ProductSearch.resolve("\"Oats\"", selected = null, session, cache)
        assertEquals("Oats", hit?.name)
        assertTrue(hit!!.fromSession)
    }

    @Test
    fun hostHitsKeepRankWithoutContainsFilter() {
        val fuzzy =
            listOf(
                CatalogProduct(hostId = 9, name = "Avena Instantanea", referenceUnit = "g"),
                CatalogProduct(hostId = 1, name = "Morixe Instant Oats", referenceUnit = "g"),
            )
        val hits = ProductSearch.suggest("avena", session, cache, hostHits = fuzzy)
        assertEquals(listOf("Avena Instantanea", "Morixe Instant Oats"), hits.map { it.name })
    }

    @Test
    fun resolveFallsBackToCache() {
        val hit = ProductSearch.resolve("Milk", selected = null, session, cache)
        assertEquals(2L, hit?.productId)
        assertEquals("ml", hit?.referenceUnit)
    }
}
