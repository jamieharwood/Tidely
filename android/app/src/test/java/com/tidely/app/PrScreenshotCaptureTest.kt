package com.tidely.app

import android.graphics.Bitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.pressKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PrScreenshotCaptureTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @OptIn(ExperimentalTestApi::class)
    @Test
    @Config(sdk = [35], qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun captureTvFocusReachingDailyTides() {
        assumeTrue(captureEnabled())
        waitForHome()
        write("tv_01_change_shore_focused.png")
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.onNodeWithContentDescription("Tide curve chart").assertIsDisplayed()
        write("tv_02_curve_focused.png")
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.onNodeWithText("High and low tides").assertIsDisplayed()
        composeRule.onNodeWithText("TODAY AND THE NEXT 3 DAYS").assertIsDisplayed()
        write("tv_03_daily_tides_focused.png")
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.onNodeWithContentDescription("Tide disclaimer").assertIsDisplayed()
        write("tv_04_disclaimer_focused.png")
    }

    @Test
    @Config(sdk = [35], qualifiers = "w344dp-h882dp-xxhdpi")
    fun captureFoldCover344() {
        captureSchedule("fold_cover_344.png")
    }

    @Test
    @Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
    fun captureFoldCover412() {
        captureSchedule("fold_cover_412.png")
    }

    @Test
    @Config(sdk = [35], qualifiers = "w880dp-h1024dp-xhdpi")
    fun captureFoldInnerPortrait880() {
        captureSchedule("fold_inner_portrait_880.png")
    }

    @Test
    @Config(sdk = [35], qualifiers = "w1024dp-h880dp-land-xhdpi")
    fun captureFoldInnerLandscape1024() {
        captureSchedule("fold_inner_landscape_1024.png")
    }

    @Test
    @Config(sdk = [35], qualifiers = "w390dp-h844dp-xxhdpi")
    fun capturePhone390() {
        captureSchedule("phone_390.png")
    }

    @Test
    @Config(sdk = [35], qualifiers = "w800dp-h1280dp-xhdpi")
    fun captureTablet800() {
        captureSchedule("tablet_800.png")
    }

    @Test
    @Config(sdk = [35], qualifiers = "w960dp-h540dp-land-television-xhdpi")
    fun captureTvSchedule1920() {
        captureSchedule("tv_schedule_1920.png")
    }

    private fun captureSchedule(name: String) {
        assumeTrue(captureEnabled())
        waitForHome()
        composeRule.onNodeWithText("High and low tides").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText("HIGH")[0].performScrollTo()
        write(name)
    }

    private fun waitForHome() {
        composeRule.waitUntil(timeoutMillis = 45_000) {
            composeRule.onAllNodesWithText("Tide curve").fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun write(name: String) {
        lateinit var bitmap: Bitmap
        composeRule.runOnIdle {
            bitmap = StoreListingCaptureTest.drawView(composeRule.activity.window.decorView)
        }
        StoreListingCaptureTest.write(bitmap, outDir(), name)
    }

    companion object {
        fun captureEnabled(): Boolean = System.getenv("TIDELY_CAPTURE_PR") == "1"

        fun outDir(): File = File("/opt/cursor/artifacts").apply { mkdirs() }
    }
}
