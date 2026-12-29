package com.tidely.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

class TideWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TideGlanceWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        TideWidgetScheduler.schedule(context)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        TideWidgetScheduler.schedule(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val store = widgetStore(context)
        appWidgetIds.forEach { clearWidgetPrefs(store, it) }
        super.onDeleted(context, appWidgetIds)
    }

    override fun onDisabled(context: Context) {
        TideWidgetScheduler.cancel(context)
        super.onDisabled(context)
    }
}
