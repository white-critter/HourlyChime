package com.hourlychime.ui

import android.app.Application
import android.media.AudioManager
import android.os.PowerManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hourlychime.alarm.ChimeScheduler
import com.hourlychime.alarm.DeviceStateReader
import com.hourlychime.alarm.ScheduleResult
import com.hourlychime.data.SettingsRepository
import com.hourlychime.domain.ActiveHours
import com.hourlychime.domain.ChimeAction
import com.hourlychime.domain.ChimeActionResolver
import com.hourlychime.domain.ChimeMode
import com.hourlychime.domain.ChimeSettings
import com.hourlychime.domain.ChimeSound
import com.hourlychime.domain.NextChimeCalculator
import com.hourlychime.domain.RingerState
import com.hourlychime.domain.SkipReason
import com.hourlychime.domain.SoundStream
import com.hourlychime.domain.VibrationChannel
import com.hourlychime.domain.VibrationPattern
import com.hourlychime.playback.ChimePlayer
import com.hourlychime.playback.VibrationPatternSpec
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = SettingsRepository(appContext)
    private val scheduler = ChimeScheduler(appContext)
    private val player = ChimePlayer(appContext)
    private val powerManager = appContext.getSystemService(PowerManager::class.java)
    private val hasAmplitudeControl = player.hasAmplitudeControl()

    private val _uiState = MutableStateFlow(
        MainUiState(hasAmplitudeControl = hasAmplitudeControl)
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private var previewJob: Job? = null
    private var vibrationFeedbackJob: Job? = null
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

    fun refreshClockAndDeviceState() {
        val current = _uiState.value
        val now = ZonedDateTime.now()
        val deviceState = DeviceStateReader.read(appContext)
        val nextTrigger = NextChimeCalculator.nextChimeTime(
            now = now,
            activeHours = current.settings.activeHours,
            isEnabled = current.settings.isEnabled && current.canScheduleExactAlarms
        )
        _uiState.update { state ->
            state.copy(
                nextChimeLabel = NextChimeFormatter.format(
                    isEnabled = state.settings.isEnabled,
                    canScheduleExactAlarms = state.canScheduleExactAlarms,
                    nextTrigger = nextTrigger,
                    now = now
                ),
                hero = NextChimeFormatter.hero(
                    isEnabled = state.settings.isEnabled,
                    canScheduleExactAlarms = state.canScheduleExactAlarms,
                    nextTrigger = nextTrigger,
                    now = now
                ),
                hourProgress = NextChimeFormatter.dialProgress(now, nextTrigger),
                nextTriggerHour = nextTrigger?.hour,
                deviceState = deviceState
            )
        }
    }

    fun onToggleEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setEnabled(enabled)
        }
    }

    fun onSelectMode(mode: ChimeMode) {
        viewModelScope.launch {
            repository.setMode(mode)
        }
    }

    fun onToggleAllDay(isAllDay: Boolean) {
        viewModelScope.launch {
            repository.setAllDay(isAllDay)
        }
    }

    fun onChangeStartHour(hour: Int) {
        viewModelScope.launch {
            repository.setStartHour(hour)
        }
    }

    fun onChangeEndHour(hour: Int) {
        viewModelScope.launch {
            repository.setEndHour(hour)
        }
    }

    fun onChangeRepeatCount(count: Int) {
        viewModelScope.launch {
            repository.setRepeatCount(count)
        }
    }

    fun onChangeRepeatIntervalMs(intervalMs: Int) {
        viewModelScope.launch {
            repository.setRepeatIntervalMs(intervalMs)
        }
    }

    fun onSelectSound(sound: ChimeSound) {
        viewModelScope.launch {
            repository.setSound(sound)
            if (DeviceStateReader.isStreamVolumeZero(appContext, AudioManager.STREAM_MUSIC)) {
                _snackbarMessages.tryEmit("미디어 볼륨이 0입니다. 기기 볼륨을 올려주세요.")
            }
            previewJob?.cancel()
            previewJob = launch {
                _uiState.update { it.copy(previewingSound = sound) }
                try {
                    player.playSound(sound, SoundStream.NOTIFICATION, isPreview = true)
                } finally {
                    _uiState.update { state ->
                        if (state.previewingSound == sound) state.copy(previewingSound = null) else state
                    }
                }
            }
        }
    }

    fun onSelectVibrationPattern(pattern: VibrationPattern) {
        viewModelScope.launch {
            val updated = repository.setVibrationPattern(pattern)
            previewVibration(updated.vibrationPattern, updated.vibrationIntensity)
        }
    }

    fun onChangeVibrationIntensity(intensity: Int) {
        viewModelScope.launch {
            val updated = repository.setVibrationIntensity(intensity)
            previewVibration(updated.vibrationPattern, updated.vibrationIntensity)
        }
    }

    private fun previewVibration(pattern: VibrationPattern, intensity: Int) {
        player.vibrate(
            pattern = pattern,
            channel = VibrationChannel.NOTIFICATION,
            intensity = intensity,
            isPreview = true
        )
        vibrationFeedbackJob?.cancel()
        vibrationFeedbackJob = viewModelScope.launch {
            _uiState.update { it.copy(previewingVibration = pattern) }
            try {
                val durationMs = VibrationPatternSpec.forPattern(pattern, intensity)
                    .durationMs(hasAmplitudeControl)
                delay(durationMs.coerceAtLeast(300L))
            } finally {
                _uiState.update { state ->
                    if (state.previewingVibration == pattern) {
                        state.copy(previewingVibration = null)
                    } else {
                        state
                    }
                }
            }
        }
    }

    fun onDeviceStatusTapped() {
        val deviceState = DeviceStateReader.read(appContext)
        _uiState.update { it.copy(deviceState = deviceState) }
        val message = when {
            deviceState.isInCall -> "현재 통화 중 상태라 정각 시보가 건너뛰어집니다"
            deviceState.isDndActive -> "방해금지 모드가 켜져 있어 정각 시보가 건너뛰어집니다"
            deviceState.ringerState == RingerState.NORMAL -> "현재 기기: 소리 모드 (폰 모드 따르기 시 시보음 재생)"
            deviceState.ringerState == RingerState.VIBRATE -> "현재 기기: 진동 모드 (폰 모드 따르기 시 진동 실행)"
            else -> "현재 기기: 무음 모드 (폰 모드 따르기 시 건너뜀)"
        }
        _snackbarMessages.tryEmit(message)
    }

    fun onTestCurrentSettings() {
        viewModelScope.launch {
            val settings = repository.getCurrentSettings()
            val deviceState = DeviceStateReader.read(appContext)
            _uiState.update { it.copy(deviceState = deviceState) }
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
                    if (action.sound != null && action.soundStream != null) {
                        val streamType = if (action.soundStream == SoundStream.NOTIFICATION) {
                            AudioManager.STREAM_NOTIFICATION
                        } else {
                            AudioManager.STREAM_ALARM
                        }
                        if (DeviceStateReader.isStreamVolumeZero(appContext, streamType)) {
                            val streamName = if (streamType == AudioManager.STREAM_NOTIFICATION) {
                                "알림"
                            } else {
                                "알람"
                            }
                            _snackbarMessages.tryEmit("${streamName} 볼륨이 0입니다. 기기 볼륨을 올려주세요.")
                        }
                    }
                    previewJob?.cancel()
                    player.stopPreview()
                    previewJob = launch {
                        player.playChime(
                            sound = action.sound,
                            soundStream = action.soundStream,
                            vibration = action.vibration,
                            vibrationChannel = action.vibrationChannel,
                            repeatCount = action.repeatCount,
                            repeatIntervalMs = action.repeatIntervalMs,
                            vibrationIntensity = action.vibrationIntensity,
                            isPreview = false,
                            trackForegroundHandle = true
                        )
                    }
                }
            }
        }
    }

    private fun applyState(settings: ChimeSettings, forceReschedule: Boolean) {
        val canExact = scheduler.canScheduleExactAlarms()
        val ignoringBattery = powerManager?.isIgnoringBatteryOptimizations(appContext.packageName)
            ?: true

        var effectiveCanExact = canExact
        val currentKey = Triple(settings.isEnabled, settings.activeHours, canExact)
        if (forceReschedule || currentKey != lastScheduleKey) {
            if (settings.isEnabled && canExact) {
                val result = scheduler.scheduleNext(settings)
                if (result is ScheduleResult.PermissionMissing) {
                    effectiveCanExact = false
                }
            } else {
                scheduler.cancel()
            }
            lastScheduleKey = Triple(settings.isEnabled, settings.activeHours, effectiveCanExact)
        }

        val now = ZonedDateTime.now()
        val deviceState = DeviceStateReader.read(appContext)
        val nextTrigger = NextChimeCalculator.nextChimeTime(
            now = now,
            activeHours = settings.activeHours,
            isEnabled = settings.isEnabled && effectiveCanExact
        )

        _uiState.update { current ->
            current.copy(
                settings = settings,
                canScheduleExactAlarms = effectiveCanExact,
                isIgnoringBatteryOptimizations = ignoringBattery,
                nextChimeLabel = NextChimeFormatter.format(
                    isEnabled = settings.isEnabled,
                    canScheduleExactAlarms = effectiveCanExact,
                    nextTrigger = nextTrigger,
                    now = now
                ),
                hero = NextChimeFormatter.hero(
                    isEnabled = settings.isEnabled,
                    canScheduleExactAlarms = effectiveCanExact,
                    nextTrigger = nextTrigger,
                    now = now
                ),
                hourProgress = NextChimeFormatter.dialProgress(now, nextTrigger),
                nextTriggerHour = nextTrigger?.hour,
                deviceState = deviceState
            )
        }
    }

    override fun onCleared() {
        previewJob?.cancel()
        vibrationFeedbackJob?.cancel()
        player.stopPreview()
        super.onCleared()
    }
}
