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
     * The best day in the next [withinDays] (from today): highest rating, ties to
     * the earlier day. Null when there's nothing at least "fair".
     */
    fun bestDay(days: List<FeedDay>, withinDays: Int = 7): FeedDay? =
        days.take(withinDays).filter { it.r >= FAIR }.maxWithOrNull(compareBy<FeedDay> { it.r }.thenByDescending { days.indexOf(it) })

    fun dayLabel(day: FeedDay, index: Int): String = when (index) {
        0 -> "Today"
        1 -> "Tomorrow"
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

    /** Hours since the feed was generated. */
    fun ageHours(generated: String, now: Instant): Double? =
        parseGenerated(generated)?.let { (now.epochSecond - it.epochSecond) / 3600.0 }

    /** One line for the home list, e.g. "Today 0–1 ft · poor". */
    fun todayLine(ratings: List<String>, day: FeedDay?): String =
        if (day == null) "No forecast for today" else "Today ${band(day)}${unsure(day)} · ${ratingWord(ratings, day.r)}"

    /** "Best Tue 5–7 ft · good" or a quiet-week note. */
    fun bestLine(ratings: List<String>, days: List<FeedDay>): String {
        val best = bestDay(days) ?: return "Nothing fair in the next week"
        val i = days.indexOf(best)
        val label = when (i) { 0 -> "today"; 1 -> "tomorrow"; else -> best.dow }
        return "Best $label ${band(best)}${unsure(best)} · ${ratingWord(ratings, best.r)}"
    }
}
