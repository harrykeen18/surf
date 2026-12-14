package com.harrykeen.surf

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

sealed interface BrowseLevel {
    data object Countries : BrowseLevel
    data class Regions(val country: String) : BrowseLevel
    data class Spots(val country: String, val region: String) : BrowseLevel
}

/**
 * Countries, then a country's regions, then a region's spots with tick boxes.
 * Ticks change the board's choice in place; the picker saves it on back.
 */
internal class BrowseScreen(
    sealedActivity: SealedLightActivity,
    private val index: SpotIndex,
    private val level: BrowseLevel,
    private val chosen: SnapshotStateList<String>,
) : SimpleLightScreen<Unit>(sealedActivity) {

    @Composable
    override fun Content() {
        val themeColors by LightThemeController.colors.collectAsState()
        val title = when (level) {
            BrowseLevel.Countries -> "Countries"
            is BrowseLevel.Regions -> level.country
            is BrowseLevel.Spots -> level.region
        }
        LightTheme(colors = themeColors) {
            Column(Modifier.fillMaxSize().background(LightThemeTokens.colors.background)) {
                LightTopBar(
                    leftButton = LightBarButton.LightIcon(LightIcons.BACK, onClick = { goBack(Unit) }, contentDescription = "Back"),
                    center = LightTopBarCenter.Text(title),
                    modifier = topBarPadding(),
                )
                LightScrollView(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (level) {
                        BrowseLevel.Countries -> for ((country, n) in SpotCatalog.countries(index.spots)) {
                            val on = index.spots.count { it.country == country && it.id in chosen }
                            Row(country, countLine(n, on)) { open(BrowseLevel.Regions(country)) }
                        }
                        is BrowseLevel.Regions -> for ((region, n) in SpotCatalog.regions(index.spots, level.country)) {
                            val on = index.spots.count { it.country == level.country && it.region == region && it.id in chosen }
                            Row(region, countLine(n, on)) { open(BrowseLevel.Spots(level.country, region)) }
                        }
                        is BrowseLevel.Spots -> for (spot in SpotCatalog.inRegion(index.spots, level.country, level.region)) {
                            SpotToggleRow(spot, chosen, detail = if (spot.tuned) "Tuned by hand" else spot.region)
                        }
                    }
                }
            }
        }
    }

    private fun open(next: BrowseLevel) = navigateTo(screenFactory = { BrowseScreen(it, index, next, chosen) })

    private fun countLine(n: Int, on: Int) = (if (n == 1) "1 spot" else "$n spots") + if (on > 0) " · $on on your board" else ""

    @Composable
    private fun Row(title: String, detail: String, onClick: () -> Unit) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .lightClickable(onClick = onClick)
                .padding(horizontal = 1f.gridUnitsAsDp(), vertical = 0.5f.gridUnitsAsDp()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                LightText(title, LightTextVariant.Copy, maxLines = 1)
                LightText(detail, LightTextVariant.Detail, lighten = true, maxLines = 1)
            }
            LightText("›", LightTextVariant.Copy)
        }
    }
}
