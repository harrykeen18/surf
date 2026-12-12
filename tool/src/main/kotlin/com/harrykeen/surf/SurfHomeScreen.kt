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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.InitialScreen
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.SealedLightActivity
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
import com.thelightphone.sdk.ui.lightClickable
import java.time.Instant

/** Your spots: today at a glance, and the best day in the coming week. */
@InitialScreen
class SurfHomeScreen(sealedActivity: SealedLightActivity) :
    LightScreen<Unit, SurfViewModel>(sealedActivity) {

    override val viewModelClass: Class<SurfViewModel> get() = SurfViewModel::class.java

    override fun createViewModel(): SurfViewModel = SurfViewModel(lightContext.dataStore, lightContext.filesDir)

    @Composable
    override fun Content() {
        val themeColors by LightThemeController.colors.collectAsState()
        val ui by viewModel.state.collectAsState()

        LightTheme(colors = themeColors) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background),
            ) {
                LightTopBar(
                    center = LightTopBarCenter.Text("Surf"),
                    modifier = Modifier.padding(bottom = 0.25f.gridUnitsAsDp()),
                )
                val feed = ui.feed
                if (feed == null) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        LightText(
                            text = if (ui.loading) "Getting the forecast…" else (ui.error ?: "No forecast yet") +
                                "\n\nNeeds a connection the first time.",
                            variant = LightTextVariant.Copy,
                            align = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 1f.gridUnitsAsDp()),
                        )
                    }
                } else {
                    val now = Instant.now()
                    LightText(
                        text = when {
                            ui.loading -> "Updating…"
                            ui.error != null -> "Offline · " + SurfFormat.freshness(feed.generated, now)
                            else -> SurfFormat.freshness(feed.generated, now)
                        },
                        variant = LightTextVariant.Detail,
                        lighten = true,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 1f.gridUnitsAsDp()),
                    )
                    Spacer(Modifier.height(0.4f.gridUnitsAsDp()))
                    val byId = feed.spots.associateBy { it.id }
                    val spots = ui.spotIds.mapNotNull { byId[it] }
                    LightScrollView(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        if (spots.isEmpty()) {
                            LightText(
                                "No spots chosen. Tap the settings button to pick some.",
                                LightTextVariant.Copy,
                                modifier = Modifier.padding(1f.gridUnitsAsDp()),
                            )
                        }
                        for (spot in spots) SpotRow(spot, feed.ratings, now) { openSpot(spot, feed) }
                    }
                }
                LightBottomBar(
                    items = listOf(
                        LightBarButton.LightIcon(
                            icon = LightIcons.SETTINGS,
                            onClick = { openPicker() },
                            contentDescription = "Choose spots",
                        ),
                        null,
                        LightBarButton.LightIcon(
                            icon = LightIcons.REFRESH,
                            onClick = { viewModel.refresh() },
                            contentDescription = "Update forecast",
                            enabled = !ui.loading,
                        ),
                    ),
                )
            }
        }
    }

    @Composable
    private fun SpotRow(spot: FeedSpot, ratings: List<String>, now: Instant, onClick: () -> Unit) {
        val days = SurfFormat.upcoming(spot, now)
        val today = days.firstOrNull()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .lightClickable(onClick = onClick)
                .padding(horizontal = 1f.gridUnitsAsDp(), vertical = 0.55f.gridUnitsAsDp()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                LightText(spot.name, LightTextVariant.Copy, maxLines = 1)
                LightText(SurfFormat.todayLine(ratings, today), LightTextVariant.Detail, maxLines = 1)
                LightText(SurfFormat.bestLine(ratings, days), LightTextVariant.Detail, lighten = true, maxLines = 1)
            }
            Spacer(Modifier.width(8.dp))
            today?.let { Skyline(it.sessionRatings(), faint = it.conf == "low") }
        }
    }

    private fun openSpot(spot: FeedSpot, feed: Feed) {
        navigateTo(screenFactory = { SpotScreen(it, spot, feed.ratings) })
    }

    private fun openPicker() {
        val feed = viewModel.state.value.feed ?: return
        navigateTo(
            screenFactory = { SpotPickerScreen(it, feed, viewModel.state.value.spotIds) },
            resultCallback = { ids -> ids?.let(viewModel::setSpots) },
        )
    }
}
