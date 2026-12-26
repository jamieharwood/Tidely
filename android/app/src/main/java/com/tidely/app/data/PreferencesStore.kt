package com.tidely.app.data

import com.tidely.app.model.SavedLocation
import com.tidely.app.model.UnitSystem
import com.tidely.app.model.defaultLocation
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

const val LOCATION_KEY = "tidely.location"
const val RECENTS_KEY = "tidely.recents"
const val UNITS_KEY = "tidely.units"
const val BACKEND_KEY = "tidely.backend"
const val MAX_RECENTS = 8

interface KeyValueStore {
    fun get(key: String): String?
    fun set(key: String, value: String)
}

class MemoryStore : KeyValueStore {
    private val values = mutableMapOf<String, String>()
    override fun get(key: String): String? = values[key]
    override fun set(key: String, value: String) {
        values[key] = value
    }
}

private val prefsJson = Json { ignoreUnknownKeys = true }

fun isLocation(location: SavedLocation): Boolean {
    return location.name.isNotEmpty() || location.latitude.isFinite()
}

fun loadLocation(store: KeyValueStore): SavedLocation {
    val raw = store.get(LOCATION_KEY) ?: return defaultLocation()
    return try {
        prefsJson.decodeFromString<SavedLocation>(raw).takeIf(::isLocation) ?: defaultLocation()
    } catch (_: Exception) {
        defaultLocation()
    }
}

fun saveLocation(store: KeyValueStore, location: SavedLocation) {
    store.set(LOCATION_KEY, prefsJson.encodeToString(location))
}

fun loadRecents(store: KeyValueStore): List<SavedLocation> {
    val raw = store.get(RECENTS_KEY) ?: return emptyList()
    return try {
        prefsJson.decodeFromString<List<SavedLocation>>(raw).filter(::isLocation).take(MAX_RECENTS)
    } catch (_: Exception) {
        emptyList()
    }
}

fun rememberLocation(store: KeyValueStore, location: SavedLocation): List<SavedLocation> {
    val next = mutableListOf(location)
    next += loadRecents(store).filter { item ->
        !("%.4f".format(java.util.Locale.US, item.latitude) == "%.4f".format(java.util.Locale.US, location.latitude) &&
            "%.4f".format(java.util.Locale.US, item.longitude) == "%.4f".format(java.util.Locale.US, location.longitude))
    }
    val trimmed = next.take(MAX_RECENTS)
    store.set(RECENTS_KEY, prefsJson.encodeToString(trimmed))
    return trimmed
}

fun loadUnits(store: KeyValueStore): UnitSystem = UnitSystem.parse(store.get(UNITS_KEY))

fun saveUnits(store: KeyValueStore, units: UnitSystem) {
    store.set(UNITS_KEY, units.asStorage())
}

fun loadBackendUrl(store: KeyValueStore): String = store.get(BACKEND_KEY).orEmpty().trim().trimEnd('/')

fun saveBackendUrl(store: KeyValueStore, url: String) {
    store.set(BACKEND_KEY, url.trim().trimEnd('/'))
}
