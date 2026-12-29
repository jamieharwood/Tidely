package com.tidely.app.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.lifecycleScope
import com.tidely.app.TidelyApplication
import com.tidely.app.data.loadLocation
import com.tidely.app.data.loadRecents
import com.tidely.app.model.SavedLocation
import com.tidely.app.ui.theme.SourceSans
import com.tidely.app.ui.theme.TidelyAccent
import com.tidely.app.ui.theme.TidelyBg
import com.tidely.app.ui.theme.TidelyBgElev
import com.tidely.app.ui.theme.TidelyLine
import com.tidely.app.ui.theme.TidelyMuted
import com.tidely.app.ui.theme.TidelyText
import com.tidely.app.ui.theme.TidelyTheme
import kotlinx.coroutines.launch
import java.util.Locale

class TideWidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        )
        setResult(RESULT_CANCELED)
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val app = application as TidelyApplication
        val current = loadLocation(app.store)
        val recents = loadRecents(app.store)
        val choices = buildList {
            add(current)
            recents.filterNot { samePlace(it, current) }.forEach(::add)
        }

        setContent {
            TidelyTheme {
                var followApp by remember { mutableStateOf(widgetFollowsApp(app.store, appWidgetId)) }
                var pinned by remember {
                    mutableStateOf(resolveWidgetLocation(app.store, appWidgetId))
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(TidelyBg)
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Tide curve widget",
                        color = TidelyText,
                        fontFamily = SourceSans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 22.sp,
                    )
                    Text(
                        text = "Follow the shore selected in Tidely, or pin this widget to one place.",
                        color = TidelyMuted,
                        fontFamily = SourceSans,
                        fontSize = 14.sp,
                    )
                    ChoiceRow(
                        title = "Follow Tidely",
                        subtitle = current.label.ifBlank { current.name },
                        selected = followApp,
                        onClick = { followApp = true },
                    )
                    choices.forEach { location ->
                        ChoiceRow(
                            title = location.name,
                            subtitle = location.label,
                            selected = !followApp && samePlace(pinned, location),
                            onClick = {
                                followApp = false
                                pinned = location
                            },
                        )
                    }
                    Button(
                        onClick = {
                            if (followApp) {
                                saveWidgetFollowsApp(app.store, appWidgetId)
                            } else {
                                saveWidgetPinnedLocation(app.store, appWidgetId, pinned)
                            }
                            lifecycleScope.launch {
                                val glanceId = GlanceAppWidgetManager(this@TideWidgetConfigActivity)
                                    .getGlanceIdBy(appWidgetId)
                                TideGlanceWidget().update(this@TideWidgetConfigActivity, glanceId)
                                TideWidgetScheduler.schedule(this@TideWidgetConfigActivity)
                                setResult(
                                    RESULT_OK,
                                    Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId),
                                )
                                finish()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TidelyAccent, contentColor = TidelyBg),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Save widget", fontFamily = SourceSans, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChoiceRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(TidelyBgElev)
            .border(1.dp, if (selected) TidelyAccent else TidelyLine, shape)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, color = TidelyText, fontFamily = SourceSans, fontWeight = FontWeight.SemiBold)
        Text(subtitle, color = TidelyMuted, fontFamily = SourceSans, fontSize = 13.sp)
    }
}

private fun samePlace(a: SavedLocation, b: SavedLocation): Boolean {
    return "%.4f".format(Locale.US, a.latitude) == "%.4f".format(Locale.US, b.latitude) &&
        "%.4f".format(Locale.US, a.longitude) == "%.4f".format(Locale.US, b.longitude)
}
