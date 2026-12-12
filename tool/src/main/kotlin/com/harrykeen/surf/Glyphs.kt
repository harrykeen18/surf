package com.harrykeen.surf

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightThemeTokens
import java.time.Instant
import java.time.ZoneId
import kotlin.math.max

/*
 * LightOS is monochrome, so quality is drawn as shape, never colour:
 *  - RatingMeter: six cells, as many filled as the rating (0 = very poor .. 6 = epic).
 *  - Skyline: AM / Noon / PM as three bars whose height is the rating.
 *  - DirectionArrow: points the way the wind blows / the swell travels.
 *  - SurfCurve: the next three days of size, with a strip of rating bars under it.
 * Every glyph sits next to words that say the same thing.
 */

/** Six cells, [rating] of them filled. */
@Composable
fun RatingMeter(rating: Int, modifier: Modifier = Modifier, cell: Dp = 7.dp, gap: Dp = 3.dp, faint: Boolean = false) {
    val content = LightThemeTokens.colors.content
    val secondary = LightThemeTokens.colors.contentSecondary
    val fill = if (faint) secondary else content
    Canvas(modifier.size(width = cell * MAX_RATING + gap * (MAX_RATING - 1), height = cell)) {
        val c = cell.toPx()
        val g = gap.toPx()
        val stroke = 1.dp.toPx()
        for (i in 0 until MAX_RATING) {
            val x = i * (c + g)
            if (i < rating) {
                drawRect(fill, topLeft = Offset(x, 0f), size = Size(c, c))
            } else {
                drawRect(
                    secondary,
                    topLeft = Offset(x + stroke / 2, stroke / 2),
                    size = Size(c - stroke, c - stroke),
                    style = Stroke(stroke),
                )
            }
        }
    }
}

/**
 * AM / Noon / PM as three bars, height = rating (a stub for "very poor"); a
 * dotted outline where a session is missing (e.g. AM has already passed).
 */
@Composable
fun Skyline(ratings: List<Int?>, modifier: Modifier = Modifier, height: Dp = 18.dp, bar: Dp = 6.dp, gap: Dp = 3.dp, faint: Boolean = false) {
    val content = LightThemeTokens.colors.content
    val secondary = LightThemeTokens.colors.contentSecondary
    val fill = if (faint) secondary else content
    Canvas(modifier.size(width = bar * 3 + gap * 2, height = height)) {
        val b = bar.toPx()
        val g = gap.toPx()
        val h = size.height
        for (i in 0 until 3) {
            val x = i * (b + g)
            val r = ratings.getOrNull(i)
            if (r == null) {
                drawLine(
                    secondary, Offset(x, h - 1f), Offset(x + b, h - 1f), strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f, 3f)),
                )
            } else {
                val bh = max(2.dp.toPx(), h * (r + 1) / (MAX_RATING + 1).toFloat())
                drawRoundRect(fill, topLeft = Offset(x, h - bh), size = Size(b, bh), cornerRadius = CornerRadius(1.dp.toPx()))
            }
        }
    }
}

/** The three session ratings in AM, Noon, PM order (null where a session is absent). */
fun FeedDay.sessionRatings(): List<Int?> = listOf("AM", "Noon", "PM").map { n -> s.firstOrNull { it.n == n }?.r }

/**
 * An arrow for a direction given as "coming from" [fromDeg] (wind, swell), drawn
 * pointing the way it travels: north wind -> arrow pointing south.
 */
