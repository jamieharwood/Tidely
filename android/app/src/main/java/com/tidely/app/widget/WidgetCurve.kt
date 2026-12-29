package com.tidely.app.widget

import com.tidely.app.chart.interpolate
import com.tidely.app.format.parseTimeMsOrNull
import com.tidely.app.model.ExtremeType
import com.tidely.app.model.TideExtreme
import com.tidely.app.model.TidePoint
import com.tidely.app.model.TidePrediction

private const val HOUR_MS = 60L * 60L * 1000L
private const val MINUTE_MS = 60L * 1000L

enum class WidgetLayoutKind {
    Compact,
    Medium,
    Large,
}

data class WidgetCurveWindow(
    val startMs: Long,
    val endMs: Long,
    val points: List<TidePoint>,
)

data class NextExtremes(
    val nextHigh: TideExtreme?,
    val nextLow: TideExtreme?,
)

fun widgetLayoutKind(widthDp: Float, heightDp: Float): WidgetLayoutKind = when {
    heightDp < 120f -> WidgetLayoutKind.Compact
    widthDp >= 300f && heightDp >= 168f -> WidgetLayoutKind.Large
    else -> WidgetLayoutKind.Medium
}

fun nextExtremesAfter(extremes: List<TideExtreme>, nowMs: Long): NextExtremes {
    val upcoming = extremes.filter { event ->
        val time = parseTimeMsOrNull(event.time) ?: return@filter false
        time > nowMs
    }
    return NextExtremes(
        nextHigh = upcoming.firstOrNull { it.kind == ExtremeType.High },
        nextLow = upcoming.firstOrNull { it.kind == ExtremeType.Low },
    )
}

fun widgetCurveWindow(
    prediction: TidePrediction,
    nowMs: Long,
    kind: WidgetLayoutKind,
): WidgetCurveWindow {
    val predictionStart = parseTimeMsOrNull(prediction.window.start) ?: (nowMs - 24L * HOUR_MS)
    val predictionEnd = parseTimeMsOrNull(prediction.window.end) ?: (nowMs + 72L * HOUR_MS)
    val (rawStart, rawEnd) = when (kind) {
        WidgetLayoutKind.Compact -> compactWindow(prediction, nowMs)
        WidgetLayoutKind.Medium, WidgetLayoutKind.Large -> dayWindow(nowMs)
    }
    val start = rawStart.coerceAtLeast(predictionStart)
    val end = rawEnd.coerceAtMost(predictionEnd).coerceAtLeast(start + HOUR_MS)
    return WidgetCurveWindow(
        startMs = start,
        endMs = end,
        points = widgetCurvePoints(prediction.timeline, start, end),
    )
}

fun widgetCurvePoints(timeline: List<TidePoint>, startMs: Long, endMs: Long): List<TidePoint> {
    if (timeline.isEmpty()) {
        return emptyList()
    }
    val points = mutableListOf(interpolate(timeline, startMs))
    for (point in timeline) {
        val time = parseTimeMsOrNull(point.time) ?: continue
        if (time > startMs && time < endMs) {
            points += point
        }
    }
    val last = interpolate(timeline, endMs)
    if (points.last().time != last.time) {
        points += last
    }
    return points
}

fun nowMarkerFraction(window: WidgetCurveWindow, nowMs: Long): Float {
    val span = (window.endMs - window.startMs).coerceAtLeast(1L)
    return ((nowMs - window.startMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
}

fun extremesInWindow(extremes: List<TideExtreme>, window: WidgetCurveWindow): List<TideExtreme> {
    return extremes.filter { event ->
        val time = parseTimeMsOrNull(event.time) ?: return@filter false
        time in window.startMs..window.endMs
    }
}

private fun compactWindow(prediction: TidePrediction, nowMs: Long): Pair<Long, Long> {
    val next = nextExtremesAfter(prediction.extremes, nowMs)
    val laterExtreme = listOfNotNull(
        next.nextHigh?.time?.let(::parseTimeMsOrNull),
        next.nextLow?.time?.let(::parseTimeMsOrNull),
    ).maxOrNull() ?: (nowMs + 8L * HOUR_MS)
    val start = nowMs - 90L * MINUTE_MS
    var end = laterExtreme + 45L * MINUTE_MS
    if (end - start < 8L * HOUR_MS) {
        end = start + 8L * HOUR_MS
    }
    if (end - start > 16L * HOUR_MS) {
        end = start + 16L * HOUR_MS
    }
    return start to end
}

private fun dayWindow(nowMs: Long): Pair<Long, Long> {
    return (nowMs - 4L * HOUR_MS) to (nowMs + 20L * HOUR_MS)
}
