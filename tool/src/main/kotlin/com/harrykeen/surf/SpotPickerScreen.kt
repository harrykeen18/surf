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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.StateFlow
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.checkPermission
import com.thelightphone.sdk.rememberPermissionRequestLauncher
import com.thelightphone.sdk.shared.LightServiceMethod
import com.thelightphone.sdk.shared.asKotlinResult
import com.thelightphone.sdk.textentry.LightTextEditResult
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcon
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightScrollView
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextField
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeController
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable

/** How many spots "Near you" lists. */
private const val NEAR_COUNT = 10

/**
 * Choose the board's spots: search by name, pick on a map, browse country then
 * region, or take from the ten nearest. Ticks show what's on the board; back
 * saves the choice. Also says where the data comes from.
 */
class SpotPickerScreen(
    sealedActivity: SealedLightActivity,
    private val index: SpotIndex,
    selected: List<String>,
    /** The board's state, live, so the footer follows a download as it happens. */
    private val ui: StateFlow<SurfUiState>,
    private val knownLocation: Pair<Double, Double>?,
    private val onLocation: (Double, Double) -> Unit,
    private val onRefresh: () -> Unit,
) : SimpleLightScreen<List<String>?>(sealedActivity) {

    private val chosen = mutableStateListOf<String>().apply { addAll(selected.filter { index[it] != null }) }

    /** What "Your spots" lists: the board as it was, plus anything added, so an untick can be undone. */
    private val listed = mutableStateListOf<String>().apply { addAll(chosen) }

    // Kept on the screen, not in composition: the search editor and the map take this
    // screen out of composition while they're open.
    private var query by mutableStateOf("")
    private var here by mutableStateOf(knownLocation)

    @Composable
    override fun Content() {
        val themeColors by LightThemeController.colors.collectAsState()
        val permissionLauncher = rememberPermissionRequestLauncher(LOCATION_PERMISSION)

        // Ask once for coarse location, then use it for "Near you" (and the map's start)
        LaunchedEffect(Unit) {
            val granted = checkPermission(LOCATION_PERMISSION).asKotlinResult
                .map { it.permissionResult == LightServiceMethod.GetPermission.Result.Granted }
                .getOrDefault(false)
            if (!granted) {
                permissionLauncher?.launch()
                return@LaunchedEffect
            }
            lightOsLocation()?.let { (lat, lon) ->
                here = lat to lon
                onLocation(lat, lon)
            }
        }
        // keep newly ticked spots in "Your spots"
        for (id in chosen) if (id !in listed) listed.add(id)

        LightTheme(colors = themeColors) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background),
            ) {
                LightTopBar(
                    leftButton = LightBarButton.LightIcon(LightIcons.BACK, onClick = { goBack(chosen.toList()) }, contentDescription = "Save and go back"),
                    center = LightTopBarCenter.Text("Spots"),
                    modifier = topBarPadding(),
                )
                LightScrollView(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    LightTextField(
                        label = "Search",
                        value = query,
                        placeholder = "Spot, region or country",
                        onClick = {
                            editText(title = "Search spots", text = query, singleLine = true, submitLabel = "SEARCH") { result ->
                                if (result is LightTextEditResult.Submitted) query = result.text.toString().trim()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 1f.gridUnitsAsDp()),
                    )
                    Spacer(Modifier.height(0.5f.gridUnitsAsDp()))
                    if (query.isNotEmpty()) {
                        val found = SpotCatalog.search(index.spots, query)
                        Section(if (found.isEmpty()) "Nothing matches \"$query\"" else "Matches") {
                            LightText("Clear", LightTextVariant.Detail, underline = true, modifier = Modifier.lightClickable { query = "" })
                        }
                        for (spot in found) SpotToggleRow(spot, chosen, detail = placeLine(spot))
                    } else {
                        NavRow("Choose on map", "Every spot, on a world map") {
                            val (lat, lon) = here ?: index[chosen.firstOrNull() ?: ""]?.let { it.latitude to it.longitude } ?: (38.7 to -9.3)
                            navigateTo(screenFactory = { MapScreen(it, index.spots.map(::MapPoint), lat, lon, chosen) })
                        }
                        NavRow("By country", "${SpotCatalog.countries(index.spots).size} countries, then region") {
                            navigateTo(screenFactory = { BrowseScreen(it, index, BrowseLevel.Countries, chosen) })
                        }
                        Section("Your spots")
                        if (listed.isEmpty()) Hint("None yet. Tick some below, or search.")
                        for (id in listed) index[id]?.let { SpotToggleRow(it, chosen, detail = it.region) }
                        Section("Near you")
                        val near = here?.let { (lat, lon) -> SpotCatalog.nearest(index.spots, lat, lon, NEAR_COUNT) }
                        if (near == null) Hint("Allow location to see the spots near you.")
                        near?.forEach { (spot, km) -> SpotToggleRow(spot, chosen, detail = "${formatKm(km)} · ${spot.region}") }
                    }
                    Spacer(Modifier.height(1f.gridUnitsAsDp()))
                    // the forecast updates itself when opened and over an hour old; this is the manual nudge
                    val state by ui.collectAsState()
                    val header = state.index?.file ?: index.file
                    val generated = state.feed?.generated ?: header.generated
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(2f.gridUnitsAsDp())
                            .lightClickable(enabled = !state.loading) { onRefresh() }
                            .padding(horizontal = 1f.gridUnitsAsDp()),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LightText(
                            if (state.error != null && !state.loading) "Couldn't update" else "Forecast ${SurfFormat.freshnessShort(generated)}",
                            LightTextVariant.Detail, lighten = true, maxLines = 1, modifier = Modifier.weight(1f),
                        )
                        LightText(
                            when {
                                state.loading -> "Updating…"
                                state.error != null -> "Try again"
                                else -> "Update now"
                            },
                            LightTextVariant.Detail, underline = !state.loading, maxLines = 1,
                        )
                    }
                    LightText(
                        ABOUT + "\n\nModel runs: " + header.runs + "\n\n" + header.attribution,
                        LightTextVariant.Detail, lighten = true,
                        modifier = Modifier.padding(horizontal = 1f.gridUnitsAsDp(), vertical = 0.5f.gridUnitsAsDp()),
                    )
                }
            }
        }
    }

    @Composable
    private fun NavRow(title: String, detail: String, onClick: () -> Unit) {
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

/** "Hawaii · Oahu · United States", but just "Portugal · Sintra" when the region already says the country. */
internal fun placeLine(spot: IndexSpot): String =
    if (spot.region.startsWith(spot.country) || spot.country.isEmpty()) spot.region else "${spot.region} · ${spot.country}"

/** A section heading, with an optional action on the right. */
@Composable
internal fun Section(title: String, action: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(start = 1f.gridUnitsAsDp(), end = 1f.gridUnitsAsDp(), top = 0.75f.gridUnitsAsDp(), bottom = 0.25f.gridUnitsAsDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LightText(title, LightTextVariant.Subheading, maxLines = 1, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}

@Composable
internal fun Hint(text: String) {
    LightText(text, LightTextVariant.Detail, lighten = true, modifier = Modifier.padding(horizontal = 1f.gridUnitsAsDp(), vertical = 0.25f.gridUnitsAsDp()))
}

/** One spot with a tick box: tapping puts it on the board or takes it off. */
@Composable
internal fun SpotToggleRow(spot: IndexSpot, chosen: SnapshotStateList<String>, detail: String) {
    val on = spot.id in chosen
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .lightClickable { if (on) chosen.remove(spot.id) else chosen.add(spot.id) }
            .padding(horizontal = 1f.gridUnitsAsDp(), vertical = 0.4f.gridUnitsAsDp()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LightIcon(if (on) LightIcons.SELECT_ON else LightIcons.SELECT_OFF, contentDescription = if (on) "On the board" else "Not on the board")
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            LightText(spot.name, LightTextVariant.Copy, maxLines = 1)
            LightText(detail, LightTextVariant.Detail, lighten = true, maxLines = 1)
        }
    }
}

private const val ABOUT =
    "Forecasts are made by surfcast from open weather and wave models and published every " +
        "~6 hours on GitHub Pages. This tool downloads the list of spots and the forecasts for " +
        "the spots on your board, and nothing else; your location stays on the phone. Spots " +
        "tuned by hand are calibrated against local reports; the rest take their direction from " +
        "the coastline, so treat them as a first guess. Ratings: six squares, filled for better " +
        "surf (none = very poor, all = epic). Bars under a day are its morning, midday and " +
        "afternoon. Arrows point the way wind blows and swell travels. \"?\" means the models disagree."
