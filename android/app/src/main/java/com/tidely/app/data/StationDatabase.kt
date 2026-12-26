package com.tidely.app.data

import com.tidely.app.geo.haversineKm
import com.tidely.app.model.ExtremeOffsets
import com.tidely.app.model.HarmonicConstituent
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.util.zip.GZIPInputStream

@Serializable
data class SourceInfo(
    val name: String,
    val id: String = "",
    val url: String? = null,
)

@Serializable
data class HarmonicIn(
    val name: String,
    val amplitude: Double,
    val phase: Double,
)

@Serializable
data class HeightOffset(
    val high: Double? = null,
    val low: Double? = null,
    @SerialName("type") val kind: String? = null,
)

@Serializable
data class TimeOffset(
    val high: Double? = null,
    val low: Double? = null,
)

@Serializable
data class OffsetsIn(
    val height: HeightOffset? = null,
    val time: TimeOffset? = null,
)

@Serializable
data class Station(
    val id: String,
    val name: String,
    val continent: String = "",
    val country: String,
    val locality: String? = null,
    val region: String? = null,
    val timezone: String,
    val disclaimers: String = "",
    val latitude: Double,
    val longitude: Double,
    val source: SourceInfo,
    val datums: Map<String, Double> = emptyMap(),
    @SerialName("chart_datum") val chartDatum: String? = null,
    @SerialName("type") val stationType: String = "reference",
    @SerialName("harmonic_constituents") val harmonicConstituents: List<HarmonicIn> = emptyList(),
    val offsets: OffsetsIn? = null,
    val attribution: String = "",
    val aliases: List<String> = emptyList(),
) {
    fun harmonics(): List<HarmonicConstituent> = harmonicConstituents.map {
        HarmonicConstituent(it.name, it.amplitude, it.phase)
    }

    fun extremeOffsets(): ExtremeOffsets? {
        val offsets = offsets ?: return null
        return ExtremeOffsets(
            heightHigh = offsets.height?.high,
            heightLow = offsets.height?.low,
            heightFixed = offsets.height?.kind == "fixed",
            timeHigh = offsets.time?.high,
            timeLow = offsets.time?.low,
        )
    }

    fun datumOffset(): Double? {
        val defaultDatum = chartDatum?.takeIf { datums.containsKey(it) } ?: return null
        val datumOffset = datums[defaultDatum]
            ?: throw IllegalStateException("Station $id missing $defaultDatum datum.")
        val msl = datums["MSL"]
            ?: throw IllegalStateException("Station $id missing MSL datum, so predictions can't be given in $defaultDatum.")
        return msl - datumOffset
    }
}

class StationDatabase(val stations: List<Station>) {
    fun nearest(latitude: Double, longitude: Double): Pair<Station, Double>? {
        return stations
            .map { station -> station to haversineKm(latitude, longitude, station.latitude, station.longitude) }
            .minByOrNull { it.second }
    }

    fun search(query: String, maxResults: Int): List<Station> {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) return emptyList()
        return stations.mapNotNull { station ->
            val name = station.name.lowercase()
            val locality = station.locality.orEmpty().lowercase()
            val region = station.region.orEmpty().lowercase()
            val country = station.country.lowercase()
            val aliases = station.aliases.map { it.lowercase() }
            val score = when {
                name == needle -> 100
                name.startsWith(needle) -> 80
                name.contains(needle) -> 60
                aliases.any { it.contains(needle) } -> 50
                locality.contains(needle) -> 40
                region.contains(needle) || country.contains(needle) -> 20
                else -> return@mapNotNull null
            }
            score to station
        }
            .sortedWith(compareByDescending<Pair<Int, Station>> { it.first }.thenBy { it.second.name })
            .take(maxResults)
            .map { it.second }
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true; isLenient = true }

        fun loadGzip(stream: InputStream): StationDatabase {
            val text = GZIPInputStream(stream).bufferedReader().use { it.readText() }
            return StationDatabase(json.decodeFromString(text))
        }

        fun loadJson(text: String): StationDatabase = StationDatabase(json.decodeFromString(text))
    }
}
