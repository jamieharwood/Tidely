package com.tidely.app.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import com.tidely.app.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val COMPACT_SIZE = DpSize(220.dp, 96.dp)
private val MEDIUM_SIZE = DpSize(280.dp, 156.dp)
private val LARGE_SIZE = DpSize(340.dp, 220.dp)

class TideGlanceWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(setOf(COMPACT_SIZE, MEDIUM_SIZE, LARGE_SIZE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val density = context.resources.displayMetrics.density
        val nowMs = System.currentTimeMillis()
        val snapshot = withContext(Dispatchers.Default) {
            TideWidgetLoader.load(context, appWidgetId)
        }
        val bitmaps = withContext(Dispatchers.Default) {
            mapOf(
                COMPACT_SIZE to TideWidgetRenderer.render(context, snapshot, WidgetLayoutKind.Compact, density, nowMs),
                MEDIUM_SIZE to TideWidgetRenderer.render(context, snapshot, WidgetLayoutKind.Medium, density, nowMs),
                LARGE_SIZE to TideWidgetRenderer.render(context, snapshot, WidgetLayoutKind.Large, density, nowMs),
            )
        }
        provideContent {
            TideWidgetContent(bitmaps)
        }
    }
}

@Composable
private fun TideWidgetContent(bitmaps: Map<DpSize, Bitmap>) {
    val size = LocalSize.current
    val kind = widgetLayoutKind(size.width.value, size.height.value)
    val bitmap = when (kind) {
        WidgetLayoutKind.Compact -> bitmaps.getValue(COMPACT_SIZE)
        WidgetLayoutKind.Medium -> bitmaps.getValue(MEDIUM_SIZE)
        WidgetLayoutKind.Large -> bitmaps.getValue(LARGE_SIZE)
    }
    Image(
        provider = ImageProvider(bitmap),
        contentDescription = "Tidely tide curve",
        modifier = GlanceModifier
            .fillMaxSize()
            .clickable(actionStartActivity<MainActivity>()),
        contentScale = ContentScale.FillBounds,
    )
}
