package com.hourlychime.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.hourlychime.data.SettingsCodec
import com.hourlychime.domain.ChimeMode
import com.hourlychime.domain.ChimeSettings
import com.hourlychime.domain.ChimeSound
import com.hourlychime.domain.DeviceAudioState
import com.hourlychime.domain.RingerState
import com.hourlychime.domain.VibrationPattern
import com.hourlychime.playback.VibrationPatternSpec
import com.hourlychime.ui.theme.NocturnePalette
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class HourPickerTarget {
    START,
    END
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    uiState: MainUiState,
    snackbarMessages: SharedFlow<String>,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectMode: (ChimeMode) -> Unit,
    onToggleAllDay: (Boolean) -> Unit,
    onChangeStartHour: (Int) -> Unit,
    onChangeEndHour: (Int) -> Unit,
    onSelectSound: (ChimeSound) -> Unit,
    onSelectVibrationPattern: (VibrationPattern) -> Unit,
    onChangeRepeatCount: (Int) -> Unit,
    onChangeRepeatIntervalMs: (Int) -> Unit,
    onTestCurrentSettings: () -> Unit,
    onDeviceStatusClick: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var activeHourPickerTarget by remember { mutableStateOf<HourPickerTarget?>(null) }

    val openSettingsSafely: (Intent) -> Unit = { primaryIntent ->
        try {
            context.startActivity(primaryIntent)
        } catch (_: ActivityNotFoundException) {
            val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = "package:${context.packageName}".toUri()
            }
            try {
                context.startActivity(fallback)
            } catch (_: ActivityNotFoundException) {
                coroutineScope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar("설정 화면을 열 수 없습니다.")
                }
            }
        }
    }

    LaunchedEffect(snackbarMessages) {
        snackbarMessages.collect { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        containerColor = NocturnePalette.Canvas,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = NocturnePalette.Subtle,
                    contentColor = NocturnePalette.Ink,
                    shape = RoundedCornerShape(14.dp)
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            NocturneTopBar(
                deviceState = uiState.deviceState,
                onDeviceStatusClick = onDeviceStatusClick
            )

            if (!uiState.canScheduleExactAlarms && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ExactAlarmPermissionBanner(
                    onOpenSettings = {
                        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                            data = "package:${context.packageName}".toUri()
                        }
                        openSettingsSafely(intent)
                    }
                )
            }

            HorologicalHeroSection(
                isEnabled = uiState.settings.isEnabled,
                heroTimeLabel = uiState.heroTimeLabel,
                countdownLabel = uiState.countdownLabel,
                nextChimeLabel = uiState.nextChimeLabel,
                hourProgress = uiState.hourProgress,
                onToggleEnabled = onToggleEnabled
            )

            ChimeModeSection(
                selectedMode = uiState.settings.mode,
                onSelectMode = onSelectMode
            )

            ActiveHoursSection(
                isEnabled = uiState.settings.isEnabled,
                isAllDay = uiState.settings.activeHours.isAllDay,
                startHour = uiState.settings.activeHours.startHour,
                endHour = uiState.settings.activeHours.endHour,
                nextTriggerHour = uiState.nextTriggerHour,
                onToggleAllDay = onToggleAllDay,
                onOpenStartPicker = { activeHourPickerTarget = HourPickerTarget.START },
                onOpenEndPicker = { activeHourPickerTarget = HourPickerTarget.END }
            )

            SoundPresetSection(
                selectedSound = uiState.settings.sound,
                previewingSound = uiState.previewingSound,
                onSelectSound = onSelectSound
            )

            VibrationPresetSection(
                selectedPattern = uiState.settings.vibrationPattern,
                previewingVibration = uiState.previewingVibration,
                onSelectPattern = onSelectVibrationPattern
            )

            RepeatSection(
                repeatCount = uiState.settings.repeatCount,
                repeatIntervalMs = uiState.settings.repeatIntervalMs,
                onChangeRepeatCount = onChangeRepeatCount,
                onChangeRepeatIntervalMs = onChangeRepeatIntervalMs
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onTestCurrentSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NocturnePalette.Accent,
                        contentColor = NocturnePalette.OnAccent
                    )
                ) {
                    Text(
                        text = "현재 설정으로 테스트",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (!uiState.isIgnoringBatteryOptimizations) {
                    TextButton(
                        onClick = {
                            openSettingsSafely(
                                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                            )
                        }
                    ) {
                        Text(
                            text = "정각이 밀린다면? 배터리 최적화 제외 ↗",
                            style = MaterialTheme.typography.bodySmall,
                            color = NocturnePalette.Secondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    activeHourPickerTarget?.let { target ->
        val selectedHour = when (target) {
            HourPickerTarget.START -> uiState.settings.activeHours.startHour
            HourPickerTarget.END -> uiState.settings.activeHours.endHour
        }
        HourGridPickerBottomSheet(
            title = if (target == HourPickerTarget.START) "시작 시각 선택" else "종료 시각 선택",
            selectedHour = selectedHour,
            onSelectHour = { hour ->
                when (target) {
                    HourPickerTarget.START -> onChangeStartHour(hour)
                    HourPickerTarget.END -> onChangeEndHour(hour)
                }
                activeHourPickerTarget = null
            },
            onDismiss = { activeHourPickerTarget = null }
        )
    }
}

@Composable
private fun NocturneTopBar(
    deviceState: DeviceAudioState,
    onDeviceStatusClick: () -> Unit
) {
    val (dotColor, statusText) = when {
        deviceState.isInCall -> NocturnePalette.StatusMuted to "통화 중"
        deviceState.isDndActive -> NocturnePalette.StatusMuted to "방해금지"
        deviceState.ringerState == RingerState.NORMAL -> NocturnePalette.StatusNormal to "기기 소리"
        deviceState.ringerState == RingerState.VIBRATE -> NocturnePalette.StatusVibrate to "기기 진동"
        else -> NocturnePalette.StatusMuted to "기기 무음"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "정각 시보",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = NocturnePalette.Ink
        )

        Surface(
            shape = CircleShape,
            color = NocturnePalette.Subtle,
            border = BorderStroke(1.dp, NocturnePalette.RimBorder),
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onDeviceStatusClick)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = NocturnePalette.Ink
                )
            }
        }
    }
}

