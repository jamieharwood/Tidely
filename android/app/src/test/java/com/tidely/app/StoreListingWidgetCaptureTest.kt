package com.tidely.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.core.app.ApplicationProvider
import com.tidely.app.model.UnitSystem
import com.tidely.app.model.defaultLocation
import com.tidely.app.widget.TideWidgetRenderer
import com.tidely.app.widget.TideWidgetSnapshot
import com.tidely.app.widget.WidgetLayoutKind
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StoreListingWidgetCaptureTest {
    @Test
    fun captureWidgetListingScreen() {
        assumeTrue(StoreListingCaptureTest.captureEnabled())
        val context = ApplicationProvider.getApplicationContext<TidelyApplication>()
        val now = Instant.parse("2026-06-15T12:00:00Z")
        val prediction = TestData.engine.predictTides(51.3606, 1.0257, UnitSystem.Metric, now)
        val snapshot = TideWidgetSnapshot.from(defaultLocation(), prediction, now.toEpochMilli())
        val widget = TideWidgetRenderer.render(context, snapshot, WidgetLayoutKind.Large, 2f, now.toEpochMilli())
        val canvasBitmap = Bitmap.createBitmap(1920, 1200, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(canvasBitmap)
        canvas.drawColor(Color.parseColor("#071018"))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E8F1F5")
            textSize = 48f
        }
        canvas.drawText("Tidely home-screen widget", 80f, 120f, paint)
        canvas.drawBitmap(widget, (1920 - widget.width) / 2f, (1200 - widget.height) / 2f, null)
        StoreListingCaptureTest.write(canvasBitmap, StoreListingCaptureTest.tabletDir(), "04-widget-1920x1200.png")
    }
}
