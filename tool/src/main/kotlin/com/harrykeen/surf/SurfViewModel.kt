package com.harrykeen.surf

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SimpleLightScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant

internal object SurfPreferences {
    /** Comma-separated spot ids shown on the home screen, in order. */
    val SPOTS = stringPreferencesKey("spots")
}

/** Shown until the user picks their own. */
internal val DEFAULT_SPOTS = listOf("carcavelos", "sao-pedro", "santo-amaro", "guincho", "supertubos")

/** Re-download when the copy we have is older than this (the feed updates ~6-hourly). */
private const val REFRESH_AFTER_HOURS = 1.0

data class SurfUiState(
    val feed: Feed? = null,
    val spotIds: List<String> = DEFAULT_SPOTS,
    val loading: Boolean = false,
    /** Set when the last download failed; the cached feed (if any) is still shown. */
    val error: String? = null,
)

class SurfViewModel internal constructor(
    private val dataStore: DataStore<Preferences>,
    filesDir: File,
) : LightViewModel<Unit>() {

    private val repo = FeedRepository(File(filesDir, "surf"))
    private val _state = MutableStateFlow(SurfUiState())
    val state: StateFlow<SurfUiState> = _state.asStateFlow()
    private var lastFetchAttempt = 0L

    override fun onScreenShow(screen: SimpleLightScreen<Unit>) {
        super.onScreenShow(screen)
        viewModelScope.launch(Dispatchers.IO) {
            val ids = dataStore.data.first()[SurfPreferences.SPOTS]
                ?.split(',')?.filter { it.isNotBlank() }
            val cached = _state.value.feed ?: repo.cached()
            _state.update { it.copy(feed = cached, spotIds = ids ?: it.spotIds) }
            val age = cached?.let { SurfFormat.ageHours(it.generated, Instant.now()) }
            val recentlyTried = System.currentTimeMillis() - lastFetchAttempt < 5 * 60_000
            if (!recentlyTried && (age == null || age > REFRESH_AFTER_HOURS)) refreshNow()
        }
    }

    fun refresh() {
        viewModelScope.launch(Dispatchers.IO) { refreshNow() }
    }

    private suspend fun refreshNow() {
        lastFetchAttempt = System.currentTimeMillis()
        _state.update { it.copy(loading = true, error = null) }
        runCatching { repo.fetch() }
            .onSuccess { feed -> _state.update { it.copy(feed = feed, loading = false, error = null) } }
            .onFailure { e ->
                _state.update { it.copy(loading = false, error = "Couldn't update (${e.message ?: "no connection"})") }
            }
    }

    fun setSpots(ids: List<String>) {
        _state.update { it.copy(spotIds = ids) }
        viewModelScope.launch(Dispatchers.IO) {
            dataStore.edit { it[SurfPreferences.SPOTS] = ids.joinToString(",") }
        }
    }
}