@Composable
private fun ExactAlarmPermissionBanner(onOpenSettings: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = NocturnePalette.ErrorContainer,
        border = BorderStroke(1.dp, Color(0x40FF897D))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = NocturnePalette.OnErrorContainer
            )
            Text(
                text = "정확한 정각 알림을 위해 알람 권한 허용이 필요합니다.",
                style = MaterialTheme.typography.bodyMedium,
                color = NocturnePalette.OnErrorContainer,
                modifier = Modifier.weight(1f)
            )
            FilledTonalButton(
                onClick = onOpenSettings,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = NocturnePalette.Error,
                    contentColor = NocturnePalette.OnAccent
                )
            ) {
                Text("설정")
            }
        }
    }
}

@Composable
private fun HorologicalHeroSection(
    isEnabled: Boolean,
    heroTimeLabel: String,
    countdownLabel: String,
    nextChimeLabel: String,
    hourProgress: Float,
    onToggleEnabled: (Boolean) -> Unit
) {
    val animatedSweep by animateFloatAsState(
        targetValue = if (isEnabled) hourProgress * 360f else 0f,
        animationSpec = tween(durationMillis = 500),
        label = "HorologicalArcSweep"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier.size(188.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokePx = 6.dp.toPx()
                val inset = strokePx / 2f + 10.dp.toPx()
                val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                val arcTopLeft = Offset(inset, inset)
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = arcSize.width / 2f

                // 12 subtle horological tick marks along perimeter
                for (tick in 0 until 12) {
                    val angleRad = (-90.0 + tick * 30.0) * PI / 180.0
                    val outerR = radius + 9.dp.toPx()
                    val innerR = radius + 5.dp.toPx()
                    drawLine(
                        color = if (tick == 0 && isEnabled) {
                            NocturnePalette.AccentSecondary.copy(alpha = 0.85f)
                        } else {
                            NocturnePalette.Secondary.copy(alpha = 0.25f)
                        },
                        start = Offset(
                            center.x + (innerR * cos(angleRad)).toFloat(),
                            center.y + (innerR * sin(angleRad)).toFloat()
                        ),
                        end = Offset(
                            center.x + (outerR * cos(angleRad)).toFloat(),
                            center.y + (outerR * sin(angleRad)).toFloat()
                        ),
                        strokeWidth = if (tick == 0) 2.2.dp.toPx() else 1.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Base ring
                drawArc(
                    color = NocturnePalette.Subtle,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )

                // Active hour sweep arc
                if (animatedSweep > 0.5f) {
                    drawArc(
                        color = NocturnePalette.Accent,
                        startAngle = -90f,
                        sweepAngle = animatedSweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }

                // 12 o'clock zenith dot
                drawCircle(
                    color = if (isEnabled) NocturnePalette.AccentSecondary else NocturnePalette.Secondary.copy(alpha = 0.4f),
                    radius = 4.5.dp.toPx(),
                    center = Offset(center.x, center.y - radius)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 20.dp)
            ) {
                Text(
                    text = if (isEnabled) "다음 시보" else "상태",
                    style = MaterialTheme.typography.labelMedium,
                    color = NocturnePalette.Secondary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = heroTimeLabel.ifEmpty { "—" },
                    style = TextStyle(
                        fontSize = 28.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                        color = if (isEnabled) NocturnePalette.Ink else NocturnePalette.Secondary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = countdownLabel.ifEmpty { "확인 중" },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isEnabled) NocturnePalette.Accent else NocturnePalette.Secondary,
                    maxLines = 1
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = NocturnePalette.Surface,
            border = BorderStroke(1.dp, NocturnePalette.RimBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "정각 알림",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = NocturnePalette.Ink
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = nextChimeLabel.ifEmpty { "상태를 불러오는 중" },
                        style = MaterialTheme.typography.bodySmall,
                        color = NocturnePalette.Secondary
                    )
                }
                Switch(
                    checked = isEnabled,
                    onCheckedChange = onToggleEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = NocturnePalette.OnAccent,
                        checkedTrackColor = NocturnePalette.Accent,
                        uncheckedThumbColor = NocturnePalette.Secondary,
                        uncheckedTrackColor = NocturnePalette.Subtle,
                        uncheckedBorderColor = NocturnePalette.Outline
                    )
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChimeModeSection(
    selectedMode: ChimeMode,
    onSelectMode: (ChimeMode) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "알림 방식",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = NocturnePalette.Ink
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChimeMode.entries.forEach { mode ->
                val selected = mode == selectedMode
                Surface(
                    shape = CircleShape,
                    color = if (selected) NocturnePalette.Accent else NocturnePalette.Surface,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (selected) NocturnePalette.Accent else NocturnePalette.RimBorder
                    ),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onSelectMode(mode) }
                ) {
                    Text(
                        text = mode.labelKo(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) NocturnePalette.OnAccent else NocturnePalette.Ink,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = NocturnePalette.Secondary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = selectedMode.descriptionKo(),
                style = MaterialTheme.typography.bodySmall,
                color = NocturnePalette.Secondary
            )
        }
    }
}

@Composable
private fun ActiveHoursSection(
    isEnabled: Boolean,
    isAllDay: Boolean,
    startHour: Int,
    endHour: Int,
    nextTriggerHour: Int?,
    onToggleAllDay: (Boolean) -> Unit,
    onOpenStartPicker: () -> Unit,
    onOpenEndPicker: () -> Unit
) {
    val rangeSummary = when {
        isAllDay -> "24시간 모든 정각"
        else -> "%02d:00 ~ %02d:00".format(startHour, endHour)
    }
    val rangeCopy = when {
        isAllDay -> "하루 24시간 모든 정각에 울립니다."
        startHour == endHour -> "매일 %02d:00 정각에 하루 1회 울립니다.".format(startHour)
        startHour > endHour -> "%02d:00부터 다음 날 %02d:00 정각까지 울립니다.".format(startHour, endHour)
        else -> "시작 시각부터 종료 시각 정각까지 울립니다."
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = NocturnePalette.Surface,
        border = BorderStroke(1.dp, NocturnePalette.RimBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "활동 시간",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = NocturnePalette.Ink
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = rangeSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = NocturnePalette.Secondary
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "24시간",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isAllDay) NocturnePalette.Accent else NocturnePalette.Secondary
                    )
                    Switch(
                        checked = isAllDay,
                        onCheckedChange = onToggleAllDay,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = NocturnePalette.OnAccent,
                            checkedTrackColor = NocturnePalette.Accent,
                            uncheckedThumbColor = NocturnePalette.Secondary,
                            uncheckedTrackColor = NocturnePalette.Subtle,
                            uncheckedBorderColor = NocturnePalette.Outline
                        )
                    )
                }
            }

            Timeline24HourBar(
                isEnabled = isEnabled,
                isAllDay = isAllDay,
                startHour = startHour,
                endHour = endHour,
                nextTriggerHour = nextTriggerHour
            )

            if (!isAllDay) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TimeTileButton(
                        label = "시작",
                        hour = startHour,
                        onClick = onOpenStartPicker,
                        modifier = Modifier.weight(1f)
                    )
                    TimeTileButton(
                        label = "종료",
                        hour = endHour,
                        onClick = onOpenEndPicker,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Text(
                text = rangeCopy,
                style = MaterialTheme.typography.bodySmall,
                color = NocturnePalette.Secondary
            )
        }
    }
}

