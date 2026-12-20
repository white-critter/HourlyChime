package com.hourlychime.ui

import com.hourlychime.domain.ChimeSettings
import com.hourlychime.domain.ChimeSound
import com.hourlychime.domain.DeviceAudioState
import com.hourlychime.domain.RingerState
import com.hourlychime.domain.VibrationPattern

data class MainUiState(
    val settings: ChimeSettings = ChimeSettings(),
    val canScheduleExactAlarms: Boolean = true,
    val isIgnoringBatteryOptimizations: Boolean = true,
    val nextChimeLabel: String = "",
    val hero: HeroDisplay = HeroDisplay.Loading,
    val hourProgress: Float = 0f,
    val nextTriggerHour: Int? = null,
    val deviceState: DeviceAudioState = DeviceAudioState(
        ringerState = RingerState.NORMAL,
        isDndActive = false,
        isInCall = false
    ),
    val previewingSound: ChimeSound? = null,
    val previewingVibration: VibrationPattern? = null,
    val hasAmplitudeControl: Boolean = true
)
