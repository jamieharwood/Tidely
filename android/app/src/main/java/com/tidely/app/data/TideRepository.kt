package com.tidely.app.data

import com.tidely.app.model.GeocodeResult
import com.tidely.app.model.TidePrediction
import com.tidely.app.model.UnitSystem
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.Instant

@Serializable
private data class ErrorBody(val error: String? = null)

@Serializable
private data class GeocodeBody(val results: List<GeocodeResult> = emptyList())

@Serializable
private data class ReverseBody(val result: GeocodeResult)

class TideRepository(
    private val engine: TideEngine,
    private val geocoder: Geocoder,
    private val fetcher: HttpFetcher,
    private val backendUrl: () -> String,
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun predict(
        latitude: Double,
        longitude: Double,
        units: UnitSystem,
        now: Instant = Instant.now(),
    ): TidePrediction {
        val backend = backendUrl().trim().trimEnd('/')
        if (backend.isNotEmpty()) {
            return try {
                fetchBackendTides(backend, latitude, longitude, units)
            } catch (_: Exception) {
                engine.predictTides(latitude, longitude, units, now)
            }
        }
        return engine.predictTides(latitude, longitude, units, now)
    }

    fun search(query: String): List<GeocodeResult> {
        val backend = backendUrl().trim().trimEnd('/')
        if (backend.isNotEmpty()) {
            return try {
                val encoded = URLEncoder.encode(query, StandardCharsets.UTF_8)
                val body = fetcher.get("$backend/api/geocode?q=$encoded", emptyMap())
                json.decodeFromString<GeocodeBody>(body).results
            } catch (_: Exception) {
                geocoder.geocode(query)
            }
        }
        return geocoder.geocode(query)
    }

    fun reverse(latitude: Double, longitude: Double): GeocodeResult {
        val backend = backendUrl().trim().trimEnd('/')
        if (backend.isNotEmpty()) {
            return try {
                val body = fetcher.get("$backend/api/reverse?lat=$latitude&lon=$longitude", emptyMap())
                json.decodeFromString<ReverseBody>(body).result
            } catch (_: Exception) {
                geocoder.reverse(latitude, longitude)
            }
        }
        return geocoder.reverse(latitude, longitude)
    }

    private fun fetchBackendTides(
        backend: String,
        latitude: Double,
        longitude: Double,
        units: UnitSystem,
    ): TidePrediction {
        val url = "$backend/api/tides?lat=$latitude&lon=$longitude&units=${units.asStorage()}"
        val body = fetcher.get(url, emptyMap())
        return try {
            json.decodeFromString<TidePrediction>(body)
        } catch (error: Exception) {
            val message = try {
                json.decodeFromString<ErrorBody>(body).error
            } catch (_: Exception) {
                null
            }
            throw IllegalStateException(message ?: error.message ?: "Unable to load tides")
        }
    }
}
