package com.tidely.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tidely.app.ui.TidelyScreen
import com.tidely.app.ui.TidelyTvScreen
import com.tidely.app.ui.theme.SourceSans
import com.tidely.app.widget.TideWidgetScheduler
import com.tidely.app.ui.theme.TidelyBg
import com.tidely.app.ui.theme.TidelyDanger
import com.tidely.app.ui.theme.TidelyText
import com.tidely.app.ui.theme.TidelyTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        val television = isTelevisionDevice(this)
        val app = application as TidelyApplication
        setContent {
            TidelyTheme {
                val runtime by app.runtime.collectAsStateWithLifecycle()
                val loadError by app.loadError.collectAsStateWithLifecycle()
                when {
                    loadError != null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(TidelyBg)
                                .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = loadError ?: "Unable to load tide data",
                                color = TidelyDanger,
                                fontFamily = SourceSans,
                            )
                        }
                    }
                    runtime == null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(TidelyBg)
                                .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Loading tide database…",
                                color = TidelyText,
                                fontFamily = SourceSans,
                            )
                        }
                    }
                    else -> {
                        val ready = runtime!!
                        val viewModel: TidelyViewModel = viewModel(
                            factory = TidelyViewModel.factory(ready.store, ready.repository) {
                                TideWidgetScheduler.refreshNow(app)
                            },
                        )
                        if (television) {
                            TidelyTvScreen(viewModel)
                        } else {
                            TidelyScreen(viewModel)
                        }
                    }
                }
            }
        }
    }
}
