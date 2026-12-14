package com.harrykeen.surf

import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** Pure formatting and selection logic (no Android), unit-tested on the JVM. */
object SurfFormat {

    fun ratingWord(ratings: List<String>, r: Int): String = ratings.getOrElse(r) { DEFAULT_RATINGS.getOrElse(r) { "?" } }

    /** "5–7 ft", with "+" when the upper end is likely to be exceeded: "5–7+ ft". */
    fun band(day: FeedDay): String = band(day.surf, day.plus)

    fun band(surf: String, plus: Boolean = false): String =
        surf.replace("-", "–") + (if (plus) "+" else "") + " ft"

    /** "?" suffix for days the models disagree on or that are far out. */
    fun unsure(day: FeedDay): String = if (day.conf == "low") "?" else ""

    /** Index of today's day in the spot's list (in the spot's own time zone), or the first future day. */
    fun todayIndex(spot: FeedSpot, now: Instant): Int {
        val zone = runCatching { ZoneId.of(spot.tz) }.getOrDefault(ZoneId.of("UTC"))
        val today = LocalDate.ofInstant(now, zone).toString()
        val exact = spot.days.indexOfFirst { it.date == today }
        if (exact >= 0) return exact
        return spot.days.indexOfFirst { it.date > today }
    }

    /** Today onwards. Empty if the feed has run out (very stale). */
    fun upcoming(spot: FeedSpot, now: Instant): List<FeedDay> {
        val i = todayIndex(spot, now)
        return if (i < 0) emptyList() else spot.days.drop(i)
    }

    /**
     * The spot's best day, the one that gets the outline everywhere: highest
     * rating among days that are not low confidence, ties to the earlier day.
     * Null only when every day is low confidence.
     */
    fun bestDay(days: List<FeedDay>): FeedDay? {
        var best: FeedDay? = null
        for (d in days) if (d.conf != "low" && (best == null || d.r > best.r)) best = d
        return best
    }

    /** Rating words short enough for a 4-unit board cell. */
    /** The rating word for a board cell: the in-between ratings shortened to fit a day column. */
    fun shortRatingWord(ratings: List<String>, r: Int): String = when (val w = ratingWord(ratings, r)) {
        "poor to fair" -> "poor+"
        "fair to good" -> "fair+"
        else -> w
    }

    /** Board size: band without " ft" (the corner says ft), with "+" and "?". */
    fun boardBand(day: FeedDay): String = day.surf.replace("-", "–") + (if (day.plus) "+" else "") + unsure(day)

    /** Board header, line 2: "Mon 14" for today, then the day number. */
    fun headerDate(day: FeedDay, index: Int): String =
        if (index == 0) "${day.dow} ${day.date.takeLast(2).trimStart('0')}" else day.date.takeLast(2).trimStart('0')

    /** Which session a local "HH:mm" falls in: AM before 10:00, Noon 10-14, PM after. */
    fun sessionOf(time: String): String? {
        val h = time.substringBefore(':').toIntOrNull() ?: return null
        return when { h < 10 -> "AM"; h < 14 -> "Noon"; else -> "PM" }
    }

    /** The day's best session: highest rated; ties to the one containing [FeedDay.best]. */
    fun bestSession(day: FeedDay): Session? {
        val top = day.s.maxOfOrNull { it.r } ?: return null
        val tied = day.s.filter { it.r == top }
        return tied.firstOrNull { it.n == sessionOf(day.best) } ?: tied.first()
    }

    /**
     * "Go PM, best around 17:00". Null when every session is poor or worse.
     * The time is left out if the best hour isn't inside the chosen session.
     */
    fun goLine(day: FeedDay): String? {
        val s = bestSession(day) ?: return null
        if (s.r <= 1) return null
        val name = when (s.n) { "Noon" -> "midday"; else -> s.n }
        return if (day.best.isNotBlank() && sessionOf(day.best) == s.n) "Go $name, best around ${day.best}" else "Go $name"
    }

    fun dayLabel(day: FeedDay, index: Int): String = when (index) {
        0 -> "Today"
        else -> "${day.dow} ${day.date.takeLast(2).trimStart('0')}"
    }

    /** "Tue 15 Dec" */
    fun longDate(day: FeedDay): String {
        val d = LocalDate.parse(day.date)
        return d.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.UK))
    }

    fun windLine(s: Session): String = "${s.kn} kn ${s.dir}"

    fun swellLine(s: Swell): String = String.format(Locale.UK, "%.1f m  %d s  %s", s.h, s.t, s.dir)

    fun tidesLine(day: FeedDay): String =
        day.tideEvents().joinToString("  ·  ") { (if (it.high) "High " else "Low ") + it.time }

    /** "7 in 10 chance of fair or better · 4–5 ft likely" */
    fun oddsLine(e: Ensemble): String {
        val n = (e.fair * 10).roundToInt()
        val lo = e.lo.roundToInt()
        val hi = e.hi.roundToInt().coerceAtLeast(lo)
        val range = if (lo == hi) "about $lo ft" else "$lo–$hi ft likely"
        return "$n in 10 chance of fair or better · $range"
    }

    fun confidenceLine(conf: String): String = when (conf) {
        "high" -> "Models agree"
        "low" -> "Low confidence: the models disagree"
        else -> "Some uncertainty"
    }

    /** Parses the feed's "2026-12-13T06:40Z" (no seconds). */
    fun parseGenerated(s: String): Instant? = runCatching { OffsetDateTime.parse(s).toInstant() }.getOrNull()

    /** "Forecast 06:40 today", "Forecast Sat 06:40" - in the phone's zone. */
    fun freshness(generated: String, now: Instant, zone: ZoneId = ZoneId.systemDefault()): String {
        val t = parseGenerated(generated) ?: return ""
        val local = t.atZone(zone)
        val time = local.format(DateTimeFormatter.ofPattern("HH:mm", Locale.UK))
        val sameDay = local.toLocalDate() == now.atZone(zone).toLocalDate()
        return if (sameDay) "Forecast $time today" else "Forecast " + local.format(DateTimeFormatter.ofPattern("EEE HH:mm", Locale.UK))
    }

    /** Board corner: "Mon 06:00" (when the forecast was made, phone's zone). */
    fun freshnessShort(generated: String, zone: ZoneId = ZoneId.systemDefault()): String {
        val t = parseGenerated(generated) ?: return ""
        return t.atZone(zone).format(DateTimeFormatter.ofPattern("EEE HH:mm", Locale.UK))
    }

    /** Hours since the feed was generated. */
    fun ageHours(generated: String, now: Instant): Double? =
        parseGenerated(generated)?.let { (now.epochSecond - it.epochSecond) / 3600.0 }

    /** One line for the home list, e.g. "Today 0–1 ft · poor". */
    fun todayLine(ratings: List<String>, day: FeedDay?): String =
        if (day == null) "No forecast for today" else "Today ${band(day)}${unsure(day)} · ${ratingWord(ratings, day.r)}"

    /** "Best Tue 5–7 ft · good" or a quiet-week note (list view). */
    fun bestLine(ratings: List<String>, days: List<FeedDay>): String {
        val best = bestDay(days)?.takeIf { it.r >= FAIR } ?: return "Nothing fair coming up"
        val i = days.indexOf(best)
        val label = when (i) { 0 -> "today"; 1 -> "tomorrow"; else -> best.dow }
        return "Best $label ${band(best)}${unsure(best)} · ${ratingWord(ratings, best.r)}"
    }
}
