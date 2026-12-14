package com.harrykeen.surf

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightScrollView
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeController
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import java.time.Instant

private val COMPASS = listOf("N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW")
internal fun compass(deg: Int): String = COMPASS[((deg % 360 + 360) % 360 * 16 + 180) / 360 % 16]

/** One spot: the best day, the next three days as a curve, then a row per day. */
class SpotScreen(
    sealedActivity: SealedLightActivity,
    private val spot: FeedSpot,
    private val ratings: List<String>,
) : SimpleLightScreen<Unit>(sealedActivity) {

    @Composable
    override fun Content() {
        val themeColors by LightThemeController.colors.collectAsState()
        val days = SurfFormat.upcoming(spot, Instant.now())
        val best = SurfFormat.bestDay(days)
        val u = 1f.gridUnitsAsDp()

        LightTheme(colors = themeColors) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background),
            ) {
                LightTopBar(
                    leftButton = LightBarButton.LightIcon(LightIcons.BACK, onClick = { goBack() }, contentDescription = "Back"),
                    center = LightTopBarCenter.Text(spot.name),
                    modifier = topBarPadding(),
                )
                LightScrollView(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val pad = Modifier.padding(horizontal = u)
                    LightText(
                        "${spot.region} · ${spot.kind} · faces ${compass(spot.facing)}",
                        LightTextVariant.Detail, lighten = true, maxLines = 1, modifier = pad,
                    )
                    if (days.isEmpty()) {
                        LightText("This forecast has run out. Update it from the home screen.", LightTextVariant.Copy, modifier = pad)
                        return@LightScrollView
                    }
                    best?.let { b ->
                        val i = days.indexOf(b)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(u * 1.6f)
                                .lightClickable { openDay(days, i) }
                                .padding(horizontal = u),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LightText("Best", LightTextVariant.Fine, lighten = true, maxLines = 1)
                            Spacer(Modifier.width(u * 0.4f))
                            LightText("${SurfFormat.dayLabel(b, i)} · ${SurfFormat.band(b)}${SurfFormat.unsure(b)}", LightTextVariant.Fine, maxLines = 1)
                            Spacer(Modifier.width(u * 0.4f))
                            RatingMeter(b.r, cell = 6.dp, gap = 2.dp)
                            Spacer(Modifier.width(u * 0.3f))
                            LightText(SurfFormat.shortRatingWord(ratings, b.r), LightTextVariant.Fine, maxLines = 1)
                        }
                    }
                    SurfCurve(spot, days = days, modifier = pad.fillMaxWidth().height(u * 7.5f))
                    Spacer(Modifier.height(u * 0.4f))
                    days.forEachIndexed { i, day -> DayRow(day, i, isBest = day === best) { openDay(days, i) } }
                    if (spot.notes.isNotBlank()) {
                        Spacer(Modifier.height(u * 0.6f))
                        LightText(spot.notes, LightTextVariant.Detail, lighten = true, modifier = pad)
                        Spacer(Modifier.height(u * 0.6f))
                    }
                }
            }
        }
    }

    private fun openDay(days: List<FeedDay>, index: Int) {
        navigateTo(screenFactory = { DayScreen(it, spot, ratings, days, index) })
    }

    @Composable
    private fun DayRow(day: FeedDay, index: Int, isBest: Boolean, onClick: () -> Unit) {
        val u = 1f.gridUnitsAsDp()
        val low = day.conf == "low"
        Box(Modifier.padding(start = u * 0.7f, end = u * 0.3f).height(u * 2).fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .bestOutline(isBest)
                    .lightClickable(onClick = onClick)
                    .padding(horizontal = u * 0.3f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // minimum widths keep the columns lined up; a longer label or size (a bigger
                // system font, "20–25+ ft?") pushes the rest along instead of running into it
                LightText(SurfFormat.dayLabel(day, index), LightTextVariant.Fine, lighten = low, maxLines = 1,
                    modifier = Modifier.widthIn(min = u * 5.1f).padding(end = u * 0.3f))
                LightText(SurfFormat.band(day) + SurfFormat.unsure(day), LightTextVariant.Fine, lighten = low, maxLines = 1,
                    modifier = Modifier.widthIn(min = u * 6.9f).padding(end = u * 0.3f))
                Box(Modifier.widthIn(min = u * 3.75f)) { RatingMeter(day.r, cell = 6.dp, gap = 2.dp, faint = low) }
                LightText(SurfFormat.ratingWord(ratings, day.r), LightTextVariant.Detail, lighten = true, maxLines = 1,
                    modifier = Modifier.weight(1f))
                Skyline(day.sessionRatings(), height = 16.dp, bar = 5.dp, gap = 2.dp, faint = low)
            }
        }
    }
}