@Composable
private fun Timeline24HourBar(
    isEnabled: Boolean,
    isAllDay: Boolean,
    startHour: Int,
    endHour: Int,
    nextTriggerHour: Int?
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            for (hour in 0..23) {
                val inWindow = isAllDay || if (startHour <= endHour) {
                    hour in startHour..endHour
                } else {
                    hour >= startHour || hour <= endHour
                }
                val isNext = isEnabled && inWindow && nextTriggerHour == hour
                val segmentColor = when {
                    !isEnabled || !inWindow -> NocturnePalette.Subtle
                    isNext -> NocturnePalette.AccentSecondary
                    else -> NocturnePalette.Accent.copy(alpha = 0.72f)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(segmentColor)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("00", "06", "12", "18", "24").forEach { mark ->
                Text(
                    text = mark,
                    style = TextStyle(
                        fontSize = 11.sp,
                        fontFeatureSettings = "tnum",
                        color = NocturnePalette.Secondary
                    )
                )
            }
        }
    }
}

@Composable
private fun TimeTileButton(
    label: String,
    hour: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = NocturnePalette.Subtle,
        border = BorderStroke(1.dp, NocturnePalette.RimBorder),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = NocturnePalette.Secondary
            )
            Text(
                text = "%02d:00".format(hour),
                style = TextStyle(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                    color = NocturnePalette.Ink
                )
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HourGridPickerBottomSheet(
    title: String,
    selectedHour: Int,
    onSelectHour: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = NocturnePalette.Surface,
        contentColor = NocturnePalette.Ink
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = NocturnePalette.Ink
            )
            for (row in 0 until 6) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (col in 0 until 4) {
                        val hour = row * 4 + col
                        val selected = hour == selectedHour
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) NocturnePalette.Accent else NocturnePalette.Subtle,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (selected) NocturnePalette.Accent else NocturnePalette.RimBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectHour(hour) }
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "%02d:00".format(hour),
                                    style = TextStyle(
                                        fontSize = 14.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        fontFeatureSettings = "tnum",
                                        color = if (selected) NocturnePalette.OnAccent else NocturnePalette.Ink
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SoundPresetSection(
    selectedSound: ChimeSound,
    previewingSound: ChimeSound?,
    onSelectSound: (ChimeSound) -> Unit
) {
    val entries = ChimeSound.entries
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "시보음 (탭하여 미리듣기)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = NocturnePalette.Ink
        )
        Column(
            modifier = Modifier.selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SoundTile(
                    sound = entries[0],
                    selected = entries[0] == selectedSound,
                    isPreviewing = entries[0] == previewingSound,
                    onClick = { onSelectSound(entries[0]) },
                    modifier = Modifier.weight(1f)
                )
                SoundTile(
                    sound = entries[1],
                    selected = entries[1] == selectedSound,
                    isPreviewing = entries[1] == previewingSound,
                    onClick = { onSelectSound(entries[1]) },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SoundTile(
                    sound = entries[2],
                    selected = entries[2] == selectedSound,
                    isPreviewing = entries[2] == previewingSound,
                    onClick = { onSelectSound(entries[2]) },
                    modifier = Modifier.weight(1f)
                )
                SoundTile(
                    sound = entries[3],
                    selected = entries[3] == selectedSound,
                    isPreviewing = entries[3] == previewingSound,
                    onClick = { onSelectSound(entries[3]) },
                    modifier = Modifier.weight(1f)
                )
            }
            SoundTile(
                sound = entries[4],
                selected = entries[4] == selectedSound,
                isPreviewing = entries[4] == previewingSound,
                onClick = { onSelectSound(entries[4]) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SoundTile(
    sound: ChimeSound,
    selected: Boolean,
    isPreviewing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulseFraction = if (isPreviewing) {
        val transition = rememberInfiniteTransition(label = "SoundWavePulse")
        transition.animateFloat(
            initialValue = 0.72f,
            targetValue = 1.18f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 260),
                repeatMode = RepeatMode.Reverse
            ),
            label = "SoundWaveScale"
        ).value
    } else {
        1f
    }

    val containerColor = if (selected) NocturnePalette.AccentSoft else NocturnePalette.Surface
    val borderColor = if (selected) NocturnePalette.Accent else NocturnePalette.RimBorder

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(containerColor)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(16.dp)
            )
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton
            )
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = sound.labelKo(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = NocturnePalette.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = sound.durationLabelKo(),
                style = MaterialTheme.typography.bodySmall,
                color = if (selected) NocturnePalette.AccentSecondary else NocturnePalette.Secondary
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        SoundWaveformGlyph(
            bars = sound.waveformBars(),
            active = selected || isPreviewing,
            pulseScale = pulseFraction
        )
    }
}

