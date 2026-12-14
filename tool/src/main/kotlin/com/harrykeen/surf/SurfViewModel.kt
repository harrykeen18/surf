package com.harrykeen.surf

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SimpleLightScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.time.Instant

internal object SurfPreferences {
    /** Comma-separated spot ids shown on the home screen, in order. */
    val SPOTS = stringPreferencesKey("spots")

    /** The phone's last known position, so "near you" works before a new fix arrives. */
    val LAST_LATITUDE = doublePreferencesKey("last_latitude")
    val LAST_LONGITUDE = doublePreferencesKey("last_longitude")
}

/** Shown until the user picks their own. */
internal val DEFAULT_SPOTS = listOf("carcavelos", "sao-pedro", "santo-amaro", "guincho", "supertubos")

/** Re-download when the copy we have is older than this (the feed updates ~6-hourly). */
private const val REFRESH_AFTER_HOURS = 1.0

data class SurfUiState(
    /** The board's spots, as one feed (built from the index and each spot's own file). */
    val feed: Feed? = null,
    /** Every spot there is a forecast for; null until the first download. */
    val index: SpotIndex? = null,
    val spotIds: List<String> = DEFAULT_SPOTS,
    /** True from the start, so a cold open says "Getting the forecast…" rather than "No forecast yet". */
    val loading: Boolean = true,
    /** Set when the last download failed; the cached forecast (if any) is still shown. */
    val error: String? = null,
    /** The phone's position, once known. */
    val location: Pair<Double, Double>? = null,
)

class SurfViewModel internal constructor(
    private val dataStore: DataStore<Preferences>,
    filesDir: File,
) : LightViewModel<Unit>() {

    private val repo = FeedRepository(File(filesDir, "surf"))
    private val _state = MutableStateFlow(SurfUiState())
    val state: StateFlow<SurfUiState> = _state.asStateFlow()
    private var lastFetchAttempt = 0L
    private val fetching = Mutex()

    /**
     * The saved choice is read once, on the first show. After that the state is the
     * truth: coming back from the picker, the show runs before (or while) the new
     * choice is saved, and re-reading would put the old spots back for one visit.
     */
    private var restored = false

    override fun onScreenShow(screen: SimpleLightScreen<Unit>) {
        super.onScreenShow(screen)
        viewModelScope.launch(Dispatchers.IO) {
            val prefs = dataStore.data.first()
            val ids = if (restored) null else prefs[SurfPreferences.SPOTS]?.split(',')?.filter { it.isNotBlank() }
            restored = true
            val lat = prefs[SurfPreferences.LAST_LATITUDE]
            val lon = prefs[SurfPreferences.LAST_LONGITUDE]
            val index = _state.value.index ?: repo.cachedIndex()
            _state.update {
                it.copy(index = index, spotIds = ids ?: it.spotIds,
                        location = it.location ?: if (lat != null && lon != null) lat to lon else null)
            }
            rebuild()
            _state.update { it.copy(loading = false) }
            val age = index?.let { SurfFormat.ageHours(it.file.generated, Instant.now()) }
            val recentlyTried = System.currentTimeMillis() - lastFetchAttempt < 5 * 60_000
            if (!recentlyTried && (age == null || age > REFRESH_AFTER_HOURS)) refreshNow()
            else fetchMissing()
        }
    }

    fun refresh() {
        viewModelScope.launch(Dispatchers.IO) { refreshNow() }
    }

    /** The index, then every spot on the board, in parallel. */
    private suspend fun refreshNow() = fetching.withLock {
        lastFetchAttempt = System.currentTimeMillis()
        _state.update { it.copy(loading = true, error = null) }
        val result = runCatching {
            val index = repo.fetchIndex()
            _state.update { it.copy(index = index) }
            fetchSpots(_state.value.spotIds.filter { index[it] != null })
        }
        rebuild()
        _state.update {
            it.copy(loading = false, error = result.exceptionOrNull()?.let { e -> "Couldn't update (${e.message ?: "no connection"})" })
        }
    }

    /** Spots just added to the board, which have no forecast on the phone yet. */
    private suspend fun fetchMissing() = fetching.withLock {
        val missing = _state.value.spotIds.filter { repo.cachedSpot(it) == null }
        if (missing.isEmpty()) return@withLock
        _state.update { it.copy(loading = true) }
        val result = runCatching { fetchSpots(missing) }
        rebuild()
        _state.update { it.copy(loading = false, error = result.exceptionOrNull()?.let { e -> "Couldn't update (${e.message ?: "no connection"})" }) }
    }

    private suspend fun fetchSpots(ids: List<String>) = coroutineScope {
        ids.map { id -> async { runCatching { repo.fetchSpot(id) } } }.awaitAll()
            .firstNotNullOfOrNull { it.exceptionOrNull() }?.let { throw it }
    }

    /** The board's feed from what's on the phone: the index's header, each chosen spot's file. */
    private fun rebuild() {
        val s = _state.value
        val files = s.spotIds.mapNotNull { repo.cachedSpot(it) }
        val header = s.index?.file
        if (header == null && files.isEmpty()) {
            _state.update { it.copy(feed = null) }
            return
        }
        val feed = Feed(
            v = 2,
            // the oldest spot sets how fresh the board is
            generated = files.map { it.generated }.filter { it.isNotEmpty() }.minOrNull() ?: header?.generated.orEmpty(),
            runs = header?.runs ?: files.firstOrNull()?.runs.orEmpty(),
            ratings = header?.ratings ?: DEFAULT_RATINGS,
            spots = files.map { it.toFeedSpot() },
            attribution = header?.attribution.orEmpty(),
        )
        _state.update { it.copy(feed = feed) }
    }

    fun setSpots(ids: List<String>) {
        _state.update { it.copy(spotIds = ids) }
        viewModelScope.launch(Dispatchers.IO) {
            dataStore.edit { it[SurfPreferences.SPOTS] = ids.joinToString(",") }
            repo.forgetExcept(ids)
            rebuild()
            fetchMissing()
        }
    }

    fun onLocation(latitude: Double, longitude: Double) {
        _state.update { it.copy(location = latitude to longitude) }
        viewModelScope.launch(Dispatchers.IO) {
            dataStore.edit {
                it[SurfPreferences.LAST_LATITUDE] = latitude
                it[SurfPreferences.LAST_LONGITUDE] = longitude
            }
        }
    }
}
