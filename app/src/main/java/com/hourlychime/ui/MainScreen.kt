package com.hourlychime.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchColors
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.hourlychime.data.SettingsCodec
import com.hourlychime.domain.ChimeMode
import com.hourlychime.domain.ChimeSettings
import com.hourlychime.domain.ChimeSound
import com.hourlychime.domain.DeviceAudioState
import com.hourlychime.domain.RingerState
import com.hourlychime.domain.VibrationPattern
import com.hourlychime.playback.VibrationPatternSpec
import com.hourlychime.playback.VibrationSpec
import com.hourlychime.ui.theme.NocturnePalette
import com.hourlychime.ui.theme.NocturneType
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

private val PanelShape = RoundedCornerShape(24.dp)
private val TileShape = RoundedCornerShape(16.dp)
private val InsetShape = RoundedCornerShape(14.dp)
private val RimStroke = BorderStroke(1.dp, NocturnePalette.RimBorder)

/** 진동 리듬 그림들이 서로 길이를 비교할 수 있도록 공유하는 시간 축. */
private const val RHYTHM_AXIS_MS = 700f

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
    onChangeVibrationIntensity: (Int) -> Unit,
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
                    shape = InsetShape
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
            verticalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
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
            }

            ChimeDialSection(
                isEnabled = uiState.settings.isEnabled,
                hero = uiState.hero,
                hourProgress = uiState.hourProgress,
                spokenSummary = uiState.nextChimeLabel,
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

            VibrationSection(
                selectedPattern = uiState.settings.vibrationPattern,
                intensity = uiState.settings.vibrationIntensity,
                hasAmplitudeControl = uiState.hasAmplitudeControl,
                previewingVibration = uiState.previewingVibration,
                onSelectPattern = onSelectVibrationPattern,
                onChangeIntensity = onChangeVibrationIntensity
            )

            RepeatSection(
                repeatCount = uiState.settings.repeatCount,
                repeatIntervalMs = uiState.settings.repeatIntervalMs,
                onChangeRepeatCount = onChangeRepeatCount,
                onChangeRepeatIntervalMs = onChangeRepeatIntervalMs
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Button(
                    onClick = onTestCurrentSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NocturnePalette.Accent,
                        contentColor = NocturnePalette.OnAccent
                    )
                ) {
                    Text(
                        text = "현재 설정으로 테스트",
                        style = NocturneType.Body,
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
                            text = "정각이 밀린다면 배터리 최적화에서 제외하세요",
                            style = NocturneType.Caption,
                            color = NocturnePalette.Secondary,
                            textDecoration = TextDecoration.Underline
                        )
                    }
                }
            }
        }
    }

    activeHourPickerTarget?.let { target ->
        val selectedHour = when (target) {
            HourPickerTarget.START -> uiState.settings.activeHours.startHour
            HourPickerTarget.END -> uiState.settings.activeHours.endHour
        }
        HourGridPickerBottomSheet(
            title = if (target == HourPickerTarget.START) "시작 시각" else "종료 시각",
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

// ---------------------------------------------------------------------------
// 공용 부품
// ---------------------------------------------------------------------------

@Composable
private fun SectionHeader(
    title: String,
    trailing: String? = null
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = NocturneType.Section,
            color = NocturnePalette.Ink,
            modifier = Modifier
                .weight(1f)
                .alignByBaseline()
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = NocturneType.Caption,
                color = NocturnePalette.Secondary,
                modifier = Modifier.alignByBaseline()
            )
        }
    }
}

/** 화면의 모든 "하나 고르기" 항목이 공유하는 선택 표현: 옅은 파랑 바탕 + 파랑 실선. */
@Composable
private fun SelectableSurface(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = TileShape,
    restColor: Color = NocturnePalette.Surface,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable () -> Unit
) {
    val container by animateColorAsState(
        targetValue = if (selected) NocturnePalette.AccentSoft else restColor,
        animationSpec = tween(durationMillis = 180),
        label = "SelectableContainer"
    )
    val outline by animateColorAsState(
        targetValue = if (selected) NocturnePalette.Accent else NocturnePalette.RimBorder,
        animationSpec = tween(durationMillis = 180),
        label = "SelectableOutline"
    )
    Box(
        modifier = modifier
            .clip(shape)
            .background(container)
            .border(width = 1.dp, color = outline, shape = shape)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton
            ),
        contentAlignment = contentAlignment
    ) {
        content()
    }
}

