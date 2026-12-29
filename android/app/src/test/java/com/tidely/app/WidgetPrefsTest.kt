package com.tidely.app

import com.tidely.app.data.MemoryStore
import com.tidely.app.data.saveLocation
import com.tidely.app.model.SavedLocation
import com.tidely.app.model.defaultLocation
import com.tidely.app.widget.resolveWidgetLocation
import com.tidely.app.widget.saveWidgetFollowsApp
import com.tidely.app.widget.saveWidgetPinnedLocation
import com.tidely.app.widget.widgetFollowsApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetPrefsTest {
    @Test
    fun widgetFollowsAppLocationUntilPinned() {
        val store = MemoryStore()
        val whitstable = defaultLocation()
        val sydney = SavedLocation("Sydney", "Sydney, Australia", -33.8688, 151.2093)
        saveLocation(store, whitstable)
        assertTrue(widgetFollowsApp(store, 7))
        assertEquals(whitstable.name, resolveWidgetLocation(store, 7).name)

        saveWidgetPinnedLocation(store, 7, sydney)
        assertFalse(widgetFollowsApp(store, 7))
        assertEquals("Sydney", resolveWidgetLocation(store, 7).name)

        saveLocation(store, whitstable)
        assertEquals("Sydney", resolveWidgetLocation(store, 7).name)

        saveWidgetFollowsApp(store, 7)
        assertEquals("Whitstable", resolveWidgetLocation(store, 7).name)
    }
}
