# HourlyChime — 정각 시보 안드로이드 앱 설계 문서

> [!NOTE]
> **프로젝트 규모**: 단일 화면 소규모 안드로이드 앱 프로젝트  
> **프로젝트 경로**: `C:\Users\wclov\workspace\HourlyChime`  
> **기준 기기**: Samsung Galaxy S25 Edge (Android 17 / One UI 9.0 포함, Android 8.0+ 지원)

---

## 1. 의도와 배경 (Intent & Why)

일상·업무·공부 중 시계를 수시로 보지 않고도 **정각마다 스치듯 시간의 흐름을 인지**할 수 있도록 돕는 초경량 안드로이드 정각 시보 앱이다.

핵심 경험은 **최소한의 존재감**이다.
- 화면을 내렸을 때 알림창(Notification Shade)의 알림 목록에 아무 항목도 뜨거나 쌓이지 않아야 한다.
- 평소 상태바에 상시 아이콘이나 알람시계 아이콘을 띄우지 않고, 백그라운드 배터리 소모도 사실상 0에 가깝게 유지한다.

---

## 2. 목표 / 비목표 / 절대 피해야 할 사항

### 목표 (Goals)
1. 매 정각(`HH:00:00`)에 정확하게 짧은 시보음 또는 진동(또는 둘 다)을 실행한다.
2. 알림창 목록·상태바·알림 기록(Notification History)에 흔적을 남기지 않는다.
3. 기본값으로 기기의 현재 모드(소리/진동/무음·방해금지)를 따르되, 앱 안에서 **폰 모드 따르기 / 소리 / 진동 / 소리+진동 / 무음**을 자유롭게 전환할 수 있다.
4. 활동 시간대(기본 `09:00 ~ 22:00`, 양끝 포함, 자정 넘김 지원, `24시간` 토글 지원)를 설정해 비활동 시간에는 울리지 않게 한다.
5. 시보음 프리셋(5종)과 진동 패턴 프리셋(4종)을 제공해 사용자가 미리듣기·미리느끼기 후 원하는 조합을 선택할 수 있다.
6. 기기 재부팅, 시각·시간대 변경, 앱 업데이트, 정확한 알람 권한 변경 후에도 자동으로 다음 정각 예약을 복구한다.
7. Galaxy S25 Edge(Android 17 / One UI 9.0)에서도 백그라운드 시보음과 진동이 안정적으로 동작한다.

### 비목표 (Non-Goals)
- 해제할 때까지 울리는 알람시계, 타이머, 분 단위(15분/30분 등) 주기 알림
- TTS 음성 시각 안내 ("지금은 3시입니다")
- 외부 사용자 오디오 파일(MP3 등) 불러오기
- 홈 화면 위젯, 퀵세팅 타일, Wear OS, 클라우드 동기화 (초기 버전 범위 외)

### 절대 피해야 할 사항 (Anti-Goals)
- 알림창을 내렸을 때 시보 알림 항목이 목록에 남아 있거나, 상태바에 상시 실행 아이콘·알람시계 아이콘이 떠 있는 것
- 상시 포그라운드 서비스 실행
- 불필요한 알림 권한(`POST_NOTIFICATIONS`) 요청 팝업
- 다중 화면이나 복잡한 설정으로 "단순한 정각 시보" 감각을 해치는 것

---

## 3. 환경 및 기술 제약 (Constraints)

### 로컬 개발 환경 (확인 완료)
- **프로젝트 폴더**: `C:\Users\wclov\workspace\HourlyChime`
- **Android SDK**: `C:\Users\wclov\AppData\Local\Android\Sdk` (`platforms/android-36`, `android-37.0`, `build-tools/35.0.0`, `36.0.0`)
- **JDK**: 시스템 기본 `JAVA_HOME`은 JDK 8이므로 Gradle 실행 시 Android Studio 내장 JBR(`C:\Program Files\Android\Android Studio\jbr`, Java `25.0.4.1`) 또는 호환 JDK를 명시해 빌드해야 한다.

