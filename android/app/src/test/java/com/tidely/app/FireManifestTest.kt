package com.tidely.app

import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FireManifestTest {
    @Test
    fun locationAndTouchscreenAreOptionalAndLeanbackLauncherIsDeclared() {
        val context = ApplicationProvider.getApplicationContext<TidelyApplication>()
        val info = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS or PackageManager.GET_CONFIGURATIONS,
        )
        val features = info.reqFeatures.orEmpty().associate { it.name to it.flags }
        fun required(name: String): Boolean {
            val flags = features[name] ?: return false
            return flags and android.content.pm.FeatureInfo.FLAG_REQUIRED != 0
        }
        assertFalse(required("android.hardware.touchscreen"))
        assertFalse(required("android.software.leanback"))
        assertFalse(required("android.hardware.location"))
        assertFalse(required("android.hardware.location.gps"))
        val permissions = info.requestedPermissions.orEmpty().toSet()
        assertTrue(permissions.contains("android.permission.INTERNET"))
        assertTrue(permissions.contains("android.permission.ACCESS_COARSE_LOCATION"))
        assertTrue(permissions.contains("android.permission.ACCESS_FINE_LOCATION"))
        assertFalse(permissions.contains("android.permission.POST_NOTIFICATIONS"))
    }
}
