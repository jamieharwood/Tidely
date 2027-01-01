package com.tidely.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tidely.app.chart.buildChartLayout
import com.tidely.app.chart.defaultLabelMetrics
import com.tidely.app.chart.interpolate
import com.tidely.app.chart.placeExtremeLabels
import com.tidely.app.chart.scrubTimeForX
import com.tidely.app.format.formatDayLabel
import com.tidely.app.format.formatHeight
import com.tidely.app.format.formatTime
import com.tidely.app.format.formatWeekday
import com.tidely.app.format.isoFromMs
import com.tidely.app.format.parseTimeMsOrNull
import com.tidely.app.model.ExtremeType
import com.tidely.app.model.TidePoint
import com.tidely.app.model.TidePrediction
import com.tidely.app.ui.theme.SourceSans
import com.tidely.app.ui.theme.TidelyAccent
import com.tidely.app.ui.theme.TidelyHigh
import com.tidely.app.ui.theme.TidelyLow
import com.tidely.app.ui.theme.TidelyMuted
import com.tidely.app.ui.theme.TidelyNow
import com.tidely.app.ui.theme.TidelyText
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

@Composable
fun TideChartPanel(
    tides: TidePrediction,
    compact: Boolean,
    chartHeight: Dp? = null,
    television: Boolean = false,
    televisionFocusRequester: FocusRequester? = null,
    televisionDown: FocusRequester? = null,
    televisionUp: FocusRequester? = null,
) {
    var widthPx by remember { mutableFloatStateOf(320f) }
    var scrub by remember(tides.now.time, tides.station.id) { mutableStateOf<TidePoint?>(null) }
    var focused by remember { mutableStateOf(false) }
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current.density
    val widthDp = widthPx / density.coerceAtLeast(0.5f)
    val active = scrub ?: TidePoint(tides.now.time, tides.now.height)
    val readout =
        "${formatDayLabel(active.time, tides.timezone)} · ${formatTime(active.time, tides.timezone)} · ${formatHeight(active.height, tides.units)}"
    val titleSize = if (television) 28 else 20
    val readoutSize = if (television) 22.sp else 14.sp
    val hintSize = if (television) 18.sp else 13.sp

    fun scrubBy(deltaMs: Long) {
        val current = parseTimeMsOrNull((scrub ?: TidePoint(tides.now.time, tides.now.height)).time)
            ?: return
        scrub = interpolate(tides.timeline, current + deltaMs)
    }

    TidelyCard(radius = if (compact) 14.dp else 18.dp) {
        Column(Modifier.padding(if (compact) 12.dp else if (television) 20.dp else 16.dp)) {
            if (compact) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Eyebrow("Last 24 hours to next 3 days")
                    Heading("Tide curve", size = titleSize)
                    Text(readout, color = TidelyNow, fontFamily = SourceSans, fontSize = readoutSize)
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column {
                        Eyebrow("Last 24 hours to next 3 days")
                        Heading("Tide curve", size = titleSize)
                    }
                    Text(readout, color = TidelyNow, fontFamily = SourceSans, fontSize = readoutSize)
                }
            }

            val resolvedHeight = chartHeight ?: if (widthDp < 520f) 280.dp else 360.dp
            val chartModifier = Modifier
                .padding(top = 10.dp)
                .fillMaxWidth()
                .height(resolvedHeight)
                .semantics { contentDescription = "Tide curve chart" }
                .onSizeChanged { widthPx = max(it.width.toFloat(), 280f) }
                .pointerInput(tides.timeline, widthPx, density) {
                    detectTapGestures { offset ->
                        val layout = buildChartLayout(tides, size.width.toFloat(), size.height.toFloat(), density)
                        scrub = interpolate(tides.timeline, scrubTimeForX(layout, offset.x))
                    }
                }
                .pointerInput(tides.timeline, widthPx, density) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val layout = buildChartLayout(
                            tides,
                            size.width.toFloat(),
                            size.height.toFloat(),
                            density,
                        )
                        var draggingHorizontally = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val dx = change.position.x - down.position.x
                            val dy = change.position.y - down.position.y
                            if (!draggingHorizontally && abs(dx) > viewConfiguration.touchSlop && abs(dx) > abs(dy)) {
                                draggingHorizontally = true
                            }
                            if (draggingHorizontally) {
                                if (change.positionChanged()) {
                                    change.consume()
                                }
                                scrub = interpolate(tides.timeline, scrubTimeForX(layout, change.position.x))
                            } else if (abs(dy) > viewConfiguration.touchSlop && abs(dy) > abs(dx)) {
                                // Leave vertical drags unconsumed so the page can scroll.
                                break
                            }
                        }
                    }
                }
            Canvas(
                modifier = if (television) {
                    chartModifier
                        .then(
                            if (televisionFocusRequester != null) {
                                Modifier.focusRequester(televisionFocusRequester)
                            } else {
                                Modifier
                            },
                        )
                        .focusProperties {
                            if (televisionDown != null) down = televisionDown
                            if (televisionUp != null) up = televisionUp
                        }
                        .onFocusChanged { focused = it.isFocused }
                        .focusable()
                        .border(
                            width = if (focused) 3.dp else 0.dp,
                            color = TidelyAccent,
                            shape = RoundedCornerShape(12.dp),
                        )
                        .onKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                            when (event.key) {
                                Key.DirectionLeft -> {
                                    scrubBy(-30L * 60L * 1000L)
                                    true
                                }
                                Key.DirectionRight -> {
                                    scrubBy(30L * 60L * 1000L)
                                    true
                                }
                                else -> false
                            }
                        }
                } else {
                    chartModifier
                },
            ) {
                val layout = buildChartLayout(tides, size.width, size.height, density)
                val metrics = defaultLabelMetrics(density, layout.compact)
                val nowX = layout.xFor(layout.now)
                val activePoint = scrub ?: TidePoint(tides.now.time, tides.now.height)
                val markerX = layout.xFor(parseTimeMsOrNull(activePoint.time) ?: layout.now)
                val markerY = layout.yFor(activePoint.height)
                val plotTop = layout.plotTop
                val plotBottom = layout.plotBottom

                drawRect(
                    color = Color.Black.copy(alpha = 0.28f),
                    topLeft = Offset(layout.padLeft, plotTop),
                    size = androidx.compose.ui.geometry.Size((nowX - layout.padLeft).coerceAtLeast(0f), plotBottom - plotTop),
                )
                drawRect(
                    color = TidelyAccent.copy(alpha = 0.04f),
                    topLeft = Offset(nowX, plotTop),
                    size = androidx.compose.ui.geometry.Size((size.width - layout.padRight - nowX).coerceAtLeast(0f), plotBottom - plotTop),
                )

                val ticks = listOf(layout.yMin, (layout.yMin + layout.yMax) / 2.0, layout.yMax)
                val digits = if (tides.units == "ft") 0 else 1
                ticks.forEach { tick ->
                    val y = layout.yFor(tick)
                    drawLine(
                        color = TidelyMuted.copy(alpha = 0.18f),
                        start = Offset(layout.padLeft, y),
                        end = Offset(size.width - layout.padRight, y),
                        strokeWidth = layout.dp(1f),
                    )
                    val label = "%.${digits}f".format(Locale.US, tick)
                    val measured = textMeasurer.measure(
                        label,
                        TextStyle(color = TidelyMuted, fontSize = 11.sp, fontFamily = SourceSans),
                    )
                    drawText(
                        measured,
                        topLeft = Offset(
                            layout.padLeft - layout.dp(6f) - measured.size.width,
                            y - measured.size.height / 2f,
                        ),
                    )
                }

                layout.midnights.forEach { mark ->
                    val x = layout.xFor(mark)
                    drawLine(
                        color = TidelyText.copy(alpha = 0.16f),
                        start = Offset(x, plotTop),
                        end = Offset(x, plotBottom),
                        strokeWidth = layout.dp(1.2f),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(layout.dp(3f), layout.dp(5f))),
                    )
                    val day = formatWeekday(isoFromMs(mark), tides.timezone)
                    val measured = textMeasurer.measure(
                        day,
                        TextStyle(color = TidelyText, fontSize = 11.sp, fontFamily = SourceSans, fontWeight = FontWeight.SemiBold),
                    )
                    val dayTop = ((layout.dayBandBottom - measured.size.height) / 2f).coerceAtLeast(0f)
                    drawText(
                        measured,
                        topLeft = Offset((x + layout.dp(4f)).coerceAtMost(size.width - measured.size.width), dayTop),
                    )
                }

                if (tides.timeline.isNotEmpty()) {
                    val line = Path()
                    val area = Path()
                    tides.timeline.forEachIndexed { index, point ->
                        val x = layout.xFor(parseTimeMsOrNull(point.time) ?: layout.start)
                        val y = layout.yFor(point.height)
                        if (index == 0) {
                            line.moveTo(x, y)
                            area.moveTo(x, y)
                        } else {
                            line.lineTo(x, y)
                            area.lineTo(x, y)
                        }
                    }
                    val lastX = layout.xFor(parseTimeMsOrNull(tides.timeline.last().time) ?: layout.end)
                    val firstX = layout.xFor(parseTimeMsOrNull(tides.timeline.first().time) ?: layout.start)
                    area.lineTo(lastX, plotBottom)
                    area.lineTo(firstX, plotBottom)
                    area.close()
                    drawPath(
                        path = area,
                        brush = Brush.verticalGradient(
                            colors = listOf(TidelyAccent.copy(alpha = 0.38f), TidelyAccent.copy(alpha = 0.02f)),
                            startY = plotTop,
                            endY = plotBottom,
                        ),
                    )
                    drawPath(
                        path = line,
                        color = TidelyAccent,
                        style = Stroke(width = layout.dp(2.6f), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }

                placeExtremeLabels(tides, layout, metrics).forEach { item ->
                    val high = item.event.kind == ExtremeType.High
                    val color = if (high) TidelyHigh else TidelyLow
                    drawCircle(color = color, radius = layout.dp(3.5f), center = Offset(item.x, item.peakY))
                    if (item.showLabel) {
                        val label = "${if (high) "H" else "L"} ${formatTime(item.event.time, tides.timezone)}"
                        val align = when {
                            item.x < layout.dp(28f) -> TextAlign.Left
                            item.x > size.width - layout.dp(28f) -> TextAlign.Right
                            else -> TextAlign.Center
                        }
                        val measured = textMeasurer.measure(
                            label,
                            TextStyle(color = color, fontSize = 11.sp, fontFamily = SourceSans),
                        )
                        val textX = when (align) {
                            TextAlign.Left -> item.x
                            TextAlign.Right -> item.x - measured.size.width
                            else -> item.x - measured.size.width / 2f
                        }
                        drawText(measured, topLeft = Offset(textX, item.timeTop))
                        val heightTop = item.heightTop
                        if (heightTop != null) {
                            val heightLabel = formatHeight(item.event.height, tides.units)
                            val heightMeasured = textMeasurer.measure(
                                heightLabel,
                                TextStyle(color = color, fontSize = 10.sp, fontFamily = SourceSans),
                            )
                            val heightX = when (align) {
                                TextAlign.Left -> item.x
                                TextAlign.Right -> item.x - heightMeasured.size.width
                                else -> item.x - heightMeasured.size.width / 2f
                            }
                            drawText(heightMeasured, topLeft = Offset(heightX, heightTop))
                        }
                    }
                }

                drawLine(
                    color = TidelyNow,
                    start = Offset(nowX, plotTop),
                    end = Offset(nowX, plotBottom),
                    strokeWidth = layout.dp(1.8f),
                )
                val nowLabel = textMeasurer.measure(
                    "Now",
                    TextStyle(color = TidelyText, fontSize = 11.sp, fontFamily = SourceSans, fontWeight = FontWeight.SemiBold),
                )
                drawText(
                    nowLabel,
                    topLeft = Offset(nowX - nowLabel.size.width / 2f, size.height - nowLabel.size.height - layout.dp(2f)),
                )
                drawCircle(
                    color = TidelyNow,
                    radius = layout.dp(7f),
                    center = Offset(layout.xFor(layout.now), layout.yFor(tides.now.height)),
                )
                drawCircle(
                    color = TidelyHigh,
                    radius = layout.dp(7f),
                    center = Offset(layout.xFor(layout.now), layout.yFor(tides.now.height)),
                    style = Stroke(width = layout.dp(2f)),
                )

                if (scrub != null) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.45f),
                        start = Offset(markerX, plotTop),
                        end = Offset(markerX, plotBottom),
                        strokeWidth = layout.dp(1.4f),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(layout.dp(2f), layout.dp(4f))),
                    )
                    drawCircle(color = Color.White, radius = layout.dp(5f), center = Offset(markerX, markerY))
                }
            }

            Text(
                text = if (television) {
                    "Left and right on the curve to read the exact height and time."
                } else {
                    "Drag or tap along the curve to read the exact height and time."
                },
                color = TidelyMuted,
                fontFamily = SourceSans,
                fontSize = hintSize,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}