@Composable
private fun SoundWaveformGlyph(
    bars: List<Float>,
    active: Boolean,
    pulseScale: Float
) {
    val barColor = if (active) NocturnePalette.Accent else NocturnePalette.Secondary.copy(alpha = 0.45f)
    Canvas(modifier = Modifier.size(width = 36.dp, height = 20.dp)) {
        val barWidth = 2.6.dp.toPx()
        val gap = (size.width - barWidth * bars.size) / (bars.size - 1).coerceAtLeast(1)
        bars.forEachIndexed { idx, ratio ->
            val h = (size.height * ratio * pulseScale).coerceIn(2.dp.toPx(), size.height)
            val x = idx * (barWidth + gap)
            val y = (size.height - h) / 2f
            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, y),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
private fun VibrationPresetSection(
    selectedPattern: VibrationPattern,
    previewingVibration: VibrationPattern?,
    onSelectPattern: (VibrationPattern) -> Unit
) {
    val entries = VibrationPattern.entries
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "진동 패턴 (탭하여 미리느끼기)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = NocturnePalette.Ink
        )
        Column(
            modifier = Modifier.selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VibrationTile(
                    pattern = entries[0],
                    selected = entries[0] == selectedPattern,
                    isPreviewing = entries[0] == previewingVibration,
                    onClick = { onSelectPattern(entries[0]) },
                    modifier = Modifier.weight(1f)
                )
                VibrationTile(
                    pattern = entries[1],
                    selected = entries[1] == selectedPattern,
                    isPreviewing = entries[1] == previewingVibration,
                    onClick = { onSelectPattern(entries[1]) },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VibrationTile(
                    pattern = entries[2],
                    selected = entries[2] == selectedPattern,
                    isPreviewing = entries[2] == previewingVibration,
                    onClick = { onSelectPattern(entries[2]) },
                    modifier = Modifier.weight(1f)
                )
                VibrationTile(
                    pattern = entries[3],
                    selected = entries[3] == selectedPattern,
                    isPreviewing = entries[3] == previewingVibration,
                    onClick = { onSelectPattern(entries[3]) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun VibrationTile(
    pattern: VibrationPattern,
    selected: Boolean,
    isPreviewing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (isPreviewing) 1.03f else 1f,
        animationSpec = tween(durationMillis = 160),
        label = "VibrationTileScale"
    )
    val spec = remember(pattern) { VibrationPatternSpec.forPattern(pattern) }
    val containerColor = if (selected) NocturnePalette.AccentSoft else NocturnePalette.Surface
    val borderColor = if (selected) NocturnePalette.Accent else NocturnePalette.RimBorder

    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(16.dp))
            .background(containerColor)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(16.dp)
            )
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton
            )
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = pattern.labelKo(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = NocturnePalette.Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            HapticRhythmGlyph(
                spec = spec,
                active = selected || isPreviewing
            )
            Text(
                text = "${spec.totalDurationMs}ms",
                style = TextStyle(
                    fontSize = 12.sp,
                    fontFeatureSettings = "tnum",
                    color = if (selected) NocturnePalette.AccentSecondary else NocturnePalette.Secondary
                )
            )
        }
    }
}

@Composable
private fun RepeatSection(
    repeatCount: Int,
    repeatIntervalMs: Int,
    onChangeRepeatCount: (Int) -> Unit,
    onChangeRepeatIntervalMs: (Int) -> Unit
) {
    val sanitizedCount = SettingsCodec.sanitizeRepeatCount(repeatCount)
    val sanitizedIntervalMs = SettingsCodec.sanitizeRepeatIntervalMs(repeatIntervalMs)
    var sliderStep by remember(sanitizedIntervalMs) {
        mutableIntStateOf(sanitizedIntervalMs / ChimeSettings.REPEAT_INTERVAL_STEP_MS)
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = NocturnePalette.Surface,
        border = BorderStroke(1.dp, NocturnePalette.RimBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "반복 울림",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = NocturnePalette.Ink
                )
                Text(
                    text = NextChimeFormatter.formatRepeatSummary(
                        repeatCount = sanitizedCount,
                        intervalMs = sliderStep * ChimeSettings.REPEAT_INTERVAL_STEP_MS
                    ),
                    style = TextStyle(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                        color = NocturnePalette.Accent
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (count in ChimeSettings.MIN_REPEAT_COUNT..ChimeSettings.MAX_REPEAT_COUNT) {
                    val selected = count == sanitizedCount
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) NocturnePalette.Accent else NocturnePalette.Subtle,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) NocturnePalette.Accent else NocturnePalette.RimBorder
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onChangeRepeatCount(count) }
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${count}회",
                                style = TextStyle(
                                    fontSize = 14.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    fontFeatureSettings = "tnum",
                                    color = if (selected) NocturnePalette.OnAccent else NocturnePalette.Ink
                                )
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = sanitizedCount > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "반복 간격",
                            style = MaterialTheme.typography.bodySmall,
                            color = NocturnePalette.Secondary
                        )
                        Text(
                            text = NextChimeFormatter.formatRepeatInterval(
                                sliderStep * ChimeSettings.REPEAT_INTERVAL_STEP_MS
                            ),
                            style = TextStyle(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum",
                                color = NocturnePalette.Accent
                            )
                        )
                    }

                    Slider(
                        value = sliderStep.toFloat(),
                        onValueChange = { raw ->
                            sliderStep = raw.roundToInt().coerceIn(0, 8)
                        },
                        onValueChangeFinished = {
                            onChangeRepeatIntervalMs(sliderStep * ChimeSettings.REPEAT_INTERVAL_STEP_MS)
                        },
                        valueRange = 0f..8f,
                        steps = 7,
                        colors = SliderDefaults.colors(
                            thumbColor = NocturnePalette.Accent,
                            activeTrackColor = NocturnePalette.Accent,
                            inactiveTrackColor = NocturnePalette.Subtle,
                            activeTickColor = NocturnePalette.OnAccent.copy(alpha = 0.6f),
                            inactiveTickColor = NocturnePalette.Secondary.copy(alpha = 0.4f)
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf("0.0초", "0.4초", "0.8초").forEach { tick ->
                            Text(
                                text = tick,
                                style = TextStyle(
                                    fontSize = 11.sp,
                                    fontFeatureSettings = "tnum",
                                    color = NocturnePalette.Secondary
                                )
                            )
                        }
                    }

                    Text(
                        text = "설정한 횟수와 간격은 시보음과 진동에 함께 적용되며, 하단 테스트로 바로 확인할 수 있습니다.",
                        style = MaterialTheme.typography.bodySmall,
                        color = NocturnePalette.Secondary
                    )
                }
            }
        }
    }
}

