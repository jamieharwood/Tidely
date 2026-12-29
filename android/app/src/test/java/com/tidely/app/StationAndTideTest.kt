package com.tidely.app

import com.tidely.app.geo.assertCoordinates
import com.tidely.app.model.TideTrend
import com.tidely.app.model.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class StationAndTideTest {
    private val now = Instant.parse("2026-06-15T12:00:00Z")

    @Test
    fun loadsStationsAndFindsWhitstableGauge() {
        assertTrue(TestData.database.stations.size > 1000)
        val nearest = TestData.database.nearest(51.3606, 1.0257)!!
        assertEquals("ticon/herne_bay-hby-gbr-cco", nearest.first.id)
        assertTrue(nearest.second > 0.0)
        assertTrue(nearest.second < 40.0)
    }

    @Test
    fun searchesStationsByNameAndAlias() {
        val byName = TestData.database.search("Herne Bay", 5)
        assertTrue(byName.any { it.name.contains("Herne", ignoreCase = true) })
        val byAlias = TestData.database.search("herne bay", 5)
        assertTrue(byAlias.isNotEmpty())
        assertTrue(TestData.database.search("", 5).isEmpty())
    }

    @Test
    fun whitstablePredictionMatchesReference() {
        val result = TestData.engine.predictTides(51.3606, 1.0257, UnitSystem.Metric, now)
        assertEquals("ticon/herne_bay-hby-gbr-cco", result.station.id)
        assertEquals("Europe/London", result.timezone)
        assertEquals("m", result.units)
        assertTrue(result.timeline.size > 200)
        assertEquals("2026-06-14T12:00:00.000Z", result.timeline.first().time)
        assertEquals(5.126, result.now.height, 0.05)
        assertEquals(4.329, result.timeline[10].height, 0.05)
        assertTrue(result.extremes.size >= 6)
        assertTrue(result.nextHigh != null)
        assertTrue(result.nextLow != null)
        assertEquals(TideTrend.Rising, result.now.trend)
        assertEquals(6.7, result.station.distanceKm, 0.2)
    }

    @Test
    fun imperialConversion() {
        val metric = TestData.engine.predictTides(51.3606, 1.0257, UnitSystem.Metric, now)
        val imperial = TestData.engine.predictTides(51.3606, 1.0257, UnitSystem.Imperial, now)
        assertEquals("ft", imperial.units)
        assertEquals(3.28084, imperial.now.height / metric.now.height, 0.01)
    }

    @Test
    fun sydneyStation() {
        val result = TestData.engine.predictTides(-33.8688, 151.2093, UnitSystem.Metric, now)
        assertEquals("Australia/Sydney", result.timezone)
        assertTrue(result.station.distanceKm < 30.0)
        assertEquals("ticon/sydney_fort_denison-60370-aus-bom", result.station.id)
        assertEquals(1.766, result.now.height, 0.05)
        assertEquals(TideTrend.Falling, result.now.trend)
    }

    @Test
    fun rejectsInvalidCoordinates() {
        try {
            TestData.engine.predictTides(120.0, 0.0, UnitSystem.Metric, now)
            throw AssertionError("expected invalid latitude")
        } catch (error: IllegalArgumentException) {
            assertTrue(error.message!!.lowercase().contains("latitude"))
        }
        try {
            assertCoordinates(0.0, 200.0)
            throw AssertionError("expected invalid longitude")
        } catch (error: IllegalArgumentException) {
            assertTrue(error.message!!.lowercase().contains("longitude"))
        }
    }
}