### 플랫폼·스택 (설계자 결정)
- **기술 스택**: Kotlin + Jetpack Compose (Material 3) + Preferences DataStore, 단일 `:app` 모듈
- **SDK 타겟**: `minSdk = 26` (Android 8.0+), `compileSdk = 36`, `targetSdk = 36`
  - `targetSdk = 36` 선택 이유: Android 17(API 37) 기기에서 `targetSdk = 37`의 While-In-Use(WIU) 포그라운드 서비스 추가 제약을 피하면서도 `specialUse` 단기 포그라운드 서비스로 `USAGE_NOTIFICATION`·`USAGE_ALARM` 시보음을 모두 자연스럽게 재생하기 위함. *(향후 `targetSdk = 37` 상향 시에는 `SCHEDULE_EXACT_ALARM` + `USAGE_ALARM` 예외 경로로 전환 가능)*

### Android OS 및 Samsung One UI 제약
- **정확한 알람 (Android 12+ / API 31+)**: `SCHEDULE_EXACT_ALARM` 권한 선언 및 `AlarmManager.canScheduleExactAlarms()` 런타임 확인 필수 (`USE_EXACT_ALARM`은 알람시계·캘린더 전용 정책이므로 미사용).
- **백그라운드 진동 (Android 13+ / API 33+)**: `Vibrator.vibrate(effect, VibrationAttributes)`로 반드시 attentional usage(`USAGE_NOTIFICATION` 또는 `USAGE_ALARM`)를 전달해야 OS에 의해 무시되지 않는다.
- **백그라운드 오디오 제한 (Android 17+ / API 37+)**: Android 17부터는 `targetSdk`와 무관하게 `BroadcastReceiver`나 `SHORT_SERVICE`에서의 백그라운드 오디오 재생이 무음 차단된다. 따라서 API 37+에서 소리를 재생할 때만 `specialUse` 포그라운드 서비스를 1~2초간 띄웠다가 즉시 종료한다.
- **알림창 비노출 보장**:
  - `POST_NOTIFICATIONS` 런타임 권한을 요청하지 않는다.
  - API 26–36 및 API 37+ 진동 전용 실행에서는 알림·포그라운드 서비스를 전혀 사용하지 않는다.
  - API 37+ 소리 실행용 `specialUse` 서비스는 무음·최소 중요도(`IMPORTANCE_MIN`) 채널과 `FOREGROUND_SERVICE_DEFERRED`(기본 10초 알림 지연)를 사용하고 1~2초 안에 `stopForeground(STOP_FOREGROUND_REMOVE)` + `stopSelf()`로 종료하므로, 정상 동작 시 알림창에 표시되기 전에 종료된다.
- **Samsung One UI 9 (Galaxy S25 Edge) 절전 관리**: One UI의 '절전/초절전 앱' 대상이 되면 알람이 지연될 수 있으므로, 앱 최하단에 조용한 보조 링크로 배터리 최적화 제외 안내를 제공한다.

---

## 4. 검토한 구현 방식 (Approaches)

### 채택: 방식 A + Android 17+ 하이브리드 (사용자 선택)
- **공통 스케줄링**: `AlarmManager.setExactAndAllowWhileIdle(RTC_WAKEUP, nextHourMillis, pendingIntent)`로 다음 유효 정각 1건만 연쇄 예약.
- **Android 8–16 (API 26–36) & 진동 전용 실행**: `BroadcastReceiver.goAsync()` + 짧은 `PARTIAL_WAKE_LOCK`(최대 5초)에서 직접 `AudioTrack` / `Vibrator` 실행. 알림 API·포그라운드 서비스 완전 미사용.
- **Android 17+ (API 37+) 소리 재생 시에만**: `AlarmManager`의 공식 백그라운드 FGS 시작 허용 윈도우를 활용해 `ChimePlaybackService`(`foregroundServiceType="specialUse"`, `FOREGROUND_SERVICE_DEFERRED`)를 시작해 1~2초 시보음 재생 후 즉시 종료.
- **트레이드오프**:
  - 장점: Android 16 이하에서는 알림·FGS 0%, Android 17+(Galaxy S25 Edge)에서도 소리와 진동이 모두 안정적으로 울리며 10초 알림 지연 덕분에 알림창이 깨끗하게 유지된다. `POST_NOTIFICATIONS` 권한 팝업도 필요 없다.
  - 단점: API 37+ 대응을 위해 `specialUse` FGS와 내부용 무음 채널 코드가 추가되며, 드물게 OS 지연 예외 시 알림이 잠깐 깜빡일 수 있고 향후 Play 스토어 배포 시 `specialUse` 용도 소명이 필요하다.