@Composable
private fun HapticRhythmGlyph(
    spec: com.hourlychime.playback.VibrationSpec,
    active: Boolean
) {
    val barColor = if (active) NocturnePalette.Accent else NocturnePalette.Secondary.copy(alpha = 0.45f)
    Canvas(modifier = Modifier.size(width = 56.dp, height = 16.dp)) {
        val totalMs = spec.totalDurationMs.coerceAtLeast(1L).toFloat()
        var cursorMs = 0L
        spec.timingsMs.forEachIndexed { idx, durationMs ->
            val amp = spec.amplitudes.getOrElse(idx) { 0 }
            if (amp > 0 && durationMs > 0L) {
                val x = (cursorMs / totalMs) * size.width
                val w = ((durationMs / totalMs) * size.width).coerceAtLeast(5.dp.toPx())
                val hRatio = (amp / 255f).coerceIn(0.35f, 1f)
                val h = size.height * hRatio
                val y = (size.height - h) / 2f
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(x, y),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
            }
            cursorMs += durationMs
        }
    }
}

private fun ChimeMode.labelKo(): String = when (this) {
    ChimeMode.FOLLOW_SYSTEM -> "폰 모드 따르기"
    ChimeMode.SOUND -> "소리"
    ChimeMode.VIBRATE -> "진동"
    ChimeMode.SOUND_AND_VIBRATE -> "소리+진동"
    ChimeMode.MUTE -> "무음"
}

