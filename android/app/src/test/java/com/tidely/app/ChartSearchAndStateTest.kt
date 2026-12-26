package com.tidely.app

import com.tidely.app.chart.buildChartLayout
import com.tidely.app.chart.interpolate
import com.tidely.app.chart.scheduleDays
import com.tidely.app.chart.scrubTimeForX
import com.tidely.app.data.Geocoder
import com.tidely.app.data.MemoryStore
import com.tidely.app.data.loadLocation
import com.tidely.app.data.loadRecents
import com.tidely.app.data.loadUnits
import com.tidely.app.data.rememberLocation
import com.tidely.app.data.saveLocation
import com.tidely.app.data.saveUnits
import com.tidely.app.data.uniqueResults
import com.tidely.app.format.parseTimeMs
import com.tidely.app.model.GeocodeResult
import com.tidely.app.model.SavedLocation
import com.tidely.app.model.TidePoint
import com.tidely.app.model.UnitSystem
import com.tidely.app.model.defaultLocation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class ChartSearchAndStateTest {
    private val now = Instant.parse("2026-06-15T12:00:00Z")

    @Test
    fun interpolatesTideCurve() {
        val timeline = listOf(
            TidePoint("2026-06-15T12:00:00.000Z", 1.0),
            TidePoint("2026-06-15T12:10:00.000Z", 2.0),
        )
        val mid = interpolate(timeline, parseTimeMs("2026-06-15T12:05:00.000Z"))
        assertEquals(1.5, mid.height, 0.0001)
        assertEquals(1.0, interpolate(timeline, parseTimeMs("2026-06-15T11:00:00.000Z")).height, 0.0)
        assertEquals(2.0, interpolate(timeline, parseTimeMs("2026-06-15T13:00:00.000Z")).height, 0.0)
    }

    @Test
    fun chartScrubMapsXToWindow() {
        val tides = TestData.engine.predictTides(51.3606, 1.0257, UnitSystem.Metric, now)
        val layout = buildChartLayout(tides, 360f, 280f, 1f)
        val start = scrubTimeForX(layout, layout.padLeft)
        val end = scrubTimeForX(layout, layout.width - layout.padRight)
        assertEquals(layout.start, start)
        assertEquals(layout.end, end)
        assertTrue(layout.compact)
        val days = scheduleDays(tides)
        assertEquals(4, days.size)
        assertEquals("Today", days.first().label)
        assertTrue(days.any { it.events.isNotEmpty() })
    }

    @Test
    fun geocodesCoordinatesWithoutNetwork() {
        val geocoder = Geocoder(
            database = TestData.database,
            fetcher = { _, _ -> error("network should not be used") },
            sleeper = {},
        )
        val results = geocoder.geocode("51.3606, 1.0257")
        assertEquals(1, results.size)
        assertEquals(51.3606, results[0].latitude, 0.0001)
        assertEquals("coordinates", results[0].source)
    }

    @Test
    fun geocodeUsesOpenMeteoAndStationSearch() {
        val geocoder = Geocoder(
            database = TestData.database,
            fetcher = { url, _ ->
                if (url.contains("open-meteo") || url.contains("name=Whitstable")) {
                    """{"results":[{"name":"Whitstable","latitude":51.3607,"longitude":1.0257,"timezone":"Europe/London","country":"United Kingdom","admin1":"England"}]}"""
                } else {
                    "[]"
                }
            },
            openMeteoBase = "https://example.test/search",
            nominatimBase = "https://example.test/nominatim",
            sleeper = {},
        )
        val results = geocoder.geocode("Whitstable")
        assertTrue(results.isNotEmpty())
        assertEquals("Whitstable", results[0].name)
    }

    @Test
    fun uniqueResultsDedupesNearbyPlaces() {
        val results = uniqueResults(
            listOf(
                GeocodeResult("A", "A", 51.3606, 1.0257, source = "a"),
                GeocodeResult("B", "B", 51.36061, 1.02571, source = "b"),
                GeocodeResult("C", "C", 50.0, 1.0, source = "c"),
            ),
        )
        assertEquals(2, results.size)
    }

    @Test
    fun remembersLocationUnitsAndRecents() {
        val store = MemoryStore()
        assertEquals(defaultLocation(), loadLocation(store))
        assertEquals(UnitSystem.Metric, loadUnits(store))
        val whitstable = defaultLocation()
        val sydney = SavedLocation("Sydney", "Sydney, Australia", -33.8688, 151.2093)
        saveLocation(store, sydney)
        saveUnits(store, UnitSystem.Imperial)
        val recents = rememberLocation(store, sydney)
        rememberLocation(store, whitstable)
        assertEquals(sydney, loadLocation(store))
        assertEquals(UnitSystem.Imperial, loadUnits(store))
        assertEquals("Whitstable", loadRecents(store).first().name)
        assertEquals(2, loadRecents(store).size)
        assertEquals(1, recents.size)
    }
}
