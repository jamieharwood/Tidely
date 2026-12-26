package com.tidely.app

import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "w344dp-h840dp-xxhdpi")
class MainActivityStartupTest {
    @Test
    fun applicationAndMainActivityStartWithoutCrash() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertFalse(activity.isFinishing)
                assertFalse(activity.isDestroyed)
            }
            val app = ApplicationProvider.getApplicationContext<TidelyApplication>()
            val deadline = System.currentTimeMillis() + 30_000
            while (app.runtime.value == null && app.loadError.value == null && System.currentTimeMillis() < deadline) {
                shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(25)
            }
            assertNull(app.loadError.value)
            assertNotNull(app.runtime.value)
            scenario.onActivity { activity ->
                assertFalse(activity.isFinishing)
            }
        }
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w344dp-h840dp-xxhdpi")
class MainActivityCoverLaunchTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun launchesAndRendersOnCoverDisplay() {
        assertLaunchedAndRendered(composeRule)
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w700dp-h800dp-xhdpi")
class MainActivityInnerLaunchTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun launchesAndRendersOnInnerDisplay() {
        assertLaunchedAndRendered(composeRule)
    }
}

private fun assertLaunchedAndRendered(
    composeRule: androidx.compose.ui.test.junit4.AndroidComposeTestRule<*, MainActivity>,
) {
    composeRule.waitUntil(timeoutMillis = 45_000) {
        composeRule.onAllNodesWithText("Tide curve").fetchSemanticsNodes().isNotEmpty() ||
            composeRule.onAllNodesWithText("Loading tide", substring = true).fetchSemanticsNodes().isNotEmpty()
    }
    composeRule.waitUntil(timeoutMillis = 45_000) {
        composeRule.onAllNodesWithText("Tide curve").fetchSemanticsNodes().isNotEmpty()
    }
    composeRule.onNodeWithText("Tide curve").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithText("High and low tides").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithText("CURRENT TIDE").performScrollTo().assertIsDisplayed()
    assertFalse(composeRule.activity.isFinishing)
    assertFalse(composeRule.activity.isDestroyed)
}
