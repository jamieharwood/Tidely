package com.tidely.app

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h600dp-land-xhdpi")
class StoreListingShoreCaptureTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun captureShoreSelection() {
        assumeTrue(StoreListingCaptureTest.captureEnabled())
        composeRule.waitUntil(timeoutMillis = 45_000) {
            composeRule.onAllNodesWithText("Tide curve").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription("Menu").performClick()
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText("LOCATION").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription("Select shore").performClick()
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText("Use my location").fetchSemanticsNodes().isNotEmpty()
        }
        lateinit var bitmap: android.graphics.Bitmap
        composeRule.runOnIdle {
            bitmap = StoreListingCaptureTest.drawView(composeRule.activity.window.decorView)
        }
        StoreListingCaptureTest.write(bitmap, StoreListingCaptureTest.tabletDir(), "03-shore-selection-1920x1200.png")
    }
}
