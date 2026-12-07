package com.hourlychime

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hourlychime.ui.MainScreen
import com.hourlychime.ui.MainViewModel
import com.hourlychime.ui.theme.HourlyChimeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HourlyChimeTheme {
                val viewModel: MainViewModel = viewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                    viewModel.refreshEnvironmentState()
                }

                MainScreen(
                    uiState = uiState,
                    snackbarMessages = viewModel.snackbarMessages,
                    onToggleEnabled = viewModel::onToggleEnabled,
                    onSelectMode = viewModel::onSelectMode,
                    onToggleAllDay = viewModel::onToggleAllDay,
                    onChangeStartHour = viewModel::onChangeStartHour,
                    onChangeEndHour = viewModel::onChangeEndHour,
                    onSelectSound = viewModel::onSelectSound,
                    onSelectVibrationPattern = viewModel::onSelectVibrationPattern,
                    onTestCurrentSettings = viewModel::onTestCurrentSettings
                )
            }
        }
    }
}
