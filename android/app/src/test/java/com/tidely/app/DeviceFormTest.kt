package com.tidely.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class DeviceFormTest {
    @Test
    @Config(sdk = [35], qualifiers = "television")
    fun televisionUiModeIsDetected() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(isTelevisionDevice(context))
    }

    @Test
    @Config(sdk = [35], qualifiers = "w1280dp-h800dp")
    fun tabletUiModeIsNotTelevision() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertFalse(isTelevisionDevice(context))
    }
}