### 미채택: 방식 B (`shortService` 단기 포그라운드 서비스 일괄 사용)
- Android 17의 Background Audio Hardening에서 `SHORT_SERVICE`가 명시적으로 오디오 허용 대상에서 제외되어 Android 17+ 소리 재생이 불가능하다. 또한 Android 11 이하 및 일부 제조사 UI에서 알림 깜빡임 위험이 있다.

### 제외 후보
- `WorkManager`: 정각 정확도 보장 불가(수~수십 분 지연).
- 상시 `ForegroundService` / `Notification.setTimeoutAfter`: 상태바·알림창·알림 기록에 흔적이 남아 핵심 반목표에 위배.
- `AlarmManager.setAlarmClock()`: 상태바와 잠금화면에 상시 알람시계 아이콘을 노출해 핵심 반목표에 위배.

---

## 5. 상세 동작 및 UX 설계

### 5.1 알림 방식 및 단일 상태 모델
- `ChimeMode` 5종:
  - `FOLLOW_SYSTEM` (**폰 모드 따르기 — 기본값**)
  - `SOUND` (**소리**)
  - `VIBRATE` (**진동**)
  - `SOUND_AND_VIBRATE` (**소리+진동**)
  - `MUTE` (**무음 / 꺼짐**)
- `lastActiveMode`: `MUTE`를 제외한 마지막 선택 모드를 저장 (최초 기본값 `FOLLOW_SYSTEM`).
- **상단 ON/OFF 스위치 ↔ `MUTE` 단일 상태 동기화 (설계자 결정)**:
  - 상단 스위치를 끄면 `mode = MUTE`로 전환하고 예약 알람을 즉시 취소한다.
  - 상단 스위치를 켜면 `mode = lastActiveMode`로 복원하고 다음 정각을 즉시 예약한다.
  - 칩에서 `무음`을 고르면 상단 스위치가 OFF로 동기화되고, 다른 모드를 고르면 자동으로 ON + `lastActiveMode` 갱신 + 재예약된다.

#### 모드별 실행 규칙 (`ChimeActionResolver`)
- **공통 차단 (설계자 결정)**: 방해금지(DND: `currentInterruptionFilter`가 `INTERRUPTION_FILTER_PRIORITY`, `NONE`, `ALARMS`일 때) 또는 통화 중(`AudioManager.mode`가 `MODE_IN_CALL`, `MODE_IN_COMMUNICATION`, `MODE_RINGTONE`일 때)에는 **모든 모드에서 시보 실행을 건너뛰되, 다음 정각 예약은 유지**한다.
- **`FOLLOW_SYSTEM`**:
  - `RINGER_MODE_NORMAL` → 선택한 시보음 재생 (`AudioAttributes.USAGE_NOTIFICATION`)
  - `RINGER_MODE_VIBRATE` → 선택한 진동 패턴 실행 (`VibrationAttributes.USAGE_NOTIFICATION`)
  - `RINGER_MODE_SILENT` → 건너뜀
- **`SOUND` (수동 고정, 설계자 결정)**:
  - `RINGER_MODE_NORMAL` → `AudioAttributes.USAGE_NOTIFICATION`으로 자연스러운 알림 볼륨 재생
  - `RINGER_MODE_VIBRATE` / `RINGER_MODE_SILENT` → 사용자가 명시적으로 소리를 선택한 의도를 반영해 `AudioAttributes.USAGE_ALARM` + 완화된 게인(`0.5f`)으로 짧게 재생
- **`VIBRATE` (수동 고정, 설계자 결정)**:
  - 기기 `ringerMode`와 무관하게 `VibrationAttributes.USAGE_ALARM`으로 진동 실행 (무음 모드에서 OS가 `USAGE_NOTIFICATION` 진동을 차단하는 현상 방지)
- **`SOUND_AND_VIBRATE` (수동 고정)**: `SOUND` 규칙과 `VIBRATE` 규칙을 함께 실행
- **`MUTE`**: 알람 자체를 예약하지 않음