private fun ChimeMode.descriptionKo(): String = when (this) {
    ChimeMode.FOLLOW_SYSTEM -> "소리 모드→시보음, 진동→진동, 무음·방해금지→건너뜀"
    ChimeMode.SOUND -> "진동/무음 상태에서도 부드러운 시보음으로 알려줍니다 (방해금지 제외)"
    ChimeMode.VIBRATE -> "소리 없이 진동으로만 알려줍니다 (방해금지 제외)"
    ChimeMode.SOUND_AND_VIBRATE -> "시보음과 진동을 함께 울립니다 (방해금지 제외)"
    ChimeMode.MUTE -> "정각 시보가 꺼져 있으며 알람을 예약하지 않습니다"
}

private fun ChimeSound.labelKo(): String = when (this) {
    ChimeSound.SOFT_BELL -> "맑은 종소리"
    ChimeSound.GENTLE_CHIME -> "딩동"
    ChimeSound.WATER_DROP -> "물방울"
    ChimeSound.WOOD_TICK -> "우드블록"
    ChimeSound.DIGITAL_BEEP -> "전자시계"
}

private fun ChimeSound.durationLabelKo(): String = when (this) {
    ChimeSound.SOFT_BELL -> "0.9초"
    ChimeSound.GENTLE_CHIME -> "1.0초"
    ChimeSound.WATER_DROP -> "0.35초"
    ChimeSound.WOOD_TICK -> "0.45초"
    ChimeSound.DIGITAL_BEEP -> "0.4초"
}

