package com.tidely.app

import androidx.test.core.app.ApplicationProvider
import com.tidely.app.data.loadTideData
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AssetPackagingTest {
    @Test
    fun packagedStationAssetUsesUncompressedJsonName() {
        val assets = ApplicationProvider.getApplicationContext<android.content.Context>().assets
        val names = assets.list("")?.toSet().orEmpty()
        assertTrue("stations.json should be present after APK asset packaging", names.contains("stations.json"))
        assertFalse("Android unpacks .gz assets and drops the suffix", names.contains("stations.json.gz"))
        val loaded = loadTideData(assets)
        assertTrue(loaded.database.stations.size > 1000)
    }
}
