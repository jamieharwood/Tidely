package com.tidely.app

import com.tidely.app.format.addLocalDateKey
import com.tidely.app.format.formatDistance
import com.tidely.app.format.formatHeight
import com.tidely.app.format.formatPageTitle
import com.tidely.app.format.formatTime
import com.tidely.app.format.isoFromMs
import com.tidely.app.format.localDateKey
import com.tidely.app.format.parseTimeMs
import com.tidely.app.geo.formatCoordinates
import com.tidely.app.geo.parseCoordinates
import com.tidely.app.model.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormatAndCoordsTest {
    @Test
    fun pageTitleIncludesLocation() {
        assertEquals("Tidely @ Whitstable", formatPageTitle("Whitstable"))
        assertEquals("Tidely @ Brighton", formatPageTitle("Brighton"))
    }

    @Test
    fun pageTitleTrimsAndFallsBack() {
        assertEquals("Tidely @ Lyme Regis", formatPageTitle("  Lyme Regis  "))
        assertEquals("Tidely", formatPageTitle(null))
        assertEquals("Tidely", formatPageTitle(""))
        assertEquals("Tidely", formatPageTitle("   "))
    }

    @Test
    fun heightAndDistanceFormatting() {
        assertEquals("2.77 m", formatHeight(2.766, "m"))
        assertEquals("9.1 ft", formatHeight(9.1, "ft"))
        assertEquals("6.7 km", formatDistance(6.673, UnitSystem.Metric))
        assertEquals("6.2 mi", formatDistance(10.0, UnitSystem.Imperial))
    }

    @Test
    fun dateKeyAddition() {
        assertEquals("2026-06-15", addLocalDateKey("2026-06-15", 0))
        assertEquals("2026-06-18", addLocalDateKey("2026-06-15", 3))
        assertEquals("2027-01-02", addLocalDateKey("2026-12-30", 3))
    }

    @Test
    fun timezoneFormattingUsesLocationZone() {
        val iso = "2026-06-15T12:00:00.000Z"
        assertEquals("13:00", formatTime(iso, "Europe/London"))
        assertEquals("22:00", formatTime(iso, "Australia/Sydney"))
        assertEquals("2026-06-15", localDateKey(iso, "Europe/London"))
        assertEquals(iso, isoFromMs(parseTimeMs(iso)))
    }

    @Test
    fun parsesCoordinates() {
        assertEquals(51.3606, parseCoordinates("51.3606, 1.0257")!!.latitude, 0.0)
        assertEquals(1.0257, parseCoordinates("51.3606 1.0257")!!.longitude, 0.0)
        assertEquals(-33.8688, parseCoordinates("-33.8688, 151.2093")!!.latitude, 0.0)
        assertEquals(-122.4194, parseCoordinates("37.7749, -122.4194")!!.longitude, 0.0)
    }

    @Test
    fun rejectsInvalidCoordinatesAndPlaceNames() {
        assertNull(parseCoordinates("91, 0"))
        assertNull(parseCoordinates("0, 181"))
        assertNull(parseCoordinates("Whitstable"))
        assertNull(parseCoordinates("Herne Bay harbour"))
    }

    @Test
    fun formatsCoordinates() {
        assertEquals("51.3606°N, 1.0257°E", formatCoordinates(51.3606, 1.0257))
    }
}