@Composable
private fun nocturneSwitchColors(): SwitchColors = SwitchDefaults.colors(
    checkedThumbColor = NocturnePalette.OnAccent,
    checkedTrackColor = NocturnePalette.Accent,
    uncheckedThumbColor = NocturnePalette.Secondary,
    uncheckedTrackColor = NocturnePalette.Subtle,
    uncheckedBorderColor = NocturnePalette.Outline
)

/** 얇은 선로와 둥근 손잡이를 쓰는 슬라이더. 단계가 있으면 선로 위에 작은 점으로 표시한다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NocturneSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val colors = SliderDefaults.colors(
        thumbColor = NocturnePalette.Accent,
        activeTrackColor = NocturnePalette.Accent,
        inactiveTrackColor = NocturnePalette.Outline,
        activeTickColor = NocturnePalette.OnAccent.copy(alpha = 0.5f),
        inactiveTickColor = NocturnePalette.Secondary.copy(alpha = 0.7f)
    )
    Slider(
        value = value,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        valueRange = valueRange,
        steps = steps,
        colors = colors,
        interactionSource = interactionSource,
        modifier = modifier,
        thumb = {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .background(NocturnePalette.Surface, CircleShape)
                    .padding(3.dp)
                    .background(NocturnePalette.Accent, CircleShape)
            )
        },
        track = { sliderState ->
            SliderDefaults.Track(
                sliderState = sliderState,
                modifier = Modifier.height(4.dp),
                colors = colors,
                drawStopIndicator = null,
                drawTick = { offset, color ->
                    drawCircle(color = color, radius = 1.dp.toPx(), center = offset)
                },
                thumbTrackGapSize = 0.dp,
                trackInsideCornerSize = 0.dp
            )
        }
    )
}

/**
 * 여러 줄로 넘어갈 수 있는 설명 문구. 한글이 낱말 중간에서 끊기지 않도록
 * 낱말 안 글자 사이에 WORD JOINER(U+2060)를 넣어 띄어쓰기에서만 줄을 바꾼다.
 */
@Composable
private fun Caption(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = NocturnePalette.Secondary
) {
    Text(
        text = remember(text) { text.keepWordsTogether() },
        style = NocturneType.Caption,
        color = color,
        modifier = modifier.semantics { contentDescription = text }
    )
}

private fun String.keepWordsTogether(): String = buildString(length * 2) {
    for (index in this@keepWordsTogether.indices) {
        val current = this@keepWordsTogether[index]
        append(current)
        val next = this@keepWordsTogether.getOrNull(index + 1) ?: break
        if (!current.isWhitespace() && !next.isWhitespace()) append('\u2060')
    }
}

// ---------------------------------------------------------------------------
// 상단
// ---------------------------------------------------------------------------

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
            style = NocturneType.Title,
            color = NocturnePalette.Ink
        )

        Surface(
            shape = CircleShape,
            color = NocturnePalette.Surface,
            border = RimStroke,
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onDeviceStatusClick)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = statusText,
                    style = NocturneType.Caption,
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
        border = BorderStroke(1.dp, NocturnePalette.Error.copy(alpha = 0.22f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = NocturnePalette.OnErrorContainer,
                modifier = Modifier.size(20.dp)
            )
            Caption(
                text = "정각에 정확히 울리려면 알람 권한이 필요합니다.",
                color = NocturnePalette.OnErrorContainer,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NocturnePalette.Error,
                    contentColor = NocturnePalette.OnAccent
                )
            ) {
                Text(
                    text = "권한 허용",
                    style = NocturneType.Label,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 문자판
// ---------------------------------------------------------------------------

@Composable
private fun ChimeDialSection(
    isEnabled: Boolean,
    hero: HeroDisplay,
    hourProgress: Float,
    spokenSummary: String,
    onToggleEnabled: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        ChimeDial(
            isEnabled = isEnabled,
            hero = hero,
            hourProgress = hourProgress,
            spokenSummary = spokenSummary
        )

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = NocturnePalette.Surface,
            border = RimStroke
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "정각 알림",
                    style = NocturneType.Body,
                    color = NocturnePalette.Ink,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = isEnabled,
                    onCheckedChange = onToggleEnabled,
                    colors = nocturneSwitchColors()
                )
            }
        }
    }
}

