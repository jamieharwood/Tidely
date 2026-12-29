package com.tidely.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.tidely.app.R
import com.tidely.app.format.formatHeight
import com.tidely.app.format.formatTime
import com.tidely.app.format.parseTimeMsOrNull
import com.tidely.app.format.trendLabel
import com.tidely.app.model.ExtremeType
import com.tidely.app.model.TideTrend
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private const val BG = 0xFF071018.toInt()
private const val ELEV = 0xFF0D1B27.toInt()
private const val TEXT = 0xFFE8F1F5.toInt()
private const val MUTED = 0xFF8AA4B3.toInt()
private const val ACCENT = 0xFF3EE0C5.toInt()
private const val HIGH = 0xFFF0C36A.toInt()
private const val LOW = 0xFF7EB6FF.toInt()
private const val NOW = 0xFFFFF4D6.toInt()
private const val LINE = 0xFF234056.toInt()

data class WidgetBitmapSize(
    val widthPx: Int,
    val heightPx: Int,
)

fun widgetBitmapSize(kind: WidgetLayoutKind, density: Float): WidgetBitmapSize {
    val safeDensity = density.coerceIn(1f, 2.6f)
    val (widthDp, heightDp) = when (kind) {
        WidgetLayoutKind.Compact -> 280f to 96f
        WidgetLayoutKind.Medium -> 320f to 156f
        WidgetLayoutKind.Large -> 360f to 220f
    }
    return WidgetBitmapSize(
        widthPx = (widthDp * safeDensity).toInt().coerceIn(240, 960),
        heightPx = (heightDp * safeDensity).toInt().coerceIn(96, 640),
    )
}

object TideWidgetRenderer {
    fun render(
        context: Context,
        snapshot: TideWidgetSnapshot,
        kind: WidgetLayoutKind,
        density: Float,
        nowMs: Long,
    ): Bitmap {
        val size = widgetBitmapSize(kind, density)
        val bitmap = Bitmap.createBitmap(size.widthPx, size.heightPx, Bitmap.Config.RGB_565)
        val canvas = Canvas(bitmap)
        draw(context, canvas, snapshot, kind, nowMs, size.widthPx.toFloat(), size.heightPx.toFloat())
        return bitmap
    }