### 5.2 활동 시간대 (`ActiveHours`)
- **기본값 (설계자 결정)**: `isAllDay = false`, `startHour = 9`, `endHour = 22` (`0..23` 정수)
- **판정 규칙 (양끝 포함, inclusive)**:
  - `isAllDay == true` → 00:00~23:00 모든 정각
  - `startHour <= endHour` → `hour in startHour..endHour` (예: `09:00 ~ 22:00`이면 09시 첫 울림, 22시 마지막 울림; `startHour == endHour`이면 하루 1회 해당 정각)
  - `startHour > endHour` (자정 넘김 지원) → `hour >= startHour || hour <= endHour` (예: `22:00 ~ 02:00`이면 22, 23, 00, 01, 02시 울림)
- **다음 정각 계산 (`NextChimeCalculator`)**:
  - `java.time.ZonedDateTime` 기반으로 서머타임(DST)·시간대 변경을 안전하게 처리한다.
  - 기준 시각 `base = max(now, lastExpectedTrigger)`에서 `base.plusSeconds(1)` 이후 가장 가까운 유효 정각을 반환해 동일 정각 중복 발사를 원천 차단한다.

### 5.3 시보음 프리셋 (5종) 및 진동 패턴 프리셋 (4종)
- **시보음 프리셋 (설계자 결정 — 순수 Kotlin PCM 합성 + `AudioTrack(MODE_STATIC)`, 44.1kHz 16-bit Mono, 모두 1.5초 이하)**:
  1. `SOFT_BELL` (**맑은 종소리 — 기본값**, ~0.9초): 기본음 + 은은한 배음 감쇠
  2. `GENTLE_CHIME` (**딩동**, ~1.0초): 부드러운 2음 하강 차임
  3. `WATER_DROP` (**물방울**, ~0.35초): 짧고 경쾌한 피치 스윕 톤
  4. `WOOD_TICK` (**우드블록**, ~0.45초): 절제된 짧은 2타
  5. `DIGITAL_BEEP` (**전자시계**, ~0.4초): 클래식 전자손목시계 스타일 짧은 2연음
  - 모든 파형 시작·끝에 `>= 5ms` 페이드 인/아웃을 적용해 클릭·팝 노이즈를 제거한다.
  - 백그라운드 재생 시 `requestAudioFocus()`는 호출하지 않고(Android 15+ 백그라운드 포커스 차단 회피) 1초 안팎으로 스치듯 재생한다.
- **진동 패턴 프리셋 (설계자 결정 — API 26+ `VibrationEffect`, 모두 1.0초 이하)**:
  1. `SINGLE_TAP` (**가볍게 한 번 — 기본값**): `[0, 120]`
  2. `DOUBLE_TAP` (**톡톡 두 번**): `[0, 80, 100, 80]`
  3. `GENTLE_PULSE` (**부드러운 파동**): `[0, 220]` (진폭 제어 지원 기기에서는 부드러운 램프 파형)
  4. `FIRM_DOUBLE` (**또렷한 두 번**): `[0, 180, 120, 180]`
  - `vibrator.hasVibrator() == false`인 기기에서는 예외 없이 안전하게 무시한다.
- **진동 세기 (v1.2.0 추가 — 5단계, `ChimeSettings.vibrationIntensity` `1..5`, 기본값 `3`)**:
  - 단계별 배율 `0.4 / 0.7 / 1.0 / 1.3 / 1.6`. 기본값 3단계는 위 패턴 원본과 완전히 같다(기존 사용자 체감 변화 없음).
  - 진폭 제어 지원 기기: 진폭에 배율을 곱한다(`1..255`로 제한). 배율을 곱한 최대 진폭이 255를 넘으면 넘는 비율만큼(최대 1.5배) 펄스 길이를 늘려, 이미 최대 진폭인 패턴도 강한 단계에서 더 세게 느껴지게 한다.
  - 진폭 제어 미지원 기기(`hasAmplitudeControl() == false`): 켜짐 구간의 길이에 배율을 곱해(최소 30ms) 세기를 대신한다.
  - 슬라이더를 놓으면 저장과 함께 현재 패턴을 새 세기로 1회 미리 울린다. 기기 설정의 진동 세기(사용 유형별)는 OS가 추가로 적용한다.
- **미리듣기 / 테스트 UX**:
  - 시보음 항목을 탭하면 즉시 해당 시보음 1회 미리듣기(이전 미리듣기 진행 중이면 취소 후 재생; 포그라운드 UI이므로 사용자가 바로 확인할 수 있게 `USAGE_MEDIA`로 재생).
  - 진동 패턴 항목을 탭하면 즉시 해당 패턴 1회 미리느끼기.
  - 하단 **"현재 설정으로 테스트"** 버튼: 현재 `ChimeMode` + 실제 기기 상태 규칙(`ChimeActionResolver`) 그대로 시보 실행. 단, `MUTE`이거나 기기 무음·방해금지·통화 상태로 인해 건너뛰어질 경우 스낵바로 이유를 짧게 안내한다.