@Composable
private fun ChimeDial(
    isEnabled: Boolean,
    hero: HeroDisplay,
    hourProgress: Float,
    spokenSummary: String
) {
    val progress by animateFloatAsState(
        targetValue = if (hero.isScheduled) hourProgress.coerceIn(0f, 1f) else 0f,
        animationSpec = tween(durationMillis = 600),
        label = "DialProgress"
    )

    // 문자판 안의 큰 숫자는 그림의 일부라 크기를 dp로 고정한다(글꼴 크기 설정에 넘치지 않게).
    val density = LocalDensity.current
    val primarySize = with(density) { (if (hero.period != null) 46.dp else 30.dp).toSp() }
    val periodSize = with(density) { 17.dp.toSp() }

    Box(
        modifier = Modifier
            .size(248.dp)
            .clearAndSetSemantics {
                contentDescription = spokenSummary.ifEmpty { hero.primary }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawChimeDial(
                progress = progress,
                isLive = isEnabled && hero.isScheduled
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 40.dp)
        ) {
            Text(
                text = hero.overline,
                style = NocturneType.Caption,
                color = NocturnePalette.Secondary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row {
                if (hero.period != null) {
                    Text(
                        text = hero.period,
                        style = TextStyle(
                            fontSize = periodSize,
                            fontWeight = FontWeight.Medium,
                            color = NocturnePalette.Secondary
                        ),
                        modifier = Modifier
                            .alignByBaseline()
                            .padding(end = 6.dp)
                    )
                }
                Text(
                    text = hero.primary,
                    style = TextStyle(
                        fontSize = primarySize,
                        fontWeight = if (hero.period != null) FontWeight.Light else FontWeight.Normal,
                        fontFeatureSettings = "tnum",
                        color = if (hero.isScheduled) NocturnePalette.Ink else NocturnePalette.Secondary
                    ),
                    maxLines = 1,
                    modifier = Modifier.alignByBaseline()
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = hero.caption,
                style = if (hero.isScheduled) NocturneType.Label else NocturneType.Caption,
                color = if (hero.isScheduled) NocturnePalette.Brass else NocturnePalette.Secondary,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
    }
}

/**
 * 60칸 분 눈금. 12시 방향 황동색 지표가 "정각"이고, 이번 시간에 지나간 분만큼
 * 파란 눈금이 그 지표를 향해 차오른다.
 */
private fun DrawScope.drawChimeDial(
    progress: Float,
    isLive: Boolean
) {
    val outerRadius = size.minDimension / 2f - 1.dp.toPx()
    val trackRadius = outerRadius - 20.dp.toPx()
    val litTicks = progress * 60f

    fun pointAt(radius: Float, degrees: Float): Offset {
        val radians = degrees * PI / 180.0
        return Offset(
            x = center.x + (radius * cos(radians)).toFloat(),
            y = center.y + (radius * sin(radians)).toFloat()
        )
    }

    if (isLive) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    NocturnePalette.Accent.copy(alpha = 0.09f),
                    Color.Transparent
                ),
                center = center,
                radius = outerRadius
            ),
            radius = outerRadius,
            center = center
        )
    }

    drawCircle(
        color = NocturnePalette.Outline.copy(alpha = if (isLive) 0.9f else 0.55f),
        radius = trackRadius,
        center = center,
        style = Stroke(width = 1.dp.toPx())
    )

    for (tick in 0 until 60) {
        val isIndex = tick == 0
        val isMajor = tick % 5 == 0
        val isLit = isLive && !isIndex && tick <= litTicks
        val length = when {
            isIndex -> 14.dp.toPx()
            isMajor -> 10.dp.toPx()
            else -> 5.dp.toPx()
        }
        val color = when {
            isIndex && isLive -> NocturnePalette.Brass
            isIndex -> NocturnePalette.Secondary.copy(alpha = 0.5f)
            isLit -> NocturnePalette.Accent.copy(alpha = 0.55f + 0.45f * (tick / litTicks))
            isMajor -> NocturnePalette.Secondary.copy(alpha = 0.5f)
            else -> NocturnePalette.Secondary.copy(alpha = 0.24f)
        }
        val degrees = -90f + tick * 6f
        drawLine(
            color = color,
            start = pointAt(outerRadius - length, degrees),
            end = pointAt(outerRadius, degrees),
            strokeWidth = when {
                isIndex -> 2.5.dp.toPx()
                isMajor -> 1.8.dp.toPx()
                isLit -> 1.6.dp.toPx()
                else -> 1.2.dp.toPx()
            },
            cap = StrokeCap.Round
        )
    }

    if (isLive && progress > 0f) {
        val head = pointAt(trackRadius, -90f + progress * 360f)
        drawCircle(
            color = NocturnePalette.Accent.copy(alpha = 0.2f),
            radius = 9.dp.toPx(),
            center = head
        )
        drawCircle(
            color = NocturnePalette.Accent,
            radius = 4.dp.toPx(),
            center = head
        )
    }
}

