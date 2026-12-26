package com.tidely.app.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class UnitSystem {
    Metric,
    Imperial;

    fun asStorage(): String = when (this) {
        Metric -> "metric"
        Imperial -> "imperial"
    }

    fun tideUnit(): String = when (this) {
        Metric -> "m"
        Imperial -> "ft"
    }

    companion object {
        fun parse(value: String?): UnitSystem = when (value) {
            "imperial", "ft" -> Imperial
            else -> Metric
        }
    }
}

@Serializable
enum class TideTrend {
    @SerialName("rising") Rising,
    @SerialName("falling") Falling,
}

@Serializable
enum class ExtremeType {
    @SerialName("high") High,
    @SerialName("low") Low,
}

@Serializable
data class SavedLocation(
    val name: String,
    val label: String,
    val latitude: Double,
    val longitude: Double,
)

fun defaultLocation(): SavedLocation = SavedLocation(
    name = "Whitstable",
    label = "Whitstable, Kent, United Kingdom",
    latitude = 51.3606,
    longitude = 1.0257,
)

@Serializable
data class GeocodeResult(
    val name: String,
    val label: String,
    val latitude: Double,
    val longitude: Double,
    val timezone: String? = null,
    val country: String? = null,
    val source: String,
)

fun GeocodeResult.toSaved(): SavedLocation = SavedLocation(
    name = name,
    label = label,
    latitude = latitude,
    longitude = longitude,
)

@Serializable
data class TidePoint(
    val time: String,
    val height: Double,
)

@Serializable
data class TideExtreme(
    val time: String,
    val height: Double,
    @SerialName("type") val kind: ExtremeType,
)

@Serializable
data class TideStationInfo(
    val id: String,
    val name: String,
    val locality: String? = null,
    val region: String? = null,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val distanceKm: Double,
    @SerialName("type") val stationType: String,
    val datum: String,
    val source: String,
    val sourceUrl: String? = null,
    val attribution: String,
    val timezone: String,
)

@Serializable
data class LocationOut(
    val latitude: Double,
    val longitude: Double,
)

@Serializable
data class WindowOut(
    val start: String,
    val end: String,
)

@Serializable
data class NowOut(
    val time: String,
    val height: Double,
    val trend: TideTrend,
)

@Serializable
data class TidePrediction(
    val location: LocationOut,
    val timezone: String,
    val units: String,
    val window: WindowOut,
    val station: TideStationInfo,
    val now: NowOut,
    val nextHigh: TideExtreme? = null,
    val nextLow: TideExtreme? = null,
    val extremes: List<TideExtreme>,
    val timeline: List<TidePoint>,
    val disclaimer: String,
)

data class HarmonicConstituent(
    val name: String,
    val amplitude: Double,
    val phase: Double,
)

data class ExtremeOffsets(
    val heightHigh: Double? = null,
    val heightLow: Double? = null,
    val heightFixed: Boolean = false,
    val timeHigh: Double? = null,
    val timeLow: Double? = null,
)