### 5.4 알람 실행 흐름, 연쇄 예약 및 자동 복구

```mermaid
flowchart TD
    A["정각 알람 도착 (HourlyChimeReceiver)"] --> B["goAsync 및 짧은 WakeLock 획득 (5초)"]
    B --> C["DataStore에서 최신 설정 로드"]
    C --> D{"mode != MUTE?"}
    D -- "아니오" --> Z["WakeLock 해제 및 finish"]
    D -- "예" --> E["다음 유효 정각 즉시 연쇄 예약"]
    E --> F{"지연 시간 2분 초과?"}
    F -- "예" --> Z
    F -- "아니오" --> G["ChimeActionResolver 판정 (DND / 통화 / 모드)"]
    G --> H{"실행 액션?"}
    H -- "건너뜀" --> Z
    H -- "진동만" --> I["리시버에서 Vibrator 직접 실행"] --> Z
    H -- "소리 포함" --> J{"API 37 이상?"}
    J -- "아니오 (API 26-36)" --> K["리시버에서 AudioTrack (+진동) 직접 실행"] --> Z
    J -- "예 (API 37+)" --> L["ChimePlaybackService 시작 (specialUse, 10초 지연 알림)"]
    L --> M["1-2초 시보음 (+진동) 완료 후 stopForeground & stopSelf"]
    M --> Z
```

- **단일 예약 보장**: 고정 `requestCode = 1001`, `FLAG_UPDATE_CURRENT or FLAG_IMMUTABLE`의 `PendingIntent` 1건만 유지.
- **지연 허용 오차 (설계자 결정)**: `nowMillis - expectedTriggerMillis > 120_000L` (2분 초과 지연)이면 늦은 시보를 생략하고 다음 정각만 예약.
- **자동 복구 (`RescheduleReceiver`)**: 아래 브로드캐스트 수신 시 저장된 설정을 읽어 활성화 상태면 즉시 다음 정각을 재예약한다.
  - `ACTION_BOOT_COMPLETED`
  - `ACTION_TIME_CHANGED` (`TIME_SET`)
  - `ACTION_TIMEZONE_CHANGED`
  - `ACTION_MY_PACKAGE_REPLACED`
  - `AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`
- **API 37+ 서비스 예외 방어**: 드물게 FGS 시작 예외(`ForegroundServiceStartNotAllowedException`)가 발생하더라도 크래시하지 않고, 진동이 허용된 상황이면 진동 폴백 후 안전 종료한다.

### 5.5 화면 구성 (단일 화면, Material 3)

```text
+------------------------------------------+
|  정각 시보                                |
+------------------------------------------+
|  [!] 정확한 알람 권한이 필요합니다  [설정] |  <- 미허용 시에만 노출
+------------------------------------------+
|  ┌────────────────────────────────────┐  |
|  │  정각 알림                    [ON] │  |
|  │  다음 시보: 오늘 오후 8:00          │  |
|  └────────────────────────────────────┘  |
|                                          |
|  알림 방식                                |
|  [폰 모드 따르기] [소리] [진동]            |
|  [소리+진동] [무음]                       |
|  ⓘ 소리 모드→시보음, 진동→진동, 무음→건너뜀 |
|                                          |
|  활동 시간                                |
|  ┌────────────────────────────────────┐  |
|  │  24시간 알림                 [OFF] │  |
|  │  시작: 09:00   ~   종료: 22:00      │  |
|  └────────────────────────────────────┘  |
|                                          |
|  시보음 (탭하여 미리듣기)                 |
|  ┌────────────────────────────────────┐  |
|  │  (●) 맑은 종소리   ( ) 딩동         │  |
|  │  ( ) 물방울        ( ) 우드블록     │  |
|  │  ( ) 전자시계                       │  |
|  └────────────────────────────────────┘  |
|                                          |
|  진동 패턴 (탭하여 미리느끼기)            |
|  ┌────────────────────────────────────┐  |
|  │  (●) 가볍게 한 번  ( ) 톡톡 두 번   │  |
|  │  ( ) 부드러운 파동 ( ) 또렷한 두 번 │  |
|  └────────────────────────────────────┘  |
|                                          |
|         [ 현재 설정으로 테스트 ]          |
|  ⓘ 정각이 밀린다면? 배터리 최적화 제외 ↗  |  <- 미제외 시에만 조용히 노출
+------------------------------------------+
```

