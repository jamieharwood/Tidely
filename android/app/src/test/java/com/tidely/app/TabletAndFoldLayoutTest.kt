package com.tidely.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w880dp-h1024dp-xhdpi")
class FoldInnerPortraitLayoutTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun foldInnerPortraitShowsReadableScheduleAndScrollsToFooter() {
        assertScheduleAndFooterReachable(composeRule)
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1024dp-h880dp-land-xhdpi")
class FoldInnerLandscapeLayoutTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun foldInnerLandscapeShowsReadableScheduleAndScrollsToFooter() {
        assertScheduleAndFooterReachable(composeRule)
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w800dp-h1280dp-xhdpi")
class FireTabletPortraitLayoutTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun fireTabletPortraitScrollsToEverySection() {
        assertScheduleAndFooterReachable(composeRule)
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-land-xhdpi")
class FireTabletLandscapeLayoutTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun fireTabletLandscapeScrollsToEverySection() {
        assertScheduleAndFooterReachable(composeRule)
    }
}

private fun assertScheduleAndFooterReachable(
    composeRule: androidx.compose.ui.test.junit4.AndroidComposeTestRule<*, MainActivity>,
) {
    composeRule.waitUntil(timeoutMillis = 45_000) {
        composeRule.onAllNodesWithText("Tide curve").fetchSemanticsNodes().isNotEmpty()
    }
    composeRule.onNodeWithText("Tide curve").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithText("High and low tides").performScrollTo().assertIsDisplayed()
    composeRule.onAllNodesWithText("HIGH")[0].performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithText("NEAREST REFERENCE STATION").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithText("CURRENT TIDE").performScrollTo().assertIsDisplayed()
    assertFalse(composeRule.activity.isFinishing)
}
