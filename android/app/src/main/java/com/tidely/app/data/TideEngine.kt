package com.tidely.app.data

import com.tidely.app.format.isoFromMs
import com.tidely.app.geo.assertCoordinates
import com.tidely.app.model.ExtremeType
import com.tidely.app.model.LocationOut
import com.tidely.app.model.NowOut
import com.tidely.app.model.TideExtreme
import com.tidely.app.model.TidePoint
import com.tidely.app.model.TidePrediction
import com.tidely.app.model.TideStationInfo
import com.tidely.app.model.TideTrend
import com.tidely.app.model.UnitSystem
import com.tidely.app.model.WindowOut
import com.tidely.app.predictor.ConstituentCatalog
import com.tidely.app.predictor.predict
import com.tidely.app.predictor.waterLevelAt
import java.time.Instant
import kotlin.math.roundToInt

private const val PAST_MS = 24L * 60L * 60L * 1000L
private const val FUTURE_MS = 72L * 60L * 60L * 1000L
private const val TIMELINE_FIDELITY_SECONDS = 300L
private const val TREND_LOOKAHEAD_MS = 10L * 60L * 1000L
private const val FEET_PER_METER = 3.2808399
const val TIDE_DISCLAIMER =
    "Astronomical tide predictions from harmonic constituents. Not for navigation. Local weather, surge, and river flow can change actual water levels."

class TideEngine(
    private val database: StationDatabase,
    private val catalog: ConstituentCatalog,
) {
    fun predictTides(
        latitude: Double,
        longitude: Double,
        units: UnitSystem,
        now: Instant = Instant.now(),
        timezoneOverride: String? = null,
    ): TidePrediction {
        assertCoordinates(latitude, longitude)
        val nearest = database.nearest(latitude, longitude)
            ?: throw IllegalStateException("No tide station found for this location")
        val station = nearest.first
        val distanceKm = nearest.second

        val start = now.minusMillis(PAST_MS)
        val end = now.plusMillis(FUTURE_MS)
        val offset = station.datumOffset()
        val harmonics = station.harmonics()
        val offsets = station.extremeOffsets()

        val (timelineRaw, _) = predict(
            harmonics,
            offset,
            start,
            end,
            TIMELINE_FIDELITY_SECONDS,
            offsets,
            catalog,
        )
        val (_, extremesRaw) = predict(harmonics, offset, start, end, 600, offsets, catalog)
        val current = waterLevelAt(harmonics, offset, now, offsets, catalog)
        val later = waterLevelAt(harmonics, offset, now.plusMillis(TREND_LOOKAHEAD_MS), offsets, catalog)

        val timeline = timelineRaw.map { point ->
            TidePoint(
                time = toIso(point.time),
                height = roundHeight(convertUnits(point.level, units)),
            )
        }
        val extremes = extremesRaw.map { event ->
            TideExtreme(
                time = toIso(event.time),
                height = roundHeight(convertUnits(event.level, units)),
                kind = if (event.high) ExtremeType.High else ExtremeType.Low,
            )
        }
        val upcoming = extremes.filter { Instant.parse(it.time).toEpochMilli() > now.toEpochMilli() }
        val nextHigh = upcoming.firstOrNull { it.kind == ExtremeType.High }
        val nextLow = upcoming.firstOrNull { it.kind == ExtremeType.Low }
        val currentU = convertUnits(current, units)
        val laterU = convertUnits(later, units)
        val defaultDatum = station.chartDatum?.takeIf { station.datums.containsKey(it) }

        return TidePrediction(
            location = LocationOut(latitude, longitude),
            timezone = timezoneOverride?.takeIf { it.isNotBlank() }
                ?: station.timezone.ifBlank { "UTC" },
            units = units.tideUnit(),
            window = WindowOut(start = toIso(start), end = toIso(end)),
            station = TideStationInfo(
                id = station.id,
                name = station.name,
                locality = station.locality,
                region = station.region,
                country = station.country,
                latitude = station.latitude,
                longitude = station.longitude,
                distanceKm = (distanceKm * 10.0).roundToInt() / 10.0,
                stationType = station.stationType,
                datum = stationDatum(station, defaultDatum),
                source = station.source.name,
                sourceUrl = station.source.url,
                attribution = station.attribution,
                timezone = station.timezone,
            ),
            now = NowOut(
                time = toIso(now),
                height = roundHeight(currentU),
                trend = if (laterU >= currentU) TideTrend.Rising else TideTrend.Falling,
            ),
            nextHigh = nextHigh,
            nextLow = nextLow,
            extremes = extremes,
            timeline = timeline,
            disclaimer = TIDE_DISCLAIMER,
        )
    }
}

private fun roundHeight(value: Double): Double = (value * 1000.0).roundToInt() / 1000.0

private fun toIso(time: Instant): String = isoFromMs(time.toEpochMilli())

private fun convertUnits(level: Double, units: UnitSystem): Double = when (units) {
    UnitSystem.Imperial -> level * FEET_PER_METER
    UnitSystem.Metric -> level
}

private fun stationDatum(station: Station, timelineDatum: String?): String {
    return timelineDatum
        ?: station.chartDatum
        ?: station.datums.keys.firstOrNull()
        ?: "station datum"
}
