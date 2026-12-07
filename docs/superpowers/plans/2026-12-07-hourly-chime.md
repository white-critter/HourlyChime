# HourlyChime Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build HourlyChime, a minimal single-screen Android hourly chime app that leaves zero notification-shade clutter while supporting customizable sound/vibration presets, active hours, and Android 17 (Galaxy S25 Edge) background audio compatibility.

**Architecture:** Single `:app` module with pure-Kotlin domain logic (`NextChimeCalculator`, `ChimeActionResolver`, `SettingsCodec`, `ChimeToneGenerator`, `ChimeTriggerPolicy`) isolated for fast JVM unit tests, backed by Preferences DataStore, exact-alarm chaining via `AlarmManager.setExactAndAllowWhileIdle`, direct `BroadcastReceiver.goAsync()` playback on API 26–36 (and vibration-only on API 37+), and a 1–2s `specialUse` transient foreground service with 10-second notification deferral (`FOREGROUND_SERVICE_DEFERRED`) strictly for API 37+ audible chimes.

**Tech Stack:** Kotlin 2.2.21, AGP 9.5.3 (built-in Kotlin — do NOT apply `org.jetbrains.kotlin.android`), Gradle 9.9.2, Jetpack Compose (BOM 2025.10.01) + Material 3, AndroidX Preferences DataStore, JUnit 4.13.2.

**Spec:** `docs/superpowers/specs/2026-12-07-hourly-chime-design.md`

## Global Constraints

- Project root: `C:\Users\wclov\workspace\HourlyChime`, package/namespace `com.hourlychime`.
- SDK levels: `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`.
- Local JDK/SDK: System `JAVA_HOME` is JDK 8; every Gradle invocation MUST set `JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"` (Java 25.0.4.1) and `local.properties` MUST set `sdk.dir=C\:\\Users\\wclov\\AppData\\Local\\Android\\Sdk`.
- AGP 9.5.3 built-in Kotlin: apply `com.android.application` and `org.jetbrains.kotlin.plugin.compose` only; never apply `org.jetbrains.kotlin.android`; set `compileOptions` to `JavaVersion.VERSION_17` without forcing a `jvmToolchain` download.
- Zero `POST_NOTIFICATIONS` permission in `AndroidManifest.xml` (and verified absent from merged manifest).
- Zero persistent Foreground Service and zero `AlarmManager.setAlarmClock()`.
- All synthesized chime sounds MUST be `<= 1500ms` (44.1kHz, 16-bit mono PCM) with `>= 5ms` fade-in/out; all vibration patterns MUST be `<= 1000ms`.
- Background chime playback MUST NOT call `AudioManager.requestAudioFocus()`.
- DND active (`INTERRUPTION_FILTER_PRIORITY`, `NONE`, `ALARMS`) or active call (`MODE_IN_CALL`, `MODE_IN_COMMUNICATION`, `MODE_RINGTONE`) skips chime playback in ALL modes while preserving the next-hour alarm chain.

## Review Focus

- **Early or exact-millisecond `AlarmManager` wakeup (`13:59:59.950` or `14:00:00.000`)**: Must still play the 14:00 chime (grace check permits slight early wakeups) and chain to `15:00`, never scheduling `14:00` twice — pinned in Task 2 (`NextChimeCalculatorTest`) and Task 5 (`ChimeTriggerPolicyTest`).
- **DST transitions & cross-midnight / single-hour active windows (`22:00..02:00`, `14:00..14:00`)**: Must never infinite-loop or miscalculate the next valid hour across midnight or DST spring-forward/fall-back — pinned in Task 2 (`NextChimeCalculatorTest`).
- **Corrupt/unknown persisted DataStore strings or out-of-range hours (`-1`, `24`)**: Must fall back safely to spec defaults instead of crashing on `enum.valueOf()` — pinned in Task 3 (`SettingsCodecTest`).
- **PCM clipping, duration overflow, or speaker pop/click**: Every preset must stay strictly `<= 1500ms`, stay non-silent without integer overflow, and begin/end near zero amplitude — pinned in Task 4 (`ChimeToneGeneratorTest`).
- **Revoked exact-alarm permission, missing vibrator hardware, or API 37+ `ForegroundServiceStartNotAllowedException`**: Must never crash the app or receiver; `ChimeScheduler` returns `ScheduleResult.PermissionMissing`, `ChimePlayer` guards `hasVibrator()`, and API 37+ FGS failure falls back to vibration when appropriate — pinned in Task 4 (`VibrationPatternSpecTest`) and Task 5 (`ChimeTriggerPolicyTest`).

---

## File Structure

