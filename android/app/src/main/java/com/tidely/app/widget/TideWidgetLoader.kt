package com.tidely.app.widget

import android.content.Context
import com.tidely.app.TidelyApplication
import com.tidely.app.data.loadUnits
import java.time.Instant

object TideWidgetLoader {
    fun load(context: Context, appWidgetId: Int, now: Instant = Instant.now()): TideWidgetSnapshot {
        val app = context.applicationContext as? TidelyApplication
            ?: return TideWidgetSnapshot.error("Tidely", "Open Tidely to load tides")
        val store = app.store
        val location = resolveWidgetLocation(store, appWidgetId)
        return try {
            val runtime = app.ensureRuntime()
            val prediction = runtime.repository.predict(
                location.latitude,
                location.longitude,
                loadUnits(store),
                now,
            )
            TideWidgetSnapshot.from(location, prediction, now.toEpochMilli())
        } catch (error: Exception) {
            TideWidgetSnapshot.error(
                location.name.ifBlank { "Tidely" },
                error.message ?: "Unable to load tides",
            )
        }
    }
}
