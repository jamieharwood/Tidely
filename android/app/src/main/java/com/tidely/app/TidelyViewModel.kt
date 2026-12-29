package com.tidely.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tidely.app.data.KeyValueStore
import com.tidely.app.data.TideRepository
import com.tidely.app.data.loadLocation
import com.tidely.app.data.loadRecents
import com.tidely.app.data.loadUnits
import com.tidely.app.data.rememberLocation
import com.tidely.app.data.saveBackendUrl
import com.tidely.app.data.saveLocation
import com.tidely.app.data.saveUnits
import com.tidely.app.data.loadBackendUrl
import com.tidely.app.model.GeocodeResult
import com.tidely.app.model.SavedLocation
import com.tidely.app.model.TidePrediction
import com.tidely.app.model.UnitSystem
import com.tidely.app.model.toSaved
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class TidelyUiState(
    val location: SavedLocation,
    val recents: List<SavedLocation>,
    val units: UnitSystem,
    val backendUrl: String,
    val tides: TidePrediction? = null,
    val loading: Boolean = true,
    val error: String? = null,
    val menuOpen: Boolean = false,
    val pickerOpen: Boolean = false,
    val query: String = "",
    val results: List<GeocodeResult> = emptyList(),
    val searchBusy: Boolean = false,
    val searchError: String? = null,
)

class TidelyViewModel(
    private val store: KeyValueStore,
    private val repository: TideRepository,
    private val onStationContextChanged: () -> Unit = {},
) : ViewModel() {
    private val _state = MutableStateFlow(
        TidelyUiState(
            location = loadLocation(store),
            recents = loadRecents(store),
            units = loadUnits(store),
            backendUrl = loadBackendUrl(store),
        ),
    )
    val state: StateFlow<TidelyUiState> = _state.asStateFlow()

    private var searchJob: Job? = null
    private var refreshJob: Job? = null
    private var searchRequestId = 0
    private var tideRequestId = 0
    private val crashGuard = CoroutineExceptionHandler { _, error ->
        _state.update {
            it.copy(
                loading = false,
                searchBusy = false,
                error = error.message ?: "Something went wrong while updating tides",
            )
        }
    }

    init {
        refreshTides()
        startTicker()
    }

    fun setMenuOpen(open: Boolean) {
        _state.update { it.copy(menuOpen = open) }
    }

    fun openPicker() {
        _state.update { it.copy(menuOpen = false, pickerOpen = true, query = "", results = emptyList(), searchError = null) }
    }

    fun closePicker() {
        searchJob?.cancel()
        _state.update { it.copy(pickerOpen = false, query = "", results = emptyList(), searchBusy = false, searchError = null) }
    }

    fun setUnits(units: UnitSystem) {
        saveUnits(store, units)
        _state.update { it.copy(units = units) }
        refreshTides()
        onStationContextChanged()
    }

    fun setBackendUrl(url: String) {
        saveBackendUrl(store, url)
        _state.update { it.copy(backendUrl = url.trim().trimEnd('/')) }
        refreshTides()
        onStationContextChanged()
    }

    fun selectLocation(location: SavedLocation) {
        saveLocation(store, location)
        val recents = rememberLocation(store, location)
        _state.update {
            it.copy(
                location = location,
                recents = recents,
                pickerOpen = false,
                query = "",
                results = emptyList(),
                searchBusy = false,
                searchError = null,
            )
        }
        refreshTides()
        onStationContextChanged()
    }

    fun onQueryChange(query: String) {
        _state.update { it.copy(query = query, searchError = null) }
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _state.update { it.copy(results = emptyList(), searchBusy = false) }
            return
        }
        val requestId = ++searchRequestId
        searchJob = viewModelScope.launch(crashGuard) {
            delay(280)
            _state.update { it.copy(searchBusy = true) }
            try {
                val results = withContext(Dispatchers.IO) { repository.search(trimmed) }
                if (requestId == searchRequestId) {
                    _state.update { it.copy(results = results, searchBusy = false) }
                }
            } catch (error: Exception) {
                if (requestId == searchRequestId) {
                    _state.update {
                        it.copy(
                            searchBusy = false,
                            searchError = error.message ?: "Search failed",
                            results = emptyList(),
                        )
                    }
                }
            }
        }
    }

    fun submitSearch() {
        val trimmed = _state.value.query.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch(crashGuard) {
            _state.update { it.copy(searchBusy = true, searchError = null) }
            try {
                val current = _state.value.results
                val list = if (current.isEmpty()) {
                    withContext(Dispatchers.IO) { repository.search(trimmed) }
                } else {
                    current
                }
                val first = list.firstOrNull()
                if (first == null) {
                    _state.update { it.copy(searchBusy = false, searchError = "No matching coastal places found") }
                } else {
                    selectLocation(first.toSaved())
                }
            } catch (error: Exception) {
                _state.update { it.copy(searchBusy = false, searchError = error.message ?: "Search failed") }
            }
        }
    }

    fun useCoordinates(latitude: Double, longitude: Double) {
        viewModelScope.launch(crashGuard) {
            _state.update { it.copy(searchBusy = true, searchError = null) }
            val place = try {
                withContext(Dispatchers.IO) { repository.reverse(latitude, longitude) }
            } catch (_: Exception) {
                null
            }
            if (place != null) {
                selectLocation(
                    SavedLocation(
                        name = place.name,
                        label = place.label,
                        latitude = latitude,
                        longitude = longitude,
                    ),
                )
            } else {
                selectLocation(
                    SavedLocation(
                        name = "My location",
                        label = "%.4f, %.4f".format(java.util.Locale.US, latitude, longitude),
                        latitude = latitude,
                        longitude = longitude,
                    ),
                )
            }
        }
    }

    fun setSearchError(message: String) {
        _state.update { it.copy(searchBusy = false, searchError = message) }
    }

    fun refreshTides() {
        val snapshot = _state.value
        val requestId = ++tideRequestId
        viewModelScope.launch(crashGuard) {
            _state.update { it.copy(loading = it.tides == null, error = null) }
            try {
                val prediction = withContext(Dispatchers.Default) {
                    repository.predict(snapshot.location.latitude, snapshot.location.longitude, snapshot.units)
                }
                if (requestId == tideRequestId) {
                    _state.update { it.copy(tides = prediction, loading = false, error = null) }
                }
            } catch (error: Exception) {
                if (requestId == tideRequestId) {
                    _state.update {
                        it.copy(
                            loading = false,
                            error = error.message ?: "Unable to load tide predictions",
                        )
                    }
                }
            }
        }
    }

    private fun startTicker() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch(crashGuard) {
            while (isActive) {
                delay(60_000)
                refreshTides()
            }
        }
    }

    companion object {
        fun factory(
            store: KeyValueStore,
            repository: TideRepository,
            onStationContextChanged: () -> Unit = {},
        ): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return TidelyViewModel(store, repository, onStationContextChanged) as T
                }
            }
        }
    }
}
