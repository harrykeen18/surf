package com.harrykeen.surf

import java.time.Instant
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SurfFormatTest {

    private val feed: Feed by lazy {
        parseFeed(requireNotNull(javaClass.classLoader!!.getResource("feed.json")).readText())
    }

    private fun day(date: String, r: Int, surf: String = "3-4", conf: String = "high", dow: String = "Tue") =
        FeedDay(date = date, dow = dow, surf = surf, r = r, conf = conf)

    @Test
    fun parsesTheRealFeed() {
        assertEquals(1, feed.v)
        assertTrue(feed.spots.size >= 10)
        val c = feed.spots.first { it.id == "carcavelos" }
        assertEquals("Europe/Lisbon", c.tz)
        assertTrue(c.days.size >= 7)
        assertTrue(c.hourPoints().size >= 10)
        val tides = c.days.first().tideEvents()
        assertTrue(tides.isNotEmpty() && tides.all { it.time.length == 5 })
        assertEquals(7, feed.ratings.size)
    }

    @Test
    fun bandAndUnsure() {
        assertEquals("5–7 ft", SurfFormat.band("5-7"))
        assertEquals("4–6+ ft", SurfFormat.band("4-6", plus = true))
        assertEquals("?", SurfFormat.unsure(day("2026-12-15", 3, conf = "low")))
        assertEquals("", SurfFormat.unsure(day("2026-12-15", 3)))
    }

    @Test
    fun todayIsFoundInTheSpotsZone() {
        val spot = FeedSpot(id = "x", name = "X", tz = "Europe/Lisbon",
            days = listOf(day("2026-12-12", 1), day("2026-12-13", 2), day("2026-12-14", 3)))
        // 00:30 on the 13th in Lisbon (UTC+0 in December)
        assertEquals(1, SurfFormat.todayIndex(spot, Instant.parse("2026-12-13T00:30:00Z")))
        assertEquals(listOf("2026-12-14"), SurfFormat.upcoming(spot, Instant.parse("2026-12-14T10:00:00Z")).map { it.date })
        assertTrue(SurfFormat.upcoming(spot, Instant.parse("2026-12-20T10:00:00Z")).isEmpty())
    }

    @Test
    fun bestDayPrefersHighestThenEarliest() {
        val days = listOf(day("d0", 1), day("d1", 4, dow = "Mon"), day("d2", 5, dow = "Tue"), day("d3", 5, dow = "Wed"), day("d4", 2))
        assertEquals("d2", SurfFormat.bestDay(days)?.date)
        assertNull(SurfFormat.bestDay(listOf(day("a", 1), day("b", 2))))
        assertEquals("Best Tue 3–4 ft · good", SurfFormat.bestLine(DEFAULT_RATINGS, days))
        assertEquals("Nothing fair in the next week", SurfFormat.bestLine(DEFAULT_RATINGS, listOf(day("a", 0))))
    }

    @Test
    fun oddsLine() {
        assertEquals("7 in 10 chance of fair or better · 4–5 ft likely",
            SurfFormat.oddsLine(Ensemble(fair = 0.68, good = 0.1, lo = 3.8, hi = 5.1)))
        assertEquals("0 in 10 chance of fair or better · about 1 ft",
            SurfFormat.oddsLine(Ensemble(fair = 0.0, good = 0.0, lo = 0.6, hi = 1.2)))
    }

    @Test
    fun generatedTimestampWithoutSeconds() {
        val t = assertNotNull(SurfFormat.parseGenerated("2026-12-13T06:40Z"))
        assertEquals(Instant.parse("2026-12-13T06:40:00Z"), t)
        val now = Instant.parse("2026-12-13T09:40:00Z")
        assertEquals(3.0, SurfFormat.ageHours("2026-12-13T06:40Z", now))
        assertEquals("Forecast 06:40 today", SurfFormat.freshness("2026-12-13T06:40Z", now, ZoneId.of("UTC")))
    }

    @Test
    fun compassPoints() {
        assertEquals("N", compass(0)); assertEquals("SSW", compass(200)); assertEquals("WNW", compass(292)); assertEquals("N", compass(355))
    }

    @Test
    fun sessionRatingsInOrderWithGaps() {
        val d = FeedDay(date = "x", dow = "Sat", surf = "1-2", s = listOf(
            Session("PM", 2, "1-2", 5, "N", 0, "light offshore"), Session("Noon", 1, "1-2", 3, "N", 0, "glassy")))
        assertEquals(listOf(null, 1, 2), d.sessionRatings())
    }
}
