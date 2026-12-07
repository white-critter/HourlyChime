package com.hourlychime.ui

import android.app.Application
import android.os.PowerManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hourlychime.alarm.ChimeScheduler
import com.hourlychime.alarm.DeviceStateReader
import com.hourlychime.data.SettingsRepository
import com.hourlychime.domain.ActiveHours
import com.hourlychime.domain.ChimeAction
import com.hourlychime.domain.ChimeActionResolver
import com.hourlychime.domain.ChimeMode
import com.hourlychime.domain.ChimeSettings
import com.hourlychime.domain.ChimeSound
import com.hourlychime.domain.NextChimeCalculator
import com.hourlychime.domain.SkipReason
import com.hourlychime.domain.SoundStream
import com.hourlychime.domain.VibrationChannel
import com.hourlychime.domain.VibrationPattern
import com.hourlychime.playback.ChimePlayer
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = SettingsRepository(appContext)
    private val scheduler = ChimeScheduler(appContext)
    private val player = ChimePlayer(appContext)
    private val powerManager = appContext.getSystemService(PowerManager::class.java)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private var previewJob: Job? = null
    private var lastScheduleKey: Triple<Boolean, ActiveHours, Boolean>? = null

    init {
        viewModelScope.launch {
            repository.settingsFlow.collect { settings ->
                applyState(settings, forceReschedule = false)
            }
        }
    }

    fun refreshEnvironmentState() {
        viewModelScope.launch {
            val settings = repository.getCurrentSettings()
            applyState(settings, forceReschedule = true)
        }
    }

    fun onToggleEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val updated = repository.setEnabled(enabled)
            applyState(updated, forceReschedule = false)
        }
    }

    fun onSelectMode(mode: ChimeMode) {
        viewModelScope.launch {
            val updated = repository.setMode(mode)
            applyState(updated, forceReschedule = false)
        }
    }

    fun onToggleAllDay(isAllDay: Boolean) {
        viewModelScope.launch {
            val current = repository.getCurrentSettings()
            val updated = repository.setActiveHours(current.activeHours.copy(isAllDay = isAllDay))
            applyState(updated, forceReschedule = false)
        }
    }

    fun onChangeStartHour(hour: Int) {
        viewModelScope.launch {
            val current = repository.getCurrentSettings()
            val updated = repository.setActiveHours(
                current.activeHours.copy(isAllDay = false, startHour = hour.coerceIn(0, 23))
            )
            applyState(updated, forceReschedule = false)
        }
    }

    fun onChangeEndHour(hour: Int) {
        viewModelScope.launch {
            val current = repository.getCurrentSettings()
            val updated = repository.setActiveHours(
                current.activeHours.copy(isAllDay = false, endHour = hour.coerceIn(0, 23))
            )
            applyState(updated, forceReschedule = false)
        }
    }

    fun onSelectSound(sound: ChimeSound) {
        viewModelScope.launch {
            val updated = repository.setSound(sound)
            applyState(updated, forceReschedule = false)
            previewJob?.cancel()
            previewJob = launch {
                player.playSound(sound, SoundStream.NOTIFICATION, isPreview = true)
            }
        }
    }

    fun onSelectVibrationPattern(pattern: VibrationPattern) {
        viewModelScope.launch {
            val updated = repository.setVibrationPattern(pattern)
            applyState(updated, forceReschedule = false)
            player.vibrate(pattern, VibrationChannel.NOTIFICATION, isPreview = true)
        }
    }

    fun onTestCurrentSettings() {
        viewModelScope.launch {
            val settings = repository.getCurrentSettings()
            val deviceState = DeviceStateReader.read(appContext)
            when (val action = ChimeActionResolver.resolve(settings, deviceState)) {
                is ChimeAction.Skip -> {
                    val message = when (action.reason) {
                        SkipReason.MUTED -> "무음 상태입니다"
                        SkipReason.DND_ACTIVE -> "방해금지 모드가 켜져 있어 건너뜁니다"
                        SkipReason.IN_CALL -> "통화 중이라 건너뜁니다"
                        SkipReason.DEVICE_SILENT -> "기기가 무음 모드라 건너뜁니다"
                    }
                    _snackbarMessages.tryEmit(message)
                }
                is ChimeAction.Execute -> {
                    previewJob?.cancel()
                    previewJob = launch {
                        if (action.vibration != null && action.vibrationChannel != null) {
                            player.vibrate(action.vibration, action.vibrationChannel)
                        }
                        if (action.sound != null && action.soundStream != null) {
                            player.playSound(action.sound, action.soundStream, isPreview = false)
                        }
                    }
                }
            }
        }
    }

    private fun applyState(settings: ChimeSettings, forceReschedule: Boolean) {
        val canExact = scheduler.canScheduleExactAlarms()
        val ignoringBattery = powerManager?.isIgnoringBatteryOptimizations(appContext.packageName)
            ?: true

        val currentKey = Triple(settings.isEnabled, settings.activeHours, canExact)
        if (forceReschedule || currentKey != lastScheduleKey) {
            lastScheduleKey = currentKey
            if (settings.isEnabled && canExact) {
                scheduler.scheduleNext(settings)
            } else {
                scheduler.cancel()
            }
        }

        val now = ZonedDateTime.now()
        val nextTrigger = NextChimeCalculator.nextChimeTime(
            now = now,
            activeHours = settings.activeHours,
            isEnabled = settings.isEnabled && canExact
        )
        val label = NextChimeFormatter.format(
            isEnabled = settings.isEnabled,
            canScheduleExactAlarms = canExact,
            nextTrigger = nextTrigger,
            now = now
        )

        _uiState.value = MainUiState(
            settings = settings,
            canScheduleExactAlarms = canExact,
            isIgnoringBatteryOptimizations = ignoringBattery,
            nextChimeLabel = label
        )
    }

    override fun onCleared() {
        player.stopPreview()
        super.onCleared()
    }
}
