package com.tidely.app.widget

import android.content.Context
import com.tidely.app.data.KeyValueStore
import com.tidely.app.data.SharedPreferencesStore
import com.tidely.app.data.loadLocation
import com.tidely.app.model.SavedLocation
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val widgetJson = Json { ignoreUnknownKeys = true }

fun widgetFollowKey(appWidgetId: Int): String = "tidely.widget.$appWidgetId.follow"

fun widgetLocationKey(appWidgetId: Int): String = "tidely.widget.$appWidgetId.location"

fun widgetFollowsApp(store: KeyValueStore, appWidgetId: Int): Boolean {
    return store.get(widgetFollowKey(appWidgetId)) != "0"
}

fun saveWidgetFollowsApp(store: KeyValueStore, appWidgetId: Int) {
    store.set(widgetFollowKey(appWidgetId), "1")
}

fun saveWidgetPinnedLocation(store: KeyValueStore, appWidgetId: Int, location: SavedLocation) {
    store.set(widgetFollowKey(appWidgetId), "0")
    store.set(widgetLocationKey(appWidgetId), widgetJson.encodeToString(location))
}

fun clearWidgetPrefs(store: KeyValueStore, appWidgetId: Int) {
    store.set(widgetFollowKey(appWidgetId), "")
    store.set(widgetLocationKey(appWidgetId), "")
}

fun resolveWidgetLocation(store: KeyValueStore, appWidgetId: Int): SavedLocation {
    if (widgetFollowsApp(store, appWidgetId)) {
        return loadLocation(store)
    }
    val raw = store.get(widgetLocationKey(appWidgetId)).orEmpty()
    if (raw.isBlank()) {
        return loadLocation(store)
    }
    return try {
        widgetJson.decodeFromString<SavedLocation>(raw)
    } catch (_: Exception) {
        loadLocation(store)
    }
}

fun widgetStore(context: Context): SharedPreferencesStore = SharedPreferencesStore(context)
