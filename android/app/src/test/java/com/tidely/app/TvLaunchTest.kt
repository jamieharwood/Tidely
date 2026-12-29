package com.tidely.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.requestFocus
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-television-xhdpi")
class TvLaunchTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun televisionLayoutShowsCurveScheduleAndShorePicker() {
        composeRule.waitUntil(timeoutMillis = 45_000) {
            composeRule.onAllNodesWithText("Tide curve").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Tide curve").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("High and low tides").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("CURRENT TIDE").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Change shore").performScrollTo().requestFocus().performClick()
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText("SELECT SHORE").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("SELECT SHORE").assertIsDisplayed()
        composeRule.onNodeWithText("Close").assertIsDisplayed()
        assertFalse(composeRule.activity.isFinishing)
    }
}
