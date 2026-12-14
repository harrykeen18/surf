package com.harrykeen.surf

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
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

/** One day at one spot. Swipe (or PREV / NEXT) to move between days. */
class DayScreen(
    sealedActivity: SealedLightActivity,
    private val spot: FeedSpot,
    private val ratings: List<String>,
    private val days: List<FeedDay>,
    private val start: Int,
) : SimpleLightScreen<Unit>(sealedActivity) {

    @Composable
    override fun Content() {
        val themeColors by LightThemeController.colors.collectAsState()
        var index by remember { mutableIntStateOf(start) }
        val day = days[index]
        fun move(by: Int) { index = (index + by).coerceIn(0, days.lastIndex) }

        LightTheme(colors = themeColors) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background)
                    .pointerInput(Unit) {
                        var dx = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { dx = 0f },
                            onDragEnd = { if (dx <= -SWIPE_PX) move(1) else if (dx >= SWIPE_PX) move(-1) },
                            onHorizontalDrag = { change, amount -> dx += amount; change.consume() },
                        )
                    },
            ) {
                LightTopBar(
                    leftButton = LightBarButton.LightIcon(LightIcons.BACK, onClick = { goBack() }, contentDescription = "Back"),
                    center = LightTopBarCenter.Text(SurfFormat.dayLabel(day, index).let { if (index < 2) "$it · ${day.dow}" else SurfFormat.longDate(day) }),
                    modifier = topBarPadding(),
                )
                LightScrollView(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Column(Modifier.padding(horizontal = 1f.gridUnitsAsDp())) {
                        DayContent(day)
                    }
                }
                // name the day each button goes to: "‹ MON" / "WED ›" (the date wouldn't fit on the LP3)
                LightBottomBar(
                    items = listOf(
                        days.getOrNull(index - 1)?.let { LightBarButton.Text("‹ " + shortDay(it), onClick = { move(-1) }) },
                        null,
                        days.getOrNull(index + 1)?.let { LightBarButton.Text(shortDay(it) + " ›", onClick = { move(1) }) },
                    ),
                )
            }
        }
    }

    @Composable
    private fun DayContent(day: FeedDay) {
        val word = SurfFormat.ratingWord(ratings, day.r)
        LightText(spot.name, LightTextVariant.Detail, lighten = true, maxLines = 1)
        val low = day.conf == "low"
        LightText(SurfFormat.band(day) + SurfFormat.unsure(day), LightTextVariant.Title, lighten = low, maxLines = 1)
        Row(verticalAlignment = Alignment.CenterVertically) {
            RatingMeter(day.r, cell = 11.dp, gap = 4.dp, faint = low)
            Spacer(Modifier.width(12.dp))
            LightText(word, LightTextVariant.Subtitle, lighten = low, maxLines = 1)
        }
        SurfFormat.goLine(day)?.let {
            Spacer(Modifier.height(0.3f.gridUnitsAsDp()))
            LightText(it, LightTextVariant.Copy, maxLines = 1)
        }
        Spacer(Modifier.height(0.3f.gridUnitsAsDp()))
        LightText(SurfFormat.confidenceLine(day.conf), LightTextVariant.Fine, lighten = true)
        day.ens?.let { LightText(SurfFormat.oddsLine(it), LightTextVariant.Fine) }

        Spacer(Modifier.height(0.6f.gridUnitsAsDp()))
        LightText("Sessions", LightTextVariant.Heading)
        Spacer(Modifier.height(4.dp))
        val bestSession = if (SurfFormat.goLine(day) != null) SurfFormat.bestSession(day) else null
        val u = 1f.gridUnitsAsDp()
        for (s in day.s) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = u * 2.6f)
                    .bestOutline(s === bestSession)
                    .padding(horizontal = u * 0.3f, vertical = u * 0.2f),
            ) {
                LightText(s.n, LightTextVariant.Copy, maxLines = 1, modifier = Modifier.widthIn(min = u * 4.6f).padding(end = u * 0.3f))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RatingMeter(s.r, cell = 6.dp, gap = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        LightText(SurfFormat.shortRatingWord(ratings, s.r), LightTextVariant.Copy, maxLines = 1)
                    }
                    LightText(SurfFormat.band(s.surf), LightTextVariant.Fine, lighten = true, maxLines = 1)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DirectionArrow(s.deg)
                        Spacer(Modifier.width(5.dp))
                        LightText(SurfFormat.windLine(s), LightTextVariant.Copy, maxLines = 1)
                    }
                    // content colour: offshore vs onshore decides the session
                    LightText(s.wind, LightTextVariant.Fine, maxLines = 1)
                }
            }
        }

        day.swell?.let { sw ->
            Section("Swell")
            Row(verticalAlignment = Alignment.CenterVertically) {
                DirectionArrow(sw.deg)
                Spacer(Modifier.width(6.dp))
                LightText(SurfFormat.swellLine(sw), LightTextVariant.Copy, maxLines = 1)
            }
            day.beach?.takeIf { it != sw }?.let { b ->
                LightText("At the break: " + SurfFormat.swellLine(b), LightTextVariant.Detail, lighten = true, maxLines = 1)
            }
        }

        if (day.tides.isNotEmpty()) {
            Section("Tide")
            LightText(SurfFormat.tidesLine(day), LightTextVariant.Copy)
        }

        Section("Daylight")
        val sun = if (day.sun.size == 2) "${day.sun[0]}–${day.sun[1]}" else ""
        LightText(listOf(sun, if (day.best.isNotBlank()) "best around ${day.best}" else "").filter { it.isNotBlank() }.joinToString(" · "),
            LightTextVariant.Copy)
        Spacer(Modifier.height(1f.gridUnitsAsDp()))
    }

    @Composable
    private fun Section(title: String) {
        Spacer(Modifier.height(0.6f.gridUnitsAsDp()))
        LightText(title, LightTextVariant.Subheading)
        Spacer(Modifier.height(4.dp))
    }
}

private const val SWIPE_PX = 80f

/** "MON 14", for the bottom-bar buttons. */
private fun shortDay(day: FeedDay): String = day.dow.uppercase()
