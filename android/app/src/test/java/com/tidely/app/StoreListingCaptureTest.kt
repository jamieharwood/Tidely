package com.tidely.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.requestFocus
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tidely.app.model.UnitSystem
import com.tidely.app.model.defaultLocation
import com.tidely.app.widget.TideWidgetRenderer
import com.tidely.app.widget.TideWidgetSnapshot
import com.tidely.app.widget.WidgetLayoutKind
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Instant

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StoreListingCaptureTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    @Config(sdk = [35], qualifiers = "w960dp-h600dp-land-xhdpi")
    fun captureTabletListingScreens() {
        assumeTrue(captureEnabled())
        waitForText("Tide curve")
        write(captureActivity(), tabletDir(), "01-tide-curve-1920x1200.png")
        composeRule.onNodeWithText("High and low tides").performScrollTo()
        composeRule.onAllNodesWithText("HIGH")[0].performScrollTo()
        write(captureActivity(), tabletDir(), "02-four-day-view-1920x1200.png")
    }

    private fun waitForText(text: String) {
        composeRule.waitUntil(timeoutMillis = 45_000) {
            composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun captureActivity(): Bitmap {
        lateinit var bitmap: Bitmap
        composeRule.runOnIdle {
            bitmap = drawView(composeRule.activity.window.decorView)
        }
        return bitmap
    }

    private fun widgetShot(): Bitmap {
        val context = ApplicationProvider.getApplicationContext<MainActivity>()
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
        val left = (1920 - widget.width) / 2f
        val top = (1200 - widget.height) / 2f
        canvas.drawBitmap(widget, left, top, null)
        return canvasBitmap
    }

    companion object {
        fun captureEnabled(): Boolean = System.getenv("TIDELY_CAPTURE_STORE") == "1"

        fun tabletDir(): File = File("/cursor/stores/self/tidely-amazon-assets").apply { mkdirs() }

        fun write(bitmap: Bitmap, dir: File, name: String) {
            dir.mkdirs()
            File(dir, name).outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
        }

        fun drawView(view: View): Bitmap {
            val width = view.width.coerceAtLeast(1)
            val height = view.height.coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            return bitmap
        }
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-television-xhdpi")
class StoreListingTvCaptureTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun captureTvListingScreens() {
        assumeTrue(StoreListingCaptureTest.captureEnabled())
        composeRule.waitUntil(timeoutMillis = 45_000) {
            composeRule.onAllNodesWithText("Tide curve").fetchSemanticsNodes().isNotEmpty()
        }
        val tvDir = File("/cursor/stores/self/tidely-amazon-assets/tv").apply { mkdirs() }
        StoreListingCaptureTest.write(captureActivity(), tvDir, "01-tide-curve-1920x1080.png")
        composeRule.onNodeWithText("High and low tides").performScrollTo()
        composeRule.onAllNodesWithText("LOW")[0].performScrollTo()
        StoreListingCaptureTest.write(captureActivity(), tvDir, "02-four-day-view-1920x1080.png")
        composeRule.onNodeWithText("Change shore").performScrollTo().requestFocus().performClick()
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText("SELECT SHORE").fetchSemanticsNodes().isNotEmpty()
        }
        StoreListingCaptureTest.write(captureActivity(), tvDir, "03-shore-selection-1920x1080.png")
    }

    private fun captureActivity(): Bitmap {
        lateinit var bitmap: Bitmap
        composeRule.runOnIdle {
            bitmap = StoreListingCaptureTest.drawView(composeRule.activity.window.decorView)
        }
        return bitmap
    }
}