- **권한 UX**: `canScheduleExactAlarms() == false`일 때만 상단 배너 표시 → 탭 시 `Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM` 이동, 앱 복귀(`ON_RESUME`) 시 자동 재검사 및 즉시 예약.
- **절전 안내 UX**: `!powerManager.isIgnoringBatteryOptimizations(packageName)`일 때만 하단 보조 링크 표시 → 탭 시 `Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS` 이동.

### 5.6 아키텍처 및 패키지 경계 (`com.hourlychime`)
- `data/`: `ChimeSettings`, `SettingsRepository` (Preferences DataStore)
- `domain/`: `ChimeMode`, `ChimeSound`, `VibrationPattern`, `ActiveHours`, `NextChimeCalculator`, `ChimeActionResolver` (순수 Kotlin — JVM 단위 테스트 대상)
- `alarm/`: `ChimeScheduler`, `HourlyChimeReceiver`, `RescheduleReceiver`
- `playback/`: `ChimeToneGenerator` (순수 Kotlin PCM 합성 — JVM 단위 테스트 대상), `ChimePlayer` (`AudioTrack` + `Vibrator`), `ChimePlaybackService` (API 37+ 소리 전용 단기 `specialUse` FGS)
- `ui/`: `MainViewModel`, `MainScreen`, Material 3 테마

---

## 6. 설계자 결정 항목 (검토 시 확인 포인트)

사용자가 직접 지정하지 않아 설계자가 합리적으로 결정한 항목들입니다. 변경을 원하시면 구현 전에 바로 수정할 수 있습니다.

1. **방해금지(DND)·통화 중 공통 차단**: 모든 알림 방식에서 DND·통화 중에는 시보를 건너뛰고 다음 정각 예약만 유지.
2. **수동 `소리` 모드 + 기기 진동/무음 상태 처리**: 기기가 소리 모드면 알림 스트림(`USAGE_NOTIFICATION`), 기기가 진동·무음 모드여도 사용자가 명시적으로 `소리`를 골랐으면 `USAGE_ALARM` + 50% 게인으로 짧게 재생.
3. **수동 `진동` 모드**: 기기가 무음이어도 진동이 차단되지 않도록 `VibrationAttributes.USAGE_ALARM` 사용 (`폰 모드 따르기`에서는 `USAGE_NOTIFICATION` 사용).
4. **ON/OFF 스위치와 `무음` 모드 통합**: 상단 스위치를 끄면 `무음`과 동기화되고, 다시 켜면 직전 활성 모드(`lastActiveMode`)로 복원.
5. **활동 시간 기본값 및 경계**: 기본 `09:00 ~ 22:00` 양끝 포함, 자정 넘김 범위 지원, 2분 초과 지연 알람은 생략.
6. **시보음·진동 프리셋 구성**: 저작권·파일 부담 없는 순수 Kotlin PCM 합성 5종(맑은 종소리/딩동/물방울/우드블록/전자시계, 1.5초 이하) + 진동 패턴 4종(1.0초 이하).
7. **기술 스택 및 SDK 타겟**: Kotlin + Jetpack Compose(Material 3) + DataStore, `minSdk 26` / `compileSdk 36` / `targetSdk 36`.

---

## 7. 빌더에게 위임하는 사항 (What's Left to the Builder)

- Gradle 버전 카탈로그(`libs.versions.toml`), AGP/Kotlin/Compose 호환 버전 선정 및 로컬 Android Studio JBR(Java 25) 기준 빌드 설정
- 앱 아이콘, Material 3 다크/라이트 및 다이내믹 컬러 세부 스타일링, 시작/종료 시각 선택 피커 UI 형태
- 5종 PCM 시보음의 세부 주파수·배음·엔벨로프 파라미터 튜닝 (단, 귀로 명확히 구분되고 부드러운 톤 유지)
- 단위 테스트(`NextChimeCalculator`, `ChimeActionResolver`, `ChimeToneGenerator`) 및 빌드/실행 검증 구성