    fun draw(
        context: Context,
        canvas: Canvas,
        snapshot: TideWidgetSnapshot,
        kind: WidgetLayoutKind,
        nowMs: Long,
        width: Float,
        height: Float,
    ) {
        val density = (width / 280f).coerceAtLeast(1f)
        val regular = font(context, R.font.source_sans_3_regular)
        val semibold = font(context, R.font.source_sans_3_semibold)
        canvas.drawColor(BG)

        val card = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ELEV }
        val radius = 18f * density
        canvas.drawRoundRect(RectF(0f, 0f, width, height), radius, radius, card)
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = LINE
            style = Paint.Style.STROKE
            strokeWidth = 1.4f * density
        }
        canvas.drawRoundRect(
            RectF(border.strokeWidth, border.strokeWidth, width - border.strokeWidth, height - border.strokeWidth),
            radius,
            radius,
            border,
        )

        if (snapshot.error != null) {
            drawError(canvas, snapshot, regular, semibold, density, width, height)
            return
        }

        val pad = 10f * density
        val headerBottom = drawHeader(canvas, snapshot, kind, regular, semibold, density, pad, width)
        val footerTop = drawFooter(canvas, snapshot, kind, regular, semibold, density, pad, width, height)
        drawCurve(
            canvas = canvas,
            snapshot = snapshot,
            kind = kind,
            nowMs = nowMs,
            regular = regular,
            semibold = semibold,
            density = density,
            left = pad,
            top = headerBottom + 4f * density,
            right = width - pad,
            bottom = footerTop - 4f * density,
        )
    }

    private fun drawHeader(
        canvas: Canvas,
        snapshot: TideWidgetSnapshot,
        kind: WidgetLayoutKind,
        regular: Typeface,
        semibold: Typeface,
        density: Float,
        pad: Float,
        width: Float,
    ): Float {
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT
            typeface = semibold
            textSize = if (kind == WidgetLayoutKind.Compact) 13f * density else 15f * density
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ACCENT
            typeface = semibold
            textSize = if (kind == WidgetLayoutKind.Compact) 12f * density else 13f * density
            textAlign = Paint.Align.RIGHT
        }
        val title = snapshot.stationName.ifBlank { snapshot.locationName }
        val heightLabel = formatHeight(snapshot.height, snapshot.units)
        val trend = trendLabel(snapshot.trend)
        val meta = if (kind == WidgetLayoutKind.Compact) {
            "$heightLabel · $trend"
        } else {
            heightLabel
        }
        val titleMax = width - pad * 2f - metaPaint.measureText(meta) - 8f * density
        canvas.drawText(ellipsize(title, titlePaint, titleMax), pad, pad + titlePaint.textSize, titlePaint)
        canvas.drawText(meta, width - pad, pad + titlePaint.textSize, metaPaint)
        var bottom = pad + titlePaint.textSize + 4f * density
        if (kind != WidgetLayoutKind.Compact) {
            val trendPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (snapshot.trend == TideTrend.Rising) HIGH else LOW
                typeface = regular
                textSize = 12f * density
            }
            canvas.drawText("$trend · ${snapshot.locationName}", pad, bottom + trendPaint.textSize, trendPaint)
            bottom += trendPaint.textSize + 4f * density
        }
        return bottom
    }

    private fun drawFooter(
        canvas: Canvas,
        snapshot: TideWidgetSnapshot,
        kind: WidgetLayoutKind,
        regular: Typeface,
        semibold: Typeface,
        density: Float,
        pad: Float,
        width: Float,
        height: Float,
    ): Float {
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = semibold
            textSize = if (kind == WidgetLayoutKind.Compact) 11f * density else 12f * density
        }
        val highText = snapshot.nextHigh?.let { event ->
            "H ${formatTime(event.time, snapshot.timezone)}" +
                if (kind == WidgetLayoutKind.Compact) "" else "  ${formatHeight(event.height, snapshot.units)}"
        } ?: "H —"
        val lowText = snapshot.nextLow?.let { event ->
            "L ${formatTime(event.time, snapshot.timezone)}" +
                if (kind == WidgetLayoutKind.Compact) "" else "  ${formatHeight(event.height, snapshot.units)}"
        } ?: "L —"
        val baseline = height - pad
        labelPaint.color = HIGH
        canvas.drawText(highText, pad, baseline, labelPaint)
        labelPaint.color = LOW
        labelPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(lowText, width - pad, baseline, labelPaint)
        return baseline - labelPaint.textSize - 2f * density
    }

    private fun drawCurve(
        canvas: Canvas,
        snapshot: TideWidgetSnapshot,
        kind: WidgetLayoutKind,
        nowMs: Long,
        regular: Typeface,
        semibold: Typeface,
        density: Float,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
    ) {
        val window = widgetCurveWindow(snapshot.prediction, nowMs, kind)
        if (window.points.size < 2 || bottom - top < 16f) {
            return
        }
        var minH = snapshot.height
        var maxH = snapshot.height
        for (point in window.points) {
            minH = min(minH, point.height)
            maxH = max(maxH, point.height)
        }
        val span = (maxH - minH).coerceAtLeast(0.4)
        val yMin = minH - span * 0.12
        val yMax = maxH + span * 0.18
        val plotW = (right - left).coerceAtLeast(1f)
        val plotH = (bottom - top).coerceAtLeast(1f)

        fun xFor(time: Long): Float {
            val fraction = ((time - window.startMs).toFloat() / (window.endMs - window.startMs).toFloat()).coerceIn(0f, 1f)
            return left + fraction * plotW
        }
        fun yFor(value: Double): Float {
            return top + (((yMax - value) / (yMax - yMin)) * plotH).toFloat()
        }

        val nowX = xFor(nowMs)
        val past = Paint().apply { color = 0x47000000 }
        canvas.drawRect(left, top, nowX, bottom, past)
        val future = Paint().apply { color = 0x143EE0C5 }
        canvas.drawRect(nowX, top, right, bottom, future)

        val line = Path()
        val area = Path()
        window.points.forEachIndexed { index, point ->
            val x = xFor(parseTimeMsOrNull(point.time) ?: window.startMs)
            val y = yFor(point.height)
            if (index == 0) {
                line.moveTo(x, y)
                area.moveTo(x, y)
            } else {
                val prev = window.points[index - 1]
                val px = xFor(parseTimeMsOrNull(prev.time) ?: window.startMs)
                val py = yFor(prev.height)
                val midX = (px + x) / 2f
                line.quadTo(px, py, midX, (py + y) / 2f)
                area.quadTo(px, py, midX, (py + y) / 2f)
                if (index == window.points.lastIndex) {
                    line.lineTo(x, y)
                    area.lineTo(x, y)
                }
            }
        }
        area.lineTo(right, bottom)
        area.lineTo(left, bottom)
        area.close()
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                top,
                0f,
                bottom,
                0x613EE0C5,
                0x053EE0C5,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawPath(area, fill)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ACCENT
            style = Paint.Style.STROKE
            strokeWidth = 2.4f * density
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawPath(line, stroke)

        if (kind != WidgetLayoutKind.Compact) {
            val extremes = extremesInWindow(snapshot.prediction.extremes, window)
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = regular
                textSize = 10f * density
                textAlign = Paint.Align.CENTER
            }
            var lastLabelX = Float.NEGATIVE_INFINITY
            val minGap = 42f * density
            val nowClearance = 28f * density
            for (event in extremes) {
                val time = parseTimeMsOrNull(event.time) ?: continue
                val x = xFor(time)
                val y = yFor(event.height)
                val high = event.kind == ExtremeType.High
                val color = if (high) HIGH else LOW
                canvas.drawCircle(x, y, 3.2f * density, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
                val clearOfNow = abs(x - nowX) >= nowClearance
                if (clearOfNow && x - lastLabelX >= minGap) {
                    lastLabelX = x
                    labelPaint.color = color
                    val label = "${if (high) "H" else "L"} ${formatTime(event.time, snapshot.timezone)}"
                    val labelY = if (high) {
                        (y - 8f * density).coerceAtLeast(top + labelPaint.textSize)
                    } else {
                        (y + 14f * density).coerceAtMost(bottom - 2f * density)
                    }
                    canvas.drawText(label, x.coerceIn(left + 18f * density, right - 18f * density), labelY, labelPaint)
                }
            }
        }

        val nowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = NOW
            strokeWidth = 1.6f * density
        }
        canvas.drawLine(nowX, top, nowX, bottom, nowPaint)
        val markerY = yFor(snapshot.height)
        canvas.drawCircle(nowX, markerY, 5.4f * density, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = NOW })
        canvas.drawCircle(
            nowX,
            markerY,
            5.4f * density,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = HIGH
                style = Paint.Style.STROKE
                strokeWidth = 1.8f * density
            },
        )
        if (kind == WidgetLayoutKind.Large) {
            val nowLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEXT
                typeface = semibold
                textSize = 10f * density
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("Now", nowX.coerceIn(left + 12f * density, right - 12f * density), bottom - 2f * density, nowLabel)
        }
    }

    private fun drawError(
        canvas: Canvas,
        snapshot: TideWidgetSnapshot,
        regular: Typeface,
        semibold: Typeface,
        density: Float,
        width: Float,
        height: Float,
    ) {
        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT
            typeface = semibold
            textSize = 14f * density
        }
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = MUTED
            typeface = regular
            textSize = 12f * density
        }
        canvas.drawText("Tidely", 12f * density, 24f * density, title)
        canvas.drawText(snapshot.error ?: "Unable to load tides", 12f * density, height / 2f, body)
        canvas.drawText("Tap to open the app", 12f * density, height - 14f * density, body)
        canvas.drawText(snapshot.locationName, width - 12f * density, 24f * density, body.apply { textAlign = Paint.Align.RIGHT })
    }

    private fun font(context: Context, id: Int): Typeface {
        return ResourcesCompat.getFont(context, id) ?: Typeface.SANS_SERIF
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "…"
    }
}
