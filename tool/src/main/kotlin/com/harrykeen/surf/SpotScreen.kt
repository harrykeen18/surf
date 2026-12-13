package com.harrykeen.surf

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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

/** One spot: the next three days as a curve, then a line per day. */
class SpotScreen(
    sealedActivity: SealedLightActivity,
    private val spot: FeedSpot,
    private val ratings: List<String>,
) : SimpleLightScreen<Unit>(sealedActivity) {

    @Composable
    override fun Content() {
        val themeColors by LightThemeController.colors.collectAsState()
        val days = SurfFormat.upcoming(spot, Instant.now())

        LightTheme(colors = themeColors) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background),
            ) {
                LightTopBar(
                    leftButton = LightBarButton.LightIcon(LightIcons.BACK, onClick = { goBack() }, contentDescription = "Back"),
                    center = LightTopBarCenter.Text(spot.name),
                    modifier = Modifier.padding(bottom = 0.25f.gridUnitsAsDp()),
                )
                LightScrollView(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val pad = Modifier.padding(horizontal = 1f.gridUnitsAsDp())
                    LightText(
                        "${spot.region} · ${spot.kind} · faces ${compass(spot.facing)}",
                        LightTextVariant.Detail, lighten = true, maxLines = 1, modifier = pad,
                    )
                    Spacer(Modifier.height(0.4f.gridUnitsAsDp()))
                    SurfCurve(spot, modifier = pad.fillMaxWidth().height(150.dp))
                    Spacer(Modifier.height(0.6f.gridUnitsAsDp()))
                    if (days.isEmpty()) {
                        LightText("This forecast has run out. Update it from the home screen.", LightTextVariant.Copy, modifier = pad)
                    }
                    days.forEachIndexed { i, day ->
                        DayRow(day, i) {
                            navigateTo(screenFactory = { DayScreen(it, spot, ratings, days, i) })
                        }
                    }
                    if (spot.notes.isNotBlank()) {
                        Spacer(Modifier.height(0.6f.gridUnitsAsDp()))
                        LightText(spot.notes, LightTextVariant.Detail, lighten = true, modifier = pad)
                        Spacer(Modifier.height(0.6f.gridUnitsAsDp()))
                    }
                }
            }
        }
    }

    @Composable
    private fun DayRow(day: FeedDay, index: Int, onClick: () -> Unit) {
        val faint = day.conf == "low"
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .lightClickable(onClick = onClick)
                .padding(horizontal = 1f.gridUnitsAsDp(), vertical = 0.45f.gridUnitsAsDp()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LightText(SurfFormat.dayLabel(day, index), LightTextVariant.Copy, lighten = faint, maxLines = 1,
                modifier = Modifier.width(5.2f.gridUnitsAsDp()))
            LightText(SurfFormat.band(day) + SurfFormat.unsure(day), LightTextVariant.Copy, lighten = faint, maxLines = 1,
                modifier = Modifier.width(5.2f.gridUnitsAsDp()))
            Skyline(day.sessionRatings(), faint = faint)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                LightText(SurfFormat.ratingWord(ratings, day.r), LightTextVariant.Fine, lighten = faint, maxLines = 1)
                day.ens?.let {
                    LightText("${(it.fair * 100).toInt()}% fair+", LightTextVariant.Detail, lighten = true, maxLines = 1)
                }
            }
        }
    }
}
