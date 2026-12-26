package com.tidely.app.data

import com.tidely.app.geo.formatCoordinates
import com.tidely.app.geo.parseCoordinates
import com.tidely.app.model.GeocodeResult
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

const val TIDELY_USER_AGENT = "Tidely/1.0 (ocean tide app; nominatim usage)"

fun interface HttpFetcher {
    fun get(url: String, headers: Map<String, String>): String
}

@Serializable
private data class OpenMeteoResponse(val results: List<OpenMeteoPlace>? = null)

@Serializable
private data class OpenMeteoPlace(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val timezone: String? = null,
    val country: String? = null,
    val admin1: String? = null,
)

@Serializable
private data class NominatimResult(
    val name: String? = null,
    @kotlinx.serialization.SerialName("display_name") val displayName: String,
    val lat: String,
    val lon: String,
    val address: NominatimAddress? = null,
)

@Serializable
private data class NominatimAddress(
    val country: String? = null,
)

class Geocoder(
    private val database: StationDatabase,
    private val fetcher: HttpFetcher,
    private val openMeteoBase: String = "https://geocoding-api.open-meteo.com/v1/search",
    private val nominatimBase: String = "https://nominatim.openstreetmap.org",
    private val sleeper: (Long) -> Unit = { Thread.sleep(it) },
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val cache = LinkedHashMap<String, Pair<Long, List<GeocodeResult>>>()
    private var lastNominatim = 0L
    private val cacheTtlMs = 24L * 60L * 60L * 1000L

    fun geocode(query: String): List<GeocodeResult> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            throw IllegalArgumentException("Search query is required")
        }
        val key = cacheKey(trimmed)
        cached(key)?.let { return it }

        parseCoordinates(trimmed)?.let { coordinates ->
            val label = formatCoordinates(coordinates.latitude, coordinates.longitude)
            val result = listOf(
                GeocodeResult(
                    name = label,
                    label = label,
                    latitude = coordinates.latitude,
                    longitude = coordinates.longitude,
                    source = "coordinates",
                ),
            )
            store(key, result)
            return result
        }

        val collected = mutableListOf<GeocodeResult>()
        val errors = mutableListOf<String>()
        try {
            collected += searchOpenMeteo(trimmed)
        } catch (error: Exception) {
            errors += error.message ?: error.toString()
        }
        if (collected.size < 3) {
            try {
                collected += searchNominatim(trimmed)
            } catch (error: Exception) {
                errors += error.message ?: error.toString()
            }
        }
        collected += searchTideStations(trimmed)
        val results = uniqueResults(collected)
        if (results.isEmpty() && errors.isNotEmpty()) {
            throw IllegalStateException(errors.first())
        }
        store(key, results)
        return results
    }

    fun reverse(latitude: Double, longitude: Double): GeocodeResult {
        val key = cacheKey("rev:${"%.4f".format(java.util.Locale.US, latitude)},${"%.4f".format(java.util.Locale.US, longitude)}")
        cached(key)?.firstOrNull()?.let { return it }
        return try {
            val result = reverseNominatim(latitude, longitude)
            store(key, listOf(result))
            result
        } catch (_: Exception) {
            GeocodeResult(
                name = formatCoordinates(latitude, longitude),
                label = formatCoordinates(latitude, longitude),
                latitude = latitude,
                longitude = longitude,
                source = "coordinates",
            )
        }
    }

    private fun searchOpenMeteo(query: String): List<GeocodeResult> {
        val url = "$openMeteoBase?name=${encode(query)}&count=8&language=en&format=json"
        val data = json.decodeFromString<OpenMeteoResponse>(fetch(url))
        return data.results.orEmpty().map { result ->
            val parts = listOfNotNull(result.name, result.admin1, result.country)
            GeocodeResult(
                name = result.name,
                label = parts.joinToString(", "),
                latitude = result.latitude,
                longitude = result.longitude,
                timezone = result.timezone,
                country = result.country,
                source = "open-meteo",
            )
        }
    }

    private fun searchNominatim(query: String): List<GeocodeResult> {
        waitForNominatim()
        val url = "$nominatimBase/search?q=${encode(query)}&format=jsonv2&addressdetails=1&limit=6"
        val data = json.decodeFromString<List<NominatimResult>>(fetch(url))
        return data.map { result ->
            GeocodeResult(
                name = result.name ?: result.displayName.substringBefore(","),
                label = result.displayName,
                latitude = result.lat.toDoubleOrNull() ?: 0.0,
                longitude = result.lon.toDoubleOrNull() ?: 0.0,
                country = result.address?.country,
                source = "nominatim",
            )
        }
    }

    private fun reverseNominatim(latitude: Double, longitude: Double): GeocodeResult {
        waitForNominatim()
        val url = "$nominatimBase/reverse?lat=$latitude&lon=$longitude&format=jsonv2&zoom=12"
        val data = json.decodeFromString<NominatimResult>(fetch(url))
        return GeocodeResult(
            name = data.name ?: data.displayName.substringBefore(",").ifBlank { formatCoordinates(latitude, longitude) },
            label = data.displayName,
            latitude = latitude,
            longitude = longitude,
            country = data.address?.country,
            source = "nominatim",
        )
    }

    private fun searchTideStations(query: String): List<GeocodeResult> {
        return database.search(query, 5).map { station ->
            GeocodeResult(
                name = station.name,
                label = listOfNotNull(station.name, station.region, station.country).joinToString(", "),
                latitude = station.latitude,
                longitude = station.longitude,
                timezone = station.timezone,
                country = station.country,
                source = "tide-station",
            )
        }
    }

    private fun fetch(url: String): String {
        return fetcher.get(
            url,
            mapOf(
                "Accept" to "application/json",
                "User-Agent" to TIDELY_USER_AGENT,
            ),
        )
    }

    private fun waitForNominatim() {
        val elapsed = clock() - lastNominatim
        if (elapsed < 1100) {
            sleeper(1100 - elapsed)
        }
        lastNominatim = clock()
    }

    private fun cacheKey(query: String) = query.trim().lowercase()

    private fun cached(key: String): List<GeocodeResult>? {
        val entry = cache[key] ?: return null
        if (clock() - entry.first > cacheTtlMs) {
            cache.remove(key)
            return null
        }
        return entry.second
    }

    private fun store(key: String, value: List<GeocodeResult>) {
        if (cache.size >= 500 && !cache.containsKey(key)) {
            val oldest = cache.keys.firstOrNull()
            if (oldest != null) cache.remove(oldest)
        }
        cache[key] = clock() to value
    }
}

fun uniqueResults(results: List<GeocodeResult>): List<GeocodeResult> {
    val seen = mutableSetOf<String>()
    val unique = mutableListOf<GeocodeResult>()
    for (result in results) {
        val key = "%.3f,%.3f".format(java.util.Locale.US, result.latitude, result.longitude)
        if (seen.add(key)) {
            unique += result
        }
        if (unique.size == 8) break
    }
    return unique
}

fun encode(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20")
