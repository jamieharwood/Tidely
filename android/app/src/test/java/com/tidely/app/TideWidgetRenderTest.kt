package com.tidely.app

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.tidely.app.model.UnitSystem
import com.tidely.app.model.defaultLocation
import com.tidely.app.widget.TideWidgetRenderer
import com.tidely.app.widget.TideWidgetSnapshot
import com.tidely.app.widget.WidgetLayoutKind
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TideWidgetRenderTest {
    private val now = Instant.parse("2026-06-15T12:00:00Z")

    @Test
    fun rendersCompactAndLargeWidgetBitmaps() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prediction = TestData.engine.predictTides(51.3606, 1.0257, UnitSystem.Metric, now)
        val snapshot = TideWidgetSnapshot.from(defaultLocation(), prediction, now.toEpochMilli())
        val compact = TideWidgetRenderer.render(context, snapshot, WidgetLayoutKind.Compact, 2f, now.toEpochMilli())
        val large = TideWidgetRenderer.render(context, snapshot, WidgetLayoutKind.Large, 2f, now.toEpochMilli())
        assertTrue(compact.width > 200 && compact.height > 80)
        assertTrue(large.width > compact.width)
        assertTrue(large.height > compact.height)
        assertTrue(hasAccentPixels(compact))
        assertTrue(hasAccentPixels(large))
        writePreview(compact, "tidely_widget_compact_3x1.png")
        writePreview(large, "tidely_widget_large_4x2.png")
        val medium = TideWidgetRenderer.render(context, snapshot, WidgetLayoutKind.Medium, 2f, now.toEpochMilli())
        writePreview(medium, "tidely_widget_medium_4x2.png")
    }

    private fun hasAccentPixels(bitmap: Bitmap): Boolean {
        var hits = 0
        val stepX = (bitmap.width / 24).coerceAtLeast(1)
        val stepY = (bitmap.height / 16).coerceAtLeast(1)
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val color = bitmap.getPixel(x, y)
                val g = (color shr 8) and 0xFF
                val r = (color shr 16) and 0xFF
                if (g > 160 && r < 120) {
                    hits++
                }
                x += stepX
            }
            y += stepY
        }
        return hits >= 3
    }

    private fun writePreview(bitmap: Bitmap, name: String) {
        val dirs = listOf(
            File("/opt/cursor/artifacts"),
            File("/tmp/tidely-widget-previews"),
        )
        for (dir in dirs) {
            if (dir.exists() || dir.mkdirs()) {
                File(dir, name).outputStream().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
            }
        }
    }
}
