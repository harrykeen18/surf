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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcon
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

private val REGION_NAMES = mapOf("PT" to "Portugal", "UK" to "Cornwall", "FR" to "France", "IE" to "Ireland")

/** Tick the spots for the home screen. Back saves the choice. Also says where the data comes from. */
class SpotPickerScreen(
    sealedActivity: SealedLightActivity,
    private val feed: Feed,
    selected: List<String>,
    private val forecastTime: String,
    private val onRefresh: () -> Unit,
) : SimpleLightScreen<List<String>?>(sealedActivity) {

    private val initial = selected

    @Composable
    override fun Content() {
        val themeColors by LightThemeController.colors.collectAsState()
        val chosen = remember { mutableStateListOf<String>().apply { addAll(initial) } }
        // keep the feed's order (grouped by region) for the home screen
        fun result() = feed.spots.map { it.id }.filter { it in chosen }

        LightTheme(colors = themeColors) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background),
            ) {
                LightTopBar(
                    leftButton = LightBarButton.LightIcon(LightIcons.BACK, onClick = { goBack(result()) }, contentDescription = "Save and go back"),
                    center = LightTopBarCenter.Text("Spots"),
                    modifier = Modifier.padding(bottom = 0.25f.gridUnitsAsDp()),
                )
                LightScrollView(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    // the forecast updates itself when opened and over an hour old; this is the manual nudge
                    var asked by remember { mutableStateOf(false) }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(2f.gridUnitsAsDp())
                            .lightClickable(enabled = !asked) { asked = true; onRefresh() }
                            .padding(horizontal = 1f.gridUnitsAsDp()),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LightText("Forecast $forecastTime", LightTextVariant.Detail, lighten = true, maxLines = 1, modifier = Modifier.weight(1f))
                        LightText(if (asked) "Updating…" else "Update now", LightTextVariant.Detail, underline = !asked, maxLines = 1)
                    }
                    for ((country, spots) in feed.spots.groupBy { it.country }) {
                        Spacer(Modifier.height(0.5f.gridUnitsAsDp()))
                        LightText(
                            REGION_NAMES[country] ?: country, LightTextVariant.Subheading,
                            modifier = Modifier.padding(horizontal = 1f.gridUnitsAsDp()),
                        )
                        for (spot in spots) {
                            val on = spot.id in chosen
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .lightClickable { if (on) chosen.remove(spot.id) else chosen.add(spot.id) }
                                    .padding(horizontal = 1f.gridUnitsAsDp(), vertical = 0.4f.gridUnitsAsDp()),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LightIcon(if (on) LightIcons.SELECT_ON else LightIcons.SELECT_OFF, contentDescription = if (on) "Shown" else "Hidden")
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    LightText(spot.name, LightTextVariant.Copy, maxLines = 1)
                                    LightText(spot.region, LightTextVariant.Detail, lighten = true, maxLines = 1)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(1f.gridUnitsAsDp()))
                    LightText(
                        ABOUT + "\n\nModel runs: " + feed.runs + "\n\n" + feed.attribution,
                        LightTextVariant.Detail, lighten = true,
                        modifier = Modifier.padding(horizontal = 1f.gridUnitsAsDp(), vertical = 0.5f.gridUnitsAsDp()),
                    )
                }
            }
        }
    }
}

private const val ABOUT =
    "Forecasts are made by surfcast from open weather and wave models, tuned per spot, and " +
        "published every ~6 hours as one file on GitHub Pages. This tool downloads that file " +
        "and nothing else; it sends nothing about you. Ratings: six squares, filled for better " +
        "surf (none = very poor, all = epic). Bars under a day are its morning, midday and " +
        "afternoon. Arrows point the way wind blows and swell travels. \"?\" means the models disagree."
