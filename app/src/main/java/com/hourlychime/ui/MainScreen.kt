package com.hourlychime.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hourlychime.domain.ChimeMode
import com.hourlychime.domain.ChimeSound
import com.hourlychime.domain.VibrationPattern
import kotlinx.coroutines.flow.SharedFlow

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    onTestCurrentSettings: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val openSettingsSafely: (Intent) -> Unit = { primaryIntent ->
        try {
            context.startActivity(primaryIntent)
        } catch (_: ActivityNotFoundException) {
            val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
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
        topBar = {
            TopAppBar(
                title = { Text("정각 시보") }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!uiState.canScheduleExactAlarms && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ExactAlarmPermissionBanner(
                    onOpenSettings = {
                        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        openSettingsSafely(intent)
                    }
                )
            }

            MainStatusCard(
                isEnabled = uiState.settings.isEnabled,
                nextChimeLabel = uiState.nextChimeLabel,
                onToggleEnabled = onToggleEnabled
            )

            ChimeModeSection(
                selectedMode = uiState.settings.mode,
                onSelectMode = onSelectMode
            )

            ActiveHoursSection(
                isAllDay = uiState.settings.activeHours.isAllDay,
                startHour = uiState.settings.activeHours.startHour,
                endHour = uiState.settings.activeHours.endHour,
                onToggleAllDay = onToggleAllDay,
                onChangeStartHour = onChangeStartHour,
                onChangeEndHour = onChangeEndHour
            )

            SoundPresetSection(
                selectedSound = uiState.settings.sound,
                onSelectSound = onSelectSound
            )

            VibrationPresetSection(
                selectedPattern = uiState.settings.vibrationPattern,
                onSelectPattern = onSelectVibrationPattern
            )

            Button(
                onClick = onTestCurrentSettings,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("현재 설정으로 테스트")
            }

            if (!uiState.isIgnoringBatteryOptimizations) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ExactAlarmPermissionBanner(onOpenSettings: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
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
                tint = MaterialTheme.colorScheme.onErrorContainer
            )
            Text(
                text = "정확한 정각 알림을 위해 알람 권한 허용이 필요합니다.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
            FilledTonalButton(onClick = onOpenSettings) {
                Text("설정")
            }
        }
    }
}

@Composable
private fun MainStatusCard(
    isEnabled: Boolean,
    nextChimeLabel: String,
    onToggleEnabled: (Boolean) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "정각 알림",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = nextChimeLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Switch(
                checked = isEnabled,
                onCheckedChange = onToggleEnabled
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChimeModeSection(
    selectedMode: ChimeMode,
    onSelectMode: (ChimeMode) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "알림 방식",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ChimeMode.entries.forEach { mode ->
                FilterChip(
                    selected = mode == selectedMode,
                    onClick = { onSelectMode(mode) },
                    label = { Text(mode.labelKo()) }
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.height(16.dp)
            )
            Text(
                text = selectedMode.descriptionKo(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ActiveHoursSection(
    isAllDay: Boolean,
    startHour: Int,
    endHour: Int,
    onToggleAllDay: (Boolean) -> Unit,
    onChangeStartHour: (Int) -> Unit,
    onChangeEndHour: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "활동 시간",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium
        )
        Card {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "24시간 알림",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = isAllDay,
                        onCheckedChange = onToggleAllDay
                    )
                }

                if (!isAllDay) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        HourDropdownField(
                            label = "시작",
                            hour = startHour,
                            onSelectHour = onChangeStartHour,
                            modifier = Modifier.weight(1f)
                        )
                        Text("~", style = MaterialTheme.typography.titleMedium)
                        HourDropdownField(
                            label = "종료",
                            hour = endHour,
                            onSelectHour = onChangeEndHour,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "시작 시각부터 종료 시각 정각까지 울립니다.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun HourDropdownField(
    label: String,
    hour: Int,
    onSelectHour: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("$label: %02d:00".format(hour))
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            (0..23).forEach { candidateHour ->
                DropdownMenuItem(
                    text = { Text("%02d:00".format(candidateHour)) },
                    onClick = {
                        expanded = false
                        onSelectHour(candidateHour)
                    }
                )
            }
        }
    }
}

@Composable
private fun SoundPresetSection(
    selectedSound: ChimeSound,
    onSelectSound: (ChimeSound) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "시보음 (탭하여 미리듣기)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium
        )
        Card {
            Column {
                ChimeSound.entries.forEachIndexed { index, sound ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectSound(sound) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = sound == selectedSound,
                            onClick = { onSelectSound(sound) }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = sound.labelKo(),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                    if (index < ChimeSound.entries.lastIndex) {
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun VibrationPresetSection(
    selectedPattern: VibrationPattern,
    onSelectPattern: (VibrationPattern) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "진동 패턴 (탭하여 미리느끼기)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium
        )
        Card {
            Column {
                VibrationPattern.entries.forEachIndexed { index, pattern ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectPattern(pattern) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = pattern == selectedPattern,
                            onClick = { onSelectPattern(pattern) }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = pattern.labelKo(),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                    if (index < VibrationPattern.entries.lastIndex) {
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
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

private fun VibrationPattern.labelKo(): String = when (this) {
    VibrationPattern.SINGLE_TAP -> "가볍게 한 번"
    VibrationPattern.DOUBLE_TAP -> "톡톡 두 번"
    VibrationPattern.GENTLE_PULSE -> "부드러운 파동"
    VibrationPattern.FIRM_DOUBLE -> "또렷한 두 번"
}
