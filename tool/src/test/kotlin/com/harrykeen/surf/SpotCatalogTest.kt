package com.harrykeen.surf

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SpotCatalogTest {
    private val index = parseIndex(requireNotNull(javaClass.classLoader!!.getResource("index.json")).readText())

    @Test
    fun parsesCompactRows() {
        assertEquals(6, index.spots.size)
        val c = index["carcavelos"]!!
        assertEquals("Carcavelos", c.name)
        assertEquals(38.678, c.latitude)
        assertTrue(c.tuned)
        assertTrue(!index["pipeline"]!!.tuned)
    }

    @Test
    fun nearestIsOrderedByDistance() {
        val near = SpotCatalog.nearest(index.spots, 38.70, -9.40, n = 3).map { it.first.id }
        assertEquals(listOf("carcavelos", "guincho", "praia-grande-sintra"), near)
    }

    @Test
    fun searchIgnoresAccentsAndRanksNameMatchesFirst() {
        assertEquals(listOf("la-graviere"), SpotCatalog.search(index.spots, "graviere").map { it.id })
        // "portugal" only matches region/country; "grande" matches a name word
        assertEquals("praia-grande-sintra", SpotCatalog.search(index.spots, "grande").first().id)
        assertEquals(setOf("carcavelos", "guincho"), SpotCatalog.search(index.spots, "lisbon").map { it.id }.toSet())
        assertTrue(SpotCatalog.search(index.spots, "  ").isEmpty())
    }

    @Test
    fun groupsByCountryThenRegion() {
        val countries = SpotCatalog.countries(index.spots).toMap()
        assertEquals(2, countries["PT"])
        assertEquals(listOf("Lisbon, PT" to 2), SpotCatalog.regions(index.spots, "PT"))
        assertEquals(listOf("carcavelos", "guincho"), SpotCatalog.inRegion(index.spots, "PT", "Lisbon, PT").map { it.id })
    }
}
