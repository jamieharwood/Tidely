package com.tidely.app.widget

import com.tidely.app.format.stationDisplayName
import com.tidely.app.model.LocationOut
import com.tidely.app.model.NowOut
import com.tidely.app.model.SavedLocation
import com.tidely.app.model.TideExtreme
import com.tidely.app.model.TidePrediction
import com.tidely.app.model.TideStationInfo
import com.tidely.app.model.TideTrend
import com.tidely.app.model.WindowOut

data class TideWidgetSnapshot(
    val locationName: String,
    val stationName: String,
    val timezone: String,
    val units: String,
    val height: Double,
    val trend: TideTrend,
    val prediction: TidePrediction,
    val nextHigh: TideExtreme?,
    val nextLow: TideExtreme?,
    val error: String? = null,
) {
    companion object {
        fun from(location: SavedLocation, prediction: TidePrediction, nowMs: Long): TideWidgetSnapshot {
            val next = nextExtremesAfter(prediction.extremes, nowMs)
            return TideWidgetSnapshot(
                locationName = location.name,
                stationName = stationDisplayName(prediction.station.locality, prediction.station.name),
                timezone = prediction.timezone,
                units = prediction.units,
                height = prediction.now.height,
                trend = prediction.now.trend,
                prediction = prediction,
                nextHigh = next.nextHigh ?: prediction.nextHigh,
                nextLow = next.nextLow ?: prediction.nextLow,
            )
        }

        fun error(locationName: String, message: String): TideWidgetSnapshot {
            val empty = TidePrediction(
                location = LocationOut(0.0, 0.0),
                timezone = "UTC",
                units = "m",
                window = WindowOut("", ""),
                station = TideStationInfo(
                    id = "",
                    name = locationName,
                    country = "",
                    latitude = 0.0,
                    longitude = 0.0,
                    distanceKm = 0.0,
                    stationType = "",
                    datum = "",
                    source = "",
                    attribution = "",
                    timezone = "UTC",
                ),
                now = NowOut("", 0.0, TideTrend.Rising),
                extremes = emptyList(),
                timeline = emptyList(),
                disclaimer = "",
            )
            return TideWidgetSnapshot(
                locationName = locationName,
                stationName = locationName,
                timezone = "UTC",
                units = "m",
                height = 0.0,
                trend = TideTrend.Rising,
                prediction = empty,
                nextHigh = null,
                nextLow = null,
                error = message,
            )
        }
    }
}