private fun ChimeSound.waveformBars(): List<Float> = when (this) {
    ChimeSound.SOFT_BELL -> listOf(0.24f, 0.78f, 0.96f, 0.80f, 0.58f, 0.42f, 0.28f, 0.18f)
    ChimeSound.GENTLE_CHIME -> listOf(0.32f, 0.84f, 0.52f, 0.22f, 0.76f, 0.92f, 0.48f, 0.24f)
    ChimeSound.WATER_DROP -> listOf(0.18f, 0.34f, 0.70f, 0.96f, 0.55f, 0.24f, 0.15f, 0.15f)
    ChimeSound.WOOD_TICK -> listOf(0.92f, 0.34f, 0.15f, 0.88f, 0.28f, 0.15f, 0.15f, 0.15f)
    ChimeSound.DIGITAL_BEEP -> listOf(0.82f, 0.82f, 0.15f, 0.15f, 0.82f, 0.82f, 0.15f, 0.15f)
}

private fun VibrationPattern.labelKo(): String = when (this) {
    VibrationPattern.SINGLE_TAP -> "가볍게 한 번"
    VibrationPattern.DOUBLE_TAP -> "톡톡 두 번"
    VibrationPattern.GENTLE_PULSE -> "부드러운 파동"
    VibrationPattern.FIRM_DOUBLE -> "또렷한 두 번"
}
