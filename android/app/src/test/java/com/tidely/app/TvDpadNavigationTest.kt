package com.tidely.app

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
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
class TvDpadNavigationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun dpadDownReachesDailyTidesAndFooter() {
        composeRule.waitUntil(timeoutMillis = 45_000) {
            composeRule.onAllNodesWithText("Tide curve").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Change shore").assertIsFocused()

        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.onNodeWithContentDescription("Current tide").assertIsFocused()

        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.onNodeWithContentDescription("Tide curve chart").assertIsFocused()
        composeRule.onNodeWithContentDescription("Tide curve chart").assertIsDisplayed()

        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.onNodeWithContentDescription("High and low tides Today").assertIsFocused()
        composeRule.onNodeWithText("High and low tides").assertIsDisplayed()
        composeRule.onNodeWithText("TODAY AND THE NEXT 3 DAYS").assertIsDisplayed()

        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.onNodeWithContentDescription("Tide disclaimer").assertIsFocused()
        composeRule.onNodeWithContentDescription("Tide disclaimer").assertIsDisplayed()

        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionUp) }
        composeRule.onNodeWithContentDescription("High and low tides Today").assertIsFocused()
        composeRule.onNodeWithText("High and low tides").assertIsDisplayed()

        assertFalse(composeRule.activity.isFinishing)
    }
}
