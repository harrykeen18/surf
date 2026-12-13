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
        // best is now the highest-rated day even when nothing is fair (the outline still shows)
        assertEquals("b", SurfFormat.bestDay(listOf(day("a", 1), day("b", 2)))?.date)
        assertEquals("Best Tue 3–4 ft · good", SurfFormat.bestLine(DEFAULT_RATINGS, days))
        assertEquals("Nothing fair coming up", SurfFormat.bestLine(DEFAULT_RATINGS, listOf(day("a", 0))))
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

    @Test
    fun bestDaySkipsLowConfidenceAndCoversAllDays() {
        val days = (0 until 10).map { day("d$it", 2) }.toMutableList()
        days[3] = day("d3", 5)
        days[6] = day("d6", 6, conf = "low")   // higher, but unsure: not the best
        days[9] = day("d9", 5)                   // tie with d3: earliest wins
        assertEquals("d3", SurfFormat.bestDay(days)?.date)
        days[8] = day("d8", 6)                   // beyond day 7 still counts
        assertEquals("d8", SurfFormat.bestDay(days)?.date)
        assertNull(SurfFormat.bestDay(listOf(day("a", 4, conf = "low"))))
    }

    @Test
    fun shortRatingWords() {
        assertEquals("poor–fair", SurfFormat.shortRatingWord(DEFAULT_RATINGS, 2))
        assertEquals("fair–good", SurfFormat.shortRatingWord(DEFAULT_RATINGS, 4))
        assertEquals("very poor", SurfFormat.shortRatingWord(DEFAULT_RATINGS, 0))
        assertEquals("epic", SurfFormat.shortRatingWord(DEFAULT_RATINGS, 6))
    }

    @Test
    fun boardBandAndHeader() {
        val d = FeedDay(date = "2026-12-14", dow = "Mon", surf = "10-12", plus = true, conf = "low")
        assertEquals("10–12+?", SurfFormat.boardBand(d))
        assertEquals("Mon 14", SurfFormat.headerDate(d, 0))
        assertEquals("14", SurfFormat.headerDate(d, 2))
    }

    private fun sess(n: String, r: Int) = Session(n, r, "3-4", 8, "ENE", 68, "light offshore")

    @Test
    fun goLine() {
        val base = FeedDay(date = "2026-12-15", dow = "Tue", surf = "4-6", best = "17:00",
            s = listOf(sess("AM", 3), sess("Noon", 4), sess("PM", 5)))
        assertEquals("Go PM, best around 17:00", SurfFormat.goLine(base))
        // tie between Noon and PM: the one holding the best hour wins
        val tie = base.copy(best = "11:00", s = listOf(sess("AM", 2), sess("Noon", 4), sess("PM", 4)))
        assertEquals("Go midday, best around 11:00", SurfFormat.goLine(tie))
        // best hour outside the chosen session: no time given
        val apart = base.copy(best = "16:00", s = listOf(sess("AM", 5), sess("PM", 3)))
        assertEquals("Go AM", SurfFormat.goLine(apart))
        // every session poor or worse: no line
        assertNull(SurfFormat.goLine(base.copy(s = listOf(sess("AM", 1), sess("PM", 0)))))
        assertNull(SurfFormat.goLine(base.copy(s = emptyList())))
    }
}