- Root build/config: `.gitignore`, `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `local.properties` (gitignored), `gradle/libs.versions.toml`, `gradle/wrapper/*`, `gradlew`, `gradlew.bat`
- App module config & manifest: `app/build.gradle.kts`, `app/proguard-rules.pro`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/values/strings.xml`, `app/src/main/res/values/themes.xml`, `app/src/main/res/drawable/ic_chime_notification.xml`, `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` (+ foreground/background vectors)
- Domain (`app/src/main/java/com/hourlychime/domain/`): `ChimeModels.kt`, `NextChimeCalculator.kt`, `ChimeActionResolver.kt`
- Data (`app/src/main/java/com/hourlychime/data/`): `SettingsCodec.kt`, `SettingsRepository.kt`
- Playback (`app/src/main/java/com/hourlychime/playback/`): `ChimeToneGenerator.kt`, `VibrationPatternSpec.kt`, `ChimePlayer.kt`, `ChimePlaybackService.kt`
- Alarm (`app/src/main/java/com/hourlychime/alarm/`): `ChimeTriggerPolicy.kt`, `ChimeScheduler.kt`, `HourlyChimeReceiver.kt`, `RescheduleReceiver.kt`
- UI (`app/src/main/java/com/hourlychime/ui/` & root): `MainUiState.kt`, `NextChimeFormatter.kt`, `MainViewModel.kt`, `MainScreen.kt`, `theme/Theme.kt`, `MainActivity.kt`
- Unit tests (`app/src/test/java/com/hourlychime/`): `domain/NextChimeCalculatorTest.kt`, `domain/ChimeActionResolverTest.kt`, `data/SettingsCodecTest.kt`, `playback/ChimeToneGeneratorTest.kt`, `playback/VibrationPatternSpecTest.kt`, `alarm/ChimeTriggerPolicyTest.kt`, `ui/NextChimeFormatterTest.kt`

---

### Task 1: Project Scaffold, Gradle/AGP 9.5.3 Setup, Manifest & Git Init

**Files:**
- Create: `.gitignore`, `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `local.properties`, `gradle/libs.versions.toml`
- Create: `app/build.gradle.kts`, `app/proguard-rules.pro`, `app/src/main/AndroidManifest.xml`
- Create: `app/src/main/res/values/strings.xml`, `app/src/main/res/values/themes.xml`, `app/src/main/res/drawable/ic_chime_notification.xml`, `app/src/main/res/drawable/ic_launcher_foreground.xml`, `app/src/main/res/drawable/ic_launcher_background.xml`, `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`, `app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml`
- Create: `app/src/main/java/com/hourlychime/MainActivity.kt` (minimal Compose placeholder)
- Test: `app/src/test/java/com/hourlychime/SmokeTest.kt` (removed or kept minimal until Task 2 adds real tests)

**Interfaces:**
- Produces: Working Gradle 9.9.2 + AGP 9.5.3 + Compose 2025.10.01 + DataStore + Coroutines + JUnit 4 build in `C:\Users\wclov\workspace\HourlyChime`.

- [ ] **Step 1: Initialize git repo and create `.gitignore` + `local.properties`**

Initialize git in `C:\Users\wclov\workspace\HourlyChime` (`git init`). Add standard Android `.gitignore` (ignoring `local.properties`, `.gradle/`, `build/`, `app/build/`, `.idea/`, `*.iml`, `.DS_Store`). Create `local.properties` with `sdk.dir=C\:\\Users\\wclov\\AppData\\Local\\Android\\Sdk`.

- [ ] **Step 2: Create Gradle config files (`gradle/libs.versions.toml`, `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `app/build.gradle.kts`, `app/proguard-rules.pro`)**

Pin versions verified in local cache / Maven Central:
- `agp = "9.5.3"`, `kotlin = "2.2.21"`, `composeBom = "2025.10.01"`, `coreKtx = "1.15.0"`, `activityCompose = "1.11.0"`, `lifecycle = "2.9.4"`, `datastore = "1.1.7"`, `coroutines = "1.10.2"`, `junit = "4.13.2"`.
- Plugins in root `build.gradle.kts`: `alias(libs.plugins.android.application) apply false`, `alias(libs.plugins.kotlin.compose) apply false` (NO `kotlin-android`).
- In `app/build.gradle.kts`: `namespace = "com.hourlychime"`, `compileSdk = 36`, `minSdk = 26`, `targetSdk = 36`, `buildFeatures { compose = true }`, `compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }`, dependencies for `core-ktx`, `activity-compose`, `lifecycle-runtime-ktx`, `lifecycle-runtime-compose`, `lifecycle-viewmodel-compose`, Compose BOM + `ui`, `ui-graphics`, `ui-tooling-preview`, `material3`, `material-icons-extended`, `datastore-preferences`, `kotlinx-coroutines-android`, and `testImplementation(libs.junit)`.
- In `gradle.properties`: `org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8`, `android.useAndroidX=true`, `kotlin.code.style=official`.

- [ ] **Step 3: Bootstrap Gradle Wrapper 9.9.2**

Run in PowerShell with `JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"`:
`& "$env:USERPROFILE\.gradle\wrapper\dists\gradle-9.9.2-bin\97064c5p4ehinw82kldqczj5t\gradle-9.9.2\bin\gradle.bat" wrapper --gradle-version 9.9.2`
Expected: Creates `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, `gradle/wrapper/gradle-wrapper.properties`.

- [ ] **Step 4: Create `AndroidManifest.xml`, base resources, and minimal `MainActivity.kt`**

Declare ONLY these permissions in `AndroidManifest.xml` (strictly NO `POST_NOTIFICATIONS`):
- `android.permission.SCHEDULE_EXACT_ALARM`
- `android.permission.VIBRATE`
- `android.permission.WAKE_LOCK`
- `android.permission.RECEIVE_BOOT_COMPLETED`
- `android.permission.FOREGROUND_SERVICE`
- `android.permission.FOREGROUND_SERVICE_SPECIAL_USE`

Set `android:label="@string/app_name"` (`정각 시보`), adaptive launcher icon vectors, minimal monochrome `ic_chime_notification.xml` (24dp vector for internal deferred FGS notification), and placeholder `MainActivity` rendering `Text("정각 시보")`.

- [ ] **Step 5: Verify Gradle build & test runner**

Run (with `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"`):
`.\gradlew.bat :app:testDebugUnitTest :app:compileDebugKotlin`
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 6: Commit**

```powershell
git add -A
git commit -m "chore: scaffold HourlyChime Android project and docs"
```

---

### Task 2: Domain Models, `NextChimeCalculator`, and `ChimeActionResolver`

**Files:**
- Create: `app/src/main/java/com/hourlychime/domain/ChimeModels.kt`
- Create: `app/src/main/java/com/hourlychime/domain/NextChimeCalculator.kt`
- Create: `app/src/main/java/com/hourlychime/domain/ChimeActionResolver.kt`
- Test: `app/src/test/java/com/hourlychime/domain/NextChimeCalculatorTest.kt`
- Test: `app/src/test/java/com/hourlychime/domain/ChimeActionResolverTest.kt`

**Interfaces:**
- Produces:
  - `enum class ChimeMode { FOLLOW_SYSTEM, SOUND, VIBRATE, SOUND_AND_VIBRATE, MUTE }`
  - `enum class ChimeSound { SOFT_BELL, GENTLE_CHIME, WATER_DROP, WOOD_TICK, DIGITAL_BEEP }`
  - `enum class VibrationPattern { SINGLE_TAP, DOUBLE_TAP, GENTLE_PULSE, FIRM_DOUBLE }`
  - `data class ActiveHours(val isAllDay: Boolean = false, val startHour: Int = 9, val endHour: Int = 22)` with `fun containsHour(hour: Int): Boolean`
  - `data class ChimeSettings(val mode: ChimeMode = ChimeMode.FOLLOW_SYSTEM, val lastActiveMode: ChimeMode = ChimeMode.FOLLOW_SYSTEM, val activeHours: ActiveHours = ActiveHours(), val sound: ChimeSound = ChimeSound.SOFT_BELL, val vibrationPattern: VibrationPattern = VibrationPattern.SINGLE_TAP)` with `val isEnabled: Boolean get() = mode != ChimeMode.MUTE`
  - `enum class RingerState { NORMAL, VIBRATE, SILENT }`
  - `data class DeviceAudioState(val ringerState: RingerState, val isDndActive: Boolean, val isInCall: Boolean)`
  - `enum class SoundStream { NOTIFICATION, ALARM_GENTLE }`
  - `enum class VibrationChannel { NOTIFICATION, ALARM }`
  - `enum class SkipReason { MUTED, DND_ACTIVE, IN_CALL, DEVICE_SILENT }`
  - `sealed interface ChimeAction` (`data class Execute(val sound: ChimeSound?, val soundStream: SoundStream?, val vibration: VibrationPattern?, val vibrationChannel: VibrationChannel?)`, `data class Skip(val reason: SkipReason)`)
  - `object NextChimeCalculator { fun nextChimeTime(now: ZonedDateTime, activeHours: ActiveHours, isEnabled: Boolean, lastExpectedTrigger: ZonedDateTime? = null): ZonedDateTime? }`
  - `object ChimeActionResolver { fun resolve(settings: ChimeSettings, deviceState: DeviceAudioState): ChimeAction }`

- [ ] **Step 1: Write failing tests in `NextChimeCalculatorTest.kt` and `ChimeActionResolverTest.kt`**

`NextChimeCalculatorTest` cases:
- `returnsNullWhenDisabled` (`isEnabled = false` -> `null`)
- `returnsNextTopOfHourInsideActiveRange` (`14:23:10`, `09..22` -> `15:00:00`)
- `includesEndHourAndSkipsToNextMorning` (`21:30`, `09..22` -> `22:00`; `22:00:00`, `09..22` -> next day `09:00:00`)
- `allDayReturnsEveryHour` (`23:45`, `isAllDay = true` -> next day `00:00:00`)
- `crossMidnightRangeIncludesOvernightHours` (`22..02`: `21:30` -> `22:00`, `23:10` -> `00:00`, `02:00:00` -> `22:00` same day)
- `singleHourRangeFiresOncePerDay` (`14..14`: `14:00:00` -> next day `14:00:00`)
- `earlyAlarmWakeupNeverDuplicatesSameHour` (`now = 13:59:59.950`, `lastExpectedTrigger = 14:00:00.000`, `09..22` -> `15:00:00.000`)
- `handlesDstSpringForwardAndFallBackWithoutLooping` (e.g., `America/New_York` `2026-03-08T01:30` spring-forward skips non-existent 02:00 and yields `03:00` EDT; `2026-11-01T01:30-04:00` fall-back advances cleanly to the next distinct hour instant)

`ChimeActionResolverTest` cases:
- `mutedReturnsSkipMuted`
- `dndBlocksAllActiveModes` (`FOLLOW_SYSTEM`, `SOUND`, `VIBRATE`, `SOUND_AND_VIBRATE` all -> `Skip(DND_ACTIVE)`)
- `inCallBlocksAllActiveModes` (all active modes -> `Skip(IN_CALL)`)
- `followSystemMatchesRingerState` (`NORMAL` -> sound on `NOTIFICATION`; `VIBRATE` -> vibration on `NOTIFICATION`; `SILENT` -> `Skip(DEVICE_SILENT)`)
- `manualSoundUsesNotificationWhenNormalAndAlarmGentleWhenSilentOrVibrate`
- `manualVibrateAlwaysUsesAlarmVibrationChannel`
- `manualSoundAndVibrateCombinesBothRules`

- [ ] **Step 2: Run tests to verify they fail**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "com.hourlychime.domain.*"`
Expected: FAIL (unresolved references).

- [ ] **Step 3: Implement `ChimeModels.kt`, `NextChimeCalculator.kt`, and `ChimeActionResolver.kt`**

In `NextChimeCalculator.nextChimeTime`:
- Return `null` when `!isEnabled`.
- Compute `anchor = if (lastExpectedTrigger != null && lastExpectedTrigger.isAfter(now)) lastExpectedTrigger else now`.
- Step to `base = anchor.plusSeconds(1)` rounded up to the next top-of-hour (`truncatedTo(ChronoUnit.HOURS).let { if (it.isBefore(base)) it.plusHours(1) else it }`), iterating `plusHours(1)` up to 48 steps until `activeHours.containsHour(candidate.hour)` is true.
In `ChimeActionResolver.resolve`:
- Check `MUTE` first, then `isInCall`, then `isDndActive`, then branch cleanly on `settings.mode`.

- [ ] **Step 4: Run domain tests to verify they pass**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "com.hourlychime.domain.*"`
Expected: PASS (all tests green).

- [ ] **Step 5: Commit**

```powershell
git add app/src/main/java/com/hourlychime/domain app/src/test/java/com/hourlychime/domain
git commit -m "feat: add chime domain models, next-hour calculator, and action resolver"
```

---

### Task 3: Preferences DataStore Persistence (`SettingsCodec` & `SettingsRepository`)

**Files:**
- Create: `app/src/main/java/com/hourlychime/data/SettingsCodec.kt`
- Create: `app/src/main/java/com/hourlychime/data/SettingsRepository.kt`
- Test: `app/src/test/java/com/hourlychime/data/SettingsCodecTest.kt`

**Interfaces:**
- Consumes: `ChimeMode`, `ChimeSound`, `VibrationPattern`, `ActiveHours`, `ChimeSettings` from Task 2.
- Produces:
  - `object SettingsCodec`:
    - `fun decode(modeName: String?, lastActiveModeName: String?, isAllDay: Boolean?, startHour: Int?, endHour: Int?, soundName: String?, vibrationName: String?): ChimeSettings`
    - `fun withEnabled(current: ChimeSettings, enabled: Boolean): ChimeSettings`
    - `fun withMode(current: ChimeSettings, newMode: ChimeMode): ChimeSettings`
  - `class SettingsRepository(private val context: Context)`:
    - `val settingsFlow: Flow<ChimeSettings>`
    - `suspend fun getCurrentSettings(): ChimeSettings`
    - `suspend fun setEnabled(enabled: Boolean): ChimeSettings`
    - `suspend fun setMode(mode: ChimeMode): ChimeSettings`
    - `suspend fun setActiveHours(activeHours: ActiveHours): ChimeSettings`
    - `suspend fun setSound(sound: ChimeSound): ChimeSettings`
    - `suspend fun setVibrationPattern(pattern: VibrationPattern): ChimeSettings`

- [ ] **Step 1: Write failing tests in `SettingsCodecTest.kt`**

Test cases:
- `nullInputsProduceSpecDefaults` (`FOLLOW_SYSTEM`, `lastActiveMode = FOLLOW_SYSTEM`, `09..22`, `isAllDay = false`, `SOFT_BELL`, `SINGLE_TAP`)
- `corruptEnumStringsAndOutOfRangeHoursFallBackSafely` (unknown strings `"BAD"`, `startHour = -1`, `endHour = 25`, `lastActiveModeName = "MUTE"` -> safe defaults, `lastActiveMode != MUTE`)
- `toggleOffMovesToMuteAndPreservesLastActiveMode` (`VIBRATE` -> `withEnabled(false)` -> `mode = MUTE`, `lastActiveMode = VIBRATE`; then `withEnabled(true)` -> `mode = VIBRATE`)
- `selectingMuteSynchronizesOffAndSelectingActiveModeUpdatesLastActiveMode`

- [ ] **Step 2: Run test to verify it fails**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "com.hourlychime.data.SettingsCodecTest"`
Expected: FAIL.

- [ ] **Step 3: Implement `SettingsCodec.kt` and `SettingsRepository.kt`**

Use a top-level `private val Context.chimeDataStore by preferencesDataStore(name = "hourly_chime_settings")` singleton extension in `SettingsRepository.kt` to prevent multiple DataStore instances for the same file. Each mutation method updates preferences atomically via `edit` and returns the resulting `ChimeSettings`.

- [ ] **Step 4: Run data tests to verify they pass**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "com.hourlychime.data.SettingsCodecTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```powershell
git add app/src/main/java/com/hourlychime/data app/src/test/java/com/hourlychime/data
git commit -m "feat: add DataStore settings repository and safe codec"
```

---

### Task 4: PCM Tone Synthesis, Vibration Specs, and `ChimePlayer`

**Files:**
- Create: `app/src/main/java/com/hourlychime/playback/ChimeToneGenerator.kt`
- Create: `app/src/main/java/com/hourlychime/playback/VibrationPatternSpec.kt`
- Create: `app/src/main/java/com/hourlychime/playback/ChimePlayer.kt`
- Test: `app/src/test/java/com/hourlychime/playback/ChimeToneGeneratorTest.kt`
- Test: `app/src/test/java/com/hourlychime/playback/VibrationPatternSpecTest.kt`

**Interfaces:**
- Consumes: `ChimeSound`, `VibrationPattern`, `SoundStream`, `VibrationChannel` from Task 2.
- Produces:
  - `object ChimeToneGenerator`:
    - `const val DEFAULT_SAMPLE_RATE_HZ: Int = 44_100`
    - `fun generatePcm(sound: ChimeSound, sampleRateHz: Int = DEFAULT_SAMPLE_RATE_HZ): ShortArray`
    - `fun durationMs(sound: ChimeSound): Long`
  - `data class VibrationSpec(val timingsMs: LongArray, val amplitudes: IntArray)` with `val totalDurationMs: Long`
  - `object VibrationPatternSpec { fun forPattern(pattern: VibrationPattern): VibrationSpec }`
  - `class ChimePlayer(private val context: Context)`:
    - `suspend fun playSound(sound: ChimeSound, stream: SoundStream, isPreview: Boolean = false)`
    - `fun vibrate(pattern: VibrationPattern, channel: VibrationChannel)`
    - `fun stopPreview()`

- [ ] **Step 1: Write failing tests in `ChimeToneGeneratorTest.kt` and `VibrationPatternSpecTest.kt`**

`ChimeToneGeneratorTest` cases:
- `allPresetsHaveValidDurationUnder1500msAndNonZeroEnergy` (every `ChimeSound` produces non-empty PCM, `durationMs` in `250..1500`, peak amplitude between `3_000` and `32_767`)
- `allPresetsFadeInAndOutNearZeroToPreventClick` (`abs(pcm.first().toInt()) < 200` and `abs(pcm.last().toInt()) < 200` for every preset)
- `allFivePresetsProduceDistinctWaveforms` (pairwise distinct sample sizes or sample hashes)

`VibrationPatternSpecTest` cases:
- `allPatternsStayUnder1000msAndHaveMatchingTimingsAndAmplitudes` (for every `VibrationPattern`: `timingsMs.size == amplitudes.size`, `totalDurationMs in 80..1000`, all amplitudes in `0..255`, index 0 amplitude is `0` when initial delay is `0`)
- `exactSpecTimingsMatchDesign` (`SINGLE_TAP` -> `[0, 120]`, `DOUBLE_TAP` -> `[0, 80, 100, 80]`, `FIRM_DOUBLE` -> `[0, 180, 120, 180]`, `GENTLE_PULSE` total `220ms`)

- [ ] **Step 2: Run playback tests to verify they fail**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "com.hourlychime.playback.*"`
Expected: FAIL.

- [ ] **Step 3: Implement `ChimeToneGenerator.kt`, `VibrationPatternSpec.kt`, and `ChimePlayer.kt`**

Synthesis recipes in `ChimeToneGenerator`:
- `SOFT_BELL` (~900ms): 880Hz fundamental + 1760Hz (0.35) + 2640Hz (0.12) with smooth exponential decay and 8ms attack/fade-out.
- `GENTLE_CHIME` (~1000ms): two overlapping warm tones — E5 (659.25Hz) at 0..450ms followed by C5 (523.25Hz) at 320..1000ms, each with soft harmonic & decay.
- `WATER_DROP` (~350ms): upward sine pitch sweep 520Hz -> 1280Hz with crisp bell-shaped envelope.
- `WOOD_TICK` (~450ms): two short resonant taps at 0ms and 180ms (~1100Hz + 1650Hz fast decay 70ms each).
- `DIGITAL_BEEP` (~400ms): two clean classic watch beeps at 2048Hz (90ms on, 80ms off, 90ms on) with 5ms edge smoothing.
- Scale safely to ~0.75 headroom before clamping to `Short.MIN_VALUE..Short.MAX_VALUE`.

In `ChimePlayer`:
- `playSound`: maps `isPreview = true` -> `USAGE_MEDIA` (gain `1.0f`), `SoundStream.NOTIFICATION` -> `USAGE_NOTIFICATION` (gain `1.0f`), `SoundStream.ALARM_GENTLE` -> `USAGE_ALARM` (gain `0.5f`). Uses `AudioTrack.Builder()` with `MODE_STATIC`, writes PCM, calls `setVolume(gain)`, `play()`, delays `durationMs + 120ms`, then stops & releases in `finally`. Never calls `requestAudioFocus()`. When `isPreview = true`, cancels any in-flight preview `AudioTrack` first.
- `vibrate`: fetches `Vibrator` via `VibratorManager` on API 31+ (legacy `VIBRATOR_SERVICE` on API 26–30), returns early if `!vibrator.hasVibrator()`. Uses `VibrationEffect.createWaveform(timings, amplitudes, -1)` when `vibrator.hasAmplitudeControl()` else `VibrationEffect.createWaveform(timings, -1)`. On API 33+, passes `VibrationAttributes.createForUsage(USAGE_NOTIFICATION or USAGE_ALARM)`.

- [ ] **Step 4: Run playback tests to verify they pass**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "com.hourlychime.playback.*"`
Expected: PASS.

- [ ] **Step 5: Commit**

```powershell
git add app/src/main/java/com/hourlychime/playback app/src/test/java/com/hourlychime/playback
git commit -m "feat: add PCM chime synthesizer, vibration specs, and audio/haptic player"
```

---

### Task 5: Exact Alarm Scheduling, Hybrid API 37+ `ChimePlaybackService`, and Receivers

**Files:**
- Create: `app/src/main/java/com/hourlychime/alarm/ChimeTriggerPolicy.kt`
- Create: `app/src/main/java/com/hourlychime/alarm/ChimeScheduler.kt`
- Create: `app/src/main/java/com/hourlychime/playback/ChimePlaybackService.kt`
- Create: `app/src/main/java/com/hourlychime/alarm/HourlyChimeReceiver.kt`
- Create: `app/src/main/java/com/hourlychime/alarm/RescheduleReceiver.kt`
- Modify: `app/src/main/AndroidManifest.xml`
- Test: `app/src/test/java/com/hourlychime/alarm/ChimeTriggerPolicyTest.kt`

**Interfaces:**
- Consumes: `ChimeSettings`, `DeviceAudioState`, `RingerState`, `ChimeAction`, `NextChimeCalculator`, `ChimeActionResolver` (Task 2); `SettingsRepository` (Task 3); `ChimePlayer` (Task 4).
- Produces:
  - `object ChimeTriggerPolicy`:
    - `const val MAX_DELAY_MILLIS: Long = 120_000L`
    - `const val ANDROID_17_API_LEVEL: Int = 37`
    - `fun isWithinGraceWindow(nowMillis: Long, expectedTriggerMillis: Long): Boolean`
    - `fun requiresForegroundServiceForSound(sdkInt: Int): Boolean`
    - `fun isDndActive(interruptionFilter: Int): Boolean`
    - `fun isInCall(audioMode: Int): Boolean`
  - `sealed interface ScheduleResult { data class Scheduled(val triggerAt: ZonedDateTime) : ScheduleResult; data object Cancelled : ScheduleResult; data object PermissionMissing : ScheduleResult }`
  - `class ChimeScheduler(private val context: Context)`:
    - `fun canScheduleExactAlarms(): Boolean`
    - `fun scheduleNext(settings: ChimeSettings, now: ZonedDateTime = ZonedDateTime.now(), lastExpectedTrigger: ZonedDateTime? = null): ScheduleResult`
    - `fun cancel()`
  - `object DeviceStateReader { fun read(context: Context): DeviceAudioState }` (can live in `alarm/ChimeTriggerPolicy.kt` or `alarm/DeviceStateReader.kt`)

- [ ] **Step 1: Write failing tests in `ChimeTriggerPolicyTest.kt`**

Test cases:
- `withinGraceWindowAllowsOnTimeSlightEarlyAndUpToTwoMinutesLate` (`expected - 5_000`, `expected`, `expected + 120_000` -> `true`; `expected + 120_001` -> `false`; `expected <= 0L` -> `true` fallback)
- `requiresForegroundServiceOnlyOnApi37AndAbove` (`35` -> `false`, `36` -> `false`, `37` -> `true`, `38` -> `true`)
- `dndDetectionMatchesPriorityNoneAlarmsOnly` (`INTERRUPTION_FILTER_ALL` / `UNKNOWN` -> `false`; `PRIORITY` / `NONE` / `ALARMS` -> `true`)
- `inCallDetectionMatchesInCallCommunicationAndRingtone`

- [ ] **Step 2: Run alarm policy tests to verify they fail**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "com.hourlychime.alarm.ChimeTriggerPolicyTest"`
Expected: FAIL.

- [ ] **Step 3: Implement `ChimeTriggerPolicy.kt`, `ChimeScheduler.kt`, `ChimePlaybackService.kt`, `HourlyChimeReceiver.kt`, `RescheduleReceiver.kt`, and update `AndroidManifest.xml`**

Key implementation details pinned by spec:
- `ChimeScheduler`: uses fixed `REQUEST_CODE = 1001`, `FLAG_UPDATE_CURRENT or FLAG_IMMUTABLE`, `Intent(context, HourlyChimeReceiver::class.java).setAction(ACTION_HOURLY_CHIME).putExtra(EXTRA_EXPECTED_TRIGGER_MILLIS, triggerMillis)`. Checks `canScheduleExactAlarms()` on API 31+ before calling `setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)`; catches `SecurityException` as `PermissionMissing`. Cancels when `!settings.isEnabled`.
- `HourlyChimeReceiver`: calls `goAsync()`, acquires 5s `PARTIAL_WAKE_LOCK` (`HourlyChime:Trigger`), launches coroutine on `Dispatchers.Default`:
  1. Loads latest `settings` via `SettingsRepository.getCurrentSettings()`.
  2. If `settings.isEnabled`, **immediately** calls `ChimeScheduler.scheduleNext(settings, now, expectedTrigger)` BEFORE playback so the hourly chain never breaks.
  3. Checks `isWithinGraceWindow(nowMillis, expectedTriggerMillis)`; skips playback if expired.
  4. Resolves action via `ChimeActionResolver.resolve(settings, DeviceStateReader.read(context))`.
  5. On `ChimeAction.Execute`:
     - If `sound != null && requiresForegroundServiceForSound(Build.VERSION.SDK_INT)`: calls `ContextCompat.startForegroundService(context, ChimePlaybackService.createIntent(...))`; catches `IllegalStateException` / `ForegroundServiceStartNotAllowedException` and falls back to `ChimePlayer.vibrate(...)` if vibration is present.
     - Else: executes vibration (if any) and `ChimePlayer.playSound(...)` (if any) directly inside `goAsync()`.
  6. Releases `WakeLock` and calls `pendingResult.finish()` in `finally`.
- `ChimePlaybackService`:
  - Creates silent `NotificationChannel("chime_service_internal", "정각 시보 재생", IMPORTANCE_MIN)` with `setSound(null, null)`, `enableVibration(false)`, `setShowBadge(false)`.
  - Builds notification with `.setSmallIcon(R.drawable.ic_chime_notification)`, `.setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_DEFERRED)`, `.setSilent(true)`, `.setPriority(NotificationCompat.PRIORITY_MIN)`.
  - Calls `ServiceCompat.startForeground(this, 2001, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)`.
  - Plays vibration + sound via `ChimePlayer`, then immediately calls `ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)` and `stopSelf(startId)` in `finally`.
- `RescheduleReceiver`: calls `goAsync()`, loads `SettingsRepository.getCurrentSettings()`, reschedules via `ChimeScheduler.scheduleNext(settings)` (or cancels if muted).
- `AndroidManifest.xml`: register `HourlyChimeReceiver` (`exported="false"`), `RescheduleReceiver` (`exported="false"` with system intent filters for `BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`, `MY_PACKAGE_REPLACED`, `android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`), and `ChimePlaybackService` (`exported="false"`, `android:foregroundServiceType="specialUse"`, `<property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" android:value="Brief hourly time chime audio playback (1-2s) triggered by exact alarm" />`).

- [ ] **Step 4: Run all tests and compile check**

Run: `.\gradlew.bat :app:testDebugUnitTest :app:compileDebugKotlin`
Expected: PASS and `BUILD SUCCESSFUL`.

- [ ] **Step 5: Commit**

```powershell
git add app/src/main/AndroidManifest.xml app/src/main/java/com/hourlychime/alarm app/src/main/java/com/hourlychime/playback/ChimePlaybackService.kt app/src/test/java/com/hourlychime/alarm
git commit -m "feat: add exact-alarm scheduling, receivers, and API 37 hybrid chime service"
```

---

### Task 6: Single-Screen Material 3 UI, `MainViewModel`, and End-to-End Verification

**Files:**
- Create: `app/src/main/java/com/hourlychime/ui/NextChimeFormatter.kt`
- Create: `app/src/main/java/com/hourlychime/ui/MainUiState.kt`
- Create: `app/src/main/java/com/hourlychime/ui/MainViewModel.kt`
- Create: `app/src/main/java/com/hourlychime/ui/theme/Theme.kt`
- Create: `app/src/main/java/com/hourlychime/ui/MainScreen.kt`
- Modify: `app/src/main/java/com/hourlychime/MainActivity.kt`
- Test: `app/src/test/java/com/hourlychime/ui/NextChimeFormatterTest.kt`

**Interfaces:**
- Consumes: `ChimeSettings`, `ChimeMode`, `ChimeSound`, `VibrationPattern`, `ActiveHours`, `NextChimeCalculator`, `ChimeActionResolver` (Task 2); `SettingsRepository` (Task 3); `ChimePlayer` (Task 4); `ChimeScheduler`, `DeviceStateReader` (Task 5).
- Produces: Complete single-screen Compose UI wired to `MainViewModel` and `MainActivity`.

- [ ] **Step 1: Write failing tests in `NextChimeFormatterTest.kt`**

Test cases:
- `formatsMutedState` (`isEnabled = false` -> `"꺼짐"`)
- `formatsMissingPermissionState` (`canScheduleExactAlarms = false` -> `"정확한 알람 권한 필요"`)
- `formatsSameDayMorningAndAfternoon` (e.g., `now = 2026-12-07 14:30`, `next = 2026-12-07 15:00` -> `"다음 시보: 오늘 오후 3:00"`; `09:00` -> `"다음 시보: 오늘 오전 9:00"`; `00:00` -> `"다음 시보: 내일 오전 12:00"` or `"다음 시보: 내일 오전 0:00"` — pin `"오늘/내일 오전/오후 h:00"` with 12-hour clock where 0h = `오전 12:00`, 12h = `오후 12:00`)
- `formatsNextDayMorning` (`now = 2026-12-07 22:30`, `next = 2026-12-08 09:00` -> `"다음 시보: 내일 오전 9:00"`)

- [ ] **Step 2: Run formatter test to verify it fails**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "com.hourlychime.ui.NextChimeFormatterTest"`
Expected: FAIL.

- [ ] **Step 3: Implement `NextChimeFormatter.kt`, `MainUiState.kt`, `MainViewModel.kt`, `Theme.kt`, `MainScreen.kt`, and `MainActivity.kt`**

UI & ViewModel behavior pinned by spec:
- `MainViewModel(application: Application)`:
  - Exposes `uiState: StateFlow<MainUiState>` and `snackbarMessages: SharedFlow<String>`.
  - `refreshEnvironmentState()` (called on init and `ON_RESUME`): re-checks `ChimeScheduler.canScheduleExactAlarms()` and `PowerManager.isIgnoringBatteryOptimizations(packageName)`; if enabled and permission granted, calls `ChimeScheduler.scheduleNext(settings)` and updates `nextChimeLabel`.
  - Setting mutations (`onToggleEnabled`, `onSelectMode`, `onToggleAllDay`, `onChangeStartHour`, `onChangeEndHour`, `onSelectSound`, `onSelectVibrationPattern`) persist via `SettingsRepository`, reschedule immediately via `ChimeScheduler`, and for `onSelectSound` / `onSelectVibrationPattern` trigger immediate 1x preview (`ChimePlayer.playSound(..., isPreview = true)` / `ChimePlayer.vibrate(...)`).
  - `onTestCurrentSettings()`: resolves `ChimeActionResolver.resolve(settings, DeviceStateReader.read(app))`; executes sound/vibration on `Execute`, or emits a concise Korean snackbar explanation on `Skip` (`무음 상태입니다`, `방해금지 모드가 켜져 있어 건너뜁니다`, `통화 중이라 건너뜁니다`, `기기가 무음 모드라 건너뜁니다`).
- `MainScreen.kt`: matches the exact single-screen wireframe in Section 5.5 of the spec (TopAppBar `"정각 시보"`, conditional Exact Alarm permission card with `"설정"` button opening `Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM`, Main ON/OFF card with `nextChimeLabel`, 5-chip `FlowRow` for `폰 모드 따르기 / 소리 / 진동 / 소리+진동 / 무음` + 1-line dynamic explanation, Active Hours card with `24시간 알림` switch + `시작`/`종료` hour selector dropdown/dialog for `00:00..23:00`, 5-item Chime Sound selector card with tap-to-preview, 4-item Vibration Pattern selector card with tap-to-preview, full-width `"현재 설정으로 테스트"` button, conditional quiet footer link `"정각이 밀린다면? 배터리 최적화 제외"` opening `Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`).
- `MainActivity.kt`: `enableEdgeToEdge()`, hosts `HourlyChimeTheme` + `MainScreen`, wires `LifecycleEventEffect(Lifecycle.Event.ON_RESUME)` -> `viewModel.refreshEnvironmentState()`.

- [ ] **Step 4: Run full unit test suite, build Debug APK, and audit merged manifest**

Run (with `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"`):
1. `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug`
   Expected: `BUILD SUCCESSFUL`, all unit tests pass, `app/build/outputs/apk/debug/app-debug.apk` produced.
2. Inspect merged manifest (`app/build/intermediates/merged_manifest/debug/processDebugMainManifest/AndroidManifest.xml`):
   - Assert `POST_NOTIFICATIONS` does **NOT** appear anywhere.
   - Assert `SCHEDULE_EXACT_ALARM`, `FOREGROUND_SERVICE_SPECIAL_USE`, `HourlyChimeReceiver`, `RescheduleReceiver`, and `ChimePlaybackService` **DO** appear.

- [ ] **Step 5: Commit**

```powershell
git add app/src/main/java/com/hourlychime app/src/test/java/com/hourlychime/ui
git commit -m "feat: add Material 3 single-screen UI, ViewModel, and end-to-end wiring"
```
