package com.harrykeen.surf

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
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

/** Days per board page: swipe / PREV / NEXT move this many at a time. */
private const val PAGE_DAYS = 4

/**
 * Home: the board. Spots down, days across; names and the day header stay put
 * while the other axis scrolls. The old list is one tap away (bottom bar).
 */
@InitialScreen
class SurfHomeScreen(sealedActivity: SealedLightActivity) :
    LightScreen<Unit, SurfViewModel>(sealedActivity) {

    override val viewModelClass: Class<SurfViewModel> get() = SurfViewModel::class.java

    override fun createViewModel(): SurfViewModel = SurfViewModel(lightContext.dataStore, lightContext.filesDir)

    @Composable
    override fun Content() {
        val themeColors by LightThemeController.colors.collectAsState()
        val ui by viewModel.state.collectAsState()
        var page by remember { mutableIntStateOf(0) }
        var listMode by remember { mutableStateOf(false) }

        LightTheme(colors = themeColors) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background),
            ) {
                LightTopBar(
                    leftButton = LightBarButton.LightIcon(LightIcons.SETTINGS, onClick = { openPicker() }, contentDescription = "Choose spots"),
                    center = LightTopBarCenter.Text("Surf"),
                    rightButton = LightBarButton.LightIcon(
                        LightIcons.REFRESH, onClick = { viewModel.refresh() },
                        contentDescription = "Update forecast", enabled = !ui.loading,
                    ),
                )
                val feed = ui.feed
                val now = Instant.now()
                val spots = feed?.let { f -> val byId = f.spots.associateBy { it.id }; ui.spotIds.mapNotNull { byId[it] } }.orEmpty()
                val dayCount = spots.firstOrNull()?.let { SurfFormat.upcoming(it, now).size } ?: 0
                val lastPage = if (dayCount == 0) 0 else (dayCount - 1) / PAGE_DAYS
                if (page > lastPage) page = lastPage

                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        feed == null -> Message(
                            if (ui.loading) "Getting the forecast…"
                            else (ui.error ?: "No forecast yet") + "\n\nNeeds a connection the first time.",
                        )
                        spots.isEmpty() -> Message("No spots chosen. Tap the settings button to pick some.")
                        listMode -> SpotList(spots, feed, ui, now)
                        else -> Board(
                            spots, feed, ui, now, page,
                            onPage = { by -> page = (page + by).coerceIn(0, lastPage) },
                        )
                    }
                }
                LightBottomBar(
                    items = listOf(
                        if (listMode) null else LightBarButton.Text("PREV", enabled = page > 0, onClick = { page = (page - 1).coerceAtLeast(0) }),
                        LightBarButton.LightIcon(
                            if (listMode) LightIcons.LARGE_LIST else LightIcons.LIST,
                            onClick = { listMode = !listMode },
                            contentDescription = if (listMode) "Show the board" else "Show as a list",
                        ),
                        if (listMode) null else LightBarButton.Text("NEXT", enabled = page < lastPage, onClick = { page = (page + 1).coerceAtMost(lastPage) }),
                    ),
                )
            }
        }
    }

    @Composable
    private fun Message(text: String) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            LightText(text, LightTextVariant.Copy, align = TextAlign.Center, modifier = Modifier.padding(horizontal = 1f.gridUnitsAsDp()))
        }
    }

    // ------------------------------------------------------------------ board

    @Composable
    private fun Board(spots: List<FeedSpot>, feed: Feed, ui: SurfUiState, now: Instant, page: Int, onPage: (Int) -> Unit) {
        val u = 1f.gridUnitsAsDp()
        val colW = u * 4
        val nameW = u * 6
        val viewW = u * 18
        val headerDays = SurfFormat.upcoming(spots.first(), now)
        val shift by animateDpAsState(targetValue = -colW * (page * PAGE_DAYS), label = "board-page")
        val secondary = LightThemeTokens.colors.contentSecondary

        Column(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    var dx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dx = 0f },
                        onDragEnd = { if (dx <= -SWIPE_PX) onPage(1) else if (dx >= SWIPE_PX) onPage(-1) },
                        onHorizontalDrag = { change, amount -> dx += amount; change.consume() },
                    )
                },
        ) {
            // corner + sticky day header
            Row(Modifier.padding(start = u).height(u * 2), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.width(nameW)) {
                    LightText("Sizes in ft", LightTextVariant.Detail, lighten = true, maxLines = 1)
                    LightText(
                        when {
                            ui.loading -> "Updating…"
                            ui.error != null -> "Offline · " + SurfFormat.freshnessShort(feed.generated)
                            else -> SurfFormat.freshnessShort(feed.generated)
                        },
                        LightTextVariant.Detail, lighten = true, maxLines = 1,
                    )
                }
                Strip(viewW, shift, headerDays.size, colW) {
                    headerDays.forEachIndexed { i, d ->
                        Column(Modifier.width(colW).padding(start = u * 0.45f)) {
                            LightText(if (i == 0) "Today" else d.dow, LightTextVariant.Detail, maxLines = 1)
                            LightText(SurfFormat.headerDate(d, i), LightTextVariant.Detail, lighten = true, maxLines = 1)
                        }
                    }
                }
            }
            Rule(u)
            // rows: names stay, cells page sideways with the header
            LightScrollView(modifier = Modifier.weight(1f).fillMaxWidth()) {
                for (spot in spots) {
                    val days = SurfFormat.upcoming(spot, now)
                    val best = SurfFormat.bestDay(days)
                    Row(Modifier.padding(start = u).height(u * 4), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.width(nameW).fillMaxHeight().lightClickable { openSpot(spot, feed) }.padding(end = u * 0.5f),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            LightText(spot.name, LightTextVariant.Detail, maxLines = 3)
                        }
                        Strip(viewW, shift, days.size, colW) {
                            days.forEachIndexed { i, d ->
                                Cell(d, feed.ratings, isBest = d === best, size = colW) {
                                    navigateTo(screenFactory = { DayScreen(it, spot, feed.ratings, days, i) })
                                }
                            }
                        }
                    }
                    Rule(u)
                }
            }
        }
    }

    /** A clipped 18-unit window onto a row of day columns, shifted by the current page. */
    @Composable
    private fun Strip(viewW: Dp, shift: Dp, columns: Int, colW: Dp, content: @Composable () -> Unit) {
        Box(Modifier.width(viewW).fillMaxHeight().clipToBounds()) {
            Row(
                Modifier
                    .wrapContentWidth(Alignment.Start, unbounded = true)
                    .width(colW * columns)
                    .fillMaxHeight()
                    .offset(x = shift),
                verticalAlignment = Alignment.CenterVertically,
            ) { content() }
        }
    }

    @Composable
    private fun Rule(u: Dp) {
        Box(
            Modifier
                .padding(start = u)
                .width(u * 24)
                .height(1.dp)
                .background(LightThemeTokens.colors.contentSecondary),
        )
    }

    @Composable
    private fun Cell(day: FeedDay, ratings: List<String>, isBest: Boolean, size: Dp, onClick: () -> Unit) {
        val u = 1f.gridUnitsAsDp()
        val low = day.conf == "low"
        Box(
            Modifier
                .size(size)
                .padding(u * 0.15f)
                .bestOutline(isBest)
                .lightClickable(onClick = onClick)
                .padding(start = u * 0.2f),
            contentAlignment = Alignment.CenterStart,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(u * 0.15f)) {
                LightText(SurfFormat.boardBand(day), LightTextVariant.Fine, lighten = low, maxLines = 1)
                RatingMeter(day.r, cell = 6.dp, gap = 2.dp, faint = low)
                LightText(SurfFormat.shortRatingWord(ratings, day.r), LightTextVariant.Superfine, lighten = true, maxLines = 1)
            }
        }
    }

    // ------------------------------------------------------------------ list (the old home)

    @Composable
    private fun SpotList(spots: List<FeedSpot>, feed: Feed, ui: SurfUiState, now: Instant) {
        Column(Modifier.fillMaxSize()) {
            LightText(
                text = when {
                    ui.loading -> "Updating…"
                    ui.error != null -> "Offline · " + SurfFormat.freshness(feed.generated, now)
                    else -> SurfFormat.freshness(feed.generated, now)
                },
                variant = LightTextVariant.Detail, lighten = true, maxLines = 1,
                modifier = Modifier.padding(horizontal = 1f.gridUnitsAsDp()),
            )
            Spacer(Modifier.height(0.4f.gridUnitsAsDp()))
            LightScrollView(modifier = Modifier.weight(1f).fillMaxWidth()) {
                for (spot in spots) SpotRow(spot, feed.ratings, now) { openSpot(spot, feed) }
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

private const val SWIPE_PX = 80f
