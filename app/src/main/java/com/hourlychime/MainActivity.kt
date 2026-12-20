package com.hourlychime

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hourlychime.ui.MainScreen
import com.hourlychime.ui.MainViewModel
import com.hourlychime.ui.theme.HourlyChimeTheme
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            HourlyChimeTheme {
                val viewModel: MainViewModel = viewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val lifecycleOwner = LocalLifecycleOwner.current

                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                    viewModel.refreshEnvironmentState()
                }

                LaunchedEffect(lifecycleOwner) {
                    lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                        while (true) {
                            viewModel.refreshClockAndDeviceState()
                            val now = ZonedDateTime.now()
                            val nextMinute = now.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1)
                            val sleepMs = (Duration.between(now, nextMinute).toMillis() + 150L)
                                .coerceAtLeast(150L)
                            delay(sleepMs)
                        }
                    }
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
                    onChangeVibrationIntensity = viewModel::onChangeVibrationIntensity,
                    onChangeRepeatCount = viewModel::onChangeRepeatCount,
                    onChangeRepeatIntervalMs = viewModel::onChangeRepeatIntervalMs,
                    onTestCurrentSettings = viewModel::onTestCurrentSettings,
                    onDeviceStatusClick = viewModel::onDeviceStatusTapped
                )
            }
        }
    }
}