// ---------------------------------------------------------------------------
// 알림 방식
// ---------------------------------------------------------------------------

@Composable
private fun ChimeModeSection(
    selectedMode: ChimeMode,
    onSelectMode: (ChimeMode) -> Unit
) {
    val manualModes = remember { ChimeMode.entries.filter { it != ChimeMode.FOLLOW_SYSTEM } }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(title = "알림 방식")

        Column(
            modifier = Modifier.selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val followSelected = selectedMode == ChimeMode.FOLLOW_SYSTEM
            SelectableSurface(
                selected = followSelected,
                onClick = { onSelectMode(ChimeMode.FOLLOW_SYSTEM) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = ChimeMode.FOLLOW_SYSTEM.labelKo(),
                        style = NocturneType.Body,
                        color = NocturnePalette.Ink,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "자동",
                        style = NocturneType.Caption,
                        color = if (followSelected) NocturnePalette.Accent else NocturnePalette.Secondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                manualModes.forEach { mode ->
                    SelectableSurface(
                        selected = mode == selectedMode,
                        onClick = { onSelectMode(mode) },
                        modifier = Modifier
                            .weight(if (mode == ChimeMode.SOUND_AND_VIBRATE) 1.5f else 1f)
                            .height(44.dp)
                    ) {
                        Text(
                            text = mode.labelKo(),
                            style = NocturneType.Label,
                            color = NocturnePalette.Ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Caption(text = selectedMode.descriptionKo())
    }
}

// ---------------------------------------------------------------------------
// 활동 시간
// ---------------------------------------------------------------------------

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
    val rangeCopy = when {
        isAllDay -> "하루 24시간, 매시 정각에 울립니다."
        startHour == endHour -> "매일 %02d:00 정각에 한 번 울립니다.".format(startHour)
        startHour > endHour ->
            "%02d:00부터 다음 날 %02d:00까지, 매시 정각에 울립니다.".format(startHour, endHour)
        else -> "%02d:00부터 %02d:00까지, 매시 정각에 울립니다.".format(startHour, endHour)
    }

    Surface(
        shape = PanelShape,
        color = NocturnePalette.Surface,
        border = RimStroke
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "활동 시간",
                    style = NocturneType.Section,
                    color = NocturnePalette.Ink,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "24시간",
                    style = NocturneType.Caption,
                    color = if (isAllDay) NocturnePalette.Accent else NocturnePalette.Secondary
                )
                Spacer(modifier = Modifier.width(10.dp))
                Switch(
                    checked = isAllDay,
                    onCheckedChange = onToggleAllDay,
                    colors = nocturneSwitchColors(),
                    modifier = Modifier.semantics { contentDescription = "24시간 내내 울리기" }
                )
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

            Caption(text = rangeCopy)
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
                    isNext -> NocturnePalette.Brass
                    else -> NocturnePalette.Accent.copy(alpha = 0.6f)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp)
                        .clip(RoundedCornerShape(2.dp))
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
                    style = NocturneType.Micro,
                    color = NocturnePalette.Faint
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
    Row(
        modifier = modifier
            .clip(InsetShape)
            .background(NocturnePalette.Subtle)
            .clickable(onClick = onClick, role = Role.Button)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = NocturneType.Caption,
            color = NocturnePalette.Secondary
        )
        Text(
            text = "%02d:00".format(hour),
            style = NocturneType.Numeric,
            color = NocturnePalette.Ink
        )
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
                .padding(bottom = 28.dp)
                .selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = NocturneType.Section,
                color = NocturnePalette.Ink,
                modifier = Modifier.padding(bottom = 6.dp)
            )
            for (row in 0 until 6) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (col in 0 until 4) {
                        val hour = row * 4 + col
                        val selected = hour == selectedHour
                        SelectableSurface(
                            selected = selected,
                            onClick = { onSelectHour(hour) },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = InsetShape,
                            restColor = NocturnePalette.Subtle
                        ) {
                            Text(
                                text = "%02d:00".format(hour),
                                style = NocturneType.Value,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = NocturnePalette.Ink
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 시보음
// ---------------------------------------------------------------------------

@Composable
private fun SoundPresetSection(
    selectedSound: ChimeSound,
    previewingSound: ChimeSound?,
    onSelectSound: (ChimeSound) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(title = "시보음", trailing = "탭하면 미리 들립니다")
        Column(
            modifier = Modifier.selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChimeSound.entries.chunked(2).forEach { rowSounds ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowSounds.forEach { sound ->
                        SoundTile(
                            sound = sound,
                            selected = sound == selectedSound,
                            isPreviewing = sound == previewingSound,
                            onClick = { onSelectSound(sound) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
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

    SelectableSurface(
        selected = selected,
        onClick = onClick,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = sound.labelKo(),
                    style = NocturneType.Body,
                    color = NocturnePalette.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = sound.durationLabelKo(),
                    style = NocturneType.Caption.copy(fontFeatureSettings = "tnum"),
                    color = NocturnePalette.Secondary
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
}

@Composable
private fun SoundWaveformGlyph(
    bars: List<Float>,
    active: Boolean,
    pulseScale: Float
) {
    val barColor = if (active) NocturnePalette.Accent else NocturnePalette.Faint
    Canvas(modifier = Modifier.size(width = 34.dp, height = 20.dp)) {
        val barWidth = 2.dp.toPx()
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

// ---------------------------------------------------------------------------
// 진동
// ---------------------------------------------------------------------------

@Composable
private fun VibrationSection(
    selectedPattern: VibrationPattern,
    intensity: Int,
    hasAmplitudeControl: Boolean,
    previewingVibration: VibrationPattern?,
    onSelectPattern: (VibrationPattern) -> Unit,
    onChangeIntensity: (Int) -> Unit
) {
    val savedLevel = SettingsCodec.sanitizeVibrationIntensity(intensity)
    // 슬라이더를 끄는 동안에도 리듬 그림이 바로 따라오도록 화면에서만 쓰는 임시 값.
    var level by remember(savedLevel) { mutableIntStateOf(savedLevel) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(title = "진동", trailing = "탭하면 미리 울립니다")

        Column(
            modifier = Modifier.selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VibrationPattern.entries.chunked(2).forEach { rowPatterns ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowPatterns.forEach { pattern ->
                        VibrationTile(
                            pattern = pattern,
                            intensity = level,
                            hasAmplitudeControl = hasAmplitudeControl,
                            selected = pattern == selectedPattern,
                            isPreviewing = pattern == previewingVibration,
                            onClick = { onSelectPattern(pattern) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = NocturnePalette.Surface,
            border = RimStroke
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "진동 세기",
                        style = NocturneType.Label,
                        color = NocturnePalette.Ink,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = NextChimeFormatter.formatVibrationIntensity(level),
                        style = NocturneType.Value,
                        color = NocturnePalette.Accent
                    )
                }

                NocturneSlider(
                    value = level.toFloat(),
                    onValueChange = { raw ->
                        level = SettingsCodec.sanitizeVibrationIntensity(raw.roundToInt())
                    },
                    onValueChangeFinished = { onChangeIntensity(level) },
                    valueRange = ChimeSettings.MIN_VIBRATION_INTENSITY.toFloat()..
                        ChimeSettings.MAX_VIBRATION_INTENSITY.toFloat(),
                    steps = ChimeSettings.MAX_VIBRATION_INTENSITY -
                        ChimeSettings.MIN_VIBRATION_INTENSITY - 1,
                    modifier = Modifier.semantics {
                        contentDescription = "진동 세기"
                        stateDescription = NextChimeFormatter.formatVibrationIntensity(level)
                    }
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "약하게", style = NocturneType.Micro, color = NocturnePalette.Faint)
                    Text(text = "강하게", style = NocturneType.Micro, color = NocturnePalette.Faint)
                }

                Spacer(modifier = Modifier.height(10.dp))
                Caption(
                    text = if (hasAmplitudeControl) {
                        "기기 설정의 진동 세기도 함께 적용됩니다."
                    } else {
                        "이 기기는 진동의 길이로 세기를 조절합니다."
                    }
                )
            }
        }
    }
}

@Composable
private fun VibrationTile(
    pattern: VibrationPattern,
    intensity: Int,
    hasAmplitudeControl: Boolean,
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
    val spec = remember(pattern, intensity) { VibrationPatternSpec.forPattern(pattern, intensity) }

    SelectableSurface(
        selected = selected,
        onClick = onClick,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = pattern.labelKo(),
                style = NocturneType.Body,
                color = NocturnePalette.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            HapticRhythmGlyph(
                spec = spec,
                hasAmplitudeControl = hasAmplitudeControl,
                active = selected || isPreviewing
            )
        }
    }
}

/** 시간 축 위에 진동이 울리는 구간을 그린다. 막대의 길이는 지속 시간, 높이는 세기다. */
@Composable
private fun HapticRhythmGlyph(
    spec: VibrationSpec,
    hasAmplitudeControl: Boolean,
    active: Boolean
) {
    val barColor = if (active) NocturnePalette.Accent else NocturnePalette.Faint
    val timings = if (hasAmplitudeControl) spec.timingsMs else spec.fallbackTimingsMs

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(18.dp)
    ) {
        val centerY = size.height / 2f
        drawLine(
            color = NocturnePalette.Outline,
            start = Offset(0f, centerY),
            end = Offset(size.width, centerY),
            strokeWidth = 1.dp.toPx()
        )

        var cursorMs = 0L
        timings.forEachIndexed { index, durationMs ->
            val amplitude = when {
                hasAmplitudeControl -> spec.amplitudes.getOrElse(index) { 0 }
                index % 2 == 1 -> 255
                else -> 0
            }
            if (amplitude > 0 && durationMs > 0L) {
                val x = (cursorMs / RHYTHM_AXIS_MS) * size.width
                val width = ((durationMs / RHYTHM_AXIS_MS) * size.width).coerceAtLeast(3.dp.toPx())
                val barHeight = size.height * (amplitude / 255f).coerceIn(0.22f, 1f)
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(x, centerY - barHeight / 2f),
                    size = Size(width.coerceAtMost(size.width - x), barHeight),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
            }
            cursorMs += durationMs
        }
    }
}

// ---------------------------------------------------------------------------
// 반복 울림
// ---------------------------------------------------------------------------

@Composable
private fun RepeatSection(
    repeatCount: Int,
    repeatIntervalMs: Int,
    onChangeRepeatCount: (Int) -> Unit,
    onChangeRepeatIntervalMs: (Int) -> Unit
) {
    val sanitizedCount = SettingsCodec.sanitizeRepeatCount(repeatCount)
    val sanitizedIntervalMs = SettingsCodec.sanitizeRepeatIntervalMs(repeatIntervalMs)
    val maxStep = ChimeSettings.MAX_REPEAT_INTERVAL_MS / ChimeSettings.REPEAT_INTERVAL_STEP_MS
    var sliderStep by remember(sanitizedIntervalMs) {
        mutableIntStateOf(sanitizedIntervalMs / ChimeSettings.REPEAT_INTERVAL_STEP_MS)
    }

    Surface(
        shape = PanelShape,
        color = NocturnePalette.Surface,
        border = RimStroke
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "반복 울림",
                    style = NocturneType.Section,
                    color = NocturnePalette.Ink,
                    modifier = Modifier
                        .weight(1f)
                        .alignByBaseline()
                )
                Text(
                    text = NextChimeFormatter.formatRepeatSummary(
                        repeatCount = sanitizedCount,
                        intervalMs = sliderStep * ChimeSettings.REPEAT_INTERVAL_STEP_MS
                    ),
                    style = NocturneType.Value,
                    color = NocturnePalette.Accent,
                    modifier = Modifier.alignByBaseline()
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (count in ChimeSettings.MIN_REPEAT_COUNT..ChimeSettings.MAX_REPEAT_COUNT) {
                    val selected = count == sanitizedCount
                    SelectableSurface(
                        selected = selected,
                        onClick = { onChangeRepeatCount(count) },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = InsetShape,
                        restColor = NocturnePalette.Subtle
                    ) {
                        Text(
                            text = "${count}회",
                            style = NocturneType.Value.copy(
                                fontSize = NocturneType.Label.fontSize,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = NocturnePalette.Ink
                        )
                    }
                }
            }

            AnimatedVisibility(visible = sanitizedCount > 1) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "반복 간격",
                            style = NocturneType.Label,
                            color = NocturnePalette.Ink,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = NextChimeFormatter.formatRepeatInterval(
                                sliderStep * ChimeSettings.REPEAT_INTERVAL_STEP_MS
                            ),
                            style = NocturneType.Value,
                            color = NocturnePalette.Accent
                        )
                    }

                    NocturneSlider(
                        value = sliderStep.toFloat(),
                        onValueChange = { raw ->
                            sliderStep = raw.roundToInt().coerceIn(0, maxStep)
                        },
                        onValueChangeFinished = {
                            onChangeRepeatIntervalMs(sliderStep * ChimeSettings.REPEAT_INTERVAL_STEP_MS)
                        },
                        valueRange = 0f..maxStep.toFloat(),
                        steps = maxStep - 1,
                        modifier = Modifier.semantics { contentDescription = "반복 간격" }
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf("0.0초", "0.4초", "0.8초").forEach { tick ->
                            Text(
                                text = tick,
                                style = NocturneType.Micro,
                                color = NocturnePalette.Faint
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Caption(text = "횟수와 간격은 시보음과 진동에 함께 적용됩니다.")
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 표시 문구
// ---------------------------------------------------------------------------

private fun ChimeMode.labelKo(): String = when (this) {
    ChimeMode.FOLLOW_SYSTEM -> "폰 모드 따르기"
    ChimeMode.SOUND -> "소리"
    ChimeMode.VIBRATE -> "진동"
    ChimeMode.SOUND_AND_VIBRATE -> "소리+진동"
    ChimeMode.MUTE -> "무음"
}

private fun ChimeMode.descriptionKo(): String = when (this) {
    ChimeMode.FOLLOW_SYSTEM ->
        "폰이 소리 모드면 시보음, 진동 모드면 진동으로 알립니다. 무음이나 방해금지 중에는 건너뜁니다."
    ChimeMode.SOUND ->
        "폰이 진동·무음이어도 부드러운 시보음으로 알립니다. 방해금지 중에는 건너뜁니다."
    ChimeMode.VIBRATE ->
        "소리 없이 진동으로만 알립니다. 방해금지 중에는 건너뜁니다."
    ChimeMode.SOUND_AND_VIBRATE ->
        "시보음과 진동을 함께 울립니다. 방해금지 중에는 건너뜁니다."
    ChimeMode.MUTE ->
        "정각 시보가 꺼져 있어 알람을 예약하지 않습니다."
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
