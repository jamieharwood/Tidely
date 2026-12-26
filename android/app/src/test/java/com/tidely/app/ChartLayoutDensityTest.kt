package com.tidely.app

import com.tidely.app.chart.buildChartLayout
import com.tidely.app.chart.defaultLabelMetrics
import com.tidely.app.chart.placeExtremeLabels
import com.tidely.app.model.ExtremeType
import com.tidely.app.model.UnitSystem
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class ChartLayoutDensityTest {
    private val now = Instant.parse("2026-12-26T09:39:00Z")
    private val densities = listOf(1f, 2.625f, 3f)

    @Test
    fun plotHeightFillsCanvasAcrossDensities() {
        val tides = TestData.engine.predictTides(51.3606, 1.0257, UnitSystem.Metric, now)
        for (density in densities) {
            for (widthDp in listOf(344f, 700f)) {
                val compact = widthDp < 520f
                val widthPx = widthDp * density
                val heightPx = (if (compact) 280f else 360f) * density
                val layout = buildChartLayout(tides, widthPx, heightPx, density)
                assertTrue(
                    "plotHeight ${layout.plotHeight} should fill most of canvas $heightPx at density $density width $widthDp",
                    layout.plotHeight > heightPx * 0.55f,
                )
                assertTrue(layout.plotBottom <= heightPx)
                assertTrue(layout.yFor(layout.yMax) >= layout.plotTop - 0.5f)
                assertTrue(layout.yFor(layout.yMin) <= layout.plotBottom + 0.5f)
                val highY = layout.yFor(layout.yMax)
                val lowY = layout.yFor(layout.yMin)
                assertTrue(lowY - highY > layout.plotHeight * 0.95f)
            }
        }
    }

    @Test
    fun extremeLabelsStayOutOfDayBandAndDoNotOverlapEachOther() {
        val tides = TestData.engine.predictTides(51.3606, 1.0257, UnitSystem.Metric, now)
        for (density in densities) {
            for (widthDp in listOf(344f, 700f)) {
                val compact = widthDp < 520f
                val widthPx = widthDp * density
                val heightPx = (if (compact) 280f else 360f) * density
                val layout = buildChartLayout(tides, widthPx, heightPx, density)
                val metrics = defaultLabelMetrics(density, layout.compact)
                val labels = placeExtremeLabels(tides, layout, metrics).filter { it.showLabel }
                assertTrue(labels.isNotEmpty())
                for (label in labels) {
                    assertTrue(
                        "label block ${label.blockTop} overlaps day band ${layout.dayBandBottom} at density $density",
                        label.blockTop >= layout.dayBandBottom - 0.5f,
                    )
                    assertTrue(label.blockBottom <= heightPx + 0.5f)
                    if (label.event.kind == ExtremeType.High) {
                        assertTrue(label.blockBottom <= label.peakY + layout.dp(2f) || label.blockTop >= layout.dayBandBottom)
                    } else {
                        assertTrue(
                            "low label should sit below trough at density $density",
                            label.timeTop >= label.peakY + layout.dp(3f) - 0.5f,
                        )
                    }
                    val heightTop = label.heightTop
                    if (heightTop != null) {
                        val separated = if (label.event.kind == ExtremeType.High) {
                            heightTop + metrics.heightLinePx <= label.timeTop + 0.5f
                        } else {
                            heightTop >= label.timeTop + metrics.timeLinePx - 0.5f
                        }
                        assertTrue("two-line high/low labels overlap at density $density", separated)
                    }
                }
                for (i in 0 until labels.lastIndex) {
                    val a = labels[i]
                    val b = labels[i + 1]
                    assertTrue(b.x - a.x >= layout.dp(if (layout.compact) 46f else 62f) - 0.5f)
                }
            }
        }
    }
}
