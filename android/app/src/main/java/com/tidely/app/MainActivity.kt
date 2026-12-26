package com.tidely.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.tidely.app.ui.TidelyScreen
import com.tidely.app.ui.theme.TidelyTheme

class MainActivity : ComponentActivity() {
    private val viewModel: TidelyViewModel by viewModels {
        val app = application as TidelyApplication
        TidelyViewModel.factory(app.store, app.repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TidelyTheme {
                TidelyScreen(viewModel)
            }
        }
    }
}