@Composable
fun DirectionArrow(fromDeg: Int?, modifier: Modifier = Modifier, size: Dp = 14.dp) {
    if (fromDeg == null) {
        Box(modifier.size(size))
        return
    }
    val content = LightThemeTokens.colors.content
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = 1.6.dp.toPx()
        rotate(degrees = ((fromDeg + 180) % 360).toFloat()) {
            // drawn pointing up (north), rotated clockwise to the bearing it travels to
            drawLine(content, Offset(w / 2, h * 0.92f), Offset(w / 2, h * 0.1f), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(content, Offset(w / 2, h * 0.1f), Offset(w * 0.22f, h * 0.38f), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(content, Offset(w / 2, h * 0.1f), Offset(w * 0.78f, h * 0.38f), strokeWidth = stroke, cap = StrokeCap.Round)
        }
    }
}

private val CURVE_TOP = 18.dp
private val STRIP = 12.dp
private val STRIP_GAP = 4.dp
private val LABELS = 16.dp

/**
 * Surf height over the next ~3 days: a line, dashed dividers at local
 * midnight with the day's name, and under it one bar per 3 hours whose height
 * is that hour's rating.
 */
@Composable
fun SurfCurve(spot: FeedSpot, modifier: Modifier = Modifier) {
    val points = spot.hourPoints()
    if (points.size < 2) return
    val content = LightThemeTokens.colors.content
    val secondary = LightThemeTokens.colors.contentSecondary
    val zone = runCatching { ZoneId.of(spot.tz) }.getOrDefault(ZoneId.of("UTC"))
    val t0 = points.first().epochSeconds
    val t1 = points.last().epochSeconds
    val span = (t1 - t0).coerceAtLeast(1).toFloat()
    val top = max(4.0, points.maxOf { it.ft } * 1.15)

    // local midnights inside the window, and a label for each day segment
    val midnights = mutableListOf<Long>()
    var d = Instant.ofEpochSecond(t0).atZone(zone).toLocalDate().plusDays(1)
    while (true) {
        val m = d.atStartOfDay(zone).toEpochSecond()
        if (m >= t1) break
        midnights += m
        d = d.plusDays(1)
    }
    val bounds = listOf(t0) + midnights + listOf(t1)
    val labels = bounds.zipWithNext().mapIndexedNotNull { i, (a, b) ->
        if (b - a < 4 * 3600) null
        else Triple((a + b) / 2, if (i == 0) "Now" else Instant.ofEpochSecond(a).atZone(zone).dayOfWeek.name.take(3).lowercase().replaceFirstChar { it.uppercase() }, i)
    }

    BoxWithConstraints(modifier) {
        val w = maxWidth
        Canvas(Modifier.fillMaxSize()) {
            val plotTop = CURVE_TOP.toPx()
            val stripH = STRIP.toPx()
            val bottom = size.height - LABELS.toPx() - stripH - STRIP_GAP.toPx()
            val plotH = bottom - plotTop
            fun x(t: Long) = (t - t0) / span * size.width
            fun y(ft: Double) = bottom - (ft / top).toFloat() * plotH

            // baseline + midnight dividers
            drawLine(secondary, Offset(0f, bottom), Offset(size.width, bottom), strokeWidth = 1.dp.toPx())
            for (m in midnights) {
                drawLine(
                    secondary, Offset(x(m), plotTop), Offset(x(m), size.height - LABELS.toPx()),
                    strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f)),
                )
            }
            // the size line
            val path = Path()
            points.forEachIndexed { i, p ->
                if (i == 0) path.moveTo(x(p.epochSeconds), y(p.ft)) else path.lineTo(x(p.epochSeconds), y(p.ft))
            }
            drawPath(path, content, style = Stroke(width = 2.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round))
            // rating strip: one bar per point, height = rating
            val barW = max(1f, size.width / points.size - 2.dp.toPx())
            val stripTop = bottom + STRIP_GAP.toPx()
            for (p in points) {
                val bh = max(1.5.dp.toPx(), stripH * (p.rating + 1) / (MAX_RATING + 1).toFloat())
                val cx = x(p.epochSeconds).coerceIn(barW / 2, size.width - barW / 2)
                drawRect(content, topLeft = Offset(cx - barW / 2, stripTop + stripH - bh), size = Size(barW, bh))
            }
        }
        // top-of-scale label and day names (text stays text)
        LightText(
            "${top.toInt()} ft", LightTextVariant.Fine, lighten = true,
            modifier = Modifier.offset(x = 0.dp, y = 0.dp),
        )
        for ((t, label, _) in labels) {
            val cx = w * ((t - t0) / span)
            LightText(
                label, LightTextVariant.Fine, lighten = true, align = TextAlign.Center,
                modifier = Modifier
                    .width(48.dp)
                    .offset(x = cx - 24.dp, y = maxHeight - LABELS),
            )
        }
    }
}
