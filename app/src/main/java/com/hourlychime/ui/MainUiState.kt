package com.hourlychime.ui

import com.hourlychime.domain.ChimeSettings

data class MainUiState(
    val settings: ChimeSettings = ChimeSettings(),
    val canScheduleExactAlarms: Boolean = true,
    val isIgnoringBatteryOptimizations: Boolean = true,
    val nextChimeLabel: String = "꺼짐"
)
