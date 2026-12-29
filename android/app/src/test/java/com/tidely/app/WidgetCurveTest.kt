package com.tidely.app

import com.tidely.app.format.parseTimeMs
import com.tidely.app.model.ExtremeType
import com.tidely.app.model.UnitSystem
import com.tidely.app.widget.WidgetLayoutKind
import com.tidely.app.widget.extremesInWindow
import com.tidely.app.widget.nextExtremesAfter
import com.tidely.app.widget.nowMarkerFraction
import com.tidely.app.widget.widgetCurveWindow
import com.tidely.app.widget.widgetLayoutKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class WidgetCurveTest {
    private val now = Instant.parse("2026-06-15T12:00:00Z")
    private val nowMs = now.toEpochMilli()

    @Test
    fun nextExtremesAreTheFirstHighAndLowAfterNow() {
        val prediction = TestData.engine.predictTides(51.3606, 1.0257, UnitSystem.Metric, now)
        val next = nextExtremesAfter(prediction.extremes, nowMs)
        assertNotNull(next.nextHigh)
        assertNotNull(next.nextLow)
        assertEquals(ExtremeType.High, next.nextHigh!!.kind)
        assertEquals(ExtremeType.Low, next.nextLow!!.kind)
        assertTrue(parseTimeMs(next.nextHigh!!.time) > nowMs)
        assertTrue(parseTimeMs(next.nextLow!!.time) > nowMs)
        assertEquals(prediction.nextHigh!!.time, next.nextHigh!!.time)
        assertEquals(prediction.nextLow!!.time, next.nextLow!!.time)
        prediction.extremes.filter { parseTimeMs(it.time) > nowMs && it.kind == ExtremeType.High }
            .drop(1)
            .forEach { later ->
                assertTrue(parseTimeMs(later.time) > parseTimeMs(next.nextHigh!!.time))
            }
    }

    @Test
    fun compactWindowIncludesNextHighAndLow() {
        val prediction = TestData.engine.predictTides(51.3606, 1.0257, UnitSystem.Metric, now)
        val window = widgetCurveWindow(prediction, nowMs, WidgetLayoutKind.Compact)
        val next = nextExtremesAfter(prediction.extremes, nowMs)
        assertTrue(window.points.size > 8)
        assertTrue(window.startMs < nowMs)
        assertTrue(window.endMs > nowMs)
        assertTrue(parseTimeMs(next.nextHigh!!.time) in window.startMs..window.endMs)
        assertTrue(parseTimeMs(next.nextLow!!.time) in window.startMs..window.endMs)
        val fraction = nowMarkerFraction(window, nowMs)
        assertTrue(fraction > 0.05f)
        assertTrue(fraction < 0.45f)
        window.points.zipWithNext().forEach { (a, b) ->
            assertTrue(parseTimeMs(b.time) >= parseTimeMs(a.time))
        }
    }

    @Test
    fun largeWindowCoversAboutTwentyFourHours() {
        val prediction = TestData.engine.predictTides(51.3606, 1.0257, UnitSystem.Metric, now)
        val window = widgetCurveWindow(prediction, nowMs, WidgetLayoutKind.Large)
        val hours = (window.endMs - window.startMs) / 3_600_000.0
        assertEquals(24.0, hours, 0.05)
        assertTrue(nowMs in window.startMs..window.endMs)
        val labelled = extremesInWindow(prediction.extremes, window)
        assertTrue(labelled.size >= 3)
        val fraction = nowMarkerFraction(window, nowMs)
        assertEquals(4.0 / 24.0, fraction.toDouble(), 0.02)
    }

    @Test
    fun layoutKindFollowsWidgetSize() {
        assertEquals(WidgetLayoutKind.Compact, widgetLayoutKind(240f, 80f))
        assertEquals(WidgetLayoutKind.Medium, widgetLayoutKind(280f, 150f))
        assertEquals(WidgetLayoutKind.Large, widgetLayoutKind(340f, 220f))
    }
}
