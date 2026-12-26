package com.tidely.app.chart

import com.tidely.app.format.isoFromMs
import com.tidely.app.format.localDateKey
import com.tidely.app.format.parseTimeMsOrNull
import com.tidely.app.model.ExtremeType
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

data class ChartLabelMetrics(
    val timeLinePx: Float,
    val heightLinePx: Float,
    val dayLinePx: Float,
    val lineGapPx: Float,
)

fun defaultLabelMetrics(density: Float, compact: Boolean): ChartLabelMetrics {
    val safeDensity = density.coerceAtLeast(0.5f)
    return ChartLabelMetrics(
        timeLinePx = 14f * safeDensity,
        heightLinePx = if (compact) 0f else 13f * safeDensity,
        dayLinePx = 14f * safeDensity,
        lineGapPx = 2f * safeDensity,
    )
}

data class ChartLayout(
    val start: Long,
    val end: Long,
    val now: Long,
    val yMin: Double,
    val yMax: Double,
    val width: Float,
    val height: Float,
    val density: Float,
    val dayBandBottom: Float,
    val padTop: Float,
    val padRight: Float,
    val padBottom: Float,
    val padLeft: Float,
    val innerW: Float,
    val plotTop: Float,
    val plotBottom: Float,
    val compact: Boolean,
    val midnights: List<Long>,
) {
    val plotHeight: Float get() = (plotBottom - plotTop).coerceAtLeast(1f)

    fun xFor(time: Long): Float {
        return padLeft + ((time - start).toFloat() / (end - start).toFloat()) * innerW
    }

    fun yFor(value: Double): Float {
        return plotTop + (((yMax - value) / (yMax - yMin)) * plotHeight).toFloat()
    }

    fun dp(value: Float): Float = value * density
}

fun buildChartLayout(
    tides: TidePrediction,
    widthPx: Float,
    heightPx: Float,
    density: Float,
    metrics: ChartLabelMetrics = defaultLabelMetrics(density, widthPx / density.coerceAtLeast(0.5f) < 520f),
): ChartLayout {
    val safeDensity = density.coerceAtLeast(0.5f)
    val widthDp = widthPx / safeDensity
    val compact = widthDp < 520f
    fun dp(value: Float) = value * safeDensity

    val dayBandBottom = metrics.dayLinePx + dp(6f)
    val highLabelBlock = metrics.timeLinePx +
        (if (compact) 0f else metrics.heightLinePx + metrics.lineGapPx) +
        dp(8f)
    val lowLabelBlock = highLabelBlock
    val padTop = dayBandBottom + highLabelBlock
    val padBottom = lowLabelBlock + dp(16f)
    val padRight = dp(if (compact) 10f else 18f)
    val padLeft = dp(if (compact) 36f else 52f)
    val plotTop = padTop
    val plotBottom = (heightPx - padBottom).coerceAtLeast(plotTop + 1f)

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
        width = widthPx,
        height = heightPx,
        density = safeDensity,
        dayBandBottom = dayBandBottom,
        padTop = padTop,
        padRight = padRight,
        padBottom = padBottom,
        padLeft = padLeft,
        innerW = (widthPx - padLeft - padRight).coerceAtLeast(1f),
        plotTop = plotTop,
        plotBottom = plotBottom,
        compact = compact,
        midnights = localMidnightTimes(start, end, tides.timezone),
    )
}

data class LabeledExtreme(
    val event: TideExtreme,
    val x: Float,
    val showLabel: Boolean,
)

data class ExtremeLabelPlacement(
    val event: TideExtreme,
    val x: Float,
    val peakY: Float,
    val showLabel: Boolean,
    val timeTop: Float,
    val heightTop: Float?,
    val blockTop: Float,
    val blockBottom: Float,
)

fun labelExtremes(tides: TidePrediction, layout: ChartLayout): List<LabeledExtreme> {
    val minGap = layout.dp(if (layout.compact) 46f else 62f)
    var lastLabelX = Float.NEGATIVE_INFINITY
    return tides.extremes.map { event ->
        val x = layout.xFor(parseTimeMsOrNull(event.time) ?: layout.start)
        val showLabel = x - lastLabelX >= minGap
        if (showLabel) lastLabelX = x
        LabeledExtreme(event, x, showLabel)
    }
}

fun placeExtremeLabels(
    tides: TidePrediction,
    layout: ChartLayout,
    metrics: ChartLabelMetrics = defaultLabelMetrics(layout.density, layout.compact),
): List<ExtremeLabelPlacement> {
    return labelExtremes(tides, layout).map { item ->
        val high = item.event.kind == ExtremeType.High
        val peakY = layout.yFor(item.event.height)
        val timeH = metrics.timeLinePx
        val heightH = if (layout.compact) 0f else metrics.heightLinePx
        val gap = layout.dp(6f)
        val blockH = timeH + if (heightH > 0f) heightH + metrics.lineGapPx else 0f
        val (blockTop, timeTop, heightTop) = if (high) {
            var top = peakY - gap - blockH
            if (top < layout.dayBandBottom + layout.dp(2f)) {
                top = layout.dayBandBottom + layout.dp(2f)
            }
            val heightTop = if (heightH > 0f) top else null
            val timeTop = if (heightH > 0f) top + heightH + metrics.lineGapPx else top
            Triple(top, timeTop, heightTop)
        } else {
            var timeTop = peakY + gap
            val maxTimeTop = layout.plotBottom - timeH - if (heightH > 0f) heightH + metrics.lineGapPx else 0f
            if (timeTop > maxTimeTop) timeTop = maxTimeTop
            val heightTop = if (heightH > 0f) timeTop + timeH + metrics.lineGapPx else null
            Triple(timeTop, timeTop, heightTop)
        }
        ExtremeLabelPlacement(
            event = item.event,
            x = item.x,
            peakY = peakY,
            showLabel = item.showLabel,
            timeTop = timeTop,
            heightTop = heightTop,
            blockTop = blockTop,
            blockBottom = blockTop + blockH,
        )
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
