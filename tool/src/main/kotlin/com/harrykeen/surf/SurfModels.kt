package com.harrykeen.surf

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * The static forecast feed published by surfcast (`surfcast feed`, schema v1).
 * Dates and times are already local to each spot, so the tool does no
 * time-zone maths beyond finding "today".
 */
@Serializable
data class Feed(
    val v: Int = 1,
    val generated: String,
    val runs: String = "",
    val ratings: List<String> = DEFAULT_RATINGS,
    val spots: List<FeedSpot> = emptyList(),
    val attribution: String = "",
)

@Serializable
data class FeedSpot(
    val id: String,
    val name: String,
    val region: String = "",
    val country: String = "",
    val tz: String = "UTC",
    val kind: String = "",
    val facing: Int = 0,
    val notes: String = "",
    val days: List<FeedDay> = emptyList(),
    /** [epochSeconds, surfFt, rating, windKn, windDeg], 3-hourly for ~3 days. */
    val hours: List<List<Double>> = emptyList(),
)

@Serializable
data class FeedDay(
    val date: String,
    val dow: String,
    /** Band in feet, e.g. "5-7". */
    val surf: String,
    val plus: Boolean = false,
    val ft: Double = 0.0,
    /** 0 very poor .. 6 epic. */
    val r: Int = 0,
    /** "high" | "medium" | "low". */
    val conf: String = "medium",
    /** The sessions that fall in daylight that day: AM, Noon, PM. */
    val s: List<Session> = emptyList(),
    val swell: Swell? = null,
    val beach: Swell? = null,
    /** [["06:10", "H", 1.11], ...] */
    val tides: List<JsonArray> = emptyList(),
    val sun: List<String> = emptyList(),
    val best: String = "",
    val ens: Ensemble? = null,
)

@Serializable
data class Session(
    val n: String,
    val r: Int,
    val surf: String,
    val kn: Int,
    val dir: String,
    val deg: Int? = null,
    val wind: String,
)

@Serializable
data class Swell(val h: Double, val t: Int, val dir: String, val deg: Int)

/** ECMWF ensemble at midday: share of 50 members rating fair+ / good+, and the 10-90% size range. */
@Serializable
data class Ensemble(val fair: Double, val good: Double, val lo: Double, val hi: Double)

data class TideEvent(val time: String, val high: Boolean, val metres: Double)

data class HourPoint(val epochSeconds: Long, val ft: Double, val rating: Int, val windKn: Int, val windDeg: Int)

fun FeedDay.tideEvents(): List<TideEvent> = tides.mapNotNull { a ->
    if (a.size < 3) return@mapNotNull null
    val m = a[2].jsonPrimitive.doubleOrNull ?: return@mapNotNull null
    TideEvent(a[0].jsonPrimitive.content, a[1].jsonPrimitive.content == "H", m)
}

fun FeedSpot.hourPoints(): List<HourPoint> = hours.mapNotNull { h ->
    if (h.size < 5) null
    else HourPoint(h[0].toLong(), h[1], h[2].toInt(), h[3].toInt(), h[4].toInt())
}

val DEFAULT_RATINGS = listOf("very poor", "poor", "poor to fair", "fair", "fair to good", "good", "epic")

/** Rating at which a day counts as worth going: "fair". */
const val FAIR = 3
const val MAX_RATING = 6
