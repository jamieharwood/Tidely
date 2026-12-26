package com.tidely.app.chart

import com.tidely.app.format.isoFromMs
import com.tidely.app.format.localDateKey
import com.tidely.app.format.parseTimeMsOrNull
import com.tidely.app.model.TideExtreme
import com.tidely.app.model.TidePoint
import com.tidely.app.model.TidePrediction

fun interpolate(timeline: List<TidePoint>, time: Long): TidePoint {
    if (timeline.isEmpty()) {
        return TidePoint(isoFromMs(time), 0.0)
    }
    val firstTime = parseTimeMsOrNull(timeline.first().time) ?: return timeline.first()
    if (time <= firstTime) {
        return timeline.first()
    }
    val last = timeline.last()
    val lastTime = parseTimeMsOrNull(last.time) ?: return last
    if (time >= lastTime) {
        return last
    }
    var low = 0
    var high = timeline.lastIndex
    while (low < high - 1) {
        val mid = (low + high) / 2
        val midTime = parseTimeMsOrNull(timeline[mid].time) ?: break
        if (midTime <= time) {
            low = mid
        } else {
            high = mid
        }
    }
    val a = timeline[low]
    val b = timeline[high]
    val at = parseTimeMsOrNull(a.time) ?: return a
    val bt = parseTimeMsOrNull(b.time) ?: return b
    val ratio = if (bt == at) 0.0 else (time - at).toDouble() / (bt - at).toDouble()
    return TidePoint(
        time = isoFromMs(time),
        height = a.height + (b.height - a.height) * ratio,
    )
}

fun localMidnightTimes(start: Long, end: Long, timeZone: String): List<Long> {
    val marks = mutableListOf<Long>()
    var cursor = start
    var previous = localDateKey(isoFromMs(cursor), timeZone)
    while (cursor <= end) {
        cursor += 15L * 60L * 1000L
        val current = localDateKey(isoFromMs(cursor), timeZone)
        if (current != previous) {
            marks += cursor
            previous = current
        }
    }
    return marks.filter { mark ->
        mark > start + 30L * 60L * 1000L && mark < end - 30L * 60L * 1000L
    }
}

data class ChartLayout(
    val start: Long,
    val end: Long,
    val now: Long,
    val yMin: Double,
    val yMax: Double,
    val width: Float,
    val height: Float,
    val padTop: Float,
    val padRight: Float,
    val padBottom: Float,
    val padLeft: Float,
    val innerW: Float,
    val compact: Boolean,
    val midnights: List<Long>,
) {
    fun xFor(time: Long): Float {
        return padLeft + ((time - start).toFloat() / (end - start).toFloat()) * innerW
    }

    fun yFor(value: Double): Float {
        val innerH = height - padTop - padBottom
        return padTop + (((yMax - value) / (yMax - yMin)) * innerH).toFloat()
    }
}

fun buildChartLayout(tides: TidePrediction, width: Float): ChartLayout {
    val compact = width < 520f
    val height = if (compact) 280f else 360f
    val pad = if (compact) {
        floatArrayOf(28f, 10f, 34f, 36f)
    } else {
        floatArrayOf(36f, 18f, 42f, 52f)
    }
    val start = parseTimeMsOrNull(tides.window.start) ?: 0L
    val end = parseTimeMsOrNull(tides.window.end) ?: (start + 1L)
    val now = parseTimeMsOrNull(tides.now.time) ?: start
    var minH = tides.now.height
    var maxH = tides.now.height
    for (point in tides.timeline) {
        minH = minOf(minH, point.height)
        maxH = maxOf(maxH, point.height)
    }
    val span = (maxH - minH).coerceAtLeast(0.4)
    val yMin = minH - span * 0.12
    val yMax = maxH + span * 0.18
    return ChartLayout(
        start = start,
        end = end,
        now = now,
        yMin = yMin,
        yMax = yMax,
        width = width,
        height = height,
        padTop = pad[0],
        padRight = pad[1],
        padBottom = pad[2],
        padLeft = pad[3],
        innerW = (width - pad[3] - pad[1]).coerceAtLeast(1f),
        compact = compact,
        midnights = localMidnightTimes(start, end, tides.timezone),
    )
}

data class LabeledExtreme(
    val event: TideExtreme,
    val x: Float,
    val showLabel: Boolean,
)

fun labelExtremes(tides: TidePrediction, layout: ChartLayout): List<LabeledExtreme> {
    val minGap = if (layout.compact) 46f else 62f
    var lastLabelX = Float.NEGATIVE_INFINITY
    return tides.extremes.map { event ->
        val x = layout.xFor(parseTimeMsOrNull(event.time) ?: layout.start)
        val showLabel = x - lastLabelX >= minGap
        if (showLabel) lastLabelX = x
        LabeledExtreme(event, x, showLabel)
    }
}

fun scrubTimeForX(layout: ChartLayout, x: Float): Long {
    val clamped = x.coerceIn(layout.padLeft, layout.width - layout.padRight)
    val ratio = (clamped - layout.padLeft) / layout.innerW
    return layout.start + (ratio * (layout.end - layout.start)).toLong()
}

data class ScheduleDay(
    val key: String,
    val label: String,
    val events: List<TideExtreme>,
)

fun scheduleDays(tides: TidePrediction): List<ScheduleDay> {
    val todayKey = localDateKey(tides.now.time, tides.timezone)
    return (0..3).map { offset ->
        val key = com.tidely.app.format.addLocalDateKey(todayKey, offset.toLong())
        val label = if (offset == 0) "Today" else com.tidely.app.format.formatDateKey(key)
        val events = tides.extremes.filter { localDateKey(it.time, tides.timezone) == key }
        ScheduleDay(key, label, events)
    }
}
