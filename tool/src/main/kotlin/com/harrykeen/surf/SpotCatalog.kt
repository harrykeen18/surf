package com.harrykeen.surf

import java.text.Normalizer
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Finding spots in the index: by distance, by name, and by country and region. */
internal object SpotCatalog {

    fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val p1 = Math.toRadians(lat1)
        val p2 = Math.toRadians(lat2)
        val a = sin((p2 - p1) / 2).pow(2) + cos(p1) * cos(p2) * sin(Math.toRadians(lon2 - lon1) / 2).pow(2)
        return 6371.0 * 2 * asin(sqrt(a))
    }

    /** The [n] spots closest to (lat, lon), nearest first, with their distances. */
    fun nearest(spots: List<IndexSpot>, latitude: Double, longitude: Double, n: Int = 10): List<Pair<IndexSpot, Double>> =
        spots.asSequence()
            .map { it to distanceKm(latitude, longitude, it.latitude, it.longitude) }
            .sortedBy { it.second }
            .take(n)
            .toList()

    /** Lower case, accents and punctuation gone: "Praia do Guincho" and "praia-do-guincho" match. */
    fun fold(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()

    /**
     * Spots whose name, region or country contain every word of [query]. A name
     * starting with the query comes first, then a name containing it, then the rest.
     */
    fun search(spots: List<IndexSpot>, query: String, limit: Int = 60): List<IndexSpot> {
        val q = fold(query)
        if (q.isEmpty()) return emptyList()
        val words = q.split(' ')
        return spots.asSequence()
            .mapNotNull { s ->
                val name = fold(s.name)
                val all = "$name ${fold(s.region)} ${fold(s.country)}"
                if (!words.all { it in all }) return@mapNotNull null
                val rank = when {
                    name.startsWith(q) || name.split(' ').any { it.startsWith(q) } -> 0
                    q in name -> 1
                    else -> 2
                }
                rank to s
            }
            .sortedWith(compareBy({ it.first }, { it.second.name }))
            .take(limit)
            .map { it.second }
            .toList()
    }

    /** Countries with how many spots each, alphabetical. */
    fun countries(spots: List<IndexSpot>): List<Pair<String, Int>> =
        spots.groupingBy { it.country }.eachCount().toList().sortedBy { fold(it.first) }

    /** A country's regions with how many spots each, alphabetical. */
    fun regions(spots: List<IndexSpot>, country: String): List<Pair<String, Int>> =
        spots.filter { it.country == country }.groupingBy { it.region }.eachCount().toList().sortedBy { fold(it.first) }

    /** A region's spots, in the index's order (which runs along the coast). */
    fun inRegion(spots: List<IndexSpot>, country: String, region: String): List<IndexSpot> =
        spots.filter { it.country == country && it.region == region }
}
